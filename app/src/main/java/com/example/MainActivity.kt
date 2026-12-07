package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.common.MoneyFormatter
import com.example.feature.business.*
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.onboarding.PinLockScreen
import com.example.feature.personal.*
import com.example.feature.shared.*
import com.example.feature.viewmodel.ApexUiState
import com.example.feature.viewmodel.ApexViewModel
import com.example.ui.components.WorkspaceTopBar
import com.example.ui.theme.ApexMoneyTheme
import com.example.ui.theme.LocalApexColors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: ApexViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()

            ApexMoneyTheme(themePreference = state.settings.themePreference) {
                ApexMoneyApp(state = state, vm = vm)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApexMoneyApp(state: ApexUiState, vm: ApexViewModel) {
    if (state.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (!state.settings.onboardingCompleted || state.workspaces.isEmpty()) {
        OnboardingScreen(onComplete = vm::completeOnboarding)
        return
    }

    if (!state.isPinUnlocked) {
        PinLockScreen(onVerifyPin = vm::unlockWithPin)
        return
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearStatusMessage()
        }
    }

    val isBusiness = state.activeWorkspace?.type == "BUSINESS"
    var selectedTab by remember(state.activeWorkspace?.id) { mutableIntStateOf(0) } // 0=Home, 1=Bills/Parties, 3=Forecast/Billing, 4=More
    var activeOverlay by remember { mutableStateOf<String?>(null) } // "PERSONAL:INCOME", "BUSINESS:PROFIT_LOSS", "SEARCH", "CALENDAR", "SETTINGS"

    // Quick-Add & Switcher Modals
    var showQuickAddSheet by remember { mutableStateOf(false) }
    var showWorkspaceSheet by remember { mutableStateOf(false) }
    var showQuickExpenseDialog by remember { mutableStateOf(false) }
    var showQuickIncomeDialog by remember { mutableStateOf(false) }
    var showQuickBillDialog by remember { mutableStateOf(false) }
    var showQuickTransferDialog by remember { mutableStateOf(false) }
    var showCreateWorkspaceDialog by remember { mutableStateOf(false) }
    var showQuickAddPartyDialog by remember { mutableStateOf(false) }

    // Render full-screen sub-module overlays with proper BackHandler support
    val overlay = activeOverlay
    if (overlay != null) {
        when {
            overlay == "SEARCH" -> GlobalSearchScreen(state, onBack = { activeOverlay = null })
            overlay == "CALENDAR" -> FinancialCalendarScreen(state, vm::prevMonth, vm::nextMonth, onBack = { activeOverlay = null })
            overlay == "SETTINGS" -> SettingsAndSyncScreen(state, vm, onBack = { activeOverlay = null })
            overlay.startsWith("PERSONAL:") -> PersonalSubModuleScreen(overlay.removePrefix("PERSONAL:"), state, vm, onBack = { activeOverlay = null })
            overlay.startsWith("BUSINESS:") -> BusinessSubModuleScreen(overlay.removePrefix("BUSINESS:"), state, vm, onBack = { activeOverlay = null })
        }
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            WorkspaceTopBar(
                activeWorkspace = state.activeWorkspace,
                onOpenWorkspaceSwitcher = { showWorkspaceSheet = true },
                onOpenSearch = { activeOverlay = "SEARCH" },
                onOpenCalendar = { activeOverlay = "CALENDAR" }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Filled.Home, "Home") },
                    label = { Text("Home") },
                    modifier = Modifier.testTag("nav_home")
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(if (isBusiness) Icons.Filled.MenuBook else Icons.Filled.ReceiptLong, if (isBusiness) "Parties" else "Bills") },
                    label = { Text(if (isBusiness) "Parties" else "Bills") },
                    modifier = Modifier.testTag("nav_second")
                )
                // Prominent Central Quick-Add Action
                NavigationBarItem(
                    selected = false,
                    onClick = { showQuickAddSheet = true },
                    icon = {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Add, "Quick Add", tint = Color.White)
                            }
                        }
                    },
                    label = { Text("Add") },
                    modifier = Modifier.testTag("nav_add")
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(if (isBusiness) Icons.Filled.Description else Icons.Filled.AutoGraph, if (isBusiness) "Billing" else "Forecast") },
                    label = { Text(if (isBusiness) "Billing" else "Forecast") },
                    modifier = Modifier.testTag("nav_fourth")
                )
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(Icons.Filled.GridView, "More") },
                    label = { Text("More") },
                    modifier = Modifier.testTag("nav_more")
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (selectedTab) {
                0 -> if (isBusiness) {
                    BusinessDashboardScreen(
                        state = state,
                        onOpenParties = { selectedTab = 1 },
                        onOpenBilling = { selectedTab = 3 },
                        onQuickExpense = { showQuickExpenseDialog = true },
                        onOpenBusinessModule = { activeOverlay = "BUSINESS:$it" }
                    )
                } else {
                    PersonalDashboardScreen(
                        state = state,
                        onPrevMonth = vm::prevMonth,
                        onNextMonth = vm::nextMonth,
                        onQuickAddExpense = { showQuickExpenseDialog = true },
                        onQuickAddIncome = { showQuickIncomeDialog = true },
                        onQuickAddBill = { showQuickBillDialog = true },
                        onQuickTransfer = { showQuickTransferDialog = true },
                        onOpenBills = { selectedTab = 1 },
                        onOpenForecast = { selectedTab = 3 },
                        onOpenModule = { activeOverlay = "PERSONAL:$it" }
                    )
                }
                1 -> if (isBusiness) {
                    PartiesAndKhataScreen(
                        state = state,
                        onAddParty = vm::addParty,
                        onAddKhataEntry = vm::addKhataEntry
                    )
                } else {
                    BillsAndBillersScreen(
                        state = state,
                        onAddBillerRule = vm::addBillerRule,
                        onAddOneTimeBill = vm::addOneTimeBill,
                        onPayBill = vm::payBill,
                        onSkipBill = vm::skipBill,
                        onTogglePauseRule = vm::toggleBillerPaused,
                        onCancelRule = vm::cancelBillerRule
                    )
                }
                3 -> if (isBusiness) {
                    BillingAndInventoryScreen(state = state, vm = vm)
                } else {
                    ForecastAndPlannerScreen(
                        state = state,
                        onPrevMonth = vm::prevMonth,
                        onNextMonth = vm::nextMonth,
                        onSelectMode = vm::setForecastMode,
                        onSelectHorizon = vm::setForecastHorizon,
                        onSaveScenario = vm::saveScenario,
                        onDeleteScenario = vm::deleteScenario
                    )
                }
                4 -> MoreHubScreen(
                    state = state,
                    onOpenPersonalModule = { activeOverlay = "PERSONAL:$it" },
                    onOpenBusinessModule = { activeOverlay = "BUSINESS:$it" },
                    onOpenCalendar = { activeOverlay = "CALENDAR" },
                    onOpenSearch = { activeOverlay = "SEARCH" },
                    onOpenSettings = { activeOverlay = "SETTINGS" },
                    onOpenWorkspaceSwitcher = { showWorkspaceSheet = true }
                )
            }
        }
    }

    // Central Quick-Add Bottom Sheet
    if (showQuickAddSheet) {
        ModalBottomSheet(onDismissRequest = { showQuickAddSheet = false }) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(if (isBusiness) "Business Quick Actions" else "Personal Quick Actions", style = MaterialTheme.typography.titleLarge)
                if (isBusiness) {
                    QuickSheetOption("Add Customer / Supplier", Icons.Filled.PersonAdd) { showQuickAddSheet = false; showQuickAddPartyDialog = true }
                    QuickSheetOption("Open Digital Khata (You Gave / Got)", Icons.Filled.MenuBook) { showQuickAddSheet = false; selectedTab = 1 }
                    QuickSheetOption("Create GST Invoice / Inventory", Icons.Filled.Description) { showQuickAddSheet = false; selectedTab = 3 }
                    QuickSheetOption("Log Business Expense", Icons.Filled.MoneyOff) { showQuickAddSheet = false; showQuickExpenseDialog = true }
                    QuickSheetOption("Transfer Between Accounts", Icons.Filled.SwapHoriz) { showQuickAddSheet = false; showQuickTransferDialog = true }
                } else {
                    QuickSheetOption("Add Daily Expense", Icons.Filled.ShoppingBag) { showQuickAddSheet = false; showQuickExpenseDialog = true }
                    QuickSheetOption("Add Income / Salary", Icons.Filled.AddCard) { showQuickAddSheet = false; showQuickIncomeDialog = true }
                    QuickSheetOption("Schedule One-Time Bill", Icons.Filled.Receipt) { showQuickAddSheet = false; showQuickBillDialog = true }
                    QuickSheetOption("Add Recurring Biller / EMI", Icons.Filled.EventRepeat) { showQuickAddSheet = false; selectedTab = 1 }
                    QuickSheetOption("Transfer Money / Repay Card", Icons.Filled.SwapHoriz) { showQuickAddSheet = false; showQuickTransferDialog = true }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Workspace Switcher & Consolidated Summary Modal
    if (showWorkspaceSheet) {
        ModalBottomSheet(onDismissRequest = { showWorkspaceSheet = false }) {
            val totalConsolidated = state.allAccounts
                .filter { it.accountType != "CREDIT_CARD" && it.accountType != "LOAN" }
                .sumOf { it.balancePaise }

            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Switch Workspace", style = MaterialTheme.typography.titleLarge)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Consolidated Cash & Bank (All Profiles)", style = MaterialTheme.typography.labelMedium)
                        Text(MoneyFormatter.format(totalConsolidated, state.activeWorkspace?.currencyCode ?: "INR"), fontWeight = FontWeight.Bold)
                    }
                }
                state.workspaces.forEach { ws ->
                    val selected = ws.id == state.activeWorkspace?.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else LocalApexColors.current.cardBorder),
                        modifier = Modifier.fillMaxWidth().clickable {
                            vm.switchWorkspace(ws.id)
                            showWorkspaceSheet = false
                        }
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (ws.type == "BUSINESS") Icons.Filled.Storefront else Icons.Filled.Person, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ws.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${ws.type} • ${ws.currencyCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (selected) Icon(Icons.Filled.CheckCircle, "Active", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Button(
                    onClick = { showWorkspaceSheet = false; showCreateWorkspaceDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Add, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Create New Personal or Business Profile")
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Quick Action Dialogs
    if (showQuickExpenseDialog) {
        AddExpenseDialog(state, onDismiss = { showQuickExpenseDialog = false }) { t, c, a, d, acc, m, merch, notes ->
            vm.addExpense(t, c, a, d, acc, m, merch, notes)
            showQuickExpenseDialog = false
        }
    }
    if (showQuickIncomeDialog) {
        AddIncomeDialog(state, onDismiss = { showQuickIncomeDialog = false }) { s, c, a, d, r, f, now, opt, acc ->
            vm.addIncome(s, c, a, d, r, f, now, opt, acc)
            showQuickIncomeDialog = false
        }
    }
    if (showQuickBillDialog) {
        AddOneTimeBillDialog(state, onDismiss = { showQuickBillDialog = false }) { t, c, a, d, p, e, acc, n ->
            vm.addOneTimeBill(t, c, a, d, p, e, acc, n)
            showQuickBillDialog = false
        }
    }
    if (showQuickTransferDialog) {
        TransferMoneyDialog(state, onDismiss = { showQuickTransferDialog = false }) { from, to, amt, notes ->
            vm.transferMoney(from, to, amt, notes)
            showQuickTransferDialog = false
        }
    }
    if (showQuickAddPartyDialog) {
        AddPartyDialog(defaultType = "CUSTOMER", onDismiss = { showQuickAddPartyDialog = false }) { n, t, p, g, o, l, a ->
            vm.addParty(n, t, p, g, o, l, a)
            showQuickAddPartyDialog = false
        }
    }
    if (showCreateWorkspaceDialog) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("BUSINESS") }
        var gstin by remember { mutableStateOf("") }
        var upi by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateWorkspaceDialog = false },
            title = { Text("New Isolated Workspace") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = type == "PERSONAL", onClick = { type = "PERSONAL" }, label = { Text("Personal") })
                        FilterChip(selected = type == "BUSINESS", onClick = { type = "BUSINESS" }, label = { Text("Business") })
                    }
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Profile / Business Name") }, singleLine = true)
                    if (type == "BUSINESS") {
                        OutlinedTextField(value = gstin, onValueChange = { gstin = it.uppercase() }, label = { Text("GSTIN (Optional)") }, singleLine = true)
                        OutlinedTextField(value = upi, onValueChange = { upi = it }, label = { Text("Business UPI ID (Optional)") }, singleLine = true)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        vm.createNewWorkspace(name.trim(), type, "INR", gstin.trim(), upi.trim())
                        showCreateWorkspaceDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateWorkspaceDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun QuickSheetOption(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(14.dp))
            Text(label, style = MaterialTheme.typography.titleSmall)
        }
    }
}
