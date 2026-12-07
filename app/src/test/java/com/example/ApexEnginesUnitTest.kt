package com.example

import com.example.core.accounting.*
import com.example.core.common.ApexDate
import com.example.core.common.ApexYearMonth
import com.example.core.common.MoneyFormatter
import com.example.core.forecasting.*
import com.example.core.recurrence.*
import org.junit.Assert.*
import org.junit.Test

class ApexEnginesUnitTest {

    // ==========================================
    // 1. Recurrence Engine Tests
    // ==========================================

    @Test
    fun `monthly bill on 31st clamps properly for Feb leap year and 30-day months`() {
        val rule = RecurrenceRuleSpec(
            ruleId = "rent_31",
            title = "Month End Rent",
            category = "Housing",
            defaultAmountPaise = 15_000_00L,
            frequency = RecurrenceFrequency.MONTHLY,
            dayOfMonth = 31,
            startDate = ApexDate(2024, 1, 31)
        )
        val occs = RecurrenceEngine.generateOccurrences(
            rule = rule,
            windowStart = ApexDate(2024, 1, 1),
            windowEnd = ApexDate(2025, 3, 31)
        )
        val dates = occs.map { it.effectiveDueDate.toIsoString() }
        assertTrue(dates.contains("2024-01-31"))
        assertTrue("2024 is leap year -> Feb 29", dates.contains("2024-02-29"))
        assertTrue("April clamps to 30", dates.contains("2024-04-30"))
        assertTrue("2025 is non-leap -> Feb 28", dates.contains("2025-02-28"))
        assertEquals("All occurrence keys must be unique", occs.size, occs.map { it.occurrenceKey }.toSet().size)
    }

    @Test
    fun `paused rule generates zero occurrences and revisions update future amounts`() {
        val paused = RecurrenceRuleSpec(
            ruleId = "p1",
            title = "Paused Sub",
            category = "Subscriptions",
            defaultAmountPaise = 500_00L,
            frequency = RecurrenceFrequency.MONTHLY,
            startDate = ApexDate(2026, 1, 5),
            isPaused = true
        )
        assertTrue(RecurrenceEngine.generateOccurrences(paused, ApexDate(2026, 1, 1), ApexDate(2026, 12, 31)).isEmpty())

        val revised = paused.copy(
            ruleId = "r1",
            isPaused = false,
            revisions = listOf(AmountRevision(ApexDate(2026, 4, 1), 650_00L)),
            exceptions = mapOf("r1_2026-02-05" to RecurrenceException("r1_2026-02-05", isSkipped = true))
        )
        val occs = RecurrenceEngine.generateOccurrences(revised, ApexDate(2026, 1, 1), ApexDate(2026, 5, 31))
        assertEquals(500_00L, occs.first { it.occurrenceKey == "r1_2026-01-05" }.amountPaise)
        assertTrue(occs.first { it.occurrenceKey == "r1_2026-02-05" }.isSkipped)
        assertEquals(650_00L, occs.first { it.occurrenceKey == "r1_2026-04-05" }.amountPaise)
    }

    // ==========================================
    // 2. Forecasting & What-If Engine Tests
    // ==========================================

    @Test
    fun `monthly forecast performs exact balance rollover and detects shortfalls`() {
        val start = ApexYearMonth(2026, 1)
        val salaryRule = RecurrenceRuleSpec(
            ruleId = "sal",
            title = "Salary",
            category = "Salary",
            defaultAmountPaise = 50_000_00L,
            frequency = RecurrenceFrequency.MONTHLY,
            dayOfMonth = 1,
            startDate = ApexDate(2026, 1, 1)
        )
        val rentRule = RecurrenceRuleSpec(
            ruleId = "rent",
            title = "Rent",
            category = "Housing",
            defaultAmountPaise = 20_000_00L,
            frequency = RecurrenceFrequency.MONTHLY,
            dayOfMonth = 5,
            startDate = ApexDate(2026, 1, 5)
        )
        val bigOneTime = ForecastInputEvent(
            id = "laptop",
            title = "Laptop Purchase",
            category = "Shopping",
            date = ApexDate(2026, 2, 10),
            amountPaise = 100_000_00L,
            type = ForecastItemType.ONE_TIME_BILL,
            isInflow = false
        )

        val rows = ForecastEngine.buildMonthlyForecast(
            startMonth = start,
            monthCount = 3,
            currentActualLiquidBalancePaise = 10_000_00L,
            events = listOf(bigOneTime),
            recurringBillRules = listOf(rentRule),
            recurringIncomeRules = listOf(salaryRule),
            today = ApexDate(2026, 1, 1)
        )

        // Jan: 10k + 50k - 20k = 40k
        assertEquals(10_000_00L, rows[0].openingBalancePaise)
        assertEquals(40_000_00L, rows[0].projectedClosingBalancePaise)
        assertFalse(rows[0].hasShortfall)

        // Feb: 40k + 50k - 20k - 100k = -30k (Shortfall!)
        assertEquals(40_000_00L, rows[1].openingBalancePaise)
        assertEquals(-30_000_00L, rows[1].projectedClosingBalancePaise)
        assertTrue(rows[1].hasShortfall)

        // Mar: -30k + 50k - 20k = 0
        assertEquals(-30_000_00L, rows[2].openingBalancePaise)
        assertEquals(0L, rows[2].projectedClosingBalancePaise)

        // What-If Simulation: +15k salary/mo eliminates shortfall in Mar and improves end balance by +45k
        val sim = ForecastEngine.simulateWhatIf(rows, WhatIfAdjustment(salaryMonthlyDeltaPaise = 15_000_00L))
        assertEquals(45_000_00L, sim.endBalanceDeltaPaise)
    }

    @Test
    fun `paid bill is never double counted in cash rollover`() {
        val start = ApexYearMonth(2026, 5)
        val paidBill = ForecastInputEvent(
            id = "b1",
            title = "Electricity",
            category = "Utilities",
            date = ApexDate(2026, 5, 10),
            amountPaise = 3_000_00L,
            type = ForecastItemType.RECURRING_BILL,
            isInflow = false,
            isPaidOrReceived = true,
            paidAmountPaise = 3_000_00L
        )
        val rows = ForecastEngine.buildMonthlyForecast(
            startMonth = start,
            monthCount = 1,
            currentActualLiquidBalancePaise = 20_000_00L,
            events = listOf(paidBill),
            today = ApexDate(2026, 5, 12)
        )
        // Liquid balance ALREADY reflects the paid bill, so projected closing stays 20,000
        assertEquals(20_000_00L, rows[0].projectedClosingBalancePaise)
        assertEquals(3_000_00L, rows[0].actualExpensesPaise)
        assertEquals(0L, rows[0].pendingBillsPaise)
    }

    // ==========================================
    // 3. Double-Entry Accounting, EMI & GST Tests
    // ==========================================

    @Test
    fun `double entry journals are strictly balanced across all transaction types`() {
        val d = ApexDate(2026, 6, 1)
        val j1 = AccountingEngine.recordIncome(d, "inc1", 80_000_00L, "Salary")
        val j2 = AccountingEngine.recordAccountTransfer(d, "tr1", 10_000_00L, "HDFC", "ICICI Card", isCreditCardRepayment = true)
        val j3 = AccountingEngine.recordSalesInvoice(d, "inv1", "INV-0001", 10_000_00L, 1_800_00L, cogsPaise = 6_000_00L)
        val j4 = AccountingEngine.recordCustomerReceipt(d, "rcp1", "Sharma Traders", 11_800_00L)

        assertTrue(j1.isBalanced)
        assertTrue(j2.isBalanced)
        assertTrue(j3.isBalanced)
        assertTrue(j4.isBalanced)
        assertEquals(17_800_00L, j3.totalDebitPaise)
    }

    @Test
    fun `weighted average cost and Indian GST intra-state vs inter-state are exact`() {
        val avg = AccountingEngine.computeWeightedAverageCostPaise(10.0, 100_00L, 10.0, 200_00L)
        assertEquals(150_00L, avg)

        val items = listOf(InvoiceLineInput("Widget", "8471", 2.0, "Pcs", 500_00L, gstRatePercent = 18.0))
        val intra = GstCalculator.calculateInvoice(items, isGstEnabled = true, isInterState = false)
        assertEquals(1000_00L, intra.subtotalTaxablePaise)
        assertEquals(90_00L, intra.totalCgstPaise)
        assertEquals(90_00L, intra.totalSgstPaise)
        assertEquals(0L, intra.totalIgstPaise)
        assertEquals(1180_00L, intra.grandTotalPaise)

        val inter = GstCalculator.calculateInvoice(items, isGstEnabled = true, isInterState = true)
        assertEquals(0L, inter.totalCgstPaise)
        assertEquals(180_00L, inter.totalIgstPaise)
        assertEquals(1180_00L, inter.grandTotalPaise)
    }

    @Test
    fun `loan amortization reaches zero closing balance and money formatting matches Indian standard`() {
        val summary = LoanCalculator.generateAmortizationSchedule(
            principalPaise = 100_000_00L,
            annualInterestRatePercent = 12.0,
            tenureMonths = 12,
            startDate = ApexDate(2026, 1, 7)
        )
        assertEquals(12, summary.schedule.size)
        assertEquals(0L, summary.schedule.last().closingBalancePaise)
        assertTrue(summary.totalInterestPaise > 0L)

        assertEquals("₹12,34,567", MoneyFormatter.format(12_34_567_00L, "INR"))
        assertEquals("Rupees Fifteen Thousand Four Hundred Twenty Only", MoneyFormatter.toIndianWords(15_420_00L))
    }
}
