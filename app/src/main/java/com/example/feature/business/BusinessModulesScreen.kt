package com.example.feature.business

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.common.MoneyFormatter
import com.example.core.pdf.InvoicePdfAndExportEngine
import com.example.feature.personal.AddExpenseDialog
import com.example.feature.viewmodel.ApexUiState
import com.example.feature.viewmodel.ApexViewModel
import com.example.ui.components.CashFlowLineChart
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricMiniCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalApexColors
import com.example.ui.theme.MoneyTextStyleMedium
import com.example.ui.theme.MoneyTextStyleSmall

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessSubModuleScreen(
    moduleKey: String,
    state: ApexUiState,
    vm: ApexViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val title = when (moduleKey) {
        "PROFIT_LOSS" -> "Profit & Loss / Accounting"
        "CREDIT_AGING" -> "Credit Aging Report"
        "BIZ_FORECAST" -> "Business Cash Flow Forecast"
        "BIZ_EXPENSES" -> "Business Expenses"
        "BIZ_PROFILE" -> "Business Profile & GST/UPI"
        "STAFF" -> "Staff & Role Permissions"
        else -> "Business Module"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                }
            )
        }
    ) { pad ->
        Box(modifier = Modifier.fillMaxSize().padding(pad)) {
            when (moduleKey) {
                "PROFIT_LOSS" -> ProfitLossAndAccountingModule(state)
                "CREDIT_AGING" -> CreditAgingModule(state)
                "BIZ_FORECAST" -> BusinessForecastModule(state, vm)
                "BIZ_EXPENSES" -> BusinessExpensesModule(state, vm)
                "BIZ_PROFILE" -> BusinessProfileModule(state, vm)
                "STAFF" -> StaffRolesModule(state, vm)
            }
        }
    }
}

@Composable
private fun ProfitLossAndAccountingModule(state: ApexUiState) {
    val context = LocalContext.current
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    val pl = state.profitAndLoss

    val trialBalance = remember(state.journalLines) {
        state.journalLines.groupBy { it.accountCode to it.accountName }.map { (key, lines) ->
            Triple(key.first, key.second, lines.sumOf { it.debitPaise } to lines.sumOf { it.creditPaise })
        }.sortedBy { it.first }
    }
    val totalDebits = state.journalLines.sumOf { it.debitPaise }
    val totalCredits = state.journalLines.sumOf { it.creditPaise }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Accrual Profit & Loss Statement", style = MaterialTheme.typography.titleMedium)
                        StatusPill(if (totalDebits == totalCredits) "Balanced" else "Check", apex.income)
                    }
                    PlRow("Gross Sales", pl.grossSalesPaise, currency)
                    PlRow("Less: Discounts", -pl.discountsPaise, currency)
                    PlRow("Net Sales Revenue", pl.netSalesPaise, currency, bold = true)
                    PlRow("Less: Cost of Goods Sold (COGS)", -pl.cogsPaise, currency)
                    PlRow("Gross Profit", pl.grossProfitPaise, currency, bold = true)
                    PlRow("Less: Operating Expenses", -pl.operatingExpensesPaise, currency)
                    HorizontalDivider()
                    PlRow("Estimated Net Profit", pl.netProfitPaise, currency, bold = true)
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            val rows = listOf(
                                "Gross Sales" to MoneyFormatter.format(pl.grossSalesPaise, currency),
                                "Discounts" to MoneyFormatter.format(pl.discountsPaise, currency),
                                "Net Sales" to MoneyFormatter.format(pl.netSalesPaise, currency),
                                "COGS (Weighted Avg)" to MoneyFormatter.format(pl.cogsPaise, currency),
                                "Gross Profit" to MoneyFormatter.format(pl.grossProfitPaise, currency),
                                "Operating Expenses" to MoneyFormatter.format(pl.operatingExpensesPaise, currency),
                                "Net Profit" to MoneyFormatter.format(pl.netProfitPaise, currency)
                            )
                            val pdf = InvoicePdfAndExportEngine.generateTextReportPdf(context, "Profit & Loss Statement", state.activeWorkspace?.name ?: "Business", rows, "Business_PL_Report")
                            InvoicePdfAndExportEngine.shareFile(context, pdf, "application/pdf", "Profit & Loss Report")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Export P&L PDF") }
                }
            }
        }

        item { Text("Trial Balance (Double-Entry Ledger)", style = MaterialTheme.typography.titleMedium) }
        if (trialBalance.isEmpty()) {
            item { EmptyStateCard(Icons.Filled.AccountTree, "No Journal Entries Yet", "Issuing invoices, recording payments, and logging expenses automatically posts balanced double-entry journals.") }
        } else {
            items(trialBalance, key = { it.first }) { (code, name, drCr) ->
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("$code • $name", style = MaterialTheme.typography.titleSmall)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("DR ${MoneyFormatter.formatCompact(drCr.first, currency)}", style = MoneyTextStyleSmall, color = apex.expense)
                            Text("CR ${MoneyFormatter.formatCompact(drCr.second, currency)}", style = MoneyTextStyleSmall, color = apex.income)
                        }
                    }
                }
            }
            item {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Debits = Total Credits", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${MoneyFormatter.formatCompact(totalDebits, currency)} / ${MoneyFormatter.formatCompact(totalCredits, currency)}", style = MoneyTextStyleSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlRow(label: String, paise: Long, currency: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(MoneyFormatter.format(paise, currency), style = MoneyTextStyleSmall, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    }
}

@Composable
private fun CreditAgingModule(state: ApexUiState) {
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    val aging = state.creditAging
    val buckets = listOf(
        Triple("Current (Not Due Yet)", aging.currentPaise, apex.income),
        Triple("1 – 30 Days Overdue", aging.days1To30Paise, apex.pending),
        Triple("31 – 60 Days Overdue", aging.days31To60Paise, apex.pending),
        Triple("61 – 90 Days Overdue", aging.days61To90Paise, apex.expense),
        Triple("More than 90 Days Overdue", aging.over90DaysPaise, apex.expense)
    )

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(buckets) { (label, amount, color) ->
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.titleSmall)
                    Text(MoneyFormatter.format(amount, currency), style = MoneyTextStyleMedium, color = color)
                }
            }
        }
    }
}

@Composable
private fun BusinessForecastModule(state: ApexUiState, vm: ApexViewModel) {
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Overdue Receivable Collection Probability", style = MaterialTheme.typography.titleSmall)
                    Text("Adjust realistic recovery rate for overdue invoices (${state.businessCollectionProbability}%)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = state.businessCollectionProbability.toFloat(),
                        onValueChange = { vm.setBusinessCollectionProbability(it.toInt()) },
                        valueRange = 20f..100f
                    )
                }
            }
        }
        if (state.monthlyForecast.size >= 2) {
            item { CashFlowLineChart(baselineRows = state.monthlyForecast, currencyCode = currency) }
        }
        items(state.monthlyForecast.take(6), key = { it.yearMonth.toIsoString() }) { row ->
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(row.yearMonth.toDisplayString(), style = MaterialTheme.typography.titleSmall)
                        Text("Inflow: ${MoneyFormatter.formatCompact(row.expectedIncomePaise, currency)} | Outflow: ${MoneyFormatter.formatCompact(row.otherExpensesPaise, currency)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(MoneyFormatter.format(row.projectedClosingBalancePaise, currency), style = MoneyTextStyleMedium, color = if (row.hasShortfall) apex.expense else apex.income)
                }
            }
        }
    }
}

@Composable
private fun BusinessExpensesModule(state: ApexUiState, vm: ApexViewModel) {
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    var showAdd by remember { mutableStateOf(false) }
    val bizExp = state.transactions.filter { it.type == "BUSINESS_EXPENSE" }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Button(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth()) { Text("Add Business Expense") } }
        if (bizExp.isEmpty()) {
            item { EmptyStateCard(Icons.Filled.Receipt, "No Business Expenses", "Log rent, staff salaries, electricity, transport, and office supplies.") }
        } else {
            items(bizExp, key = { it.id }) { tx ->
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(tx.title, style = MaterialTheme.typography.titleSmall)
                            Text("${tx.category} • ${tx.dateIso}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("-${MoneyFormatter.format(tx.amountPaise, currency)}", style = MoneyTextStyleMedium, color = apex.expense)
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
private fun BusinessProfileModule(state: ApexUiState, vm: ApexViewModel) {
    val ws = state.activeWorkspace ?: return
    var name by remember(ws.id) { mutableStateOf(ws.name) }
    var owner by remember(ws.id) { mutableStateOf(ws.ownerName) }
    var phone by remember(ws.id) { mutableStateOf(ws.phone) }
    var gstin by remember(ws.id) { mutableStateOf(ws.gstin) }
    var pan by remember(ws.id) { mutableStateOf(ws.pan) }
    var upi by remember(ws.id) { mutableStateOf(ws.upiId) }
    var prefix by remember(ws.id) { mutableStateOf(ws.invoicePrefix) }
    var address by remember(ws.id) { mutableStateOf(ws.address) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Business Name") }, modifier = Modifier.fillMaxWidth())
        }
        item { OutlinedTextField(value = owner, onValueChange = { owner = it }, label = { Text("Owner Name") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Business Phone") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(value = gstin, onValueChange = { gstin = it.uppercase() }, label = { Text("GSTIN (15-character)") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(value = pan, onValueChange = { pan = it.uppercase() }, label = { Text("PAN") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(value = upi, onValueChange = { upi = it }, label = { Text("Business UPI ID (for QR & Reminders)") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(value = prefix, onValueChange = { prefix = it.uppercase() }, label = { Text("Invoice Prefix (e.g. INV)") }, modifier = Modifier.fillMaxWidth()) }
        item { OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Business Address") }, modifier = Modifier.fillMaxWidth()) }
        item {
            Button(
                onClick = {
                    vm.updateActiveWorkspace(
                        ws.copy(name = name, ownerName = owner, phone = phone, gstin = gstin, pan = pan, upiId = upi, invoicePrefix = prefix.ifBlank { "INV" }, address = address)
                    )
                },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("Save Business Profile") }
        }
    }
}

@Composable
private fun StaffRolesModule(state: ApexUiState, vm: ApexViewModel) {
    val apex = LocalApexColors.current
    var showAdd by remember { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Button(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth()) { Text("Add Staff Member & Assign Role") } }
        items(state.staffMembers, key = { it.id }) { s ->
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(s.emailOrPhone, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(s.role.replace("_", " "), MaterialTheme.colorScheme.primary)
                    if (s.role != "OWNER") {
                        IconButton(onClick = { vm.removeStaff(s.id) }) { Icon(Icons.Filled.DeleteOutline, "Remove Staff") }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var contact by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("ACCOUNTANT") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Invite Staff Member") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Staff Name") }, singleLine = true)
                    OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Email or Mobile") }, singleLine = true)
                    Text("Role (RBAC enforced on backend API)", style = MaterialTheme.typography.labelSmall)
                    listOf("ADMIN", "ACCOUNTANT", "SALESPERSON", "INVENTORY_MANAGER", "VIEWER").forEach { r ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = role == r, onClick = { role = r })
                            Text(r.replace("_", " "), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        vm.addStaff(name.trim(), contact.trim(), role)
                        showAdd = false
                    }
                }) { Text("Save Staff") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}
