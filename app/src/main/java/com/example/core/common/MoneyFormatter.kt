package com.example.core.common

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/**
 * Exact monetary formatting and parsing using minor currency units (paise = 1/100 INR).
 * Zero floating-point arithmetic is used for stored financial amounts.
 */
object MoneyFormatter {

    fun currencySymbol(code: String = "INR"): String = when (code.uppercase()) {
        "INR" -> "₹"
        "USD" -> "$"
        "EUR" -> "€"
        "GBP" -> "£"
        "AED" -> "د.إ"
        else -> "$code "
    }

    /**
     * Parses user-entered decimal string (e.g. "15000.50") into exact minor units (paise = 1500050L).
     */
    fun parseToPaise(input: String): Long {
        val cleaned = input.trim().replace(",", "").replace("₹", "").replace("$", "")
        if (cleaned.isEmpty()) return 0L
        return try {
            val bd = BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP)
            bd.movePointRight(2).longValueExact()
        } catch (_: Exception) {
            0L
        }
    }

    fun rupeesToPaise(rupees: Long): Long = rupees * 100L

    fun paiseToDecimalString(paise: Long): String {
        val bd = BigDecimal.valueOf(paise, 2)
        return bd.toPlainString()
    }

    /**
     * Formats paise into Indian numbering format: ₹12,34,567 or ₹12,34,567.50
     */
    fun format(
        paise: Long,
        currencyCode: String = "INR",
        showDecimals: Boolean = false,
        showPlusSign: Boolean = false
    ): String {
        val isNegative = paise < 0
        val absPaise = abs(paise)
        val wholeUnits = absPaise / 100L
        val cents = absPaise % 100L
        val symbol = currencySymbol(currencyCode)

        val formattedWhole = if (currencyCode.equals("INR", ignoreCase = true)) {
            formatIndianNumber(wholeUnits)
        } else {
            formatInternationalNumber(wholeUnits)
        }

        val decimalPart = if (showDecimals || cents != 0L) {
            ".%02d".format(cents)
        } else {
            ""
        }

        val prefix = when {
            isNegative -> "-$symbol"
            showPlusSign && paise > 0 -> "+$symbol"
            else -> symbol
        }
        return "$prefix$formattedWhole$decimalPart"
    }

    /**
     * Compact Indian format: ₹1.25L, ₹2.4Cr, ₹15.5K
     */
    fun formatCompact(paise: Long, currencyCode: String = "INR"): String {
        val isNegative = paise < 0
        val absRupees = abs(paise) / 100.0
        val symbol = currencySymbol(currencyCode)
        val sign = if (isNegative) "-" else ""

        return if (currencyCode.equals("INR", ignoreCase = true)) {
            when {
                absRupees >= 1_00_00_000.0 -> "$sign$symbol%.2fCr".format(absRupees / 1_00_00_000.0)
                absRupees >= 1_00_000.0 -> "$sign$symbol%.2fL".format(absRupees / 1_00_000.0)
                absRupees >= 1_000.0 -> "$sign$symbol%.1fK".format(absRupees / 1_000.0)
                else -> format(paise, currencyCode)
            }
        } else {
            when {
                absRupees >= 1_000_000.0 -> "$sign$symbol%.2fM".format(absRupees / 1_000_000.0)
                absRupees >= 1_000.0 -> "$sign$symbol%.1fK".format(absRupees / 1_000.0)
                else -> format(paise, currencyCode)
            }
        }
    }

    fun formatIndianNumber(number: Long): String {
        val str = number.toString()
        if (str.length <= 3) return str
        val lastThree = str.takeLast(3)
        val rest = str.dropLast(3)
        val grouped = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$grouped,$lastThree"
    }

    private fun formatInternationalNumber(number: Long): String {
        return number.toString().reversed().chunked(3).joinToString(",").reversed()
    }

    /**
     * Indian Rupee Amount in Words for GST Invoices.
     * Example: 1542050L -> "Rupees Fifteen Thousand Four Hundred Twenty and Fifty Paise Only"
     */
    fun toIndianWords(paise: Long): String {
        val absPaise = abs(paise)
        val rupees = absPaise / 100L
        val remPaise = (absPaise % 100L).toInt()
        if (rupees == 0L && remPaise == 0) return "Rupees Zero Only"

        val parts = mutableListOf<String>()
        if (rupees > 0) {
            parts.add("Rupees ${convertIndianIntegerToWords(rupees)}")
        }
        if (remPaise > 0) {
            parts.add("${convertBelowThousand(remPaise)} Paise")
        }
        return parts.joinToString(" and ") + " Only"
    }

    private val ONES = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
        "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
        "Seventeen", "Eighteen", "Nineteen"
    )
    private val TENS = arrayOf(
        "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    )

    private fun convertBelowThousand(n: Int): String {
        if (n == 0) return ""
        return when {
            n < 20 -> ONES[n]
            n < 100 -> "${TENS[n / 10]}${if (n % 10 > 0) " ${ONES[n % 10]}" else ""}"
            else -> "${ONES[n / 100]} Hundred${if (n % 100 > 0) " ${convertBelowThousand(n % 100)}" else ""}"
        }
    }

    private fun convertIndianIntegerToWords(num: Long): String {
        if (num == 0L) return "Zero"
        var n = num
        val words = mutableListOf<String>()
        val crores = (n / 1_00_00_000L).toInt()
        n %= 1_00_00_000L
        if (crores > 0) words.add("${convertIndianIntegerToWords(crores.toLong())} Crore")

        val lakhs = (n / 1_00_000L).toInt()
        n %= 1_00_000L
        if (lakhs > 0) words.add("${convertBelowThousand(lakhs)} Lakh")

        val thousands = (n / 1_000L).toInt()
        n %= 1_000L
        if (thousands > 0) words.add("${convertBelowThousand(thousands)} Thousand")

        if (n > 0) words.add(convertBelowThousand(n.toInt()))
        return words.joinToString(" ")
    }
}
