package com.example.core.insights

import com.example.core.common.ApexDate
import com.example.core.common.MoneyFormatter

enum class InsightSeverity { INFO, POSITIVE, WARNING, CRITICAL }

data class FinancialInsight(
    val id: String,
    val title: String,
    val message: String,
    val severity: InsightSeverity,
    val actionLabel: String? = null
)

/**
 * Pure Rule-Based Smart Financial Insights Engine (zero paid AI APIs).
 * Computes genuine insights strictly from real stored financial records.
 */
object SmartInsightsEngine {

    fun generatePersonalInsights(
        availableBalancePaise: Long,
        currentMonthExpensePaise: Long,
        previousMonthExpensePaise: Long,
        billsDueWithin7DaysCount: Int,
        billsDueWithin7DaysTotalPaise: Long,
        annualSubscriptionCostPaise: Long,
        creditCardOutstandingPaise: Long,
        creditCardLimitPaise: Long,
        emergencyFundPaise: Long,
        essentialMonthlyExpensePaise: Long,
        projectedClosingPaise: Long,
        currencyCode: String = "INR"
    ): List<FinancialInsight> {
        val list = mutableListOf<FinancialInsight>()

        if (projectedClosingPaise < 0L) {
            list.add(
                FinancialInsight(
                    id = "shortfall_alert",
                    title = "Projected Cash Shortfall",
                    message = "Upcoming commitments may leave you short by ${MoneyFormatter.format(-projectedClosingPaise, currencyCode)} this month.",
                    severity = InsightSeverity.CRITICAL,
                    actionLabel = "View Forecast"
                )
            )
        }

        if (billsDueWithin7DaysCount > 0) {
            val exceedsBalance = billsDueWithin7DaysTotalPaise > availableBalancePaise
            list.add(
                FinancialInsight(
                    id = "bills_due_7d",
                    title = "$billsDueWithin7DaysCount Bill${if (billsDueWithin7DaysCount > 1) "s" else ""} Due in 7 Days",
                    message = if (exceedsBalance) {
                        "${MoneyFormatter.format(billsDueWithin7DaysTotalPaise, currencyCode)} due soon exceeds your liquid balance."
                    } else {
                        "Total ${MoneyFormatter.format(billsDueWithin7DaysTotalPaise, currencyCode)} scheduled within the next 7 days."
                    },
                    severity = if (exceedsBalance) InsightSeverity.CRITICAL else InsightSeverity.WARNING,
                    actionLabel = "Review Bills"
                )
            )
        }

        if (previousMonthExpensePaise > 0L && currentMonthExpensePaise > previousMonthExpensePaise) {
            val pct = (((currentMonthExpensePaise - previousMonthExpensePaise) * 100L) / previousMonthExpensePaise).toInt()
            if (pct >= 10) {
                list.add(
                    FinancialInsight(
                        id = "mom_spending",
                        title = "Spending Up $pct% vs Last Month",
                        message = "You spent ${MoneyFormatter.format(currentMonthExpensePaise, currencyCode)} compared to ${MoneyFormatter.format(previousMonthExpensePaise, currencyCode)} last month.",
                        severity = InsightSeverity.WARNING
                    )
                )
            }
        }

        if (creditCardLimitPaise > 0L) {
            val utilPct = ((creditCardOutstandingPaise * 100L) / creditCardLimitPaise).toInt()
            if (utilPct >= 30) {
                list.add(
                    FinancialInsight(
                        id = "cc_utilization",
                        title = "Credit Card Utilization at $utilPct%",
                        message = if (utilPct >= 70) {
                            "High utilization (${MoneyFormatter.format(creditCardOutstandingPaise, currencyCode)}) can impact your credit score."
                        } else {
                            "Keeping utilization below 30% helps maintain a healthy credit profile."
                        },
                        severity = if (utilPct >= 70) InsightSeverity.CRITICAL else InsightSeverity.WARNING
                    )
                )
            }
        }

        if (annualSubscriptionCostPaise > 0L) {
            list.add(
                FinancialInsight(
                    id = "sub_annual",
                    title = "Annual Subscriptions: ${MoneyFormatter.format(annualSubscriptionCostPaise, currencyCode)}",
                    message = "Your active recurring subscriptions total ${MoneyFormatter.format(annualSubscriptionCostPaise / 12L, currencyCode)}/month.",
                    severity = InsightSeverity.INFO
                )
            )
        }

        if (essentialMonthlyExpensePaise > 0L && emergencyFundPaise > 0L) {
            val monthsCovered = emergencyFundPaise.toDouble() / essentialMonthlyExpensePaise.toDouble()
            list.add(
                FinancialInsight(
                    id = "emergency_runway",
                    title = "Emergency Runway: %.1f Months".format(monthsCovered),
                    message = if (monthsCovered >= 6.0) {
                        "Strong buffer! Your emergency fund covers %.1f months of expenses.".format(monthsCovered)
                    } else {
                        "Aim for 6 months of essential expenses (${MoneyFormatter.format(essentialMonthlyExpensePaise * 6L, currencyCode)})."
                    },
                    severity = if (monthsCovered >= 6.0) InsightSeverity.POSITIVE else InsightSeverity.INFO
                )
            )
        }

        return list
    }

    fun generateBusinessInsights(
        overdueReceivablesCount: Int,
        overdueReceivablesPaise: Long,
        lowStockCount: Int,
        outOfStockCount: Int,
        monthlyRevenuePaise: Long,
        estimatedNetProfitPaise: Long,
        payablesDueSoonPaise: Long,
        liquidCashBankPaise: Long,
        currencyCode: String = "INR"
    ): List<FinancialInsight> {
        val list = mutableListOf<FinancialInsight>()

        if (overdueReceivablesCount > 0 && overdueReceivablesPaise > 0L) {
            list.add(
                FinancialInsight(
                    id = "biz_overdue_rec",
                    title = "$overdueReceivablesCount Overdue Customer Payment${if (overdueReceivablesCount > 1) "s" else ""}",
                    message = "${MoneyFormatter.format(overdueReceivablesPaise, currencyCode)} is past due. Send UPI payment reminders to accelerate collections.",
                    severity = InsightSeverity.WARNING,
                    actionLabel = "Send Reminders"
                )
            )
        }

        if (lowStockCount > 0 || outOfStockCount > 0) {
            list.add(
                FinancialInsight(
                    id = "biz_low_stock",
                    title = "Inventory Alert: ${lowStockCount + outOfStockCount} Items Need Restock",
                    message = "$outOfStockCount out of stock and $lowStockCount below minimum threshold.",
                    severity = if (outOfStockCount > 0) InsightSeverity.CRITICAL else InsightSeverity.WARNING,
                    actionLabel = "View Stock"
                )
            )
        }

        if (payablesDueSoonPaise > liquidCashBankPaise && payablesDueSoonPaise > 0L) {
            list.add(
                FinancialInsight(
                    id = "biz_cash_crunch",
                    title = "Working Capital Warning",
                    message = "Supplier payables (${MoneyFormatter.format(payablesDueSoonPaise, currencyCode)}) exceed liquid cash & bank (${MoneyFormatter.format(liquidCashBankPaise, currencyCode)}).",
                    severity = InsightSeverity.CRITICAL
                )
            )
        }

        if (monthlyRevenuePaise > 0L) {
            val marginPct = ((estimatedNetProfitPaise * 100L) / monthlyRevenuePaise).toInt()
            list.add(
                FinancialInsight(
                    id = "biz_margin",
                    title = "Net Profit Margin: $marginPct%",
                    message = "Estimated net profit of ${MoneyFormatter.format(estimatedNetProfitPaise, currencyCode)} on ${MoneyFormatter.format(monthlyRevenuePaise, currencyCode)} revenue.",
                    severity = if (marginPct >= 15) InsightSeverity.POSITIVE else InsightSeverity.INFO
                )
            )
        }

        return list
    }

    fun buildPaymentReminderText(
        customerName: String,
        businessName: String,
        outstandingPaise: Long,
        dueDate: ApexDate?,
        invoiceRef: String?,
        upiId: String?,
        currencyCode: String = "INR"
    ): String {
        val amtStr = MoneyFormatter.format(outstandingPaise, currencyCode)
        val sb = StringBuilder()
        sb.appendLine("Dear $customerName,")
        sb.appendLine()
        sb.appendLine("This is a friendly payment reminder from $businessName.")
        sb.appendLine("Outstanding Amount: $amtStr")
        if (!invoiceRef.isNullOrBlank()) sb.appendLine("Reference: $invoiceRef")
        if (dueDate != null) sb.appendLine("Due Date: ${dueDate.toDisplayString()}")
        if (!upiId.isNullOrBlank()) {
            val upiUrl = buildUpiPaymentUri(
                upiId = upiId,
                payeeName = businessName,
                amountPaise = outstandingPaise,
                note = invoiceRef ?: "Payment to $businessName"
            )
            sb.appendLine()
            sb.appendLine("Pay quickly via UPI ($upiId):")
            sb.appendLine(upiUrl)
        }
        sb.appendLine()
        sb.append("Thank you for your business!")
        return sb.toString()
    }

    fun buildUpiPaymentUri(
        upiId: String,
        payeeName: String,
        amountPaise: Long? = null,
        note: String = "Payment"
    ): String {
        val encPa = java.net.URLEncoder.encode(upiId.trim(), "UTF-8")
        val encPn = java.net.URLEncoder.encode(payeeName.trim(), "UTF-8")
        val encTn = java.net.URLEncoder.encode(note.trim(), "UTF-8")
        val base = "upi://pay?pa=$encPa&pn=$encPn&cu=INR&tn=$encTn"
        return if (amountPaise != null && amountPaise > 0L) {
            "$base&am=${MoneyFormatter.paiseToDecimalString(amountPaise)}"
        } else {
            base
        }
    }
}
