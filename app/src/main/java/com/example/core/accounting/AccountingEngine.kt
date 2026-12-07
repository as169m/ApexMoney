package com.example.core.accounting

import com.example.core.common.ApexDate
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.pow

enum class AccountClass { ASSET, LIABILITY, EQUITY, INCOME, EXPENSE }

data class JournalLineSpec(
    val accountCode: String,
    val accountName: String,
    val accountClass: AccountClass,
    val debitPaise: Long = 0L,
    val creditPaise: Long = 0L
)

data class JournalEntrySpec(
    val entryDate: ApexDate,
    val referenceType: String,
    val referenceId: String,
    val narration: String,
    val lines: List<JournalLineSpec>
) {
    val totalDebitPaise: Long get() = lines.sumOf { it.debitPaise }
    val totalCreditPaise: Long get() = lines.sumOf { it.creditPaise }
    val isBalanced: Boolean get() = totalDebitPaise == totalCreditPaise && totalDebitPaise > 0L
}

/**
 * Standard Chart of Accounts codes used across Personal & Business workspaces.
 */
object ChartOfAccounts {
    const val CASH = "1010"
    const val BANK = "1020"
    const val ACCOUNTS_RECEIVABLE = "1100"
    const val INVENTORY = "1200"
    const val CREDIT_CARD_PAYABLE = "2010"
    const val ACCOUNTS_PAYABLE = "2020"
    const val LOANS_PAYABLE = "2100"
    const val GST_OUTPUT_PAYABLE = "2200"
    const val GST_INPUT_CREDIT = "1300"
    const val OPENING_EQUITY = "3010"
    const val OWNER_CAPITAL = "3020"
    const val PERSONAL_INCOME = "4010"
    const val SALES_REVENUE = "4100"
    const val PERSONAL_EXPENSE = "5010"
    const val COGS = "5100"
    const val OPERATING_EXPENSE = "5200"
    const val INTEREST_EXPENSE = "5300"
}

/**
 * Internal Double-Entry Accounting Engine.
 * Enforces sum(debits) == sum(credits) on every posted entry.
 */
object AccountingEngine {

    fun verifyBalanced(entry: JournalEntrySpec) {
        require(entry.isBalanced) {
            "Unbalanced journal entry '${entry.narration}': DR=${entry.totalDebitPaise} != CR=${entry.totalCreditPaise}"
        }
    }

    fun recordIncome(
        date: ApexDate,
        refId: String,
        amountPaise: Long,
        narration: String,
        toCash: Boolean = false
    ): JournalEntrySpec {
        val assetCode = if (toCash) ChartOfAccounts.CASH else ChartOfAccounts.BANK
        val assetName = if (toCash) "Cash" else "Bank Account"
        return JournalEntrySpec(
            entryDate = date,
            referenceType = "INCOME",
            referenceId = refId,
            narration = narration,
            lines = listOf(
                JournalLineSpec(assetCode, assetName, AccountClass.ASSET, debitPaise = amountPaise),
                JournalLineSpec(ChartOfAccounts.PERSONAL_INCOME, "Income", AccountClass.INCOME, creditPaise = amountPaise)
            )
        ).also(::verifyBalanced)
    }

    fun recordExpense(
        date: ApexDate,
        refId: String,
        amountPaise: Long,
        narration: String,
        isCreditCard: Boolean = false,
        isBusiness: Boolean = false
    ): JournalEntrySpec {
        val expCode = if (isBusiness) ChartOfAccounts.OPERATING_EXPENSE else ChartOfAccounts.PERSONAL_EXPENSE
        val expName = if (isBusiness) "Operating Expense" else "Living Expense"
        val creditLine = if (isCreditCard) {
            JournalLineSpec(ChartOfAccounts.CREDIT_CARD_PAYABLE, "Credit Card Liability", AccountClass.LIABILITY, creditPaise = amountPaise)
        } else {
            JournalLineSpec(ChartOfAccounts.BANK, "Bank / Cash", AccountClass.ASSET, creditPaise = amountPaise)
        }
        return JournalEntrySpec(
            entryDate = date,
            referenceType = if (isBusiness) "BUSINESS_EXPENSE" else "EXPENSE",
            referenceId = refId,
            narration = narration,
            lines = listOf(
                JournalLineSpec(expCode, expName, AccountClass.EXPENSE, debitPaise = amountPaise),
                creditLine
            )
        ).also(::verifyBalanced)
    }

    /**
     * Account transfers & Savings transfers move assets without recording income or expense.
     */
    fun recordAccountTransfer(
        date: ApexDate,
        refId: String,
        amountPaise: Long,
        fromAccountName: String,
        toAccountName: String,
        isCreditCardRepayment: Boolean = false
    ): JournalEntrySpec {
        val debitLine = if (isCreditCardRepayment) {
            JournalLineSpec(ChartOfAccounts.CREDIT_CARD_PAYABLE, toAccountName, AccountClass.LIABILITY, debitPaise = amountPaise)
        } else {
            JournalLineSpec(ChartOfAccounts.BANK, toAccountName, AccountClass.ASSET, debitPaise = amountPaise)
        }
        return JournalEntrySpec(
            entryDate = date,
            referenceType = if (isCreditCardRepayment) "CC_REPAYMENT" else "TRANSFER",
            referenceId = refId,
            narration = "Transfer: $fromAccountName -> $toAccountName",
            lines = listOf(
                debitLine,
                JournalLineSpec(ChartOfAccounts.BANK, fromAccountName, AccountClass.ASSET, creditPaise = amountPaise)
            )
        ).also(::verifyBalanced)
    }

    /**
     * Accrual Sales Invoice posting (Receivable DR = Net Sales CR + GST Payable CR, plus optional COGS DR / Inventory CR).
     */
    fun recordSalesInvoice(
        date: ApexDate,
        invoiceId: String,
        invoiceNumber: String,
        taxableAmountPaise: Long,
        taxAmountPaise: Long,
        cogsPaise: Long = 0L
    ): JournalEntrySpec {
        val totalReceivable = taxableAmountPaise + taxAmountPaise
        val lines = mutableListOf(
            JournalLineSpec(ChartOfAccounts.ACCOUNTS_RECEIVABLE, "Accounts Receivable", AccountClass.ASSET, debitPaise = totalReceivable),
            JournalLineSpec(ChartOfAccounts.SALES_REVENUE, "Sales Revenue", AccountClass.INCOME, creditPaise = taxableAmountPaise)
        )
        if (taxAmountPaise > 0L) {
            lines.add(
                JournalLineSpec(ChartOfAccounts.GST_OUTPUT_PAYABLE, "GST Output Payable", AccountClass.LIABILITY, creditPaise = taxAmountPaise)
            )
        }
        if (cogsPaise > 0L) {
            lines.add(JournalLineSpec(ChartOfAccounts.COGS, "Cost of Goods Sold", AccountClass.EXPENSE, debitPaise = cogsPaise))
            lines.add(JournalLineSpec(ChartOfAccounts.INVENTORY, "Inventory Asset", AccountClass.ASSET, creditPaise = cogsPaise))
        }
        return JournalEntrySpec(
            entryDate = date,
            referenceType = "SALES_INVOICE",
            referenceId = invoiceId,
            narration = "Sales Invoice $invoiceNumber",
            lines = lines
        ).also(::verifyBalanced)
    }

    fun recordCustomerReceipt(
        date: ApexDate,
        refId: String,
        partyName: String,
        amountPaise: Long
    ): JournalEntrySpec = JournalEntrySpec(
        entryDate = date,
        referenceType = "CUSTOMER_RECEIPT",
        referenceId = refId,
        narration = "Payment received from $partyName",
        lines = listOf(
            JournalLineSpec(ChartOfAccounts.BANK, "Cash / Bank", AccountClass.ASSET, debitPaise = amountPaise),
            JournalLineSpec(ChartOfAccounts.ACCOUNTS_RECEIVABLE, "Accounts Receivable", AccountClass.ASSET, creditPaise = amountPaise)
        )
    ).also(::verifyBalanced)

    fun recordPurchaseInvoice(
        date: ApexDate,
        refId: String,
        supplierName: String,
        taxableAmountPaise: Long,
        taxAmountPaise: Long
    ): JournalEntrySpec {
        val lines = mutableListOf(
            JournalLineSpec(ChartOfAccounts.INVENTORY, "Inventory Asset", AccountClass.ASSET, debitPaise = taxableAmountPaise),
            JournalLineSpec(ChartOfAccounts.ACCOUNTS_PAYABLE, "Accounts Payable", AccountClass.LIABILITY, creditPaise = taxableAmountPaise + taxAmountPaise)
        )
        if (taxAmountPaise > 0L) {
            lines.add(JournalLineSpec(ChartOfAccounts.GST_INPUT_CREDIT, "GST Input Credit", AccountClass.ASSET, debitPaise = taxAmountPaise))
        }
        return JournalEntrySpec(
            entryDate = date,
            referenceType = "PURCHASE_INVOICE",
            referenceId = refId,
            narration = "Purchase from $supplierName",
            lines = lines
        ).also(::verifyBalanced)
    }

    /**
     * Weighted Average Cost calculation for inventory restocking.
     */
    fun computeWeightedAverageCostPaise(
        currentQty: Double,
        currentAvgCostPaise: Long,
        addedQty: Double,
        addedUnitCostPaise: Long
    ): Long {
        val totalQty = currentQty + addedQty
        if (totalQty <= 0.0) return addedUnitCostPaise
        val currentValue = BigDecimal.valueOf(currentQty).multiply(BigDecimal.valueOf(currentAvgCostPaise))
        val addedValue = BigDecimal.valueOf(addedQty).multiply(BigDecimal.valueOf(addedUnitCostPaise))
        return currentValue.add(addedValue)
            .divide(BigDecimal.valueOf(totalQty), 0, RoundingMode.HALF_UP)
            .longValueExact()
    }
}

// ==========================================
// EMI & Loan Amortization Engine
// ==========================================

data class AmortizationRow(
    val installmentNumber: Int,
    val dueDate: ApexDate,
    val emiPaise: Long,
    val principalPaise: Long,
    val interestPaise: Long,
    val closingBalancePaise: Long
)

data class LoanSummary(
    val emiPaise: Long,
    val totalPayablePaise: Long,
    val totalInterestPaise: Long,
    val schedule: List<AmortizationRow>
)

object LoanCalculator {

    fun calculateEmiPaise(
        principalPaise: Long,
        annualInterestRatePercent: Double,
        tenureMonths: Int
    ): Long {
        if (principalPaise <= 0L || tenureMonths <= 0) return 0L
        if (annualInterestRatePercent <= 0.0) {
            return BigDecimal.valueOf(principalPaise)
                .divide(BigDecimal.valueOf(tenureMonths.toLong()), 0, RoundingMode.HALF_UP)
                .longValueExact()
        }
        val monthlyRate = annualInterestRatePercent / 12.0 / 100.0
        val factor = (1.0 + monthlyRate).pow(tenureMonths)
        val emiDouble = principalPaise * monthlyRate * factor / (factor - 1.0)
        return BigDecimal.valueOf(emiDouble).setScale(0, RoundingMode.HALF_UP).longValueExact()
    }

    fun generateAmortizationSchedule(
        principalPaise: Long,
        annualInterestRatePercent: Double,
        tenureMonths: Int,
        startDate: ApexDate,
        extraPrepaymentPaise: Long = 0L,
        prepaymentAtMonth: Int = 1
    ): LoanSummary {
        val emi = calculateEmiPaise(principalPaise, annualInterestRatePercent, tenureMonths)
        val monthlyRateBd = BigDecimal.valueOf(annualInterestRatePercent)
            .divide(BigDecimal.valueOf(1200), MathContext.DECIMAL128)

        var balance = principalPaise
        val rows = mutableListOf<AmortizationRow>()
        var totalInterest = 0L
        var totalPaid = 0L

        for (i in 1..tenureMonths) {
            if (balance <= 0L) break
            val interest = BigDecimal.valueOf(balance)
                .multiply(monthlyRateBd)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()

            var principalPortion = (emi - interest).coerceAtLeast(0L)
            var actualEmi = emi
            if (principalPortion > balance || i == tenureMonths) {
                principalPortion = balance
                actualEmi = principalPortion + interest
            }

            balance -= principalPortion
            if (extraPrepaymentPaise > 0L && i == prepaymentAtMonth && balance > 0L) {
                val appliedPrep = extraPrepaymentPaise.coerceAtMost(balance)
                balance -= appliedPrep
                totalPaid += appliedPrep
            }

            totalInterest += interest
            totalPaid += actualEmi

            rows.add(
                AmortizationRow(
                    installmentNumber = i,
                    dueDate = startDate.plusMonths(i - 1),
                    emiPaise = actualEmi,
                    principalPaise = principalPortion,
                    interestPaise = interest,
                    closingBalancePaise = balance
                )
            )
        }

        return LoanSummary(
            emiPaise = emi,
            totalPayablePaise = totalPaid,
            totalInterestPaise = totalInterest,
            schedule = rows
        )
    }
}

// ==========================================
// Indian GST & Invoice Tax Engine
// ==========================================

data class InvoiceLineInput(
    val name: String,
    val hsnCode: String,
    val quantity: Double,
    val unit: String,
    val ratePaise: Long,
    val discountPercent: Double = 0.0,
    val gstRatePercent: Double = 18.0,
    val isTaxInclusive: Boolean = false
)

data class ComputedInvoiceLine(
    val input: InvoiceLineInput,
    val grossPaise: Long,
    val discountPaise: Long,
    val taxablePaise: Long,
    val cgstPaise: Long,
    val sgstPaise: Long,
    val igstPaise: Long,
    val lineTotalPaise: Long
)

data class ComputedInvoiceTotals(
    val lines: List<ComputedInvoiceLine>,
    val subtotalTaxablePaise: Long,
    val totalDiscountPaise: Long,
    val totalCgstPaise: Long,
    val totalSgstPaise: Long,
    val totalIgstPaise: Long,
    val shippingPaise: Long,
    val roundOffPaise: Long,
    val grandTotalPaise: Long
)

object GstCalculator {

    fun calculateInvoice(
        items: List<InvoiceLineInput>,
        isGstEnabled: Boolean,
        isInterState: Boolean,
        invoiceDiscountPaise: Long = 0L,
        shippingPaise: Long = 0L,
        enableRounding: Boolean = true
    ): ComputedInvoiceTotals {
        val computed = items.map { item ->
            val rawGross = BigDecimal.valueOf(item.quantity)
                .multiply(BigDecimal.valueOf(item.ratePaise))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()

            val disc = BigDecimal.valueOf(rawGross)
                .multiply(BigDecimal.valueOf(item.discountPercent))
                .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                .longValueExact()

            val afterDisc = (rawGross - disc).coerceAtLeast(0L)
            val effectiveGstRate = if (isGstEnabled) item.gstRatePercent.coerceAtLeast(0.0) else 0.0

            val taxable: Long
            val totalTax: Long
            if (item.isTaxInclusive && effectiveGstRate > 0.0) {
                val divisor = BigDecimal.ONE.add(
                    BigDecimal.valueOf(effectiveGstRate).divide(BigDecimal.valueOf(100), MathContext.DECIMAL128)
                )
                taxable = BigDecimal.valueOf(afterDisc)
                    .divide(divisor, 0, RoundingMode.HALF_UP)
                    .longValueExact()
                totalTax = afterDisc - taxable
            } else {
                taxable = afterDisc
                totalTax = BigDecimal.valueOf(taxable)
                    .multiply(BigDecimal.valueOf(effectiveGstRate))
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP)
                    .longValueExact()
            }

            val cgst: Long
            val sgst: Long
            val igst: Long
            if (isInterState) {
                cgst = 0L
                sgst = 0L
                igst = totalTax
            } else {
                cgst = totalTax / 2L
                sgst = totalTax - cgst
                igst = 0L
            }

            ComputedInvoiceLine(
                input = item,
                grossPaise = rawGross,
                discountPaise = disc,
                taxablePaise = taxable,
                cgstPaise = cgst,
                sgstPaise = sgst,
                igstPaise = igst,
                lineTotalPaise = taxable + totalTax
            )
        }

        val subTaxable = computed.sumOf { it.taxablePaise }
        val totalDisc = computed.sumOf { it.discountPaise } + invoiceDiscountPaise
        val totalCgst = computed.sumOf { it.cgstPaise }
        val totalSgst = computed.sumOf { it.sgstPaise }
        val totalIgst = computed.sumOf { it.igstPaise }
        val preRoundTotal = (subTaxable + totalCgst + totalSgst + totalIgst + shippingPaise - invoiceDiscountPaise)
            .coerceAtLeast(0L)

        val roundedGrand = if (enableRounding) {
            ((preRoundTotal + 50L) / 100L) * 100L
        } else {
            preRoundTotal
        }
        val roundOff = roundedGrand - preRoundTotal

        return ComputedInvoiceTotals(
            lines = computed,
            subtotalTaxablePaise = subTaxable,
            totalDiscountPaise = totalDisc,
            totalCgstPaise = totalCgst,
            totalSgstPaise = totalSgst,
            totalIgstPaise = totalIgst,
            shippingPaise = shippingPaise,
            roundOffPaise = roundOff,
            grandTotalPaise = roundedGrand
        )
    }
}
