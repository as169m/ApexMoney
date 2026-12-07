package com.example.feature.business

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.common.ApexDate
import com.example.core.common.MoneyFormatter
import com.example.core.database.LedgerEntryEntity
import com.example.core.database.PartyEntity
import com.example.core.insights.SmartInsightsEngine
import com.example.core.pdf.InvoicePdfAndExportEngine
import com.example.feature.viewmodel.ApexUiState
import com.example.ui.components.*
import com.example.ui.theme.LocalApexColors
import com.example.ui.theme.MoneyTextStyleMedium
import com.example.ui.theme.MoneyTextStyleSmall

@Composable
fun PartiesAndKhataScreen(
    state: ApexUiState,
    onAddParty: (String, String, String, String, Long, Long, String) -> Unit,
    onAddKhataEntry: (String, String, Long, String, String?, String, String?) -> Unit
) {
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    var partyTab by remember { mutableIntStateOf(0) } // 0=Customers, 1=Suppliers
    var search by remember { mutableStateOf("") }
    var showAddParty by remember { mutableStateOf(false) }
    var selectedPartyId by remember { mutableStateOf<String?>(null) }

    val selectedParty = state.parties.find { it.id == selectedPartyId }
    if (selectedParty != null) {
        PartyKhataDetailScreen(
            party = selectedParty,
            entries = state.ledgerEntries.filter { it.partyId == selectedParty.id },
            state = state,
            onBack = { selectedPartyId = null },
            onAddKhataEntry = onAddKhataEntry
        )
        return
    }

    val filtered = state.parties.filter { p ->
        val matchesTab = if (partyTab == 0) p.partyType == "CUSTOMER" || p.partyType == "BOTH"
        else p.partyType == "SUPPLIER" || p.partyType == "BOTH"
        val matchesQuery = search.isBlank() || p.name.contains(search, true) || p.phone.contains(search, true)
        matchesTab && matchesQuery
    }

    val totalYouWillGet = state.parties.filter { it.currentBalancePaise > 0L }.sumOf { it.currentBalancePaise }
    val totalYouWillGive = state.parties.filter { it.currentBalancePaise < 0L }.sumOf { -it.currentBalancePaise }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = partyTab) {
            Tab(selected = partyTab == 0, onClick = { partyTab = 0 }, text = { Text("Customers") })
            Tab(selected = partyTab == 1, onClick = { partyTab = 1 }, text = { Text("Suppliers") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricMiniCard("You Will Get", MoneyFormatter.format(totalYouWillGet, currency), "Receivables", apex.income, modifier = Modifier.weight(1f))
                    MetricMiniCard("You Will Give", MoneyFormatter.format(totalYouWillGive, currency), "Payables", apex.expense, modifier = Modifier.weight(1f))
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search name or phone...") },
                        leadingIcon = { Icon(Icons.Filled.Search, null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { showAddParty = true },
                        modifier = Modifier.height(54.dp).testTag("add_party_button")
                    ) {
                        Icon(Icons.Filled.PersonAdd, null)
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.MenuBook,
                        title = if (partyTab == 0) "No Customers Yet" else "No Suppliers Yet",
                        subtitle = "Add parties to record Digital Khata (You Gave / You Got), send WhatsApp reminders, and collect UPI payments.",
                        actionLabel = if (partyTab == 0) "Add Customer" else "Add Supplier",
                        onAction = { showAddParty = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { party ->
                    val isReceivable = party.currentBalancePaise >= 0L
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, apex.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedPartyId = party.id }
                            .testTag("party_card_${party.id}")
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(party.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${party.phone.ifBlank { "No phone" }}${if (party.gstin.isNotBlank()) " • GST: ${party.gstin}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    MoneyFormatter.format(kotlin.math.abs(party.currentBalancePaise), currency),
                                    style = MoneyTextStyleMedium,
                                    color = if (party.currentBalancePaise == 0L) MaterialTheme.colorScheme.onSurfaceVariant
                                    else if (isReceivable) apex.income else apex.expense
                                )
                                Text(
                                    when {
                                        party.currentBalancePaise > 0L -> "You'll Get"
                                        party.currentBalancePaise < 0L -> "You'll Give"
                                        else -> "Settled"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showAddParty) {
        AddPartyDialog(
            defaultType = if (partyTab == 0) "CUSTOMER" else "SUPPLIER",
            onDismiss = { showAddParty = false },
            onSave = { name, type, phone, gstin, openPaise, limitPaise, addr ->
                onAddParty(name, type, phone, gstin, openPaise, limitPaise, addr)
                showAddParty = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PartyKhataDetailScreen(
    party: PartyEntity,
    entries: List<LedgerEntryEntity>,
    state: ApexUiState,
    onBack: () -> Unit,
    onAddKhataEntry: (String, String, Long, String, String?, String, String?) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val bizName = state.activeWorkspace?.name ?: "ApexMoney Business"
    val bizUpi = state.activeWorkspace?.upiId ?: ""
    val apex = LocalApexColors.current

    var entryDialogType by remember { mutableStateOf<String?>(null) }
    var showUpiQrDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(party.name, style = MaterialTheme.typography.titleMedium)
                        Text(party.partyType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                actions = {
                    if (party.currentBalancePaise > 0L) {
                        IconButton(onClick = { showUpiQrDialog = true }) {
                            Icon(Icons.Filled.QrCode2, contentDescription = "UPI QR Collect")
                        }
                        IconButton(onClick = {
                            val msg = SmartInsightsEngine.buildPaymentReminderText(
                                customerName = party.name,
                                businessName = bizName,
                                outstandingPaise = party.currentBalancePaise,
                                dueDate = null,
                                invoiceRef = null,
                                upiId = bizUpi.ifBlank { null },
                                currencyCode = currency
                            )
                            if (party.phone.isNotBlank()) {
                                InvoicePdfAndExportEngine.openWhatsAppReminder(context, party.phone, msg)
                            } else {
                                InvoicePdfAndExportEngine.shareText(context, msg, "Send Payment Reminder")
                            }
                        }) {
                            Icon(Icons.Filled.Send, contentDescription = "WhatsApp Payment Reminder")
                        }
                    }
                    IconButton(onClick = {
                        val rows = listOf("Party" to party.name, "Balance" to MoneyFormatter.format(party.currentBalancePaise, currency)) +
                            entries.map { "${it.dateIso} • ${it.entryType.replace("_", " ")} (${it.description.ifBlank { "-" }})" to MoneyFormatter.format(it.amountPaise, currency) }
                        val pdf = InvoicePdfAndExportEngine.generateTextReportPdf(context, "Party Ledger Statement", party.name, rows, "Statement_${party.name.take(12)}")
                        InvoicePdfAndExportEngine.shareFile(context, pdf, "application/pdf", "Party Statement")
                    }) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = "Export Statement PDF")
                    }
                }
            )
        },
        bottomBar = {
            Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val isSupplierOnly = party.partyType == "SUPPLIER"
                    Button(
                        onClick = { entryDialogType = if (isSupplierOnly) "PURCHASE_CREDIT" else "YOU_GAVE" },
                        colors = ButtonDefaults.buttonColors(containerColor = apex.expense, contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("khata_you_gave_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (isSupplierOnly) "Purchase Credit" else "YOU GAVE ₹", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { entryDialogType = if (isSupplierOnly) "SUPPLIER_PAYMENT" else "YOU_GOT" },
                        colors = ButtonDefaults.buttonColors(containerColor = apex.income, contentColor = Color.White),
                        modifier = Modifier.weight(1f).height(50.dp).testTag("khata_you_got_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (isSupplierOnly) "Paid Supplier" else "YOU GOT ₹", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                val isRec = party.currentBalancePaise >= 0L
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isRec) apex.incomeContainer.copy(alpha = 0.5f) else apex.expenseContainer.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, if (isRec) apex.income else apex.expense),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(
                                if (party.currentBalancePaise > 0L) "Net Receivable (You Will Get)"
                                else if (party.currentBalancePaise < 0L) "Net Payable (You Will Give)"
                                else "Account Settled",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Text(
                                MoneyFormatter.format(kotlin.math.abs(party.currentBalancePaise), currency, showDecimals = true),
                                style = MoneyTextStyleMedium,
                                color = if (isRec) apex.income else apex.expense
                            )
                        }
                        if (party.currentBalancePaise > 0L) {
                            FilledTonalButton(onClick = { showUpiQrDialog = true }) {
                                Icon(Icons.Filled.QrCode, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Collect UPI")
                            }
                        }
                    }
                }
            }

            if (entries.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.ReceiptLong,
                        title = "No Ledger Entries",
                        subtitle = "Tap YOU GAVE or YOU GOT below to record credit or payments."
                    )
                }
            } else {
                items(entries, key = { it.id }) { e ->
                    val isCreditOut = e.entryType == "YOU_GAVE" || e.entryType == "PURCHASE_CREDIT"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, apex.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(e.description.ifBlank { e.entryType.replace("_", " ") }, style = MaterialTheme.typography.titleSmall)
                                Text("${e.dateIso} • ${e.paymentMethod}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    MoneyFormatter.format(e.amountPaise, currency),
                                    style = MoneyTextStyleMedium,
                                    color = if (isCreditOut) apex.expense else apex.income
                                )
                                Text(
                                    "Bal: ${MoneyFormatter.formatCompact(e.runningBalancePaise, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    entryDialogType?.let { type ->
        var amt by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var method by remember { mutableStateOf("CASH") }
        AlertDialog(
            onDismissRequest = { entryDialogType = null },
            title = { Text(type.replace("_", " ")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = amt, onValueChange = { amt = it }, label = { Text("Amount") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Item / Description / Bill Ref") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("CASH", "UPI", "BANK").forEach { m -> FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) }) }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val p = MoneyFormatter.parseToPaise(amt)
                    if (p > 0L) {
                        onAddKhataEntry(party.id, type, p, desc, null, method, state.accounts.firstOrNull()?.id)
                        entryDialogType = null
                    }
                }) { Text("Save Entry") }
            },
            dismissButton = { TextButton(onClick = { entryDialogType = null }) { Text("Cancel") } }
        )
    }

    if (showUpiQrDialog) {
        val upiId = bizUpi.ifBlank { "business@upi" }
        val uri = SmartInsightsEngine.buildUpiPaymentUri(
            upiId = upiId,
            payeeName = bizName,
            amountPaise = party.currentBalancePaise.coerceAtLeast(0L),
            note = "Khata payment from ${party.name}"
        )
        AlertDialog(
            onDismissRequest = { showUpiQrDialog = false },
            title = { Text("Collect via UPI QR") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    UpiQrMatrixCanvas(upiUri = uri)
                    Text(MoneyFormatter.format(party.currentBalancePaise.coerceAtLeast(0L), currency), style = MoneyTextStyleMedium)
                    Text("UPI ID: $upiId", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Payment is NOT auto-marked paid on link open. Confirm via YOU GOT after receiving funds.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    InvoicePdfAndExportEngine.shareText(context, "Please pay ${MoneyFormatter.format(party.currentBalancePaise, currency)} to $bizName via UPI:\n$uri", "Share UPI Link")
                }) { Text("Share UPI Link") }
            },
            dismissButton = { TextButton(onClick = { showUpiQrDialog = false }) { Text("Close") } }
        )
    }
}

@Composable
fun AddPartyDialog(
    defaultType: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Long, Long, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(defaultType) }
    var phone by remember { mutableStateOf("") }
    var gstin by remember { mutableStateOf("") }
    var opening by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Customer / Supplier") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Party / Shop Name") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("CUSTOMER", "SUPPLIER", "BOTH").forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.lowercase().replaceFirstChar { it.uppercase() }) })
                    }
                }
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Mobile / WhatsApp Number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                OutlinedTextField(value = gstin, onValueChange = { gstin = it.uppercase() }, label = { Text("GSTIN (Optional)") }, singleLine = true)
                OutlinedTextField(value = opening, onValueChange = { opening = it }, label = { Text("Opening Balance (Optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Billing Address") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isNotBlank()) {
                    val rawOpen = MoneyFormatter.parseToPaise(opening)
                    val signedOpen = if (type == "SUPPLIER") -rawOpen else rawOpen
                    onSave(name.trim(), type, phone.trim(), gstin.trim(), signedOpen, 0L, address.trim())
                }
            }) { Text("Save Party") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
