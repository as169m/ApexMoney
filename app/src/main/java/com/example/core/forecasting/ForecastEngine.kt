package com.example.core.forecasting

import com.example.core.common.ApexDate
import com.example.core.common.ApexYearMonth
import com.example.core.recurrence.RecurrenceEngine
import com.example.core.recurrence.RecurrenceRuleSpec

enum class ForecastMode(val label: String, val subtitle: String) {
    CONSERVATIVE("Conservative", "Committed bills & high-confidence income only"),
    EXPECTED("Expected", "Normal recurring income, bills & planned spending"),
    OPTIMISTIC("Optimistic", "Includes optional expected income & favorable estimates")
}

enum class ForecastItemType {
    INCOME,
    RECURRING_BILL,
    ONE_TIME_BILL,
    EMI,
    CREDIT_CARD_REPAYMENT,
    SAVINGS_ALLOCATION,
    BUSINESS_RECEIVABLE,
    BUSINESS_PAYABLE,
    ESTIMATED_VARIABLE_EXPENSE
}

data class ForecastInputEvent(
    val id: String,
    val title: String,
    val category: String,
    val date: ApexDate,
    val amountPaise: Long,
    val type: ForecastItemType,
    val isInflow: Boolean,
    val isPaidOrReceived: Boolean = false,
    val paidAmountPaise: Long = 0L,
    val isOptionalIncome: Boolean = false,
    val isEstimated: Boolean = false,
    val isOverdue: Boolean = false,
    val collectionProbabilityPercent: Int = 100
)

data class ForecastDayEntry(
    val date: ApexDate,
    val id: String,
    val title: String,
    val category: String,
    val type: ForecastItemType,
    val expectedInflowPaise: Long,
    val expectedOutflowPaise: Long,
    val actualAmountPaise: Long,
    val status: String,
    val isEstimated: Boolean,
    val runningBalancePaise: Long
)

data class ForecastWeekSummary(
    val weekNumber: Int,
    val startDate: ApexDate,
    val endDate: ApexDate,
    val openingBalancePaise: Long,
    val expectedIncomePaise: Long,
    val expectedExpensesPaise: Long,
    val pendingPaymentsPaise: Long,
    val plannedSavingsPaise: Long,
    val closingBalancePaise: Long
)

data class MonthlyForecastRow(
    val yearMonth: ApexYearMonth,
    val openingBalancePaise: Long,
    val expectedIncomePaise: Long,
    val actualIncomePaise: Long,
    val recurringBillsPaise: Long,
    val oneTimeBillsPaise: Long,
    val emiPaise: Long,
    val otherExpensesPaise: Long,
    val plannedSavingsPaise: Long,
    val actualExpensesPaise: Long,
    val pendingBillsPaise: Long,
    val overdueBillsPaise: Long,
    val projectedClosingBalancePaise: Long,
    val projectedSurplusPaise: Long,
    val actualSurplusPaise: Long,
    val availableToSpendPaise: Long,
    val hasShortfall: Boolean
)

data class WhatIfAdjustment(
    val salaryMonthlyDeltaPaise: Long = 0L,
    val extraFreelanceMonthlyPaise: Long = 0L,
    val newEmiMonthlyPaise: Long = 0L,
    val rentOrBillMonthlyDeltaPaise: Long = 0L,
    val expenseReductionMonthlyPaise: Long = 0L,
    val extraSavingsMonthlyPaise: Long = 0L,
    val oneTimePurchasePaise: Long = 0L,
    val oneTimePurchaseMonthOffset: Int = 1
)

data class WhatIfComparison(
    val baselineRows: List<MonthlyForecastRow>,
    val simulatedRows: List<MonthlyForecastRow>,
    val monthlySavingsDeltaPaise: Long,
    val endBalanceDeltaPaise: Long,
    val baselineShortfallMonths: Int,
    val simulatedShortfallMonths: Int
)

/**
 * Core Financial Forecasting Engine (Personal & Business Workspaces).
 *
 * Formulas enforced:
 * - ProjectedClosing = Opening + ExpectedInflows - ExpectedOutflows
 * - ProjectedSurplus = ProjectedIncome - ProjectedExpenses
 * - ActualSurplus = ActualIncome - ActualExpenses
 * - AvailableToSpend = ProjectedFunds - ReservedCommitments - PlannedSavings
 * - Strict month-to-month rollover; never double-counts paid bills.
 */
object ForecastEngine {

    fun buildMonthlyForecast(
        startMonth: ApexYearMonth,
        monthCount: Int,
        currentActualLiquidBalancePaise: Long,
        events: List<ForecastInputEvent>,
        recurringBillRules: List<RecurrenceRuleSpec> = emptyList(),
        recurringIncomeRules: List<RecurrenceRuleSpec> = emptyList(),
        materializedOccurrenceKeys: Set<String> = emptySet(),
        mode: ForecastMode = ForecastMode.EXPECTED,
        today: ApexDate = ApexDate.today()
    ): List<MonthlyForecastRow> {
        val safeMonths = monthCount.coerceIn(1, 60)
        val windowStart = startMonth.firstDay()
        val windowEnd = startMonth.plusMonths(safeMonths - 1).lastDay()

        val allEvents = assembleAllEvents(
            windowStart = windowStart,
            windowEnd = windowEnd,
            explicitEvents = events,
            recurringBillRules = recurringBillRules,
            recurringIncomeRules = recurringIncomeRules,
            materializedOccurrenceKeys = materializedOccurrenceKeys,
            mode = mode,
            today = today
        )

        val rows = mutableListOf<MonthlyForecastRow>()
        var runningOpening = currentActualLiquidBalancePaise

        for (i in 0 until safeMonths) {
            val ym = startMonth.plusMonths(i)
            val mStart = ym.firstDay()
            val mEnd = ym.lastDay()
            val monthEvents = allEvents.filter { it.date in mStart..mEnd }

            var expectedIncome = 0L
            var actualIncome = 0L
            var recurringBills = 0L
            var oneTimeBills = 0L
            var emi = 0L
            var otherExpenses = 0L
            var plannedSavings = 0L
            var actualExpenses = 0L
            var pendingBills = 0L
            var overdueBills = 0L
            var remainingInflowForCashRollover = 0L
            var remainingOutflowForCashRollover = 0L

            for (ev in monthEvents) {
                val effectiveAmt = applyProbability(ev.amountPaise, ev.collectionProbabilityPercent)
                val remaining = (effectiveAmt - ev.paidAmountPaise).coerceAtLeast(0L)

                if (ev.isInflow) {
                    expectedIncome += effectiveAmt
                    if (ev.isPaidOrReceived) {
                        actualIncome += ev.paidAmountPaise.takeIf { it > 0 } ?: effectiveAmt
                    } else {
                        actualIncome += ev.paidAmountPaise
                        // Only future/unreceived inflows move the liquid balance forward
                        remainingInflowForCashRollover += remaining
                    }
                } else {
                    when (ev.type) {
                        ForecastItemType.RECURRING_BILL -> recurringBills += effectiveAmt
                        ForecastItemType.ONE_TIME_BILL -> oneTimeBills += effectiveAmt
                        ForecastItemType.EMI -> emi += effectiveAmt
                        ForecastItemType.SAVINGS_ALLOCATION -> plannedSavings += effectiveAmt
                        else -> otherExpenses += effectiveAmt
                    }

                    if (ev.isPaidOrReceived) {
                        actualExpenses += ev.paidAmountPaise.takeIf { it > 0 } ?: effectiveAmt
                    } else {
                        actualExpenses += ev.paidAmountPaise
                        if (ev.type != ForecastItemType.SAVINGS_ALLOCATION) {
                            if (ev.isOverdue || ev.date < today) {
                                overdueBills += remaining
                            } else {
                                pendingBills += remaining
                            }
                        }
                        remainingOutflowForCashRollover += remaining
                    }
                }
            }

            // Total projected expenses EXCLUDE savings transfers so net worth isn't distorted
            val totalProjectedExpenses = recurringBills + oneTimeBills + emi + otherExpenses
            // Rollover balance reflects remaining unposted inflows minus remaining unposted outflows (including planned savings reservation)
            val projectedClosing = runningOpening + remainingInflowForCashRollover - remainingOutflowForCashRollover
            val projectedSurplus = expectedIncome - totalProjectedExpenses
            val actualSurplus = actualIncome - actualExpenses
            val reservedCommitments = pendingBills + overdueBills
            val availableToSpend = (runningOpening + remainingInflowForCashRollover) - reservedCommitments - plannedSavings

            rows.add(
                MonthlyForecastRow(
                    yearMonth = ym,
                    openingBalancePaise = runningOpening,
                    expectedIncomePaise = expectedIncome,
                    actualIncomePaise = actualIncome,
                    recurringBillsPaise = recurringBills,
                    oneTimeBillsPaise = oneTimeBills,
                    emiPaise = emi,
                    otherExpensesPaise = otherExpenses,
                    plannedSavingsPaise = plannedSavings,
                    actualExpensesPaise = actualExpenses,
                    pendingBillsPaise = pendingBills,
                    overdueBillsPaise = overdueBills,
                    projectedClosingBalancePaise = projectedClosing,
                    projectedSurplusPaise = projectedSurplus,
                    actualSurplusPaise = actualSurplus,
                    availableToSpendPaise = availableToSpend,
                    hasShortfall = projectedClosing < 0L
                )
            )
            runningOpening = projectedClosing
        }

        return rows
    }

    fun buildDailyTimeline(
        startDate: ApexDate,
        endDate: ApexDate,
        openingBalancePaise: Long,
        events: List<ForecastInputEvent>,
        recurringBillRules: List<RecurrenceRuleSpec> = emptyList(),
        recurringIncomeRules: List<RecurrenceRuleSpec> = emptyList(),
        materializedOccurrenceKeys: Set<String> = emptySet(),
        mode: ForecastMode = ForecastMode.EXPECTED,
        today: ApexDate = ApexDate.today()
    ): List<ForecastDayEntry> {
        val allEvents = assembleAllEvents(
            windowStart = startDate,
            windowEnd = endDate,
            explicitEvents = events,
            recurringBillRules = recurringBillRules,
            recurringIncomeRules = recurringIncomeRules,
            materializedOccurrenceKeys = materializedOccurrenceKeys,
            mode = mode,
            today = today
        ).sortedWith(compareBy<ForecastInputEvent> { it.date }.thenByDescending { it.isInflow })

        var runningBalance = openingBalancePaise
        return allEvents.map { ev ->
            val effectiveAmt = applyProbability(ev.amountPaise, ev.collectionProbabilityPercent)
            val remaining = (effectiveAmt - ev.paidAmountPaise).coerceAtLeast(0L)

            if (!ev.isPaidOrReceived) {
                runningBalance += if (ev.isInflow) remaining else -remaining
            }

            val status = when {
                ev.isPaidOrReceived -> if (ev.isInflow) "Received" else "Paid"
                ev.paidAmountPaise > 0 -> "Partial"
                ev.isOverdue || ev.date < today -> "Overdue"
                else -> "Upcoming"
            }

            ForecastDayEntry(
                date = ev.date,
                id = ev.id,
                title = ev.title,
                category = ev.category,
                type = ev.type,
                expectedInflowPaise = if (ev.isInflow) effectiveAmt else 0L,
                expectedOutflowPaise = if (!ev.isInflow) effectiveAmt else 0L,
                actualAmountPaise = ev.paidAmountPaise,
                status = status,
                isEstimated = ev.isEstimated,
                runningBalancePaise = runningBalance
            )
        }
    }

    fun buildWeeklyBreakdown(
        yearMonth: ApexYearMonth,
        openingBalancePaise: Long,
        dailyEntries: List<ForecastDayEntry>
    ): List<ForecastWeekSummary> {
        val mStart = yearMonth.firstDay()
        val mEnd = yearMonth.lastDay()
        val weeks = mutableListOf<ForecastWeekSummary>()
        var cursor = mStart
        var weekNum = 1
        var runningOpening = openingBalancePaise

        while (cursor <= mEnd) {
            val wEnd = cursor.plusDays(6).let { if (it > mEnd) mEnd else it }
            val weekItems = dailyEntries.filter { it.date in cursor..wEnd }
            val expIncome = weekItems.sumOf { it.expectedInflowPaise }
            val expExpense = weekItems.filter { it.type != ForecastItemType.SAVINGS_ALLOCATION }
                .sumOf { it.expectedOutflowPaise }
            val savings = weekItems.filter { it.type == ForecastItemType.SAVINGS_ALLOCATION }
                .sumOf { it.expectedOutflowPaise }
            val pending = weekItems.filter { it.status == "Upcoming" || it.status == "Overdue" || it.status == "Partial" }
                .sumOf { (it.expectedOutflowPaise - it.actualAmountPaise).coerceAtLeast(0L) }
            val closing = weekItems.lastOrNull()?.runningBalancePaise ?: runningOpening

            weeks.add(
                ForecastWeekSummary(
                    weekNumber = weekNum,
                    startDate = cursor,
                    endDate = wEnd,
                    openingBalancePaise = runningOpening,
                    expectedIncomePaise = expIncome,
                    expectedExpensesPaise = expExpense,
                    pendingPaymentsPaise = pending,
                    plannedSavingsPaise = savings,
                    closingBalancePaise = closing
                )
            )
            runningOpening = closing
            cursor = wEnd.plusDays(1)
            weekNum++
        }
        return weeks
    }

    fun simulateWhatIf(
        baselineRows: List<MonthlyForecastRow>,
        adjustment: WhatIfAdjustment
    ): WhatIfComparison {
        if (baselineRows.isEmpty()) {
            return WhatIfComparison(emptyList(), emptyList(), 0L, 0L, 0, 0)
        }

        val simulated = mutableListOf<MonthlyForecastRow>()
        var runningOpening = baselineRows.first().openingBalancePaise

        baselineRows.forEachIndexed { idx, base ->
            val incDelta = adjustment.salaryMonthlyDeltaPaise + adjustment.extraFreelanceMonthlyPaise
            val oneTimeDelta = if (idx == adjustment.oneTimePurchaseMonthOffset) adjustment.oneTimePurchasePaise else 0L
            val expDelta = (adjustment.newEmiMonthlyPaise + adjustment.rentOrBillMonthlyDeltaPaise + oneTimeDelta - adjustment.expenseReductionMonthlyPaise)
            val savDelta = adjustment.extraSavingsMonthlyPaise

            val newIncome = (base.expectedIncomePaise + incDelta).coerceAtLeast(0L)
            val newEmi = (base.emiPaise + adjustment.newEmiMonthlyPaise).coerceAtLeast(0L)
            val newRecurring = (base.recurringBillsPaise + adjustment.rentOrBillMonthlyDeltaPaise).coerceAtLeast(0L)
            val newOneTime = (base.oneTimeBillsPaise + oneTimeDelta).coerceAtLeast(0L)
            val newOther = (base.otherExpensesPaise - adjustment.expenseReductionMonthlyPaise).coerceAtLeast(0L)
            val newSavings = (base.plannedSavingsPaise + savDelta).coerceAtLeast(0L)

            val baseNetDelta = base.projectedClosingBalancePaise - base.openingBalancePaise
            val simNetDelta = baseNetDelta + incDelta - expDelta - savDelta
            val newClosing = runningOpening + simNetDelta
            val newTotalExp = newRecurring + newOneTime + newEmi + newOther
            val newSurplus = newIncome - newTotalExp

            simulated.add(
                base.copy(
                    openingBalancePaise = runningOpening,
                    expectedIncomePaise = newIncome,
                    recurringBillsPaise = newRecurring,
                    oneTimeBillsPaise = newOneTime,
                    emiPaise = newEmi,
                    otherExpensesPaise = newOther,
                    plannedSavingsPaise = newSavings,
                    projectedClosingBalancePaise = newClosing,
                    projectedSurplusPaise = newSurplus,
                    availableToSpendPaise = base.availableToSpendPaise + incDelta - expDelta - savDelta,
                    hasShortfall = newClosing < 0L
                )
            )
            runningOpening = newClosing
        }

        val monthlyDelta = (adjustment.salaryMonthlyDeltaPaise + adjustment.extraFreelanceMonthlyPaise) -
            (adjustment.newEmiMonthlyPaise + adjustment.rentOrBillMonthlyDeltaPaise - adjustment.expenseReductionMonthlyPaise)
        val endDelta = (simulated.last().projectedClosingBalancePaise - baselineRows.last().projectedClosingBalancePaise)

        return WhatIfComparison(
            baselineRows = baselineRows,
            simulatedRows = simulated,
            monthlySavingsDeltaPaise = monthlyDelta,
            endBalanceDeltaPaise = endDelta,
            baselineShortfallMonths = baselineRows.count { it.hasShortfall },
            simulatedShortfallMonths = simulated.count { it.hasShortfall }
        )
    }

    private fun assembleAllEvents(
        windowStart: ApexDate,
        windowEnd: ApexDate,
        explicitEvents: List<ForecastInputEvent>,
        recurringBillRules: List<RecurrenceRuleSpec>,
        recurringIncomeRules: List<RecurrenceRuleSpec>,
        materializedOccurrenceKeys: Set<String>,
        mode: ForecastMode,
        today: ApexDate
    ): List<ForecastInputEvent> {
        val combined = mutableListOf<ForecastInputEvent>()

        // 1. Add explicit events filtered by mode
        for (ev in explicitEvents) {
            if (!shouldIncludeForMode(ev, mode)) continue
            // Unpaid overdue bills prior to windowStart carry into today/windowStart so shortfall is visible
            if (!ev.isPaidOrReceived && ev.isOverdue && ev.date < windowStart && windowStart <= today) {
                combined.add(ev.copy(date = today.coerceIn(windowStart, windowEnd)))
            } else if (ev.date in windowStart..windowEnd) {
                combined.add(ev)
            }
        }

        // 2. Materialize virtual future bill occurrences that aren't already materialized in DB
        for (rule in recurringBillRules) {
            val virtuals = RecurrenceEngine.generateOccurrences(rule, windowStart, windowEnd)
            for (v in virtuals) {
                if (v.isSkipped || v.occurrenceKey in materializedOccurrenceKeys) continue
                val type = if (v.isEmi) ForecastItemType.EMI else ForecastItemType.RECURRING_BILL
                val ev = ForecastInputEvent(
                    id = v.occurrenceKey,
                    title = v.title,
                    category = v.category,
                    date = v.effectiveDueDate,
                    amountPaise = v.amountPaise,
                    type = type,
                    isInflow = false,
                    isEstimated = v.isEstimated
                )
                if (shouldIncludeForMode(ev, mode)) combined.add(ev)
            }
        }

        // 3. Materialize virtual future recurring income occurrences
        for (rule in recurringIncomeRules) {
            val virtuals = RecurrenceEngine.generateOccurrences(rule, windowStart, windowEnd)
            for (v in virtuals) {
                if (v.isSkipped || v.occurrenceKey in materializedOccurrenceKeys) continue
                val ev = ForecastInputEvent(
                    id = v.occurrenceKey,
                    title = v.title,
                    category = v.category,
                    date = v.effectiveDueDate,
                    amountPaise = v.amountPaise,
                    type = ForecastItemType.INCOME,
                    isInflow = true,
                    isEstimated = v.isEstimated,
                    isOptionalIncome = v.isEstimated
                )
                if (shouldIncludeForMode(ev, mode)) combined.add(ev)
            }
        }

        return combined
    }

    private fun shouldIncludeForMode(ev: ForecastInputEvent, mode: ForecastMode): Boolean {
        return when (mode) {
            ForecastMode.CONSERVATIVE -> {
                if (ev.isInflow && ev.isOptionalIncome) false else true
            }
            ForecastMode.EXPECTED -> {
                if (ev.isInflow && ev.isOptionalIncome) false else true
            }
            ForecastMode.OPTIMISTIC -> true
        }
    }

    private fun applyProbability(amountPaise: Long, probabilityPercent: Int): Long {
        val clamped = probabilityPercent.coerceIn(0, 100)
        if (clamped == 100) return amountPaise
        return (amountPaise * clamped) / 100L
    }
}
