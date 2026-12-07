package com.example.feature.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.accounting.ChartOfAccounts
import com.example.core.accounting.InvoiceLineInput
import com.example.core.common.ApexDate
import com.example.core.common.ApexYearMonth
import com.example.core.database.*
import com.example.core.forecasting.*
import com.example.core.insights.FinancialInsight
import com.example.core.insights.SmartInsightsEngine
import com.example.core.network.ApexSyncApi
import com.example.core.network.SyncOutboxItemDto
import com.example.core.network.SyncPushRequest
import com.example.core.preferences.UserPreferencesStore
import com.example.core.preferences.UserSettings
import com.example.core.recurrence.*
import com.example.data.ApexMoneyRepository
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class PersonalDashboardMetrics(
    val selectedMonth: ApexYearMonth = ApexYearMonth.current(),
    val availableBalancePaise: Long = 0L,
    val monthlyIncomePaise: Long = 0L,
    val monthlyExpensePaise: Long = 0L,
    val paidBillsPaise: Long = 0L,
    val pendingBillsPaise: Long = 0L,
    val overdueBillsPaise: Long = 0L,
    val upcomingBillsCount: Int = 0,
    val expectedMonthEndBalancePaise: Long = 0L,
    val projectedMonthlySavingsPaise: Long = 0L,
    val actualMonthlySurplusPaise: Long = 0L,
    val totalLoansOutstandingPaise: Long = 0L,
    val creditCardOutstandingPaise: Long = 0L,
    val creditCardLimitPaise: Long = 0L,
    val emergencyFundPaise: Long = 0L,
    val totalSavingsSavedPaise: Long = 0L,
    val totalSavingsTargetPaise: Long = 0L,
    val totalBudgetLimitPaise: Long = 0L,
    val budgetUtilizationPercent: Int = 0,
    val expenseByCategory: Map<String, Long> = emptyMap(),
    val insights: List<FinancialInsight> = emptyList()
)

data class BusinessDashboardMetrics(
    val todaySalesPaise: Long = 0L,
    val todayPurchasesPaise: Long = 0L,
    val todayCollectionsPaise: Long = 0L,
    val todayExpensesPaise: Long = 0L,
    val monthlyRevenuePaise: Long = 0L,
    val grossProfitPaise: Long = 0L,
    val estimatedNetProfitPaise: Long = 0L,
    val totalReceivablesPaise: Long = 0L,
    val totalPayablesPaise: Long = 0L,
    val cashBalancePaise: Long = 0L,
    val bankBalancePaise: Long = 0L,
    val inventoryValuePaise: Long = 0L,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0,
    val overdueInvoicesCount: Int = 0,
    val insights: List<FinancialInsight> = emptyList()
)

data class CreditAgingBuckets(
    val currentPaise: Long = 0L,
    val days1To30Paise: Long = 0L,
    val days31To60Paise: Long = 0L,
    val days61To90Paise: Long = 0L,
    val over90DaysPaise: Long = 0L
)

data class ProfitAndLossReport(
    val grossSalesPaise: Long = 0L,
    val discountsPaise: Long = 0L,
    val netSalesPaise: Long = 0L,
    val cogsPaise: Long = 0L,
    val grossProfitPaise: Long = 0L,
    val operatingExpensesPaise: Long = 0L,
    val netProfitPaise: Long = 0L
)

data class ApexUiState(
    val isLoading: Boolean = true,
    val settings: UserSettings = UserSettings(),
    val isPinUnlocked: Boolean = false,
    val workspaces: List<WorkspaceEntity> = emptyList(),
    val activeWorkspace: WorkspaceEntity? = null,
    val allAccounts: List<FinancialAccountEntity> = emptyList(),
    val accounts: List<FinancialAccountEntity> = emptyList(),
    val billerRules: List<BillerRuleEntity> = emptyList(),
    val bills: List<BillOccurrenceEntity> = emptyList(),
    val incomes: List<IncomeRecordEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val loans: List<LoanEntity> = emptyList(),
    val parties: List<PartyEntity> = emptyList(),
    val ledgerEntries: List<LedgerEntryEntity> = emptyList(),
    val products: List<ProductEntity> = emptyList(),
    val stockMovements: List<StockMovementEntity> = emptyList(),
    val invoices: List<InvoiceEntity> = emptyList(),
    val journalEntries: List<JournalEntryEntity> = emptyList(),
    val journalLines: List<JournalLineEntity> = emptyList(),
    val forecastScenarios: List<ForecastScenarioEntity> = emptyList(),
    val staffMembers: List<StaffMemberEntity> = emptyList(),
    val outboxItems: List<SyncOutboxEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val selectedMonth: ApexYearMonth = ApexYearMonth.current(),
    val forecastMode: ForecastMode = ForecastMode.EXPECTED,
    val forecastHorizonMonths: Int = 12,
    val businessCollectionProbability: Int = 80,
    val personalMetrics: PersonalDashboardMetrics = PersonalDashboardMetrics(),
    val businessMetrics: BusinessDashboardMetrics = BusinessDashboardMetrics(),
    val monthlyForecast: List<MonthlyForecastRow> = emptyList(),
    val dailyTimeline: List<ForecastDayEntry> = emptyList(),
    val weeklyBreakdown: List<ForecastWeekSummary> = emptyList(),
    val creditAging: CreditAgingBuckets = CreditAgingBuckets(),
    val profitAndLoss: ProfitAndLossReport = ProfitAndLossReport(),
    val statusMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class ApexViewModel(application: Application) : AndroidViewModel(application) {

    val database = ApexDatabase.getInstance(application)
    val repository = ApexMoneyRepository(database)
    val prefs = UserPreferencesStore(application)

    private val _selectedMonth = MutableStateFlow(ApexYearMonth.current())
    private val _forecastMode = MutableStateFlow(ForecastMode.EXPECTED)
    private val _forecastHorizon = MutableStateFlow(12)
    private val _bizCollectionProb = MutableStateFlow(80)
    private val _isPinUnlocked = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<String?>(null)

    private val activeWorkspaceIdFlow: Flow<String> = combine(
        prefs.settingsFlow,
        repository.observeWorkspaces()
    ) { settings, workspaces ->
        when {
            settings.activeWorkspaceId.isNotBlank() && workspaces.any { it.id == settings.activeWorkspaceId } ->
                settings.activeWorkspaceId
            workspaces.isNotEmpty() -> workspaces.first().id
            else -> ""
        }
    }.distinctUntilChanged()

    private val personalDataFlow = activeWorkspaceIdFlow.flatMapLatest { wsId ->
        if (wsId.isBlank()) {
            flowOf(PersonalBundle())
        } else {
            combine(
                repository.observeAccounts(wsId),
                repository.observeBillerRules(wsId),
                repository.observeBills(wsId),
                repository.observeIncome(wsId),
                repository.observeTransactions(wsId)
            ) { accounts, rules, bills, incomes, txs ->
                PersonalBundle(accounts, rules, bills, incomes, txs)
            }.combine(
                combine(
                    repository.observeBudgets(wsId),
                    repository.observeSavingsGoals(wsId),
                    repository.observeLoans(wsId),
                    repository.observeForecastScenarios(wsId)
                ) { budgets, goals, loans, scenarios ->
                    PlanningBundle(budgets, goals, loans, scenarios)
                }
            ) { p, pl -> p.copy(budgets = pl.budgets, goals = pl.goals, loans = pl.loans, scenarios = pl.scenarios) }
        }
    }

    private val businessDataFlow = activeWorkspaceIdFlow.flatMapLatest { wsId ->
        if (wsId.isBlank()) {
            flowOf(BusinessBundle())
        } else {
            combine(
                repository.observeParties(wsId),
                repository.observeAllLedgerEntries(wsId),
                repository.observeProducts(wsId),
                repository.observeStockMovements(wsId),
                repository.observeInvoices(wsId)
            ) { parties, ledger, products, stock, invoices ->
                BusinessBundle(parties, ledger, products, stock, invoices)
            }.combine(
                combine(
                    repository.observeJournalEntries(wsId),
                    repository.observeJournalLines(wsId),
                    repository.observeStaff(wsId),
                    repository.observeAuditLogs(wsId)
                ) { je, jl, staff, audit ->
                    GovernanceBundle(je, jl, staff, audit)
                }
            ) { b, g -> b.copy(journalEntries = g.je, journalLines = g.jl, staff = g.staff, auditLogs = g.audit) }
        }
    }

    private val controlFlow = combine(
        _selectedMonth,
        _forecastMode,
        _forecastHorizon,
        _bizCollectionProb,
        _isPinUnlocked
    ) { m, mode, horizon, prob, unlocked ->
        ControlState(m, mode, horizon, prob, unlocked)
    }.combine(_statusMessage) { c, msg -> c.copy(statusMessage = msg) }

    val uiState: StateFlow<ApexUiState> = combine(
        prefs.settingsFlow,
        repository.observeWorkspaces(),
        repository.observeAllAccounts(),
        repository.observeOutbox(),
        personalDataFlow,
        businessDataFlow,
        controlFlow
    ) { arr ->
        val settings = arr[0] as UserSettings
        @Suppress("UNCHECKED_CAST")
        val workspaces = arr[1] as List<WorkspaceEntity>
        @Suppress("UNCHECKED_CAST")
        val allAccounts = arr[2] as List<FinancialAccountEntity>
        @Suppress("UNCHECKED_CAST")
        val outbox = arr[3] as List<SyncOutboxEntity>
        val p = arr[4] as PersonalBundle
        val b = arr[5] as BusinessBundle
        val ctrl = arr[6] as ControlState

        val activeWs = workspaces.find { it.id == settings.activeWorkspaceId } ?: workspaces.firstOrNull()
        val today = ApexDate.today()
        val currency = activeWs?.currencyCode ?: "INR"

        // Liquid balance excludes credit card liabilities & loans
        val liquidBalance = p.accounts
            .filter { it.accountType != "CREDIT_CARD" && it.accountType != "LOAN" && it.includeInNetWorth }
            .sumOf { it.balancePaise }

        val ccOutstanding = p.accounts.filter { it.accountType == "CREDIT_CARD" }.sumOf { it.balancePaise.coerceAtLeast(0L) }
        val ccLimit = p.accounts.filter { it.accountType == "CREDIT_CARD" }.sumOf { it.creditLimitPaise }

        // Build recurrence specs for forecasting
        val billRuleSpecs = p.rules.map { it.toRecurrenceSpec() }
        val incomeRuleSpecs = p.incomes.filter { it.isRecurring }.map { inc ->
            val startD = ApexDate.parseIsoOrNull(inc.expectedDateIso) ?: today
            RecurrenceRuleSpec(
                ruleId = "inc_${inc.id}",
                title = inc.sourceName,
                category = inc.category,
                defaultAmountPaise = inc.expectedAmountPaise,
                frequency = runCatching { RecurrenceFrequency.valueOf(inc.frequency) }.getOrDefault(RecurrenceFrequency.MONTHLY),
                dayOfMonth = startD.day,
                startDate = startD,
                isVariable = inc.isOptional
            )
        }

        val explicitEvents = buildForecastInputEvents(
            isBusiness = activeWs?.type == "BUSINESS",
            bills = p.bills,
            incomes = p.incomes,
            transactions = p.transactions,
            goals = p.goals,
            invoices = b.invoices,
            collectionProbability = ctrl.bizCollectionProb,
            today = today
        )

        val materializedKeys = p.bills.map { it.occurrenceKey }.toSet()

        val forecastRows = ForecastEngine.buildMonthlyForecast(
            startMonth = ctrl.selectedMonth,
            monthCount = ctrl.forecastHorizon,
            currentActualLiquidBalancePaise = liquidBalance,
            events = explicitEvents,
            recurringBillRules = if (activeWs?.type == "BUSINESS") emptyList() else billRuleSpecs,
            recurringIncomeRules = if (activeWs?.type == "BUSINESS") emptyList() else incomeRuleSpecs,
            materializedOccurrenceKeys = materializedKeys,
            mode = ctrl.forecastMode,
            today = today
        )

        val currentMonthRow = forecastRows.firstOrNull()
        val dailyEntries = ForecastEngine.buildDailyTimeline(
            startDate = ctrl.selectedMonth.firstDay(),
            endDate = ctrl.selectedMonth.lastDay(),
            openingBalancePaise = currentMonthRow?.openingBalancePaise ?: liquidBalance,
            events = explicitEvents,
            recurringBillRules = if (activeWs?.type == "BUSINESS") emptyList() else billRuleSpecs,
            recurringIncomeRules = if (activeWs?.type == "BUSINESS") emptyList() else incomeRuleSpecs,
            materializedOccurrenceKeys = materializedKeys,
            mode = ctrl.forecastMode,
            today = today
        )
        val weekly = ForecastEngine.buildWeeklyBreakdown(
            yearMonth = ctrl.selectedMonth,
            openingBalancePaise = currentMonthRow?.openingBalancePaise ?: liquidBalance,
            dailyEntries = dailyEntries
        )

        // Personal Dashboard calculations from real records
        val mStart = ctrl.selectedMonth.firstDay().toIsoString()
        val mEnd = ctrl.selectedMonth.lastDay().toIsoString()
        val prevYm = ctrl.selectedMonth.minusMonths(1)
        val prevStart = prevYm.firstDay().toIsoString()
        val prevEnd = prevYm.lastDay().toIsoString()

        val monthTxs = p.transactions.filter { it.dateIso in mStart..mEnd }
        val prevMonthExp = p.transactions
            .filter { it.dateIso in prevStart..prevEnd && (it.type == "EXPENSE" || it.type == "BILL_PAYMENT") }
            .sumOf { it.amountPaise }

        val actualMonthIncome = monthTxs.filter { it.type == "INCOME" }.sumOf { it.amountPaise }
        val actualMonthExpense = monthTxs.filter { it.type == "EXPENSE" || it.type == "BILL_PAYMENT" }.sumOf { it.amountPaise }

        val expenseByCat = monthTxs
            .filter { it.type == "EXPENSE" || it.type == "BILL_PAYMENT" }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amountPaise } }

        val monthBills = p.bills.filter { it.dueDateIso in mStart..mEnd && it.status != "CANCELLED" && it.status != "SKIPPED" }
        val paidBillsTotal = monthBills.sumOf { it.paidAmountPaise }
        val pendingBillsTotal = currentMonthRow?.pendingBillsPaise ?: 0L
        val overdueBillsTotal = currentMonthRow?.overdueBillsPaise ?: 0L

        val in7DaysEnd = today.plusDays(7)
        val billsDue7d = dailyEntries.filter {
            !it.status.equals("Paid", true) && !it.status.equals("Received", true) &&
                it.expectedOutflowPaise > 0L && it.type != ForecastItemType.SAVINGS_ALLOCATION &&
                it.date in today..in7DaysEnd
        }

        val annualSubs = p.rules.filter { it.isSubscription && !it.isPaused && !it.isCancelled }
            .sumOf {
                val freq = runCatching { RecurrenceFrequency.valueOf(it.frequency) }.getOrDefault(RecurrenceFrequency.MONTHLY)
                RecurrenceEngine.monthlyEquivalentPaise(it.defaultAmountPaise, freq, it.intervalCount) * 12L
            }

        val emergencyFund = p.goals.filter { it.isEmergencyFund }.sumOf { it.savedAmountPaise }
        val totalBudgetLimit = p.budgets.sumOf { it.limitAmountPaise }
        val budgetUtil = if (totalBudgetLimit > 0L) ((actualMonthExpense * 100L) / totalBudgetLimit).toInt() else 0

        val personalInsights = SmartInsightsEngine.generatePersonalInsights(
            availableBalancePaise = liquidBalance,
            currentMonthExpensePaise = actualMonthExpense,
            previousMonthExpensePaise = prevMonthExp,
            billsDueWithin7DaysCount = billsDue7d.size,
            billsDueWithin7DaysTotalPaise = billsDue7d.sumOf { it.expectedOutflowPaise },
            annualSubscriptionCostPaise = annualSubs,
            creditCardOutstandingPaise = ccOutstanding,
            creditCardLimitPaise = ccLimit,
            emergencyFundPaise = emergencyFund,
            essentialMonthlyExpensePaise = actualMonthExpense.coerceAtLeast(currentMonthRow?.recurringBillsPaise ?: 0L),
            projectedClosingPaise = currentMonthRow?.projectedClosingBalancePaise ?: liquidBalance,
            currencyCode = currency
        )

        val personalMetrics = PersonalDashboardMetrics(
            selectedMonth = ctrl.selectedMonth,
            availableBalancePaise = liquidBalance,
            monthlyIncomePaise = maxOf(actualMonthIncome, currentMonthRow?.expectedIncomePaise ?: 0L),
            monthlyExpensePaise = actualMonthExpense,
            paidBillsPaise = paidBillsTotal,
            pendingBillsPaise = pendingBillsTotal,
            overdueBillsPaise = overdueBillsTotal,
            upcomingBillsCount = billsDue7d.size,
            expectedMonthEndBalancePaise = currentMonthRow?.projectedClosingBalancePaise ?: liquidBalance,
            projectedMonthlySavingsPaise = currentMonthRow?.projectedSurplusPaise ?: 0L,
            actualMonthlySurplusPaise = actualMonthIncome - actualMonthExpense,
            totalLoansOutstandingPaise = p.loans.filter { !it.isClosed }.sumOf { it.outstandingPrincipalPaise },
            creditCardOutstandingPaise = ccOutstanding,
            creditCardLimitPaise = ccLimit,
            emergencyFundPaise = emergencyFund,
            totalSavingsSavedPaise = p.goals.sumOf { it.savedAmountPaise },
            totalSavingsTargetPaise = p.goals.sumOf { it.targetAmountPaise },
            totalBudgetLimitPaise = totalBudgetLimit,
            budgetUtilizationPercent = budgetUtil,
            expenseByCategory = expenseByCat,
            insights = personalInsights
        )

        // Business Dashboard, Profit & Loss (Accrual from Journal + Invoices), and Credit Aging
        val todayIso = today.toIsoString()
        val salesInvoices = b.invoices.filter { it.documentType == "SALES_INVOICE" && it.status != "CANCELLED" }
        val purchaseInvoices = b.invoices.filter { it.documentType == "PURCHASE_INVOICE" && it.status != "CANCELLED" }
        val todaySales = salesInvoices.filter { it.invoiceDateIso == todayIso }.sumOf { it.grandTotalPaise }
        val todayPurchases = purchaseInvoices.filter { it.invoiceDateIso == todayIso }.sumOf { it.grandTotalPaise }
        val todayCollections = b.ledger.filter { it.entryType == "YOU_GOT" && it.dateIso == todayIso }.sumOf { it.amountPaise }
        val todayBizExpenses = p.transactions.filter { it.type == "BUSINESS_EXPENSE" && it.dateIso == todayIso }.sumOf { it.amountPaise }

        val monthlySales = salesInvoices.filter { it.invoiceDateIso in mStart..mEnd }
        val monthlyRevenue = monthlySales.sumOf { it.subtotalTaxablePaise }
        val cogsFromJournal = b.journalLines.filter { it.accountCode == ChartOfAccounts.COGS }.sumOf { it.debitPaise - it.creditPaise }
        val opExFromJournal = b.journalLines.filter { it.accountCode == ChartOfAccounts.OPERATING_EXPENSE }.sumOf { it.debitPaise - it.creditPaise }
        val salesFromJournal = b.journalLines.filter { it.accountCode == ChartOfAccounts.SALES_REVENUE }.sumOf { it.creditPaise - it.debitPaise }

        val grossSales = maxOf(salesFromJournal, salesInvoices.sumOf { it.subtotalTaxablePaise })
        val totalDiscounts = salesInvoices.sumOf { it.discountPaise }
        val netSales = (grossSales - totalDiscounts).coerceAtLeast(0L)
        val grossProfit = netSales - cogsFromJournal
        val netProfit = grossProfit - opExFromJournal

        val totalReceivables = b.parties.filter { it.currentBalancePaise > 0L }.sumOf { it.currentBalancePaise }
        val totalPayables = b.parties.filter { it.currentBalancePaise < 0L }.sumOf { -it.currentBalancePaise }
        val cashBal = p.accounts.filter { it.accountType == "CASH" }.sumOf { it.balancePaise }
        val bankBal = p.accounts.filter { it.accountType != "CASH" && it.accountType != "CREDIT_CARD" && it.accountType != "LOAN" }.sumOf { it.balancePaise }
        val invValue = b.products.sumOf { (it.currentStock * (it.weightedAvgCostPaise.takeIf { c -> c > 0 } ?: it.purchasePricePaise)).toLong() }
        val lowStockCount = b.products.count { it.currentStock > 0.0 && it.currentStock <= it.minStockLevel }
        val outOfStockCount = b.products.count { it.currentStock <= 0.0 }

        val overdueInvs = salesInvoices.filter {
            val due = ApexDate.parseIsoOrNull(it.dueDateIso)
            val unpaid = it.grandTotalPaise - it.paidAmountPaise
            unpaid > 0L && due != null && due < today
        }

        val bizInsights = SmartInsightsEngine.generateBusinessInsights(
            overdueReceivablesCount = overdueInvs.size,
            overdueReceivablesPaise = overdueInvs.sumOf { it.grandTotalPaise - it.paidAmountPaise },
            lowStockCount = lowStockCount,
            outOfStockCount = outOfStockCount,
            monthlyRevenuePaise = monthlyRevenue,
            estimatedNetProfitPaise = netProfit,
            payablesDueSoonPaise = totalPayables,
            liquidCashBankPaise = cashBal + bankBal,
            currencyCode = currency
        )

        val businessMetrics = BusinessDashboardMetrics(
            todaySalesPaise = todaySales,
            todayPurchasesPaise = todayPurchases,
            todayCollectionsPaise = todayCollections,
            todayExpensesPaise = todayBizExpenses,
            monthlyRevenuePaise = monthlyRevenue,
            grossProfitPaise = grossProfit,
            estimatedNetProfitPaise = netProfit,
            totalReceivablesPaise = totalReceivables,
            totalPayablesPaise = totalPayables,
            cashBalancePaise = cashBal,
            bankBalancePaise = bankBal,
            inventoryValuePaise = invValue,
            lowStockCount = lowStockCount,
            outOfStockCount = outOfStockCount,
            overdueInvoicesCount = overdueInvs.size,
            insights = bizInsights
        )

        // Credit Aging Buckets
        var cur = 0L; var d1 = 0L; var d31 = 0L; var d61 = 0L; var d90 = 0L
        for (inv in salesInvoices) {
            val unpaid = (inv.grandTotalPaise - inv.paidAmountPaise).coerceAtLeast(0L)
            if (unpaid == 0L) continue
            val due = ApexDate.parseIsoOrNull(inv.dueDateIso) ?: today
            val daysPast = due.daysUntil(today)
            when {
                daysPast <= 0 -> cur += unpaid
                daysPast <= 30 -> d1 += unpaid
                daysPast <= 60 -> d31 += unpaid
                daysPast <= 90 -> d61 += unpaid
                else -> d90 += unpaid
            }
        }

        ApexUiState(
            isLoading = false,
            settings = settings,
            isPinUnlocked = !settings.isPinEnabled || ctrl.isPinUnlocked,
            workspaces = workspaces,
            activeWorkspace = activeWs,
            allAccounts = allAccounts,
            accounts = p.accounts,
            billerRules = p.rules,
            bills = p.bills,
            incomes = p.incomes,
            transactions = p.transactions,
            budgets = p.budgets,
            savingsGoals = p.goals,
            loans = p.loans,
            parties = b.parties,
            ledgerEntries = b.ledger,
            products = b.products,
            stockMovements = b.stock,
            invoices = b.invoices,
            journalEntries = b.journalEntries,
            journalLines = b.journalLines,
            forecastScenarios = p.scenarios,
            staffMembers = b.staff,
            outboxItems = outbox,
            auditLogs = b.auditLogs,
            selectedMonth = ctrl.selectedMonth,
            forecastMode = ctrl.forecastMode,
            forecastHorizonMonths = ctrl.forecastHorizon,
            businessCollectionProbability = ctrl.bizCollectionProb,
            personalMetrics = personalMetrics,
            businessMetrics = businessMetrics,
            monthlyForecast = forecastRows,
            dailyTimeline = dailyEntries,
            weeklyBreakdown = weekly,
            creditAging = CreditAgingBuckets(cur, d1, d31, d61, d90),
            profitAndLoss = ProfitAndLossReport(grossSales, totalDiscounts, netSales, cogsFromJournal, grossProfit, opExFromJournal, netProfit),
            statusMessage = ctrl.statusMessage
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ApexUiState())

    // ==========================================
    // UI Actions
    // ==========================================

    fun clearStatusMessage() { _statusMessage.value = null }
    fun showMessage(msg: String) { _statusMessage.value = msg }
    fun prevMonth() { _selectedMonth.value = _selectedMonth.value.minusMonths(1) }
    fun nextMonth() { _selectedMonth.value = _selectedMonth.value.plusMonths(1) }
    fun selectMonth(ym: ApexYearMonth) { _selectedMonth.value = ym }
    fun setForecastMode(mode: ForecastMode) { _forecastMode.value = mode }
    fun setForecastHorizon(months: Int) { _forecastHorizon.value = months }
    fun setBusinessCollectionProbability(pct: Int) { _bizCollectionProb.value = pct.coerceIn(10, 100) }

    fun unlockWithPin(pin: String): Boolean {
        val ok = prefs.verifyPin(pin, uiState.value.settings.pinHash)
        if (ok) _isPinUnlocked.value = true
        return ok
    }

    fun completeOnboarding(
        setupPersonal: Boolean,
        setupBusiness: Boolean,
        personalName: String,
        businessName: String,
        currencyCode: String,
        monthlySalaryPaise: Long,
        salaryDay: Int,
        openingBankPaise: Long,
        openingCashPaise: Long,
        pin: String?
    ) {
        viewModelScope.launch {
            val wsId = repository.createInitialWorkspaces(
                setupPersonal = setupPersonal,
                setupBusiness = setupBusiness,
                personalName = personalName,
                businessName = businessName,
                currencyCode = currencyCode,
                monthlySalaryPaise = monthlySalaryPaise,
                salaryDay = salaryDay,
                openingBankPaise = openingBankPaise,
                openingCashPaise = openingCashPaise
            )
            if (!pin.isNullOrBlank()) {
                prefs.setAppPin(pin)
                _isPinUnlocked.value = true
            }
            prefs.setOnboardingCompleted(wsId)
        }
    }

    fun switchWorkspace(workspaceId: String) {
        viewModelScope.launch { prefs.setActiveWorkspace(workspaceId) }
    }

    fun createNewWorkspace(name: String, type: String, currency: String, gstin: String = "", upiId: String = "") {
        viewModelScope.launch {
            val id = repository.createWorkspace(
                WorkspaceEntity(
                    name = name,
                    type = type,
                    currencyCode = currency,
                    gstin = gstin,
                    upiId = upiId
                )
            )
            prefs.setActiveWorkspace(id)
            showMessage("Created workspace: $name")
        }
    }

    fun updateActiveWorkspace(ws: WorkspaceEntity) {
        viewModelScope.launch {
            repository.updateWorkspace(ws)
            showMessage("Workspace profile saved")
        }
    }

    fun setTheme(pref: ThemePreference) { viewModelScope.launch { prefs.setThemePreference(pref) } }
    fun setLanguage(code: String) { viewModelScope.launch { prefs.setLanguage(code) } }
    fun setPin(pin: String?) {
        viewModelScope.launch {
            prefs.setAppPin(pin)
            _isPinUnlocked.value = true
            showMessage(if (pin.isNullOrBlank()) "App PIN disabled" else "App PIN updated")
        }
    }

    fun addExpense(title: String, category: String, amountPaise: Long, dateIso: String, accountId: String?, paymentMethod: String, merchant: String = "", notes: String = "") {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            repository.recordExpense(ws.id, title, category, amountPaise, dateIso, accountId, paymentMethod, merchant, notes, isBusiness = ws.type == "BUSINESS")
            showMessage("Expense recorded")
        }
    }

    fun addIncome(sourceName: String, category: String, amountPaise: Long, dateIso: String, isRecurring: Boolean, frequency: String, receiveNow: Boolean, isOptional: Boolean, accountId: String?) {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            repository.saveIncome(
                IncomeRecordEntity(
                    workspaceId = ws.id,
                    sourceName = sourceName,
                    category = category,
                    expectedAmountPaise = amountPaise,
                    expectedDateIso = dateIso,
                    isRecurring = isRecurring,
                    frequency = frequency,
                    isOptional = isOptional,
                    destinationAccountId = accountId
                ),
                receiveImmediately = receiveNow
            )
            showMessage(if (receiveNow) "Income received & balance updated" else "Expected income scheduled")
        }
    }

    fun receiveIncome(income: IncomeRecordEntity, actualPaise: Long, accountId: String?) {
        viewModelScope.launch {
            repository.markIncomeReceived(income, actualPaise, ApexDate.today().toIsoString(), accountId)
            showMessage("Income marked as received")
        }
    }

    fun addBillerRule(
        name: String,
        category: String,
        amountPaise: Long,
        frequency: String,
        dayOfMonth: Int,
        startDateIso: String,
        isVariable: Boolean,
        isSubscription: Boolean,
        consumerNo: String,
        accountId: String?,
        paymentMethod: String
    ) {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            val rule = BillerRuleEntity(
                workspaceId = ws.id,
                name = name,
                category = category,
                consumerNumber = consumerNo,
                defaultAmountPaise = amountPaise,
                isVariable = isVariable,
                estimationMode = if (isVariable) "AVERAGE_RECENT" else "FIXED",
                frequency = frequency,
                dayOfMonth = dayOfMonth.coerceIn(1, 31),
                startDateIso = startDateIso,
                linkedAccountId = accountId,
                paymentMethod = paymentMethod,
                isSubscription = isSubscription
            )
            repository.saveBillerRule(rule)
            // Materialize current month's occurrence so user can pay it immediately
            val occKey = "${rule.id}_$startDateIso"
            repository.saveBillOccurrence(
                BillOccurrenceEntity(
                    workspaceId = ws.id,
                    billerRuleId = rule.id,
                    occurrenceKey = occKey,
                    title = name,
                    category = category,
                    dueDateIso = startDateIso,
                    amountPaise = amountPaise,
                    isEstimated = isVariable,
                    linkedAccountId = accountId,
                    paymentMethod = paymentMethod
                )
            )
            showMessage("Recurring biller '$name' saved")
        }
    }

    fun addOneTimeBill(title: String, category: String, amountPaise: Long, dueDateIso: String, priority: String, isEstimated: Boolean, accountId: String?, notes: String) {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            repository.saveBillOccurrence(
                BillOccurrenceEntity(
                    workspaceId = ws.id,
                    title = title,
                    category = category,
                    dueDateIso = dueDateIso,
                    amountPaise = amountPaise,
                    priority = priority,
                    isEstimated = isEstimated,
                    linkedAccountId = accountId,
                    notes = notes
                )
            )
            showMessage("Bill '$title' scheduled")
        }
    }

    fun toggleBillerPaused(rule: BillerRuleEntity) {
        viewModelScope.launch {
            repository.saveBillerRule(rule.copy(isPaused = !rule.isPaused, updatedAt = System.currentTimeMillis()))
        }
    }

    fun cancelBillerRule(rule: BillerRuleEntity) {
        viewModelScope.launch {
            repository.saveBillerRule(rule.copy(isCancelled = true, updatedAt = System.currentTimeMillis()))
            showMessage("Future occurrences cancelled (history preserved)")
        }
    }

    fun payBill(bill: BillOccurrenceEntity, payAmountPaise: Long, accountId: String?, paymentMethod: String, referenceNo: String, lateFeePaise: Long = 0L) {
        viewModelScope.launch {
            repository.payBill(bill, payAmountPaise, accountId, paymentMethod, ApexDate.today().toIsoString(), referenceNo, lateFeePaise)
            showMessage("Bill payment recorded")
        }
    }

    fun skipBill(bill: BillOccurrenceEntity) {
        viewModelScope.launch { repository.skipOrCancelBill(bill, "SKIPPED") }
    }

    fun saveAccount(name: String, bankName: String, accountType: String, balancePaise: Long, creditLimitPaise: Long = 0L, maskedRef: String = "") {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            repository.saveAccount(
                FinancialAccountEntity(
                    workspaceId = ws.id,
                    name = name,
                    bankName = bankName,
                    accountType = accountType,
                    balancePaise = balancePaise,
                    openingBalancePaise = balancePaise,
                    creditLimitPaise = creditLimitPaise,
                    maskedRef = maskedRef
                )
            )
            showMessage("Account '$name' added")
        }
    }

    fun transferMoney(fromId: String, toId: String, amountPaise: Long, notes: String) {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            repository.transferBetweenAccounts(ws.id, fromId, toId, amountPaise, ApexDate.today().toIsoString(), notes)
            showMessage("Transfer posted (double-entry balanced)")
        }
    }

    fun addBudget(name: String, category: String, limitPaise: Long, periodType: String = "MONTHLY", thresholdPct: Int = 80) {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            repository.saveBudget(
                BudgetEntity(
                    workspaceId = ws.id,
                    name = name,
                    category = category,
                    periodType = periodType,
                    limitAmountPaise = limitPaise,
                    alertThresholdPercent = thresholdPct
                )
            )
            showMessage("Budget saved")
        }
    }

    fun deleteBudget(id: String) { viewModelScope.launch { repository.deleteBudget(id) } }

    fun addSavingsGoal(name: String, targetPaise: Long, savedPaise: Long, monthlyPaise: Long, targetDateIso: String, isEmergency: Boolean) {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            repository.saveSavingsGoal(
                SavingsGoalEntity(
                    workspaceId = ws.id,
                    name = name,
                    targetAmountPaise = targetPaise,
                    savedAmountPaise = savedPaise,
                    monthlyContributionPaise = monthlyPaise,
                    targetDateIso = targetDateIso,
                    isEmergencyFund = isEmergency
                )
            )
            showMessage("Savings goal created")
        }
    }

    fun contributeToGoal(goal: SavingsGoalEntity, amountPaise: Long, fromAccountId: String?) {
        viewModelScope.launch {
            repository.contributeToSavingsGoal(goal, amountPaise, fromAccountId, ApexDate.today().toIsoString())
            showMessage("Contribution transferred to ${goal.name}")
        }
    }

    fun addLoan(name: String, lender: String, loanType: String, principalPaise: Long, annualRate: Double, tenureMonths: Int, emiDueDay: Int, startDateIso: String, accountId: String?) {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            repository.saveLoan(
                LoanEntity(
                    workspaceId = ws.id,
                    name = name,
                    lender = lender,
                    loanType = loanType,
                    principalPaise = principalPaise,
                    outstandingPrincipalPaise = principalPaise,
                    annualInterestRate = annualRate,
                    tenureMonths = tenureMonths,
                    emiAmountPaise = 0L,
                    emiDueDay = emiDueDay,
                    startDateIso = startDateIso,
                    linkedAccountId = accountId
                )
            )
            showMessage("Loan & EMI schedule added to forecast")
        }
    }

    fun payLoanInstallment(loan: LoanEntity, amountPaise: Long, isPrepayment: Boolean, accountId: String?) {
        viewModelScope.launch {
            repository.recordLoanPayment(loan, amountPaise, isPrepayment, accountId, ApexDate.today().toIsoString())
            showMessage(if (isPrepayment) "Prepayment recorded" else "EMI installment paid")
        }
    }

    fun saveScenario(name: String, adj: WhatIfAdjustment) {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            repository.saveForecastScenario(
                ForecastScenarioEntity(
                    workspaceId = ws.id,
                    name = name,
                    salaryDeltaPaise = adj.salaryMonthlyDeltaPaise,
                    freelanceDeltaPaise = adj.extraFreelanceMonthlyPaise,
                    newEmiPaise = adj.newEmiMonthlyPaise,
                    rentDeltaPaise = adj.rentOrBillMonthlyDeltaPaise,
                    expenseReductionPaise = adj.expenseReductionMonthlyPaise,
                    extraSavingsPaise = adj.extraSavingsMonthlyPaise,
                    oneTimePurchasePaise = adj.oneTimePurchasePaise
                )
            )
            showMessage("Scenario '$name' saved")
        }
    }

    fun deleteScenario(id: String) { viewModelScope.launch { repository.deleteForecastScenario(id) } }

    // Business Actions
    fun addParty(name: String, partyType: String, phone: String, gstin: String, openingPaise: Long, creditLimitPaise: Long, address: String) {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            repository.saveParty(
                PartyEntity(
                    workspaceId = ws.id,
                    name = name,
                    partyType = partyType,
                    phone = phone,
                    whatsappNumber = phone,
                    gstin = gstin,
                    openingBalancePaise = openingPaise,
                    currentBalancePaise = openingPaise,
                    creditLimitPaise = creditLimitPaise,
                    billingAddress = address
                )
            )
            showMessage("$partyType '$name' added")
        }
    }

    fun addKhataEntry(partyId: String, entryType: String, amountPaise: Long, description: String, dueDateIso: String?, paymentMethod: String, accountId: String?) {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            repository.recordKhataEntry(
                workspaceId = ws.id,
                partyId = partyId,
                entryType = entryType,
                amountPaise = amountPaise,
                dateIso = ApexDate.today().toIsoString(),
                dueDateIso = dueDateIso,
                description = description,
                paymentMethod = paymentMethod,
                accountId = accountId
            )
            showMessage("Ledger entry recorded")
        }
    }

    fun addProduct(name: String, sku: String, category: String, unit: String, hsn: String, gstRate: Double, purchasePaise: Long, sellingPaise: Long, openingStock: Double, minStock: Double) {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            repository.saveProduct(
                ProductEntity(
                    workspaceId = ws.id,
                    name = name,
                    sku = sku,
                    category = category,
                    unit = unit,
                    hsnCode = hsn,
                    gstRatePercent = gstRate,
                    purchasePricePaise = purchasePaise,
                    sellingPricePaise = sellingPaise,
                    currentStock = openingStock,
                    minStockLevel = minStock
                )
            )
            showMessage("Product '$name' saved")
        }
    }

    fun adjustProductStock(productId: String, movementType: String, deltaQty: Double, unitCostPaise: Long, notes: String) {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            val ok = repository.adjustStock(ws.id, productId, movementType, deltaQty, unitCostPaise, notes)
            showMessage(if (ok) "Stock updated & movement logged" else "Blocked: Negative stock not allowed")
        }
    }

    fun createInvoice(
        partyId: String,
        docType: String,
        dueDateIso: String,
        isGstEnabled: Boolean,
        isInterState: Boolean,
        lines: List<Pair<String?, InvoiceLineInput>>,
        discountPaise: Long,
        initialPaidPaise: Long,
        accountId: String?,
        templateStyle: String,
        notes: String
    ) {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            val inv = repository.createInvoice(
                workspaceId = ws.id,
                partyId = partyId,
                documentType = docType,
                invoiceDateIso = ApexDate.today().toIsoString(),
                dueDateIso = dueDateIso,
                isGstEnabled = isGstEnabled,
                isInterState = isInterState,
                lineInputs = lines,
                discountPaise = discountPaise,
                initialPaidPaise = initialPaidPaise,
                accountId = accountId,
                templateStyle = templateStyle,
                notes = notes
            )
            if (inv != null) {
                showMessage("Created ${inv.invoiceNumber}")
            }
        }
    }

    fun payInvoice(invoice: InvoiceEntity, amountPaise: Long, accountId: String?, paymentMethod: String) {
        viewModelScope.launch {
            repository.recordInvoicePayment(invoice, amountPaise, accountId, ApexDate.today().toIsoString(), paymentMethod)
            showMessage("Payment recorded for ${invoice.invoiceNumber}")
        }
    }

    fun cancelInvoice(invoice: InvoiceEntity) {
        viewModelScope.launch {
            repository.cancelInvoice(invoice)
            showMessage("Cancelled ${invoice.invoiceNumber}")
        }
    }

    fun addStaff(name: String, contact: String, role: String) {
        val ws = uiState.value.activeWorkspace ?: return
        viewModelScope.launch {
            repository.saveStaff(StaffMemberEntity(workspaceId = ws.id, name = name, emailOrPhone = contact, role = role))
            showMessage("Staff member added")
        }
    }

    fun removeStaff(id: String) { viewModelScope.launch { repository.deleteStaff(id) } }

    fun saveSyncSettings(serverUrl: String, email: String) {
        viewModelScope.launch {
            prefs.setSyncConfig(serverUrl, email)
            showMessage("Sync endpoint configuration saved")
        }
    }

    fun triggerManualSync(serverUrl: String, bearerToken: String) {
        viewModelScope.launch {
            try {
                val api = ApexSyncApi.create(serverUrl)
                val pending = repository.getPendingOutbox()
                if (pending.isEmpty()) {
                    prefs.markSyncedNow()
                    showMessage("All local changes are already synced")
                    return@launch
                }
                val req = SyncPushRequest(
                    deviceId = "android_${uiState.value.activeWorkspace?.id?.take(8) ?: "local"}",
                    items = pending.map {
                        SyncOutboxItemDto(
                            idempotencyKey = it.idempotencyKey,
                            workspaceId = it.workspaceId,
                            entityType = it.entityType,
                            entityId = it.entityId,
                            operation = it.operation,
                            payloadJson = it.payloadJson
                        )
                    }
                )
                val resp = api.pushOutbox("Bearer $bearerToken", req)
                if (resp.isSuccessful && resp.body()?.success == true) {
                    pending.forEach { repository.markOutboxStatus(it.id, "SYNCED") }
                    prefs.markSyncedNow()
                    showMessage("Synced ${pending.size} records with server")
                } else {
                    showMessage("Server returned HTTP ${resp.code()}. Records remain safely queued offline.")
                }
            } catch (e: Exception) {
                showMessage("Offline or unreachable server (${e.javaClass.simpleName}). Data remains safe locally.")
            }
        }
    }

    private fun BillerRuleEntity.toRecurrenceSpec(): RecurrenceRuleSpec = RecurrenceRuleSpec(
        ruleId = id,
        title = name,
        category = category,
        defaultAmountPaise = defaultAmountPaise,
        frequency = runCatching { RecurrenceFrequency.valueOf(frequency) }.getOrDefault(RecurrenceFrequency.MONTHLY),
        interval = intervalCount,
        dayOfMonth = dayOfMonth,
        startDate = ApexDate.parseIsoOrNull(startDateIso) ?: ApexDate.today(),
        endDate = ApexDate.parseIsoOrNull(endDateIso),
        maxOccurrences = maxOccurrences,
        weekendAdjustment = runCatching { WeekendAdjustment.valueOf(weekendAdjustment) }.getOrDefault(WeekendAdjustment.NONE),
        isPaused = isPaused,
        isCancelled = isCancelled,
        isVariable = isVariable,
        estimationMode = runCatching { AmountEstimationMode.valueOf(estimationMode) }.getOrDefault(AmountEstimationMode.FIXED),
        linkedAccountId = linkedAccountId,
        priority = priority,
        isSubscription = isSubscription,
        isEmi = isEmi
    )

    private fun buildForecastInputEvents(
        isBusiness: Boolean,
        bills: List<BillOccurrenceEntity>,
        incomes: List<IncomeRecordEntity>,
        transactions: List<TransactionEntity>,
        goals: List<SavingsGoalEntity>,
        invoices: List<InvoiceEntity>,
        collectionProbability: Int,
        today: ApexDate
    ): List<ForecastInputEvent> {
        val list = mutableListOf<ForecastInputEvent>()
        if (isBusiness) {
            for (inv in invoices) {
                if (inv.status == "CANCELLED" || inv.documentType == "QUOTATION") continue
                val due = ApexDate.parseIsoOrNull(inv.dueDateIso) ?: today
                val isSales = inv.documentType == "SALES_INVOICE"
                val isOverdue = due < today && inv.paidAmountPaise < inv.grandTotalPaise
                list.add(
                    ForecastInputEvent(
                        id = inv.id,
                        title = "${inv.invoiceNumber} (${inv.partyName})",
                        category = if (isSales) "Receivable" else "Payable",
                        date = due,
                        amountPaise = inv.grandTotalPaise,
                        type = if (isSales) ForecastItemType.BUSINESS_RECEIVABLE else ForecastItemType.BUSINESS_PAYABLE,
                        isInflow = isSales,
                        isPaidOrReceived = inv.status == "PAID",
                        paidAmountPaise = inv.paidAmountPaise,
                        isOverdue = isOverdue,
                        collectionProbabilityPercent = if (isSales && isOverdue) collectionProbability else 100
                    )
                )
            }
            for (tx in transactions.filter { it.type == "BUSINESS_EXPENSE" }) {
                val d = ApexDate.parseIsoOrNull(tx.dateIso) ?: today
                list.add(
                    ForecastInputEvent(
                        id = tx.id,
                        title = tx.title,
                        category = tx.category,
                        date = d,
                        amountPaise = tx.amountPaise,
                        type = ForecastItemType.ESTIMATED_VARIABLE_EXPENSE,
                        isInflow = false,
                        isPaidOrReceived = true,
                        paidAmountPaise = tx.amountPaise
                    )
                )
            }
        } else {
            for (bill in bills) {
                if (bill.status == "CANCELLED" || bill.status == "SKIPPED") continue
                val due = ApexDate.parseIsoOrNull(bill.dueDateIso) ?: today
                list.add(
                    ForecastInputEvent(
                        id = bill.occurrenceKey,
                        title = bill.title,
                        category = bill.category,
                        date = due,
                        amountPaise = bill.amountPaise,
                        type = if (bill.billerRuleId != null) ForecastItemType.RECURRING_BILL else ForecastItemType.ONE_TIME_BILL,
                        isInflow = false,
                        isPaidOrReceived = bill.status == "PAID",
                        paidAmountPaise = bill.paidAmountPaise,
                        isEstimated = bill.isEstimated,
                        isOverdue = bill.status == "OVERDUE" || (due < today && bill.status != "PAID")
                    )
                )
            }
            for (inc in incomes) {
                val d = ApexDate.parseIsoOrNull(inc.receivedDateIso ?: inc.expectedDateIso) ?: today
                list.add(
                    ForecastInputEvent(
                        id = "inc_ev_${inc.id}",
                        title = inc.sourceName,
                        category = inc.category,
                        date = d,
                        amountPaise = if (inc.status == "RECEIVED") inc.actualAmountPaise else inc.expectedAmountPaise,
                        type = ForecastItemType.INCOME,
                        isInflow = true,
                        isPaidOrReceived = inc.status == "RECEIVED",
                        paidAmountPaise = inc.actualAmountPaise,
                        isOptionalIncome = inc.isOptional
                    )
                )
            }
            for (tx in transactions.filter { it.type == "EXPENSE" }) {
                val d = ApexDate.parseIsoOrNull(tx.dateIso) ?: today
                list.add(
                    ForecastInputEvent(
                        id = tx.id,
                        title = tx.title,
                        category = tx.category,
                        date = d,
                        amountPaise = tx.amountPaise,
                        type = ForecastItemType.ESTIMATED_VARIABLE_EXPENSE,
                        isInflow = false,
                        isPaidOrReceived = true,
                        paidAmountPaise = tx.amountPaise
                    )
                )
            }
            // Add planned monthly savings allocations for next 12 months
            for (goal in goals.filter { it.monthlyContributionPaise > 0L }) {
                val baseYm = ApexYearMonth.current()
                for (m in 0 until 12) {
                    val ym = baseYm.plusMonths(m)
                    list.add(
                        ForecastInputEvent(
                            id = "goal_${goal.id}_${ym.toIsoString()}",
                            title = "Save: ${goal.name}",
                            category = "Savings Goal",
                            date = ApexDate.ofClamped(ym.year, ym.month, 5),
                            amountPaise = goal.monthlyContributionPaise,
                            type = ForecastItemType.SAVINGS_ALLOCATION,
                            isInflow = false,
                            isPaidOrReceived = false
                        )
                    )
                }
            }
        }
        return list
    }

    private data class PersonalBundle(
        val accounts: List<FinancialAccountEntity> = emptyList(),
        val rules: List<BillerRuleEntity> = emptyList(),
        val bills: List<BillOccurrenceEntity> = emptyList(),
        val incomes: List<IncomeRecordEntity> = emptyList(),
        val transactions: List<TransactionEntity> = emptyList(),
        val budgets: List<BudgetEntity> = emptyList(),
        val goals: List<SavingsGoalEntity> = emptyList(),
        val loans: List<LoanEntity> = emptyList(),
        val scenarios: List<ForecastScenarioEntity> = emptyList()
    )

    private data class PlanningBundle(
        val budgets: List<BudgetEntity>,
        val goals: List<SavingsGoalEntity>,
        val loans: List<LoanEntity>,
        val scenarios: List<ForecastScenarioEntity>
    )

    private data class BusinessBundle(
        val parties: List<PartyEntity> = emptyList(),
        val ledger: List<LedgerEntryEntity> = emptyList(),
        val products: List<ProductEntity> = emptyList(),
        val stock: List<StockMovementEntity> = emptyList(),
        val invoices: List<InvoiceEntity> = emptyList(),
        val journalEntries: List<JournalEntryEntity> = emptyList(),
        val journalLines: List<JournalLineEntity> = emptyList(),
        val staff: List<StaffMemberEntity> = emptyList(),
        val auditLogs: List<AuditLogEntity> = emptyList()
    )

    private data class GovernanceBundle(
        val je: List<JournalEntryEntity>,
        val jl: List<JournalLineEntity>,
        val staff: List<StaffMemberEntity>,
        val audit: List<AuditLogEntity>
    )

    private data class ControlState(
        val selectedMonth: ApexYearMonth,
        val forecastMode: ForecastMode,
        val forecastHorizon: Int,
        val bizCollectionProb: Int,
        val isPinUnlocked: Boolean,
        val statusMessage: String? = null
    )
}
