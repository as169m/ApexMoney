package com.example.feature.shared

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.common.ApexDate
import com.example.core.common.MoneyFormatter
import com.example.core.pdf.InvoicePdfAndExportEngine
import com.example.feature.viewmodel.ApexUiState
import com.example.feature.viewmodel.ApexViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalApexColors
import com.example.ui.theme.MoneyTextStyleSmall
import com.example.ui.theme.ThemePreference

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchScreen(
    state: ApexUiState,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    var query by remember { mutableStateOf("") }

    val results = remember(query, state) {
        if (query.isBlank()) emptyList()
        else {
            val q = query.trim()
            val list = mutableListOf<Triple<String, String, String>>()
            state.bills.filter { it.title.contains(q, true) || it.category.contains(q, true) }
                .forEach { list.add(Triple("Bill • ${it.dueDateIso}", it.title, MoneyFormatter.format(it.amountPaise, currency))) }
            state.transactions.filter { it.title.contains(q, true) || it.category.contains(q, true) || it.merchant.contains(q, true) }
                .forEach { list.add(Triple("${it.type} • ${it.dateIso}", it.title, MoneyFormatter.format(it.amountPaise, currency))) }
            state.incomes.filter { it.sourceName.contains(q, true) || it.category.contains(q, true) }
                .forEach { list.add(Triple("Income • ${it.expectedDateIso}", it.sourceName, MoneyFormatter.format(it.expectedAmountPaise, currency))) }
            state.parties.filter { it.name.contains(q, true) || it.phone.contains(q, true) || it.gstin.contains(q, true) }
                .forEach { list.add(Triple(it.partyType, it.name, MoneyFormatter.format(it.currentBalancePaise, currency))) }
            state.invoices.filter { it.invoiceNumber.contains(q, true) || it.partyName.contains(q, true) }
                .forEach { list.add(Triple("Invoice • ${it.invoiceDateIso}", "${it.invoiceNumber} (${it.partyName})", MoneyFormatter.format(it.grandTotalPaise, currency))) }
            state.products.filter { it.name.contains(q, true) || it.sku.contains(q, true) || it.hsnCode.contains(q, true) }
                .forEach { list.add(Triple("Product • Stock ${it.currentStock}", it.name, MoneyFormatter.format(it.sellingPricePaise, currency))) }
            list
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Global Search") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search bills, expenses, parties, invoices, SKUs...") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (query.isBlank()) {
                    item { EmptyStateCard(Icons.Filled.Search, "Search Everything", "Instantly query bills, transactions, Khata parties, GST invoices, and inventory items offline.") }
                } else if (results.isEmpty()) {
                    item { EmptyStateCard(Icons.Filled.SearchOff, "No Matches", "No records matched '$query' in this workspace.") }
                } else {
                    items(results) { (meta, title, amt) ->
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.titleSmall)
                                    Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(amt, style = MoneyTextStyleSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinancialCalendarScreen(
    state: ApexUiState,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    val ym = state.selectedMonth
    val daysCount = ApexDate.daysInMonth(ym.year, ym.month)
    var selectedDay by remember(ym) { mutableIntStateOf(ApexDate.today().day.coerceAtMost(daysCount)) }

    val eventsByDay = remember(state.dailyTimeline, ym) {
        state.dailyTimeline.filter { it.date.year == ym.year && it.date.month == ym.month }
            .groupBy { it.date.day }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Smart Financial Calendar") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { MonthSelectorBar(ym, onPrevMonth, onNextMonth) }

            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val firstDow = ym.firstDay().dayOfWeek() // 1=Mon..7=Sun
                        val leadingBlanks = firstDow - 1
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                            listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                                Text(d, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        val totalCells = leadingBlanks + daysCount
                        val rows = (totalCells + 6) / 7
                        for (r in 0 until rows) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                                for (c in 0 until 7) {
                                    val cellIdx = r * 7 + c
                                    val dayNum = cellIdx - leadingBlanks + 1
                                    if (dayNum in 1..daysCount) {
                                        val dayEvents = eventsByDay[dayNum].orEmpty()
                                        val isSelected = dayNum == selectedDay
                                        Column(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                                                .clickable { selectedDay = dayNum },
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Text(
                                                "$dayNum",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                            if (dayEvents.isNotEmpty()) {
                                                val hasIn = dayEvents.any { it.expectedInflowPaise > 0 }
                                                val hasOut = dayEvents.any { it.expectedOutflowPaise > 0 }
                                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    if (hasIn) Box(Modifier.size(5.dp).clip(CircleShape).background(apex.income))
                                                    if (hasOut) Box(Modifier.size(5.dp).clip(CircleShape).background(apex.expense))
                                                }
                                            }
                                        }
                                    } else {
                                        Spacer(Modifier.size(40.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text("Events on ${ApexDate(ym.year, ym.month, selectedDay).toDisplayString()}", style = MaterialTheme.typography.titleMedium)
            }

            val dayList = eventsByDay[selectedDay].orEmpty()
            if (dayList.isEmpty()) {
                item { Text("No scheduled bills, income, or due invoices on this date.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(dayList) { ev ->
                    val isIn = ev.expectedInflowPaise > 0
                    val amt = if (isIn) ev.expectedInflowPaise else ev.expectedOutflowPaise
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ev.title, style = MaterialTheme.typography.titleSmall)
                                Text("${ev.category} • ${ev.status}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                "${if (isIn) "+" else "-"}${MoneyFormatter.format(amt, currency)}",
                                style = MoneyTextStyleSmall,
                                color = if (isIn) apex.income else apex.expense,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndSyncScreen(
    state: ApexUiState,
    vm: ApexViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val apex = LocalApexColors.current
    var serverUrl by remember(state.settings.syncServerUrl) { mutableStateOf(state.settings.syncServerUrl) }
    var email by remember(state.settings.syncUserEmail) { mutableStateOf(state.settings.syncUserEmail) }
    var bearerToken by remember { mutableStateOf("") }
    var showPinDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings, Security & Sync") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Appearance
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Theme & Appearance", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemePreference.entries.forEach { pref ->
                                FilterChip(
                                    selected = state.settings.themePreference == pref,
                                    onClick = { vm.setTheme(pref) },
                                    label = { Text(pref.name.lowercase().replaceFirstChar { it.uppercase() }) }
                                )
                            }
                        }
                        Text("Language", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = state.settings.languageCode == "en", onClick = { vm.setLanguage("en") }, label = { Text("English") })
                            FilterChip(selected = state.settings.languageCode == "hi", onClick = { vm.setLanguage("hi") }, label = { Text("हिन्दी (Hindi)") })
                        }
                    }
                }
            }

            // Security
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("App PIN Protection", style = MaterialTheme.typography.titleMedium)
                                Text("Salted SHA-256 local lock", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusPill(if (state.settings.isPinEnabled) "Enabled" else "Off", if (state.settings.isPinEnabled) apex.income else apex.pending)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { showPinDialog = true }, modifier = Modifier.weight(1f)) {
                                Text(if (state.settings.isPinEnabled) "Change PIN" else "Set 4-Digit PIN")
                            }
                            if (state.settings.isPinEnabled) {
                                OutlinedButton(onClick = { vm.setPin(null) }, modifier = Modifier.weight(1f)) { Text("Disable") }
                            }
                        }
                    }
                }
            }

            // Offline-First Sync Outbox & PHP REST Backend
            item {
                val pendingCount = state.outboxItems.count { it.status == "PENDING" }
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Cloud Sync (PHP / MySQL Backend)", style = MaterialTheme.typography.titleMedium)
                            StatusPill("$pendingCount queued", if (pendingCount > 0) apex.pending else apex.income)
                        }
                        OutlinedTextField(value = serverUrl, onValueChange = { serverUrl = it }, label = { Text("API Base URL (/api/v1/)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Account Email (Optional Online Mode)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = bearerToken, onValueChange = { bearerToken = it }, label = { Text("JWT Access Token (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { vm.saveSyncSettings(serverUrl, email) }, modifier = Modifier.weight(1f)) { Text("Save URL") }
                            Button(onClick = { vm.triggerManualSync(serverUrl, bearerToken) }, modifier = Modifier.weight(1f)) { Text("Sync Now") }
                        }
                    }
                }
            }

            // Local Backup & Data Export
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Local Backup & Export", style = MaterialTheme.typography.titleMedium)
                        Text("Export all workspace transactions, parties, and invoices as CSV for offline backup or spreadsheet analysis.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(
                            onClick = {
                                val csv = InvoicePdfAndExportEngine.writeCsvFile(
                                    context,
                                    "ApexMoney_Backup_${ApexDate.today().toIsoString()}",
                                    listOf("Date", "Workspace", "Type", "Category", "Title", "Amount"),
                                    state.transactions.map {
                                        listOf(it.dateIso, state.activeWorkspace?.name ?: "", it.type, it.category, it.title, MoneyFormatter.paiseToDecimalString(it.amountPaise))
                                    }
                                )
                                InvoicePdfAndExportEngine.shareFile(context, csv, "text/csv", "ApexMoney Backup Export")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Export Workspace Backup (CSV)") }
                    }
                }
            }

            // Audit Trail Preview
            if (state.auditLogs.isNotEmpty()) {
                item { Text("Recent Audit Trail", style = MaterialTheme.typography.titleMedium) }
                items(state.auditLogs.take(10), key = { it.id }) { log ->
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${log.action} • ${log.entityType}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // Privacy & About
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, apex.cardBorder), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("About ApexMoney v1.0", style = MaterialTheme.typography.titleMedium)
                        Text("Manage Money. Grow Business.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        Text("Privacy Guarantee: All personal and business records stay encrypted on your device in Room SQLite unless you explicitly configure and trigger synchronization. ApexMoney never requests bank passwords, card CVVs, or UPI PINs.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set 4-Digit App PIN") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("4-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(enabled = newPin.length == 4, onClick = { vm.setPin(newPin); showPinDialog = false }) { Text("Save PIN") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Cancel") } }
        )
    }
}
