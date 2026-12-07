package com.example.core.recurrence

import com.example.core.common.ApexDate

enum class RecurrenceFrequency(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    BIWEEKLY("Every 2 Weeks"),
    MONTHLY("Monthly"),
    BIMONTHLY("Every 2 Months"),
    QUARTERLY("Quarterly"),
    HALF_YEARLY("Half-Yearly"),
    YEARLY("Yearly"),
    CUSTOM_DAYS("Custom Days"),
    CUSTOM_WEEKS("Custom Weeks"),
    CUSTOM_MONTHS("Custom Months"),
    LAST_DAY_OF_MONTH("Last Day of Month"),
    FIRST_WEEKDAY("First Weekday"),
    LAST_WEEKDAY("Last Weekday")
}

enum class WeekendAdjustment(val label: String) {
    NONE("No Adjustment"),
    PREVIOUS_FRIDAY("Move to Previous Friday"),
    NEXT_MONDAY("Move to Next Monday")
}

enum class AmountEstimationMode(val label: String) {
    FIXED("Fixed Amount"),
    PREVIOUS_BILL("Previous Bill"),
    AVERAGE_RECENT("Recent Average"),
    USER_FORECAST("Custom Forecast")
}

data class AmountRevision(
    val effectiveFrom: ApexDate,
    val newAmountPaise: Long
)

data class RecurrenceException(
    val occurrenceKey: String,
    val isSkipped: Boolean = false,
    val overrideAmountPaise: Long? = null,
    val overrideDueDate: ApexDate? = null
)

data class RecurrenceRuleSpec(
    val ruleId: String,
    val title: String,
    val category: String,
    val defaultAmountPaise: Long,
    val frequency: RecurrenceFrequency,
    val interval: Int = 1,
    val dayOfMonth: Int? = null,
    val startDate: ApexDate,
    val endDate: ApexDate? = null,
    val maxOccurrences: Int? = null,
    val weekendAdjustment: WeekendAdjustment = WeekendAdjustment.NONE,
    val isPaused: Boolean = false,
    val isCancelled: Boolean = false,
    val isVariable: Boolean = false,
    val estimationMode: AmountEstimationMode = AmountEstimationMode.FIXED,
    val recentPaidAmountsPaise: List<Long> = emptyList(),
    val revisions: List<AmountRevision> = emptyList(),
    val exceptions: Map<String, RecurrenceException> = emptyMap(),
    val linkedAccountId: String? = null,
    val priority: String = "NORMAL",
    val isSubscription: Boolean = false,
    val isEmi: Boolean = false
)

data class VirtualOccurrence(
    val occurrenceKey: String,
    val ruleId: String,
    val title: String,
    val category: String,
    val originalDueDate: ApexDate,
    val effectiveDueDate: ApexDate,
    val amountPaise: Long,
    val isEstimated: Boolean,
    val isSkipped: Boolean,
    val occurrenceIndex: Int,
    val linkedAccountId: String?,
    val isSubscription: Boolean = false,
    val isEmi: Boolean = false
)

/**
 * Production-grade recurring bill & income scheduling engine.
 * - Handles 31st-of-month clamping, Feb 28/29 leap years, weekend shifting.
 * - Uses deterministic occurrence keys (${ruleId}_${yyyy-MM-dd}) to guarantee zero duplicates.
 * - Supports 24–60+ months of virtual materialization without bloating SQLite.
 */
object RecurrenceEngine {

    fun generateOccurrences(
        rule: RecurrenceRuleSpec,
        windowStart: ApexDate,
        windowEnd: ApexDate
    ): List<VirtualOccurrence> {
        if (rule.isPaused || rule.isCancelled) return emptyList()
        if (windowEnd < rule.startDate) return emptyList()

        val effectiveEnd = when {
            rule.endDate != null && rule.endDate < windowEnd -> rule.endDate
            else -> windowEnd
        }

        val results = mutableListOf<VirtualOccurrence>()
        val seenKeys = HashSet<String>()
        var index = 0
        val maxSafetyIterations = 3000 // supports > 8 years of daily or 250 years of monthly

        while (index < maxSafetyIterations) {
            if (rule.maxOccurrences != null && index >= rule.maxOccurrences) break

            val rawDate = computeDateForIndex(rule, index)
            if (rawDate > effectiveEnd) break

            val adjustedDate = applyWeekendAdjustment(rawDate, rule.weekendAdjustment)
            val occKey = "${rule.ruleId}_${rawDate.toIsoString()}"

            if (seenKeys.add(occKey)) {
                val exception = rule.exceptions[occKey]
                val finalDate = exception?.overrideDueDate ?: adjustedDate

                // Include if either original or overridden date lands in requested window
                if (finalDate in windowStart..windowEnd || rawDate in windowStart..windowEnd) {
                    val baseAmount = resolveAmountForDate(rule, rawDate)
                    val finalAmount = exception?.overrideAmountPaise ?: baseAmount
                    val isEstimated = rule.isVariable && exception?.overrideAmountPaise == null

                    if (finalDate in windowStart..windowEnd) {
                        results.add(
                            VirtualOccurrence(
                                occurrenceKey = occKey,
                                ruleId = rule.ruleId,
                                title = rule.title,
                                category = rule.category,
                                originalDueDate = rawDate,
                                effectiveDueDate = finalDate,
                                amountPaise = finalAmount,
                                isEstimated = isEstimated,
                                isSkipped = exception?.isSkipped == true,
                                occurrenceIndex = index + 1,
                                linkedAccountId = rule.linkedAccountId,
                                isSubscription = rule.isSubscription,
                                isEmi = rule.isEmi
                            )
                        )
                    }
                }
            }
            index++
        }

        return results.sortedBy { it.effectiveDueDate }
    }

    fun computeDateForIndex(rule: RecurrenceRuleSpec, index: Int): ApexDate {
        val safeInterval = rule.interval.coerceAtLeast(1)
        val anchorDay = rule.dayOfMonth ?: rule.startDate.day

        return when (rule.frequency) {
            RecurrenceFrequency.DAILY -> rule.startDate.plusDays(index.toLong())
            RecurrenceFrequency.WEEKLY -> rule.startDate.plusWeeks(index.toLong())
            RecurrenceFrequency.BIWEEKLY -> rule.startDate.plusWeeks(index.toLong() * 2L)
            RecurrenceFrequency.MONTHLY -> addMonthsClamped(rule.startDate, index, anchorDay)
            RecurrenceFrequency.BIMONTHLY -> addMonthsClamped(rule.startDate, index * 2, anchorDay)
            RecurrenceFrequency.QUARTERLY -> addMonthsClamped(rule.startDate, index * 3, anchorDay)
            RecurrenceFrequency.HALF_YEARLY -> addMonthsClamped(rule.startDate, index * 6, anchorDay)
            RecurrenceFrequency.YEARLY -> addMonthsClamped(rule.startDate, index * 12, anchorDay)
            RecurrenceFrequency.CUSTOM_DAYS -> rule.startDate.plusDays(index.toLong() * safeInterval)
            RecurrenceFrequency.CUSTOM_WEEKS -> rule.startDate.plusWeeks(index.toLong() * safeInterval)
            RecurrenceFrequency.CUSTOM_MONTHS -> addMonthsClamped(rule.startDate, index * safeInterval, anchorDay)
            RecurrenceFrequency.LAST_DAY_OF_MONTH -> {
                val ym = rule.startDate.toYearMonth().plusMonths(index * safeInterval)
                ApexDate.lastDayOfMonth(ym.year, ym.month)
            }
            RecurrenceFrequency.FIRST_WEEKDAY -> {
                val ym = rule.startDate.toYearMonth().plusMonths(index * safeInterval)
                ApexDate.firstWeekdayOfMonth(ym.year, ym.month)
            }
            RecurrenceFrequency.LAST_WEEKDAY -> {
                val ym = rule.startDate.toYearMonth().plusMonths(index * safeInterval)
                ApexDate.lastWeekdayOfMonth(ym.year, ym.month)
            }
        }
    }

    private fun addMonthsClamped(start: ApexDate, monthsToAdd: Int, anchorDay: Int): ApexDate {
        val targetYm = start.toYearMonth().plusMonths(monthsToAdd)
        return ApexDate.ofClamped(targetYm.year, targetYm.month, anchorDay)
    }

    fun applyWeekendAdjustment(date: ApexDate, adjustment: WeekendAdjustment): ApexDate {
        val dow = date.dayOfWeek() // 6 = Sat, 7 = Sun
        return when (adjustment) {
            WeekendAdjustment.NONE -> date
            WeekendAdjustment.PREVIOUS_FRIDAY -> when (dow) {
                6 -> date.minusDays(1)
                7 -> date.minusDays(2)
                else -> date
            }
            WeekendAdjustment.NEXT_MONDAY -> when (dow) {
                6 -> date.plusDays(2)
                7 -> date.plusDays(1)
                else -> date
            }
        }
    }

    fun resolveAmountForDate(rule: RecurrenceRuleSpec, date: ApexDate): Long {
        // Apply latest effective-date revision first
        val applicableRevision = rule.revisions
            .filter { it.effectiveFrom <= date }
            .maxByOrNull { it.effectiveFrom }

        if (applicableRevision != null) {
            return applicableRevision.newAmountPaise
        }

        if (!rule.isVariable) return rule.defaultAmountPaise

        return when (rule.estimationMode) {
            AmountEstimationMode.FIXED, AmountEstimationMode.USER_FORECAST -> rule.defaultAmountPaise
            AmountEstimationMode.PREVIOUS_BILL ->
                rule.recentPaidAmountsPaise.lastOrNull() ?: rule.defaultAmountPaise
            AmountEstimationMode.AVERAGE_RECENT -> {
                if (rule.recentPaidAmountsPaise.isEmpty()) {
                    rule.defaultAmountPaise
                } else {
                    val sample = rule.recentPaidAmountsPaise.takeLast(6)
                    sample.sum() / sample.size
                }
            }
        }
    }

    fun monthlyEquivalentPaise(amountPaise: Long, frequency: RecurrenceFrequency, interval: Int = 1): Long {
        val safeInt = interval.coerceAtLeast(1)
        return when (frequency) {
            RecurrenceFrequency.DAILY -> amountPaise * 30L
            RecurrenceFrequency.WEEKLY -> (amountPaise * 52L) / 12L
            RecurrenceFrequency.BIWEEKLY -> (amountPaise * 26L) / 12L
            RecurrenceFrequency.MONTHLY,
            RecurrenceFrequency.LAST_DAY_OF_MONTH,
            RecurrenceFrequency.FIRST_WEEKDAY,
            RecurrenceFrequency.LAST_WEEKDAY -> amountPaise / safeInt
            RecurrenceFrequency.BIMONTHLY -> amountPaise / 2L
            RecurrenceFrequency.QUARTERLY -> amountPaise / 3L
            RecurrenceFrequency.HALF_YEARLY -> amountPaise / 6L
            RecurrenceFrequency.YEARLY -> amountPaise / 12L
            RecurrenceFrequency.CUSTOM_DAYS -> (amountPaise * 30L) / safeInt
            RecurrenceFrequency.CUSTOM_WEEKS -> (amountPaise * 52L) / (12L * safeInt)
            RecurrenceFrequency.CUSTOM_MONTHS -> amountPaise / safeInt
        }
    }
}
