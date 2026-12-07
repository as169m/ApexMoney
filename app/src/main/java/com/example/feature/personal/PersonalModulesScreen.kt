package com.example.feature.personal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.accounting.LoanCalculator
import com.example.core.common.ApexDate
import com.example.core.common.MoneyFormatter
import com.example.core.database.*
import com.example.core.pdf.InvoicePdfAndExportEngine
import com.example.core.recurrence.RecurrenceEngine
import com.example.core.recurrence.RecurrenceFrequency
import com.example.feature.viewmodel.ApexUiState
import com.example.feature.viewmodel.ApexViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricMiniCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalApexColors
import com.example.ui.theme.MoneyTextStyleMedium
import com.example.ui.theme.MoneyTextStyleSmall

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalSubModuleScreen(
    moduleKey: String,
    state: ApexUiState,
    vm: ApexViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val title = when (moduleKey) {
        "INCOME" -> "Income Manager"
        "EXPENSES" -> "Daily Expenses"
        "ACCOUNTS" -> "Bank Accounts & Transfers"
        "BUDGETS" -> "Budgets & Limits"
        "SAVINGS" -> "Savings Goals"
        "LOANS" -> "Loans & EMI Amortization"
        "CREDIT_CARDS" -> "Credit Cards"
        "SUBSCRIPTIONS" -> "Subscriptions"
        "REPORTS" -> "Personal Financial Reports"
        else -> "Finance Module"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { pad ->
        Box(modifier = Modifier.fillMaxSize().padding(pad)) {
            when (moduleKey) {
                "INCOME" -> IncomeModuleContent(state, vm)
                "EXPENSES" -> ExpensesModuleContent(state, vm)
                "ACCOUNTS" -> AccountsAndTransferModule(state, vm)
                "BUDGETS" -> BudgetsModule(state, vm)
                "SAVINGS" -> SavingsGoalsModule(state, vm)
                "LOANS" -> LoansAndEmiModule(state, vm)
                "CREDIT_CARDS" -> CreditCardsModule(state, vm)
                "SUBSCRIPTIONS" -> SubscriptionsModule(state, vm)
                "REPORTS" -> PersonalReportsModule(state)
            }
        }
    }
}

@Composable
private fun IncomeModuleContent(state: ApexUiState, vm: ApexViewModel) {
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Button(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, null)
                Spacer(Modifier.width(6.dp))
                Text("Add Income Source / Receipt")
            }
        }
        if (state.incomes.isEmpty()) {
            item { EmptyStateCard(Icons.Filled.Payments, "No Income Recorded", "Add recurring salary, freelancing, rental, or one-time income.") }
        } else {
            items(state.incomes, key = { it.id }) { inc ->
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(inc.sourceName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${inc.category} • ${inc.expectedDateIso}${if (inc.isRecurring) " • ${inc.frequency}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(MoneyFormatter.format(inc.expectedAmountPaise, currency), style = MoneyTextStyleMedium, color = apex.income)
                            if (inc.status != "RECEIVED") {
                                TextButton(onClick = { vm.receiveIncome(inc, inc.expectedAmountPaise, inc.destinationAccountId ?: state.accounts.firstOrNull()?.id) }) {
                                    Text("Mark Received")
                                }
                            } else {
                                StatusPill("RECEIVED", apex.income)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddIncomeDialog(state, onDismiss = { showAdd = false }) { name, cat, amt, date, rec, freq, now, opt, acc ->
            vm.addIncome(name, cat, amt, date, rec, freq, now, opt, acc)
            showAdd = false
        }
    }
}

@Composable
private fun ExpensesModuleContent(state: ApexUiState, vm: ApexViewModel) {
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    var query by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }

    val expenses = state.transactions.filter {
        (it.type == "EXPENSE" || it.type == "BILL_PAYMENT") &&
            (query.isBlank() || it.title.contains(query, true) || it.category.contains(query, true))
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search expenses...") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FilledIconButton(onClick = { showAdd = true }, modifier = Modifier.size(54.dp)) {
                    Icon(Icons.Filled.Add, contentDescription = "Add Expense")
                }
            }
        }
        if (expenses.isEmpty()) {
            item { EmptyStateCard(Icons.Filled.ShoppingBag, "No Expenses Logged", "Record daily spending across Food, Groceries, Fuel, Housing, and more.") }
        } else {
            items(expenses, key = { it.id }) { tx ->
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("${tx.category} • ${tx.dateIso} • ${tx.paymentMethod}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("-${MoneyFormatter.format(tx.amountPaise, currency)}", style = MoneyTextStyleMedium, color = apex.expense)
                            IconButton(onClick = {
                                vm.addExpense(tx.title, tx.category, tx.amountPaise, ApexDate.today().toIsoString(), tx.accountId, tx.paymentMethod, tx.merchant, "Duplicated")
                            }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate Expense", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddExpenseDialog(state, onDismiss = { showAdd = false }) { t, c, a, d, acc, m, merch, notes ->
            vm.addExpense(t, c, a, d, acc, m, merch, notes)
            showAdd = false
        }
    }
}

@Composable
private fun AccountsAndTransferModule(state: ApexUiState, vm: ApexViewModel) {
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    var showAddAcc by remember { mutableStateOf(false) }
    var showTransfer by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { showAddAcc = true }, modifier = Modifier.weight(1f)) { Text("Add Account") }
                FilledTonalButton(onClick = { showTransfer = true }, modifier = Modifier.weight(1f)) { Text("Transfer Money") }
            }
        }
        items(state.accounts, key = { it.id }) { acc ->
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(acc.name, style = MaterialTheme.typography.titleMedium)
                        Text("${acc.accountType.replace("_", " ")}${if (acc.bankName.isNotBlank()) " • ${acc.bankName}" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        MoneyFormatter.format(acc.balancePaise, currency, showDecimals = true),
                        style = MoneyTextStyleMedium,
                        color = if (acc.accountType == "CREDIT_CARD") apex.expense else apex.income
                    )
                }
            }
        }
    }

    if (showAddAcc) {
        var name by remember { mutableStateOf("") }
        var bank by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("SAVINGS") }
        var balance by remember { mutableStateOf("") }
        var limit by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddAcc = false },
            title = { Text("Add Financial Account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Account Name") }, singleLine = true)
                    OutlinedTextField(value = bank, onValueChange = { bank = it }, label = { Text("Bank / Wallet Name") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("SAVINGS", "CASH", "UPI_BANK", "CREDIT_CARD", "FD").forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.replace("_", " ")) })
                        }
                    }
                    OutlinedTextField(value = balance, onValueChange = { balance = it }, label = { Text(if (type == "CREDIT_CARD") "Current Outstanding" else "Opening Balance") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    if (type == "CREDIT_CARD") {
                        OutlinedTextField(value = limit, onValueChange = { limit = it }, label = { Text("Credit Limit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        vm.saveAccount(name.trim(), bank.trim(), type, MoneyFormatter.parseToPaise(balance), MoneyFormatter.parseToPaise(limit))
                        showAddAcc = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddAcc = false }) { Text("Cancel") } }
        )
    }

    if (showTransfer) {
        TransferMoneyDialog(state, onDismiss = { showTransfer = false }) { from, to, amt, notes ->
            vm.transferMoney(from, to, amt, notes)
            showTransfer = false
        }
    }
}

@Composable
private fun BudgetsModule(state: ApexUiState, vm: ApexViewModel) {
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Button(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth()) { Text("Create Category / Monthly Budget") }
        }
        if (state.budgets.isEmpty()) {
            item { EmptyStateCard(Icons.Filled.PieChart, "No Budgets Set", "Track category spending limits with 50% / 75% / 90% / 100% alerts.") }
        } else {
            items(state.budgets, key = { it.id }) { b ->
                val spent = if (b.category == "ALL") state.personalMetrics.monthlyExpensePaise
                else state.personalMetrics.expenseByCategory[b.category] ?: 0L
                val pct = if (b.limitAmountPaise > 0L) ((spent * 100L) / b.limitAmountPaise).toInt() else 0
                val barColor = when {
                    pct >= 100 -> apex.expense
                    pct >= b.alertThresholdPercent -> apex.pending
                    else -> apex.income
                }

                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(b.name, style = MaterialTheme.typography.titleMedium)
                                Text("${b.category} • ${b.periodType}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill("$pct%", barColor)
                                IconButton(onClick = { vm.deleteBudget(b.id) }) { Icon(Icons.Filled.DeleteOutline, "Delete Budget", modifier = Modifier.size(18.dp)) }
                            }
                        }
                        LinearProgressIndicator(progress = { (pct / 100f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp), color = barColor)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Spent: ${MoneyFormatter.format(spent, currency)}", style = MoneyTextStyleSmall)
                            Text("Limit: ${MoneyFormatter.format(b.limitAmountPaise, currency)}", style = MoneyTextStyleSmall)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Food") }
        var limit by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("New Monthly Budget") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Budget Name") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ALL", "Food", "Groceries", "Transport", "Shopping", "Utilities").forEach { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(value = limit, onValueChange = { limit = it }, label = { Text("Monthly Limit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val paise = MoneyFormatter.parseToPaise(limit)
                    if (name.isNotBlank() && paise > 0L) {
                        vm.addBudget(name.trim(), category, paise)
                        showAdd = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SavingsGoalsModule(state: ApexUiState, vm: ApexViewModel) {
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    var showAdd by remember { mutableStateOf(false) }
    var contributeGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Button(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth()) { Text("Create Savings Goal") }
        }
        if (state.savingsGoals.isEmpty()) {
            item { EmptyStateCard(Icons.Filled.Savings, "No Savings Goals Yet", "Build an Emergency Fund, Laptop fund, Vacation, or Home Down Payment. Contributions are tracked as transfers, not expenses.") }
        } else {
            items(state.savingsGoals, key = { it.id }) { g ->
                val pct = if (g.targetAmountPaise > 0) ((g.savedAmountPaise * 100L) / g.targetAmountPaise).toInt().coerceIn(0, 100) else 0
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text(g.name, style = MaterialTheme.typography.titleMedium)
                                Text("Target: ${g.targetDateIso} • Monthly: ${MoneyFormatter.format(g.monthlyContributionPaise, currency)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (g.isEmergencyFund) StatusPill("Emergency", apex.income) else StatusPill("$pct%", MaterialTheme.colorScheme.primary)
                        }
                        LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth().height(8.dp), color = apex.income)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${MoneyFormatter.format(g.savedAmountPaise, currency)} / ${MoneyFormatter.format(g.targetAmountPaise, currency)}", style = MoneyTextStyleSmall)
                            FilledTonalButton(onClick = { contributeGoal = g }) { Text("Contribute") }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("") }
        var monthly by remember { mutableStateOf("") }
        var isEmerg by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("New Savings Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Goal Name (e.g. Emergency Fund)") }, singleLine = true)
                    OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text("Target Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = monthly, onValueChange = { monthly = it }, label = { Text("Monthly Contribution") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isEmerg, onCheckedChange = { isEmerg = it })
                        Text("Count as Emergency Fund", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val t = MoneyFormatter.parseToPaise(target)
                    if (name.isNotBlank() && t > 0L) {
                        vm.addSavingsGoal(name.trim(), t, 0L, MoneyFormatter.parseToPaise(monthly), ApexDate.today().plusYears(1).toIsoString(), isEmerg)
                        showAdd = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }

    contributeGoal?.let { goal ->
        var amt by remember { mutableStateOf(MoneyFormatter.paiseToDecimalString(goal.monthlyContributionPaise.takeIf { it > 0 } ?: 100000L)) }
        AlertDialog(
            onDismissRequest = { contributeGoal = null },
            title = { Text("Contribute to ${goal.name}") },
            text = {
                OutlinedTextField(value = amt, onValueChange = { amt = it }, label = { Text("Transfer Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    val p = MoneyFormatter.parseToPaise(amt)
                    if (p > 0L) {
                        vm.contributeToGoal(goal, p, state.accounts.firstOrNull()?.id)
                        contributeGoal = null
                    }
                }) { Text("Transfer") }
            },
            dismissButton = { TextButton(onClick = { contributeGoal = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun LoansAndEmiModule(state: ApexUiState, vm: ApexViewModel) {
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    var showAdd by remember { mutableStateOf(false) }
    var selectedLoanForSchedule by remember { mutableStateOf<LoanEntity?>(null) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Button(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth()) { Text("Add Loan & Auto-Calculate EMI") } }
        if (state.loans.isEmpty()) {
            item { EmptyStateCard(Icons.Filled.AccountBalance, "No Loans Tracked", "Add Home, Personal, Vehicle, or Education loans to view amortization schedules and auto-inject EMIs into your forecast.") }
        } else {
            items(state.loans, key = { it.id }) { loan ->
                val remainingInst = (loan.tenureMonths - loan.paidInstallments).coerceAtLeast(0)
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(loan.name, style = MaterialTheme.typography.titleMedium)
                                Text("${loan.lender} • ${loan.annualInterestRate}% p.a. • $remainingInst EMIs left", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill(if (loan.isClosed) "CLOSED" else "EMI ${MoneyFormatter.formatCompact(loan.emiAmountPaise, currency)}", if (loan.isClosed) apex.income else apex.pending)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Outstanding: ${MoneyFormatter.format(loan.outstandingPrincipalPaise, currency)}", style = MoneyTextStyleSmall, color = apex.expense)
                            Text("Principal: ${MoneyFormatter.formatCompact(loan.principalPaise, currency)}", style = MoneyTextStyleSmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { selectedLoanForSchedule = loan }, modifier = Modifier.weight(1f)) { Text("Amortization") }
                            if (!loan.isClosed) {
                                Button(onClick = { vm.payLoanInstallment(loan, loan.emiAmountPaise, false, loan.linkedAccountId ?: state.accounts.firstOrNull()?.id) }, modifier = Modifier.weight(1f)) { Text("Pay EMI") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var lender by remember { mutableStateOf("") }
        var principal by remember { mutableStateOf("") }
        var rate by remember { mutableStateOf("9.5") }
        var tenure by remember { mutableStateOf("36") }
        val previewEmi = LoanCalculator.calculateEmiPaise(
            MoneyFormatter.parseToPaise(principal),
            rate.toDoubleOrNull() ?: 0.0,
            tenure.toIntOrNull() ?: 12
        )
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Loan / EMI") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Loan Name (e.g. Car Loan)") }, singleLine = true)
                    OutlinedTextField(value = lender, onValueChange = { lender = it }, label = { Text("Bank / Lender") }, singleLine = true)
                    OutlinedTextField(value = principal, onValueChange = { principal = it }, label = { Text("Principal Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = rate, onValueChange = { rate = it }, label = { Text("Rate % p.a.") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = tenure, onValueChange = { tenure = it.filter { c -> c.isDigit() } }, label = { Text("Months") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Text("Estimated EMI: ${MoneyFormatter.format(previewEmi, currency)} / month", style = MoneyTextStyleSmall, color = MaterialTheme.colorScheme.primary)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val p = MoneyFormatter.parseToPaise(principal)
                    val t = tenure.toIntOrNull() ?: 12
                    if (name.isNotBlank() && p > 0L && t > 0) {
                        vm.addLoan(name.trim(), lender.ifBlank { "Bank" }, "PERSONAL", p, rate.toDoubleOrNull() ?: 0.0, t, 7, ApexDate.today().toIsoString(), state.accounts.firstOrNull()?.id)
                        showAdd = false
                    }
                }) { Text("Save Loan") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }

    selectedLoanForSchedule?.let { loan ->
        val summary = remember(loan) {
            LoanCalculator.generateAmortizationSchedule(
                principalPaise = loan.principalPaise,
                annualInterestRatePercent = loan.annualInterestRate,
                tenureMonths = loan.tenureMonths,
                startDate = ApexDate.parseIsoOrNull(loan.startDateIso) ?: ApexDate.today()
            )
        }
        AlertDialog(
            onDismissRequest = { selectedLoanForSchedule = null },
            title = { Text("${loan.name} — Estimated Schedule") },
            text = {
                Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Total Interest (Est.): ${MoneyFormatter.format(summary.totalInterestPaise, currency)}", style = MoneyTextStyleSmall, color = apex.expense)
                    Text("Note: Estimated amortization schedule; confirm exact payoff with lender.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider()
                    summary.schedule.take(24).forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("#${row.installmentNumber} ${row.dueDate.toShortString()}", style = MaterialTheme.typography.labelSmall)
                            Text("P:${MoneyFormatter.formatCompact(row.principalPaise, currency)} I:${MoneyFormatter.formatCompact(row.interestPaise, currency)}", style = MaterialTheme.typography.labelSmall)
                            Text(MoneyFormatter.formatCompact(row.closingBalancePaise, currency), style = MoneyTextStyleSmall)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedLoanForSchedule = null }) { Text("Close") } }
        )
    }
}

@Composable
private fun CreditCardsModule(state: ApexUiState, vm: ApexViewModel) {
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    val cards = state.accounts.filter { it.accountType == "CREDIT_CARD" }
    var repayCard by remember { mutableStateOf<FinancialAccountEntity?>(null) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (cards.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.CreditCard,
                    title = "No Credit Cards Added",
                    subtitle = "Add a Credit Card under Bank Accounts to track utilization, purchases, and liability repayments without double-counting expenses."
                )
            }
        } else {
            items(cards, key = { it.id }) { card ->
                val util = if (card.creditLimitPaise > 0L) ((card.balancePaise * 100L) / card.creditLimitPaise).toInt().coerceIn(0, 100) else 0
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(card.name, style = MaterialTheme.typography.titleMedium)
                                Text("${card.bankName} • Due day ${card.dueDay}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill("$util% Util", if (util >= 70) apex.expense else if (util >= 30) apex.pending else apex.income)
                        }
                        LinearProgressIndicator(progress = { util / 100f }, modifier = Modifier.fillMaxWidth().height(8.dp), color = if (util >= 70) apex.expense else apex.pending)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Due: ${MoneyFormatter.format(card.balancePaise, currency)} / ${MoneyFormatter.format(card.creditLimitPaise, currency)}", style = MoneyTextStyleSmall)
                            Button(onClick = { repayCard = card }) { Text("Pay Card") }
                        }
                    }
                }
            }
        }
    }

    repayCard?.let { card ->
        var amt by remember { mutableStateOf(MoneyFormatter.paiseToDecimalString(card.balancePaise.coerceAtLeast(0L))) }
        val bankAcc = state.accounts.firstOrNull { it.accountType != "CREDIT_CARD" }
        AlertDialog(
            onDismissRequest = { repayCard = null },
            title = { Text("Repay ${card.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Reduces card liability & bank balance without re-counting purchases as new expenses.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = amt, onValueChange = { amt = it }, label = { Text("Repayment Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val p = MoneyFormatter.parseToPaise(amt)
                    if (p > 0L && bankAcc != null) {
                        vm.transferMoney(bankAcc.id, card.id, p, "Credit Card Repayment")
                        repayCard = null
                    }
                }) { Text("Confirm Repayment") }
            },
            dismissButton = { TextButton(onClick = { repayCard = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SubscriptionsModule(state: ApexUiState, vm: ApexViewModel) {
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    val subs = state.billerRules.filter { it.isSubscription }
    val activeSubs = subs.filter { !it.isCancelled && !it.isPaused }
    val monthlyCost = activeSubs.sumOf {
        val f = runCatching { RecurrenceFrequency.valueOf(it.frequency) }.getOrDefault(RecurrenceFrequency.MONTHLY)
        RecurrenceEngine.monthlyEquivalentPaise(it.defaultAmountPaise, f, it.intervalCount)
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricMiniCard("Monthly Equivalent", MoneyFormatter.format(monthlyCost, currency), "${activeSubs.size} active", MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                MetricMiniCard("Annual Cost", MoneyFormatter.format(monthlyCost * 12L, currency), "Projected / yr", apex.pending, modifier = Modifier.weight(1f))
            }
        }
        if (subs.isEmpty()) {
            item { EmptyStateCard(Icons.Filled.Subscriptions, "No Subscriptions Tracked", "Add a Recurring Biller with 'Track as Subscription' checked to monitor Netflix, Prime, Cloud, or Gym renewals.") }
        } else {
            items(subs, key = { it.id }) { s ->
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("${s.frequency} • Day ${s.dayOfMonth}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(MoneyFormatter.format(s.defaultAmountPaise, currency), style = MoneyTextStyleMedium)
                            if (!s.isCancelled) {
                                TextButton(onClick = { vm.cancelBillerRule(s) }) { Text("Cancel", color = apex.expense) }
                            } else {
                                StatusPill("Cancelled", apex.expense)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonalReportsModule(state: ApexUiState) {
    val context = LocalContext.current
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val m = state.personalMetrics

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, LocalApexColors.current.cardBorder), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Monthly Summary (${state.selectedMonth.toDisplayString()})", style = MaterialTheme.typography.titleMedium)
                    Text("Available Balance: ${MoneyFormatter.format(m.availableBalancePaise, currency)}", style = MoneyTextStyleSmall)
                    Text("Monthly Income: ${MoneyFormatter.format(m.monthlyIncomePaise, currency)}", style = MoneyTextStyleSmall)
                    Text("Monthly Expenses: ${MoneyFormatter.format(m.monthlyExpensePaise, currency)}", style = MoneyTextStyleSmall)
                    Text("Projected Month-End: ${MoneyFormatter.format(m.expectedMonthEndBalancePaise, currency)}", style = MoneyTextStyleSmall)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val rows = listOf(
                                    "Workspace" to (state.activeWorkspace?.name ?: "Personal"),
                                    "Period" to state.selectedMonth.toDisplayString(),
                                    "Liquid Balance" to MoneyFormatter.format(m.availableBalancePaise, currency),
                                    "Monthly Income" to MoneyFormatter.format(m.monthlyIncomePaise, currency),
                                    "Monthly Expenses" to MoneyFormatter.format(m.monthlyExpensePaise, currency),
                                    "Pending Bills" to MoneyFormatter.format(m.pendingBillsPaise, currency),
                                    "Overdue Bills" to MoneyFormatter.format(m.overdueBillsPaise, currency),
                                    "Loans Outstanding" to MoneyFormatter.format(m.totalLoansOutstandingPaise, currency),
                                    "Savings Total" to MoneyFormatter.format(m.totalSavingsSavedPaise, currency),
                                    "Projected Month-End Balance" to MoneyFormatter.format(m.expectedMonthEndBalancePaise, currency)
                                )
                                val pdf = InvoicePdfAndExportEngine.generateTextReportPdf(context, "Personal Financial Report", state.selectedMonth.toDisplayString(), rows, "Personal_Report_${state.selectedMonth.toIsoString()}")
                                InvoicePdfAndExportEngine.shareFile(context, pdf, "application/pdf", "ApexMoney Financial Report")
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Export PDF") }

                        OutlinedButton(
                            onClick = {
                                val csv = InvoicePdfAndExportEngine.writeCsvFile(
                                    context,
                                    "ApexMoney_Transactions_${state.selectedMonth.toIsoString()}",
                                    listOf("Date", "Title", "Category", "Type", "Method", "Amount"),
                                    state.transactions.map { listOf(it.dateIso, it.title, it.category, it.type, it.paymentMethod, MoneyFormatter.paiseToDecimalString(it.amountPaise)) }
                                )
                                InvoicePdfAndExportEngine.shareFile(context, csv, "text/csv", "ApexMoney Transactions CSV")
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Export CSV") }
                    }
                }
            }
        }
    }
}

// Reusable Quick Entry Dialogs
@Composable
fun AddExpenseDialog(
    state: ApexUiState,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, String, String?, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Food") }
    var amount by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("UPI") }
    var merchant by remember { mutableStateOf("") }
    var selectedAcc by remember { mutableStateOf(state.accounts.firstOrNull()?.id) }

    val cats = if (state.activeWorkspace?.type == "BUSINESS") {
        listOf("Rent", "Salaries", "Electricity", "Transport", "Supplies", "Marketing", "Misc")
    } else {
        listOf("Food", "Groceries", "Transport", "Fuel", "Utilities", "Shopping", "Healthcare", "Misc")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (state.activeWorkspace?.type == "BUSINESS") "Add Business Expense" else "Quick Add Expense") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    cats.take(4).forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    cats.drop(4).forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) }) }
                }
                OutlinedTextField(value = merchant, onValueChange = { merchant = it }, label = { Text("Merchant / Notes (Optional)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("UPI", "Cash", "Card", "Bank").forEach { m -> FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) }) }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val p = MoneyFormatter.parseToPaise(amount)
                if (title.isNotBlank() && p > 0L) {
                    onSave(title.trim(), category, p, ApexDate.today().toIsoString(), selectedAcc, method, merchant, "")
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun AddIncomeDialog(
    state: ApexUiState,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, String, Boolean, String, Boolean, Boolean, String?) -> Unit
) {
    var source by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Salary") }
    var amount by remember { mutableStateOf("") }
    var dateIso by remember { mutableStateOf(ApexDate.today().toIsoString()) }
    var isRecurring by remember { mutableStateOf(true) }
    var receiveNow by remember { mutableStateOf(true) }
    var isOptional by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Income") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = source, onValueChange = { source = it }, label = { Text("Source (e.g. Salary / Freelance)") }, singleLine = true)
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Salary", "Freelancing", "Rental", "Bonus").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = receiveNow, onCheckedChange = { receiveNow = it })
                    Text("Already Received (Credit Account Now)", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isRecurring, onCheckedChange = { isRecurring = it })
                    Text("Recurring Monthly Income", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isOptional, onCheckedChange = { isOptional = it })
                    Text("Optional / Optimistic Income", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val p = MoneyFormatter.parseToPaise(amount)
                val validDate = ApexDate.parseIsoOrNull(dateIso)?.toIsoString() ?: ApexDate.today().toIsoString()
                if (source.isNotBlank() && p > 0L) {
                    onSave(source.trim(), category, p, validDate, isRecurring, "MONTHLY", receiveNow, isOptional, state.accounts.firstOrNull()?.id)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun TransferMoneyDialog(
    state: ApexUiState,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long, String) -> Unit
) {
    val allAccs = state.allAccounts
    var fromId by remember { mutableStateOf(allAccs.firstOrNull()?.id ?: "") }
    var toId by remember { mutableStateOf(allAccs.getOrNull(1)?.id ?: "") }
    var amount by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Transfer Between Accounts") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Supports Personal ↔ Business & Credit Card repayments (Double-Entry).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                Text("From Account", style = MaterialTheme.typography.labelMedium)
                allAccs.forEach { acc ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = fromId == acc.id, onClick = { fromId = acc.id })
                        Text("${acc.name} (${MoneyFormatter.format(acc.balancePaise)})", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text("To Account", style = MaterialTheme.typography.labelMedium)
                allAccs.filter { it.id != fromId }.forEach { acc ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = toId == acc.id, onClick = { toId = acc.id })
                        Text("${acc.name} (${acc.accountType})", style = MaterialTheme.typography.bodySmall)
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Note (Optional)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                val p = MoneyFormatter.parseToPaise(amount)
                if (p > 0L && fromId.isNotBlank() && toId.isNotBlank() && fromId != toId) {
                    onConfirm(fromId, toId, p, notes)
                }
            }) { Text("Transfer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
