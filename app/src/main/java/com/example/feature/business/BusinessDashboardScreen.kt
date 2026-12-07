package com.example.feature.business

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.common.ApexDate
import com.example.core.common.MoneyFormatter
import com.example.feature.viewmodel.ApexUiState
import com.example.ui.components.*
import com.example.ui.theme.LocalApexColors

@Composable
fun BusinessDashboardScreen(
    state: ApexUiState,
    onOpenParties: () -> Unit,
    onOpenBilling: () -> Unit,
    onQuickExpense: () -> Unit,
    onOpenBusinessModule: (String) -> Unit
) {
    val m = state.businessMetrics
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    val fyLabel = ApexDate.today().indianFinancialYear()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("business_dashboard_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ApexHeroBalanceCard(
                label = "Business Cash & Bank",
                balancePaise = m.cashBalancePaise + m.bankBalancePaise,
                currencyCode = currency,
                leftLabel = "You Will Get (Receivables)",
                leftValuePaise = m.totalReceivablesPaise,
                rightLabel = "You Will Give (Payables)",
                rightValuePaise = m.totalPayablesPaise,
                badgeText = fyLabel,
                isBusiness = true
            )
        }

        // Today's Activity Strip
        item {
            Text("Today's Snapshot", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricMiniCard("Today Sales", MoneyFormatter.format(m.todaySalesPaise, currency), null, apex.income, Icons.Filled.PointOfSale, onOpenBilling, Modifier.weight(1f))
                MetricMiniCard("Collections", MoneyFormatter.format(m.todayCollectionsPaise, currency), null, MaterialTheme.colorScheme.primary, Icons.Filled.Payments, onOpenParties, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricMiniCard("Purchases", MoneyFormatter.format(m.todayPurchasesPaise, currency), null, apex.pending, Icons.Filled.LocalShipping, onOpenBilling, Modifier.weight(1f))
                MetricMiniCard("Expenses", MoneyFormatter.format(m.todayExpensesPaise, currency), null, apex.expense, Icons.Filled.Receipt, { onOpenBusinessModule("BIZ_EXPENSES") }, Modifier.weight(1f))
            }
        }

        // Quick Actions Grid
        item {
            Text("Quick Actions", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickActionTile("Khata", Icons.Filled.MenuBook, apex.income, "biz_qa_khata", onOpenParties, Modifier.weight(1f))
                QuickActionTile("Invoice", Icons.Filled.Description, MaterialTheme.colorScheme.primary, "biz_qa_invoice", onOpenBilling, Modifier.weight(1f))
                QuickActionTile("Expense", Icons.Filled.MoneyOff, apex.expense, "biz_qa_expense", onQuickExpense, Modifier.weight(1f))
                QuickActionTile("P & L", Icons.Filled.Analytics, MaterialTheme.colorScheme.secondary, "biz_qa_pnl", { onOpenBusinessModule("PROFIT_LOSS") }, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickActionTile("Forecast", Icons.Filled.AutoGraph, MaterialTheme.colorScheme.primary, "biz_qa_forecast", { onOpenBusinessModule("BIZ_FORECAST") }, Modifier.weight(1f))
                QuickActionTile("Aging", Icons.Filled.Schedule, apex.pending, "biz_qa_aging", { onOpenBusinessModule("CREDIT_AGING") }, Modifier.weight(1f))
                QuickActionTile("GST Profile", Icons.Filled.Business, MaterialTheme.colorScheme.secondary, "biz_qa_profile", { onOpenBusinessModule("BIZ_PROFILE") }, Modifier.weight(1f))
                QuickActionTile("Staff", Icons.Filled.Groups, apex.income, "biz_qa_staff", { onOpenBusinessModule("STAFF") }, Modifier.weight(1f))
            }
        }

        // Profitability & Inventory Health
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricMiniCard(
                    title = "Est. Net Profit",
                    valueText = MoneyFormatter.formatCompact(m.estimatedNetProfitPaise, currency),
                    subtitle = "Gross: ${MoneyFormatter.formatCompact(m.grossProfitPaise, currency)}",
                    accentColor = if (m.estimatedNetProfitPaise >= 0) apex.income else apex.expense,
                    icon = Icons.Filled.TrendingUp,
                    onClick = { onOpenBusinessModule("PROFIT_LOSS") },
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    title = "Inventory Value",
                    valueText = MoneyFormatter.formatCompact(m.inventoryValuePaise, currency),
                    subtitle = "${m.lowStockCount + m.outOfStockCount} low/out stock",
                    accentColor = if (m.outOfStockCount > 0) apex.expense else MaterialTheme.colorScheme.primary,
                    icon = Icons.Filled.Inventory2,
                    onClick = onOpenBilling,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (m.insights.isNotEmpty()) {
            item { Text("Business Alerts & Insights", style = MaterialTheme.typography.titleMedium) }
            items(m.insights, key = { it.id }) { insight ->
                InsightBannerCard(
                    insight = insight,
                    onAction = when (insight.actionLabel) {
                        "Send Reminders" -> onOpenParties
                        "View Stock" -> onOpenBilling
                        else -> null
                    }
                )
            }
        }

        if (state.monthlyForecast.size >= 2) {
            item {
                CashFlowLineChart(baselineRows = state.monthlyForecast, currencyCode = currency)
            }
        }

        // Overdue Invoices Preview
        if (m.overdueInvoicesCount > 0) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = apex.pendingContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, apex.pending),
                    onClick = onOpenBilling,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.WarningAmber, null, tint = apex.pending)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${m.overdueInvoicesCount} Overdue Invoices", style = MaterialTheme.typography.titleSmall)
                            Text("Tap to follow up or collect UPI payment.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Filled.ChevronRight, null)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}
