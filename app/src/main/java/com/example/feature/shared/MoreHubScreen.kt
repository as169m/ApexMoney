package com.example.feature.shared

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.feature.viewmodel.ApexUiState
import com.example.ui.theme.LocalApexColors

private data class MoreMenuItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

@Composable
fun MoreHubScreen(
    state: ApexUiState,
    onOpenPersonalModule: (String) -> Unit,
    onOpenBusinessModule: (String) -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenWorkspaceSwitcher: () -> Unit
) {
    val isBusiness = state.activeWorkspace?.type == "BUSINESS"
    val apex = LocalApexColors.current

    val workspaceItems = if (isBusiness) {
        listOf(
            MoreMenuItem("PROFIT_LOSS", "Profit & Loss / Trial Balance", "Accrual accounting & double-entry ledger", Icons.Filled.Analytics),
            MoreMenuItem("CREDIT_AGING", "Credit Aging Report", "Current, 1–30, 31–60, 61–90, 90+ days overdue", Icons.Filled.Schedule),
            MoreMenuItem("BIZ_FORECAST", "Business Cash Flow Forecast", "Receivables, payables & collection probability", Icons.Filled.AutoGraph),
            MoreMenuItem("BIZ_EXPENSES", "Business Expenses", "Rent, salaries, utilities & operating costs", Icons.Filled.Receipt),
            MoreMenuItem("BIZ_PROFILE", "Business Profile & GST/UPI", "GSTIN, PAN, UPI ID & invoice numbering", Icons.Filled.Business),
            MoreMenuItem("STAFF", "Staff & Role Permissions", "Owner, Admin, Accountant, Sales & Inventory roles", Icons.Filled.Groups)
        )
    } else {
        listOf(
            MoreMenuItem("INCOME", "Income Manager", "Recurring salary, freelance, rental & expected income", Icons.Filled.Payments),
            MoreMenuItem("EXPENSES", "Daily Expenses", "Fast spending log, search & duplicate", Icons.Filled.ShoppingBag),
            MoreMenuItem("ACCOUNTS", "Bank Accounts & Transfers", "Cash, bank, wallets & double-entry transfers", Icons.Filled.AccountBalanceWallet),
            MoreMenuItem("BUDGETS", "Budgets & Limits", "Category & monthly spending caps with alerts", Icons.Filled.PieChart),
            MoreMenuItem("SAVINGS", "Savings Goals & Emergency Fund", "Track milestones & emergency runway months", Icons.Filled.Savings),
            MoreMenuItem("LOANS", "Loans & EMI Amortization", "EMI calculator, principal/interest schedule", Icons.Filled.AccountBalance),
            MoreMenuItem("CREDIT_CARDS", "Credit Cards", "Credit utilization & liability repayment", Icons.Filled.CreditCard),
            MoreMenuItem("SUBSCRIPTIONS", "Subscriptions", "Monthly & annual recurring digital renewals", Icons.Filled.Subscriptions),
            MoreMenuItem("REPORTS", "Personal Financial Reports", "Export monthly PDF & CSV transaction logs", Icons.Filled.PictureAsPdf)
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                if (isBusiness) "Business Management Tools" else "Personal Finance Tools",
                style = MaterialTheme.typography.titleMedium
            )
        }

        items(workspaceItems, key = { it.key }) { item ->
            MoreRowCard(
                title = item.title,
                subtitle = item.subtitle,
                icon = item.icon,
                testTag = "more_item_${item.key}",
                onClick = {
                    if (isBusiness) onOpenBusinessModule(item.key) else onOpenPersonalModule(item.key)
                }
            )
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text("Shared Tools & Governance", style = MaterialTheme.typography.titleMedium)
        }

        item {
            MoreRowCard("Switch / Add Workspace", "Manage Personal & Business profiles", Icons.Filled.SwitchAccount, "more_workspaces", onOpenWorkspaceSwitcher)
        }
        item {
            MoreRowCard("Smart Financial Calendar", "Unified calendar view of all due dates", Icons.Filled.CalendarMonth, "more_calendar", onOpenCalendar)
        }
        item {
            MoreRowCard("Global Search", "Find bills, transactions, parties & SKUs", Icons.Filled.Search, "more_search", onOpenSearch)
        }
        item {
            MoreRowCard("Settings, Security & Cloud Sync", "Theme, Hindi/English, App PIN, Backup & PHP Sync", Icons.Filled.Settings, "more_settings", onOpenSettings)
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun MoreRowCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalApexColors.current.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
