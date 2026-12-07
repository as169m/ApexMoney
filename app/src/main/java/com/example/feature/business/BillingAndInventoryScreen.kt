package com.example.feature.business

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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.accounting.GstCalculator
import com.example.core.accounting.InvoiceLineInput
import com.example.core.common.ApexDate
import com.example.core.common.MoneyFormatter
import com.example.core.database.InvoiceEntity
import com.example.core.database.ProductEntity
import com.example.core.pdf.InvoicePdfAndExportEngine
import com.example.core.pdf.InvoiceTemplateStyle
import com.example.core.pdf.PdfInvoiceLine
import com.example.core.pdf.PdfInvoicePayload
import com.example.feature.viewmodel.ApexUiState
import com.example.feature.viewmodel.ApexViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalApexColors
import com.example.ui.theme.MoneyTextStyleMedium
import com.example.ui.theme.MoneyTextStyleSmall
import kotlinx.coroutines.launch

@Composable
fun BillingAndInventoryScreen(
    state: ApexUiState,
    vm: ApexViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Sales Invoices, 1=Quotations, 2=Purchases, 3=Inventory
    var showCreateInvoiceDocType by remember { mutableStateOf<String?>(null) }
    var showAddProduct by remember { mutableStateOf(false) }
    var stockAdjustProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var invoiceToPay by remember { mutableStateOf<InvoiceEntity?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Invoices") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Quotations") })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Purchases") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Inventory (${state.products.size})") })
        }

        if (selectedTab < 3) {
            val docType = when (selectedTab) {
                0 -> "SALES_INVOICE"
                1 -> "QUOTATION"
                else -> "PURCHASE_INVOICE"
            }
            val list = state.invoices.filter { it.documentType == docType }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Button(
                        onClick = { showCreateInvoiceDocType = docType },
                        modifier = Modifier.fillMaxWidth().testTag("create_invoice_button")
                    ) {
                        Icon(Icons.Filled.Add, null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            when (docType) {
                                "QUOTATION" -> "Create Quotation / Estimate"
                                "PURCHASE_INVOICE" -> "Record Purchase Invoice"
                                else -> "Create GST / Non-GST Invoice"
                            }
                        )
                    }
                }

                if (list.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Description,
                            title = "No Documents Yet",
                            subtitle = "Create professional GST & Non-GST invoices with CGST/SGST/IGST breakdown, 10 PDF templates, and auto-ledger posting."
                        )
                    }
                } else {
                    items(list, key = { it.id }) { inv ->
                        val unpaid = (inv.grandTotalPaise - inv.paidAmountPaise).coerceAtLeast(0L)
                        val statusColor = when (inv.status) {
                            "PAID" -> apex.income
                            "CANCELLED" -> apex.expense
                            "PARTIALLY_PAID" -> apex.pending
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, apex.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text("${inv.invoiceNumber} • ${inv.partyName}", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Date: ${inv.invoiceDateIso} • Due: ${inv.dueDateIso}${if (inv.isGstEnabled) " • GST" else " • Non-GST"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(inv.status.replace("_", " "), statusColor)
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Total: ${MoneyFormatter.format(inv.grandTotalPaise, currency, showDecimals = true)}", style = MoneyTextStyleMedium)
                                    if (unpaid > 0L && inv.status != "CANCELLED") {
                                        Text("Due: ${MoneyFormatter.format(unpaid, currency)}", style = MoneyTextStyleSmall, color = apex.expense)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val items = vm.repository.getInvoiceItems(inv.id)
                                                val ws = state.activeWorkspace
                                                val tmpl = runCatching { InvoiceTemplateStyle.valueOf(inv.templateStyle) }
                                                    .getOrDefault(InvoiceTemplateStyle.MODERN_BLUE)
                                                val pdf = InvoicePdfAndExportEngine.generateInvoicePdf(
                                                    context,
                                                    PdfInvoicePayload(
                                                        businessName = ws?.name ?: "ApexMoney Business",
                                                        businessAddress = ws?.address ?: "",
                                                        businessGstin = ws?.gstin ?: "",
                                                        businessPhone = ws?.phone ?: "",
                                                        businessUpi = ws?.upiId ?: "",
                                                        documentTitle = inv.documentType.replace("_", " "),
                                                        invoiceNumber = inv.invoiceNumber,
                                                        invoiceDate = inv.invoiceDateIso,
                                                        dueDate = inv.dueDateIso,
                                                        customerName = inv.partyName,
                                                        customerPhone = "",
                                                        customerGstin = inv.partyGstin,
                                                        items = items.map {
                                                            PdfInvoiceLine(it.itemName, it.hsnCode, it.quantity, it.unit, it.ratePaise, it.gstRatePercent, it.lineTotalPaise)
                                                        },
                                                        subtotalPaise = inv.subtotalTaxablePaise,
                                                        cgstPaise = inv.cgstPaise,
                                                        sgstPaise = inv.sgstPaise,
                                                        igstPaise = inv.igstPaise,
                                                        discountPaise = inv.discountPaise,
                                                        grandTotalPaise = inv.grandTotalPaise,
                                                        paidPaise = inv.paidAmountPaise,
                                                        currencyCode = currency,
                                                        template = tmpl
                                                    )
                                                )
                                                InvoicePdfAndExportEngine.shareFile(context, pdf, "application/pdf", "Invoice ${inv.invoiceNumber}")
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.PictureAsPdf, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("PDF")
                                    }
                                    if (unpaid > 0L && inv.status != "CANCELLED" && inv.documentType != "QUOTATION") {
                                        Button(onClick = { invoiceToPay = inv }, modifier = Modifier.weight(1f)) {
                                            Text("Pay")
                                        }
                                    }
                                    if (inv.status != "CANCELLED") {
                                        TextButton(onClick = { vm.cancelInvoice(inv) }) {
                                            Text("Cancel", color = apex.expense)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        } else {
            // Inventory Tab
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Button(
                        onClick = { showAddProduct = true },
                        modifier = Modifier.fillMaxWidth().testTag("add_product_button")
                    ) {
                        Icon(Icons.Filled.AddBox, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Product / SKU")
                    }
                }
                if (state.products.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Inventory2,
                            title = "No Inventory Items",
                            subtitle = "Add products with HSN, GST rate, weighted-average cost, and minimum stock alerts."
                        )
                    }
                } else {
                    items(state.products, key = { it.id }) { prod ->
                        val isLow = prod.currentStock <= prod.minStockLevel
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (isLow) apex.expense.copy(alpha = 0.5f) else apex.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(prod.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "SKU: ${prod.sku.ifBlank { "-" }} • HSN: ${prod.hsnCode.ifBlank { "-" }} • GST ${prod.gstRatePercent}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        text = "${prod.currentStock} ${prod.unit}",
                                        color = if (prod.currentStock <= 0.0) apex.expense else if (isLow) apex.pending else apex.income
                                    )
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Buy: ${MoneyFormatter.format(prod.weightedAvgCostPaise.takeIf { it > 0 } ?: prod.purchasePricePaise, currency)} | Sell: ${MoneyFormatter.format(prod.sellingPricePaise, currency)}",
                                        style = MoneyTextStyleSmall
                                    )
                                    FilledTonalButton(onClick = { stockAdjustProduct = prod }) {
                                        Text("Stock +/-")
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(72.dp)) }
            }
        }
    }

    showCreateInvoiceDocType?.let { docType ->
        CreateInvoiceDialog(
            docType = docType,
            state = state,
            onDismiss = { showCreateInvoiceDocType = null },
            onCreate = { partyId, dueIso, isGst, isInter, lines, disc, paid, accId, template, notes ->
                vm.createInvoice(partyId, docType, dueIso, isGst, isInter, lines, disc, paid, accId, template, notes)
                showCreateInvoiceDocType = null
            }
        )
    }

    if (showAddProduct) {
        AddProductDialog(
            onDismiss = { showAddProduct = false },
            onSave = { name, sku, cat, unit, hsn, gst, buy, sell, openStk, minStk ->
                vm.addProduct(name, sku, cat, unit, hsn, gst, buy, sell, openStk, minStk)
                showAddProduct = false
            }
        )
    }

    stockAdjustProduct?.let { prod ->
        var qty by remember { mutableStateOf("") }
        var isStockIn by remember { mutableStateOf(true) }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { stockAdjustProduct = null },
            title = { Text("Adjust Stock: ${prod.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = isStockIn, onClick = { isStockIn = true }, label = { Text("Stock In (+)") })
                        FilterChip(selected = !isStockIn, onClick = { isStockIn = false }, label = { Text("Stock Out (-)") })
                    }
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Quantity (${prod.unit})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Reason (Purchase / Damage / Audit)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val q = qty.toDoubleOrNull() ?: 0.0
                    if (q > 0.0) {
                        val delta = if (isStockIn) q else -q
                        vm.adjustProductStock(prod.id, if (isStockIn) "PURCHASE" else "ADJUSTMENT", delta, prod.purchasePricePaise, notes.ifBlank { "Manual Stock Update" })
                        stockAdjustProduct = null
                    }
                }) { Text("Update Stock") }
            },
            dismissButton = { TextButton(onClick = { stockAdjustProduct = null }) { Text("Cancel") } }
        )
    }

    invoiceToPay?.let { inv ->
        val rem = (inv.grandTotalPaise - inv.paidAmountPaise).coerceAtLeast(0L)
        var amt by remember { mutableStateOf(MoneyFormatter.paiseToDecimalString(rem)) }
        var method by remember { mutableStateOf("UPI") }
        AlertDialog(
            onDismissRequest = { invoiceToPay = null },
            title = { Text("Record Payment: ${inv.invoiceNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amt, onValueChange = { amt = it }, label = { Text("Amount Received/Paid") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("UPI", "BANK", "CASH").forEach { m -> FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m) }) }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val p = MoneyFormatter.parseToPaise(amt)
                    if (p > 0L) {
                        vm.payInvoice(inv, p, state.accounts.firstOrNull()?.id, method)
                        invoiceToPay = null
                    }
                }) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { invoiceToPay = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun CreateInvoiceDialog(
    docType: String,
    state: ApexUiState,
    onDismiss: () -> Unit,
    onCreate: (String, String, Boolean, Boolean, List<Pair<String?, InvoiceLineInput>>, Long, Long, String?, String, String) -> Unit
) {
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    var selectedPartyId by remember { mutableStateOf(state.parties.firstOrNull()?.id ?: "") }
    var isGst by remember { mutableStateOf(true) }
    var isInterState by remember { mutableStateOf(false) }
    var selectedTemplate by remember { mutableStateOf(InvoiceTemplateStyle.MODERN_BLUE) }
    var itemName by remember { mutableStateOf("") }
    var itemQty by remember { mutableStateOf("1") }
    var itemRate by remember { mutableStateOf("") }
    var itemGst by remember { mutableStateOf("18") }
    var selectedProductId by remember { mutableStateOf<String?>(null) }
    var lines by remember { mutableStateOf<List<Pair<String?, InvoiceLineInput>>>(emptyList()) }
    var initialPaid by remember { mutableStateOf("") }

    val totals = remember(lines, isGst, isInterState) {
        GstCalculator.calculateInvoice(lines.map { it.second }, isGst, isInterState)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New ${docType.replace("_", " ")}") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.parties.isEmpty()) {
                    Text("Please add a Customer/Supplier in Parties first.", color = MaterialTheme.colorScheme.error)
                } else {
                    Text("Select Party", style = MaterialTheme.typography.labelMedium)
                    state.parties.take(6).forEach { p ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = selectedPartyId == p.id, onClick = { selectedPartyId = p.id })
                            Text(p.name, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = isGst, onClick = { isGst = !isGst }, label = { Text(if (isGst) "GST On" else "Non-GST") })
                    if (isGst) {
                        FilterChip(selected = isInterState, onClick = { isInterState = !isInterState }, label = { Text(if (isInterState) "IGST (Inter-State)" else "CGST+SGST") })
                    }
                }

                Text("Template (${selectedTemplate.label} • ${selectedTemplate.paperLabel})", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(InvoiceTemplateStyle.MODERN_BLUE, InvoiceTemplateStyle.GST_DETAILED, InvoiceTemplateStyle.THERMAL_80MM, InvoiceTemplateStyle.CLASSIC).forEach { t ->
                        FilterChip(selected = selectedTemplate == t, onClick = { selectedTemplate = t }, label = { Text(t.label.split(" ").first()) })
                    }
                }

                if (state.products.isNotEmpty()) {
                    Text("Quick Pick Product", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.products.take(4).forEach { prod ->
                            AssistChip(
                                onClick = {
                                    selectedProductId = prod.id
                                    itemName = prod.name
                                    itemRate = MoneyFormatter.paiseToDecimalString(if (docType == "PURCHASE_INVOICE") prod.purchasePricePaise else prod.sellingPricePaise)
                                    itemGst = prod.gstRatePercent.toInt().toString()
                                },
                                label = { Text(prod.name.take(12)) }
                            )
                        }
                    }
                }

                OutlinedTextField(value = itemName, onValueChange = { itemName = it; selectedProductId = null }, label = { Text("Item / Service Name") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = itemQty, onValueChange = { itemQty = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(0.7f))
                    OutlinedTextField(value = itemRate, onValueChange = { itemRate = it }, label = { Text("Rate") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1.2f))
                    OutlinedTextField(value = itemGst, onValueChange = { itemGst = it }, label = { Text("GST%") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.7f))
                }

                FilledTonalButton(
                    onClick = {
                        val q = itemQty.toDoubleOrNull() ?: 1.0
                        val r = MoneyFormatter.parseToPaise(itemRate)
                        if (itemName.isNotBlank() && q > 0 && r > 0L) {
                            lines = lines + (selectedProductId to InvoiceLineInput(
                                name = itemName.trim(),
                                hsnCode = "",
                                quantity = q,
                                unit = "Pcs",
                                ratePaise = r,
                                gstRatePercent = itemGst.toDoubleOrNull() ?: 0.0
                            ))
                            itemName = ""; itemRate = ""; selectedProductId = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("+ Add Line Item (${lines.size} added)") }

                if (lines.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Subtotal: ${MoneyFormatter.format(totals.subtotalTaxablePaise, currency)}", style = MoneyTextStyleSmall)
                    if (isGst) {
                        val taxLabel = if (isInterState) "IGST: ${MoneyFormatter.format(totals.totalIgstPaise, currency)}"
                        else "CGST: ${MoneyFormatter.format(totals.totalCgstPaise, currency)} | SGST: ${MoneyFormatter.format(totals.totalSgstPaise, currency)}"
                        Text(taxLabel, style = MaterialTheme.typography.labelSmall)
                    }
                    Text("Grand Total: ${MoneyFormatter.format(totals.grandTotalPaise, currency, showDecimals = true)}", style = MoneyTextStyleMedium, color = MaterialTheme.colorScheme.primary)
                    OutlinedTextField(value = initialPaid, onValueChange = { initialPaid = it }, label = { Text("Amount Paid Now (Optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedPartyId.isNotBlank() && lines.isNotEmpty(),
                onClick = {
                    onCreate(
                        selectedPartyId,
                        ApexDate.today().plusDays(15).toIsoString(),
                        isGst,
                        isInterState,
                        lines,
                        0L,
                        MoneyFormatter.parseToPaise(initialPaid),
                        state.accounts.firstOrNull()?.id,
                        selectedTemplate.name,
                        ""
                    )
                }
            ) { Text("Issue Document") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddProductDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Double, Long, Long, Double, Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var sku by remember { mutableStateOf("") }
    var hsn by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("Pcs") }
    var gst by remember { mutableStateOf("18") }
    var buy by remember { mutableStateOf("") }
    var sell by remember { mutableStateOf("") }
    var openStk by remember { mutableStateOf("10") }
    var minStk by remember { mutableStateOf("5") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Product") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("SKU / Barcode") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = hsn, onValueChange = { hsn = it }, label = { Text("HSN Code") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = buy, onValueChange = { buy = it }, label = { Text("Purchase Price") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sell, onValueChange = { sell = it }, label = { Text("Selling Price") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = openStk, onValueChange = { openStk = it }, label = { Text("Opening Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = minStk, onValueChange = { minStk = it }, label = { Text("Min Alert") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = gst, onValueChange = { gst = it }, label = { Text("GST %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.8f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Pcs", "Box", "Kg", "Ltr", "Mtr").forEach { u -> FilterChip(selected = unit == u, onClick = { unit = u }, label = { Text(u) }) }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isNotBlank()) {
                    onSave(
                        name.trim(), sku.trim(), "General", unit, hsn.trim(),
                        gst.toDoubleOrNull() ?: 18.0,
                        MoneyFormatter.parseToPaise(buy),
                        MoneyFormatter.parseToPaise(sell),
                        openStk.toDoubleOrNull() ?: 0.0,
                        minStk.toDoubleOrNull() ?: 5.0
                    )
                }
            }) { Text("Save Product") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
