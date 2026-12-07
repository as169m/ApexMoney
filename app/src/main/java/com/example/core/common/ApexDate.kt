package com.example.core.common

import java.util.Calendar
import java.util.TimeZone

/**
 * Pure Kotlin calendar date value class (API 24+ compatible, deterministic on JVM & Android).
 * Months are 1..12, days are 1..31.
 */
data class ApexDate(
    val year: Int,
    val month: Int,
    val day: Int
) : Comparable<ApexDate> {

    init {
        require(month in 1..12) { "Invalid month: $month" }
        require(day in 1..daysInMonth(year, month)) { "Invalid day $day for $year-$month" }
    }

    override fun compareTo(other: ApexDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    fun toIsoString(): String = "%04d-%02d-%02d".format(year, month, day)

    fun toDisplayString(): String {
        val m = MONTH_SHORT[month - 1]
        return "%02d %s %04d".format(day, m, year)
    }

    fun toShortString(): String = "%02d %s".format(day, MONTH_SHORT[month - 1])

    fun toYearMonth(): ApexYearMonth = ApexYearMonth(year, month)

    /** 1 = Monday ... 7 = Sunday (ISO-8601) */
    fun dayOfWeek(): Int {
        // Sakamoto's algorithm: returns 0 = Sunday .. 6 = Saturday
        val t = intArrayOf(0, 3, 2, 5, 0, 3, 5, 1, 4, 6, 2, 4)
        var y = year
        if (month < 3) y -= 1
        val dow0 = (y + y / 4 - y / 100 + y / 400 + t[month - 1] + day) % 7
        return if (dow0 == 0) 7 else dow0
    }

    fun isWeekend(): Boolean = dayOfWeek() >= 6

    fun toEpochDay(): Long {
        val y = year.toLong()
        val m = month.toLong()
        val d = day.toLong()
        val adjY = if (m <= 2) y - 1 else y
        val era = (if (adjY >= 0) adjY else adjY - 399) / 400
        val yoe = adjY - era * 400
        val doy = (153 * (m + (if (m > 2) -3 else 9)) + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    fun daysUntil(other: ApexDate): Int = (other.toEpochDay() - this.toEpochDay()).toInt()

    fun plusDays(days: Long): ApexDate = fromEpochDay(toEpochDay() + days)

    fun minusDays(days: Long): ApexDate = fromEpochDay(toEpochDay() - days)

    fun plusWeeks(weeks: Long): ApexDate = plusDays(weeks * 7L)

    fun plusMonths(months: Int): ApexDate {
        val totalMonths = (year * 12 + (month - 1)) + months
        val newYear = Math.floorDiv(totalMonths, 12)
        val newMonth = Math.floorMod(totalMonths, 12) + 1
        val clampedDay = day.coerceAtMost(daysInMonth(newYear, newMonth))
        return ApexDate(newYear, newMonth, clampedDay)
    }

    fun plusYears(years: Int): ApexDate {
        val newYear = year + years
        val clampedDay = day.coerceAtMost(daysInMonth(newYear, month))
        return ApexDate(newYear, month, clampedDay)
    }

    fun indianFinancialYear(): String {
        val startYear = if (month >= 4) year else year - 1
        val endYearShort = (startYear + 1) % 100
        return "FY %04d-%02d".format(startYear, endYearShort)
    }

    companion object {
        val MONTH_SHORT = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val MONTH_FULL = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December"
        )

        fun isLeapYear(year: Int): Boolean =
            (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

        fun daysInMonth(year: Int, month: Int): Int = when (month) {
            1, 3, 5, 7, 8, 10, 12 -> 31
            4, 6, 9, 11 -> 30
            2 -> if (isLeapYear(year)) 29 else 28
            else -> throw IllegalArgumentException("Invalid month: $month")
        }

        fun ofClamped(year: Int, month: Int, desiredDay: Int): ApexDate {
            val safeDay = desiredDay.coerceIn(1, daysInMonth(year, month))
            return ApexDate(year, month, safeDay)
        }

        fun lastDayOfMonth(year: Int, month: Int): ApexDate =
            ApexDate(year, month, daysInMonth(year, month))

        fun firstWeekdayOfMonth(year: Int, month: Int): ApexDate {
            var d = ApexDate(year, month, 1)
            while (d.isWeekend()) d = d.plusDays(1)
            return d
        }

        fun lastWeekdayOfMonth(year: Int, month: Int): ApexDate {
            var d = lastDayOfMonth(year, month)
            while (d.isWeekend()) d = d.minusDays(1)
            return d
        }

        fun fromEpochDay(epochDay: Long): ApexDate {
            val z = epochDay + 719468
            val era = (if (z >= 0) z else z - 146096) / 146097
            val doe = z - era * 146097
            val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
            var y = yoe + era * 400
            val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
            val mp = (5 * doy + 2) / 153
            val d = doy - (153 * mp + 2) / 5 + 1
            val m = mp + (if (mp < 10) 3 else -9)
            if (m <= 2) y += 1
            return ApexDate(y.toInt(), m.toInt(), d.toInt())
        }

        fun parseIso(iso: String): ApexDate {
            val parts = iso.trim().split("-")
            require(parts.size == 3) { "Invalid ISO date: $iso" }
            return ApexDate(parts[0].toInt(), parts[1].toInt(), parts[2].toInt())
        }

        fun parseIsoOrNull(iso: String?): ApexDate? = runCatching {
            if (iso.isNullOrBlank()) null else parseIso(iso)
        }.getOrNull()

        fun today(timeZoneId: String = "Asia/Kolkata"): ApexDate {
            val cal = Calendar.getInstance(TimeZone.getTimeZone(timeZoneId))
            return ApexDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH)
            )
        }
    }
}

data class ApexYearMonth(val year: Int, val month: Int) : Comparable<ApexYearMonth> {
    init {
        require(month in 1..12) { "Invalid month: $month" }
    }

    override fun compareTo(other: ApexYearMonth): Int {
        if (year != other.year) return year.compareTo(other.year)
        return month.compareTo(other.month)
    }

    fun firstDay(): ApexDate = ApexDate(year, month, 1)

    fun lastDay(): ApexDate = ApexDate.lastDayOfMonth(year, month)

    fun plusMonths(delta: Int): ApexYearMonth {
        val total = year * 12 + (month - 1) + delta
        return ApexYearMonth(Math.floorDiv(total, 12), Math.floorMod(total, 12) + 1)
    }

    fun minusMonths(delta: Int): ApexYearMonth = plusMonths(-delta)

    fun toDisplayString(): String = "${ApexDate.MONTH_FULL[month - 1]} $year"

    fun toShortString(): String = "${ApexDate.MONTH_SHORT[month - 1]} '${(year % 100).toString().padStart(2, '0')}"

    fun toIsoString(): String = "%04d-%02d".format(year, month)

    companion object {
        fun current(): ApexYearMonth = ApexDate.today().toYearMonth()
    }
}
