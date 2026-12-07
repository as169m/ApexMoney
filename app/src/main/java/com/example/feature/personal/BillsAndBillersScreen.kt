package com.example.feature.personal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.common.ApexDate
import com.example.core.common.MoneyFormatter
import com.example.core.database.BillOccurrenceEntity
import com.example.core.database.BillerRuleEntity
import com.example.core.recurrence.RecurrenceFrequency
import com.example.feature.viewmodel.ApexUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalApexColors
import com.example.ui.theme.MoneyTextStyleMedium

@Composable
fun BillsAndBillersScreen(
    state: ApexUiState,
    onAddBillerRule: (String, String, Long, String, Int, String, Boolean, Boolean, String, String?, String) -> Unit,
    onAddOneTimeBill: (String, String, Long, String, String, Boolean, String?, String) -> Unit,
    onPayBill: (BillOccurrenceEntity, Long, String?, String, String, Long) -> Unit,
    onSkipBill: (BillOccurrenceEntity) -> Unit,
    onTogglePauseRule: (BillerRuleEntity) -> Unit,
    onCancelRule: (BillerRuleEntity) -> Unit
) {
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    val todayIso = ApexDate.today().toIsoString()

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Upcoming/Pending, 1=Paid, 2=Recurring Billers
    var showAddOneTimeDialog by remember { mutableStateOf(false) }
    var showAddBillerDialog by remember { mutableStateOf(false) }
    var billToPay by remember { mutableStateOf<BillOccurrenceEntity?>(null) }

    val pendingBills = state.bills.filter { it.status != "PAID" && it.status != "CANCELLED" && it.status != "SKIPPED" }
    val paidBills = state.bills.filter { it.status == "PAID" }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Due (${pendingBills.size})") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Paid (${paidBills.size})") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Billers (${state.billerRules.size})") })
        }

        // Action row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilledTonalButton(
                onClick = { showAddBillerDialog = true },
                modifier = Modifier.weight(1f).testTag("add_recurring_biller_button")
            ) {
                Icon(Icons.Filled.EventRepeat, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Recurring Biller")
            }
            OutlinedButton(
                onClick = { showAddOneTimeDialog = true },
                modifier = Modifier.weight(1f).testTag("add_onetime_bill_button")
            ) {
                Icon(Icons.Filled.Receipt, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("One-Time Bill")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    if (pendingBills.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.CheckCircleOutline,
                                title = "All Caught Up!",
                                subtitle = "Add recurring billers (Rent, Electricity, EMI) or one-time future bills to track payments & cash flow.",
                                actionLabel = "Add Recurring Biller",
                                onAction = { showAddBillerDialog = true }
                            )
                        }
                    } else {
                        items(pendingBills, key = { it.id }) { bill ->
                            val isOverdue = bill.dueDateIso < todayIso
                            val remaining = (bill.amountPaise - bill.paidAmountPaise).coerceAtLeast(0L)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, if (isOverdue) apex.expense.copy(alpha = 0.5f) else apex.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(bill.title, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${bill.category} • Due ${bill.dueDateIso}${if (bill.isEstimated) " (Est.)" else ""}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusPill(
                                            text = if (isOverdue) "Overdue" else bill.status.replace("_", " "),
                                            color = if (isOverdue) apex.expense else apex.pending
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                MoneyFormatter.format(remaining, currency),
                                                style = MoneyTextStyleMedium,
                                                color = if (isOverdue) apex.expense else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (bill.paidAmountPaise > 0L) {
                                                Text(
                                                    "Paid ${MoneyFormatter.format(bill.paidAmountPaise, currency)} of ${MoneyFormatter.format(bill.amountPaise, currency)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = apex.income
                                                )
                                            }
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            TextButton(onClick = { onSkipBill(bill) }) {
                                                Text("Skip")
                                            }
                                            Button(
                                                onClick = { billToPay = bill },
                                                modifier = Modifier.testTag("pay_bill_button_${bill.id}")
                                            ) {
                                                Text("Pay Now")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    if (paidBills.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.History,
                                title = "No Paid Bills Yet",
                                subtitle = "Completed bill payments appear here with full reference history."
                            )
                        }
                    } else {
                        items(paidBills, key = { it.id }) { bill ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, apex.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bill.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "Paid ${bill.paidDateIso ?: bill.dueDateIso} • ${bill.paymentMethod}${if (bill.referenceNo.isNotBlank()) " • Ref: ${bill.referenceNo}" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(MoneyFormatter.format(bill.paidAmountPaise, currency), style = MoneyTextStyleMedium, color = apex.income)
                                        StatusPill("PAID", apex.income)
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (state.billerRules.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Filled.EventRepeat,
                                title = "No Recurring Billers",
                                subtitle = "Configure rent, electricity, internet, insurance, SIPs, or subscriptions. Future occurrences automatically feed your 24-month forecast.",
                                actionLabel = "Add Biller",
                                onAction = { showAddBillerDialog = true }
                            )
                        }
                    } else {
                        items(state.billerRules, key = { it.id }) { rule ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, apex.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(rule.name, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${rule.category} • ${rule.frequency.replace("_", " ")} • Day ${rule.dayOfMonth}${if (rule.isVariable) " • Variable" else ""}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (rule.consumerNumber.isNotBlank()) {
                                                Text("Consumer #: ${rule.consumerNumber}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        Text(MoneyFormatter.format(rule.defaultAmountPaise, currency), style = MoneyTextStyleMedium)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val statusText = when {
                                            rule.isCancelled -> "Cancelled"
                                            rule.isPaused -> "Paused"
                                            rule.isSubscription -> "Subscription"
                                            rule.isEmi -> "Loan EMI"
                                            else -> "Active"
                                        }
                                        StatusPill(statusText, if (rule.isCancelled || rule.isPaused) apex.pending else apex.income)
                                        if (!rule.isCancelled) {
                                            Row {
                                                TextButton(onClick = { onTogglePauseRule(rule) }) {
                                                    Text(if (rule.isPaused) "Resume" else "Pause")
                                                }
                                                TextButton(onClick = { onCancelRule(rule) }) {
                                                    Text("Cancel Future", color = apex.expense)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    // Add Recurring Biller Dialog
    if (showAddBillerDialog) {
        AddBillerRuleDialog(
            state = state,
            onDismiss = { showAddBillerDialog = false },
            onSave = { name, cat, amt, freq, day, startIso, isVar, isSub, consumer, accId, method ->
                onAddBillerRule(name, cat, amt, freq, day, startIso, isVar, isSub, consumer, accId, method)
                showAddBillerDialog = false
            }
        )
    }

    // Add One-Time Bill Dialog
    if (showAddOneTimeDialog) {
        AddOneTimeBillDialog(
            state = state,
            onDismiss = { showAddOneTimeDialog = false },
            onSave = { title, cat, amt, dueIso, prio, isEst, accId, notes ->
                onAddOneTimeBill(title, cat, amt, dueIso, prio, isEst, accId, notes)
                showAddOneTimeDialog = false
            }
        )
    }

    // Pay Bill Dialog (Full / Partial + Late Fee)
    billToPay?.let { bill ->
        PayBillDialog(
            bill = bill,
            state = state,
            onDismiss = { billToPay = null },
            onConfirm = { payAmt, accId, method, ref, lateFee ->
                onPayBill(bill, payAmt, accId, method, ref, lateFee)
                billToPay = null
            }
        )
    }
}

@Composable
fun AddBillerRuleDialog(
    state: ApexUiState,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, String, Int, String, Boolean, Boolean, String, String?, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Utilities") }
    var amount by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf(RecurrenceFrequency.MONTHLY.name) }
    var dayOfMonth by remember { mutableStateOf("5") }
    var consumerNo by remember { mutableStateOf("") }
    var isVariable by remember { mutableStateOf(false) }
    var isSubscription by remember { mutableStateOf(false) }
    var paymentMethod by remember { mutableStateOf("UPI") }
    val defaultAccId = state.accounts.firstOrNull()?.id

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Recurring Biller") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Biller Name (e.g. House Rent)") }, singleLine = true)
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(value = consumerNo, onValueChange = { consumerNo = it }, label = { Text("Consumer / Account No (Optional)") }, singleLine = true)

                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Housing", "Utilities", "Internet", "Insurance", "Subscriptions").forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }

                Text("Recurrence Frequency", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("MONTHLY", "QUARTERLY", "HALF_YEARLY", "YEARLY", "WEEKLY").forEach { f ->
                        FilterChip(selected = frequency == f, onClick = { frequency = f }, label = { Text(f.lowercase().replaceFirstChar { it.uppercase() }) })
                    }
                }

                OutlinedTextField(
                    value = dayOfMonth,
                    onValueChange = { dayOfMonth = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text("Due Day of Month (1–31)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isVariable, onCheckedChange = { isVariable = it })
                    Text("Variable bill (e.g. Electricity / Card)", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isSubscription, onCheckedChange = { isSubscription = it })
                    Text("Track as Subscription", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val paise = MoneyFormatter.parseToPaise(amount)
                    if (name.isNotBlank() && paise > 0L) {
                        val today = ApexDate.today()
                        val dueDay = dayOfMonth.toIntOrNull()?.coerceIn(1, 31) ?: today.day
                        val startIso = ApexDate.ofClamped(today.year, today.month, dueDay).toIsoString()
                        onSave(name.trim(), category, paise, frequency, dueDay, startIso, isVariable, isSubscription, consumerNo.trim(), defaultAccId, paymentMethod)
                    }
                }
            ) { Text("Save Biller") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun AddOneTimeBillDialog(
    state: ApexUiState,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, String, String, Boolean, String?, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Healthcare") }
    var amount by remember { mutableStateOf("") }
    var dueDateIso by remember { mutableStateOf(ApexDate.today().plusDays(7).toIsoString()) }
    var notes by remember { mutableStateOf("") }
    var isEstimated by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule One-Time Bill") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Bill Title (e.g. Car Service)") }, singleLine = true)
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(value = dueDateIso, onValueChange = { dueDateIso = it }, label = { Text("Due Date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isEstimated, onCheckedChange = { isEstimated = it })
                    Text("Estimated amount", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val paise = MoneyFormatter.parseToPaise(amount)
                val validDate = ApexDate.parseIsoOrNull(dueDateIso)?.toIsoString() ?: ApexDate.today().toIsoString()
                if (title.isNotBlank() && paise > 0L) {
                    onSave(title.trim(), category.ifBlank { "General" }, paise, validDate, "NORMAL", isEstimated, state.accounts.firstOrNull()?.id, notes)
                }
            }) { Text("Schedule") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PayBillDialog(
    bill: BillOccurrenceEntity,
    state: ApexUiState,
    onDismiss: () -> Unit,
    onConfirm: (Long, String?, String, String, Long) -> Unit
) {
    val remaining = (bill.amountPaise - bill.paidAmountPaise).coerceAtLeast(0L)
    var payAmt by remember { mutableStateOf(MoneyFormatter.paiseToDecimalString(remaining)) }
    var lateFee by remember { mutableStateOf("") }
    var refNo by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(bill.paymentMethod) }
    var selectedAccId by remember { mutableStateOf(bill.linkedAccountId ?: state.accounts.firstOrNull()?.id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pay: ${bill.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = payAmt,
                    onValueChange = { payAmt = it },
                    label = { Text("Payment Amount (Full or Partial)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = lateFee,
                    onValueChange = { lateFee = it },
                    label = { Text("Late Fee / Charge (Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = refNo,
                    onValueChange = { refNo = it },
                    label = { Text("UPI / Transaction Reference") },
                    singleLine = true
                )
                Text("Pay From Account", style = MaterialTheme.typography.labelMedium)
                state.accounts.forEach { acc ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selectedAccId == acc.id, onClick = { selectedAccId = acc.id })
                        Text("${acc.name} (${MoneyFormatter.format(acc.balancePaise)})", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("UPI", "Bank", "Card", "Cash").forEach { m ->
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val p = MoneyFormatter.parseToPaise(payAmt)
                val lf = MoneyFormatter.parseToPaise(lateFee)
                if (p > 0L) onConfirm(p, selectedAccId, method, refNo, lf)
            }) { Text("Confirm Payment") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
