package com.example.feature.personal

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.common.MoneyFormatter
import com.example.feature.viewmodel.ApexUiState
import com.example.ui.components.*
import com.example.ui.theme.LocalApexColors
import com.example.ui.theme.MoneyTextStyleMedium

@Composable
fun PersonalDashboardScreen(
    state: ApexUiState,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onQuickAddExpense: () -> Unit,
    onQuickAddIncome: () -> Unit,
    onQuickAddBill: () -> Unit,
    onQuickTransfer: () -> Unit,
    onOpenBills: () -> Unit,
    onOpenForecast: () -> Unit,
    onOpenModule: (String) -> Unit
) {
    val m = state.personalMetrics
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("personal_dashboard_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            MonthSelectorBar(
                selectedMonth = state.selectedMonth,
                onPrevious = onPrevMonth,
                onNext = onNextMonth
            )
        }

        item {
            ApexHeroBalanceCard(
                label = "Available Liquid Balance",
                balancePaise = m.availableBalancePaise,
                currencyCode = currency,
                leftLabel = "Expected Month-End",
                leftValuePaise = m.expectedMonthEndBalancePaise,
                rightLabel = "Projected Surplus",
                rightValuePaise = m.projectedMonthlySavingsPaise,
                badgeText = state.forecastMode.label
            )
        }

        // Core Income / Expense / Bills Summary Grid
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricMiniCard(
                    title = "Monthly Income",
                    valueText = MoneyFormatter.format(m.monthlyIncomePaise, currency),
                    subtitle = "Surplus: ${MoneyFormatter.formatCompact(m.actualMonthlySurplusPaise, currency)}",
                    accentColor = apex.income,
                    icon = Icons.Filled.ArrowDownward,
                    onClick = { onOpenModule("INCOME") },
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    title = "Monthly Expense",
                    valueText = MoneyFormatter.format(m.monthlyExpensePaise, currency),
                    subtitle = if (m.totalBudgetLimitPaise > 0) "Budget ${m.budgetUtilizationPercent}%" else "Tap to log",
                    accentColor = apex.expense,
                    icon = Icons.Filled.ArrowUpward,
                    onClick = { onOpenModule("EXPENSES") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricMiniCard(
                    title = "Pending Bills",
                    valueText = MoneyFormatter.format(m.pendingBillsPaise, currency),
                    subtitle = "Paid: ${MoneyFormatter.formatCompact(m.paidBillsPaise, currency)}",
                    accentColor = apex.pending,
                    icon = Icons.Filled.ReceiptLong,
                    onClick = onOpenBills,
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    title = "Overdue Bills",
                    valueText = MoneyFormatter.format(m.overdueBillsPaise, currency),
                    subtitle = "${m.upcomingBillsCount} due in 7d",
                    accentColor = if (m.overdueBillsPaise > 0) apex.expense else apex.income,
                    icon = Icons.Filled.EventBusy,
                    onClick = onOpenBills,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Quick Actions Grid
        item {
            Text("Quick Actions", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickActionTile("Income", Icons.Filled.AddCard, apex.income, "qa_add_income", onQuickAddIncome, Modifier.weight(1f))
                QuickActionTile("Expense", Icons.Filled.ShoppingBag, apex.expense, "qa_add_expense", onQuickAddExpense, Modifier.weight(1f))
                QuickActionTile("Add Bill", Icons.Filled.EventRepeat, apex.pending, "qa_add_bill", onQuickAddBill, Modifier.weight(1f))
                QuickActionTile("Transfer", Icons.Filled.SwapHoriz, MaterialTheme.colorScheme.primary, "qa_transfer", onQuickTransfer, Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickActionTile("Budgets", Icons.Filled.PieChart, MaterialTheme.colorScheme.secondary, "qa_budgets", { onOpenModule("BUDGETS") }, Modifier.weight(1f))
                QuickActionTile("Savings", Icons.Filled.Savings, apex.income, "qa_savings", { onOpenModule("SAVINGS") }, Modifier.weight(1f))
                QuickActionTile("Loans/EMI", Icons.Filled.AccountBalance, apex.pending, "qa_loans", { onOpenModule("LOANS") }, Modifier.weight(1f))
                QuickActionTile("Forecast", Icons.Filled.AutoGraph, MaterialTheme.colorScheme.primary, "qa_forecast", onOpenForecast, Modifier.weight(1f))
            }
        }

        // Smart Financial Insights
        if (m.insights.isNotEmpty()) {
            item {
                Text("Smart Insights", style = MaterialTheme.typography.titleMedium)
            }
            items(m.insights, key = { it.id }) { insight ->
                InsightBannerCard(
                    insight = insight,
                    onAction = when (insight.actionLabel) {
                        "View Forecast" -> onOpenForecast
                        "Review Bills" -> onOpenBills
                        else -> null
                    }
                )
            }
        }

        // Debt, Credit Card & Savings Health Snapshot
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricMiniCard(
                    title = "Loans Payable",
                    valueText = MoneyFormatter.formatCompact(m.totalLoansOutstandingPaise, currency),
                    subtitle = "${state.loans.count { !it.isClosed }} active loans",
                    accentColor = MaterialTheme.colorScheme.secondary,
                    icon = Icons.Filled.RequestQuote,
                    onClick = { onOpenModule("LOANS") },
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    title = "Credit Cards",
                    valueText = MoneyFormatter.formatCompact(m.creditCardOutstandingPaise, currency),
                    subtitle = if (m.creditCardLimitPaise > 0) "Limit ${MoneyFormatter.formatCompact(m.creditCardLimitPaise, currency)}" else "Manage cards",
                    accentColor = apex.pending,
                    icon = Icons.Filled.CreditCard,
                    onClick = { onOpenModule("CREDIT_CARDS") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, apex.cardBorder),
                onClick = { onOpenModule("SAVINGS") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Savings & Emergency Fund", style = MaterialTheme.typography.titleMedium)
                        Text(
                            MoneyFormatter.format(m.totalSavingsSavedPaise, currency),
                            style = MoneyTextStyleMedium,
                            color = apex.income
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    val progress = if (m.totalSavingsTargetPaise > 0L) {
                        (m.totalSavingsSavedPaise.toFloat() / m.totalSavingsTargetPaise.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = apex.income
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "Emergency Fund: ${MoneyFormatter.format(m.emergencyFundPaise, currency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Target: ${MoneyFormatter.format(m.totalSavingsTargetPaise, currency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Interactive Charts
        if (state.monthlyForecast.isNotEmpty()) {
            item {
                IncomeExpenseBarChart(rows = state.monthlyForecast, currencyCode = currency)
            }
            item {
                CashFlowLineChart(baselineRows = state.monthlyForecast, currencyCode = currency)
            }
        }

        item {
            CategoryDonutChart(categoryTotals = m.expenseByCategory, currencyCode = currency)
        }

        // Recent Transactions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Activity", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = { onOpenModule("EXPENSES") }) {
                    Text("View All")
                }
            }
        }

        if (state.transactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Receipt,
                    title = "No Transactions Yet",
                    subtitle = "Use Quick Actions above to add income, daily expenses, or recurring bills.",
                    actionLabel = "Add First Expense",
                    onAction = onQuickAddExpense
                )
            }
        } else {
            items(state.transactions.take(6), key = { it.id }) { tx ->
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
                            Text(tx.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${tx.category} • ${tx.dateIso} • ${tx.paymentMethod}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val isInflow = tx.type == "INCOME"
                        val color = when (tx.type) {
                            "INCOME" -> apex.income
                            "TRANSFER", "SAVINGS_TRANSFER", "CC_REPAYMENT" -> MaterialTheme.colorScheme.primary
                            else -> apex.expense
                        }
                        Text(
                            text = "${if (isInflow) "+" else "-"}${MoneyFormatter.format(tx.amountPaise, currency)}",
                            style = MoneyTextStyleMedium,
                            color = color
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}
