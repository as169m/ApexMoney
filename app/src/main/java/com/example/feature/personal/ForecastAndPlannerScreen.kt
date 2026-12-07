package com.example.feature.personal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.common.ApexDate
import com.example.core.common.MoneyFormatter
import com.example.core.forecasting.*
import com.example.feature.viewmodel.ApexUiState
import com.example.ui.components.*
import com.example.ui.theme.LocalApexColors
import com.example.ui.theme.MoneyTextStyleMedium
import com.example.ui.theme.MoneyTextStyleSmall

@Composable
fun ForecastAndPlannerScreen(
    state: ApexUiState,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectMode: (ForecastMode) -> Unit,
    onSelectHorizon: (Int) -> Unit,
    onSaveScenario: (String, WhatIfAdjustment) -> Unit,
    onDeleteScenario: (String) -> Unit
) {
    val currency = state.activeWorkspace?.currencyCode ?: "INR"
    val apex = LocalApexColors.current
    var subTab by remember { mutableIntStateOf(0) } // 0=Overview, 1=Date-wise, 2=Week-wise, 3=12/24M Table, 4=What-If Simulator

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = subTab, edgePadding = 12.dp) {
            listOf("Planner", "Date-wise", "Week-wise", "12–24M Table", "What-If Sim").forEachIndexed { idx, title ->
                Tab(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    text = { Text(title) },
                    modifier = Modifier.testTag("forecast_tab_$idx")
                )
            }
        }

        // Forecast Mode Selector Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ForecastMode.entries.forEach { mode ->
                FilterChip(
                    selected = state.forecastMode == mode,
                    onClick = { onSelectMode(mode) },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        when (subTab) {
            0 -> PlannerOverviewTab(state, currency, onPrevMonth, onNextMonth)
            1 -> DateWiseTimelineTab(state, currency)
            2 -> WeekWiseTab(state, currency)
            3 -> MultiMonthRolloverTab(state, currency, onSelectHorizon)
            4 -> WhatIfSimulatorTab(state, currency, onSaveScenario, onDeleteScenario)
        }
    }
}

@Composable
private fun PlannerOverviewTab(
    state: ApexUiState,
    currency: String,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit
) {
    val apex = LocalApexColors.current
    val row = state.monthlyForecast.firstOrNull()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { MonthSelectorBar(state.selectedMonth, onPrevMonth, onNextMonth) }

        if (row != null) {
            if (row.hasShortfall) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = apex.expenseContainer,
                        border = BorderStroke(1.dp, apex.expense),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, null, tint = apex.expense)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Shortfall Warning: Projected closing balance is ${MoneyFormatter.format(row.projectedClosingBalancePaise, currency)}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = apex.expense,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricMiniCard("Opening Balance", MoneyFormatter.format(row.openingBalancePaise, currency), null, MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                    MetricMiniCard("Projected Closing", MoneyFormatter.format(row.projectedClosingBalancePaise, currency), "Estimate", if (row.hasShortfall) apex.expense else apex.income, modifier = Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricMiniCard("Expected Income", MoneyFormatter.format(row.expectedIncomePaise, currency), "Received: ${MoneyFormatter.formatCompact(row.actualIncomePaise, currency)}", apex.income, modifier = Modifier.weight(1f))
                    MetricMiniCard("Safe-to-Spend", MoneyFormatter.format(row.availableToSpendPaise, currency), "After bills & savings", MaterialTheme.colorScheme.secondary, modifier = Modifier.weight(1f))
                }
            }
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, apex.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Monthly Commitments Breakdown", style = MaterialTheme.typography.titleMedium)
                        BreakdownLine("Recurring Bills", row.recurringBillsPaise, currency)
                        BreakdownLine("One-Time Planned Bills", row.oneTimeBillsPaise, currency)
                        BreakdownLine("Loan EMIs", row.emiPaise, currency)
                        BreakdownLine("Other Expenses", row.otherExpensesPaise, currency)
                        BreakdownLine("Planned Savings Allocation", row.plannedSavingsPaise, currency)
                        HorizontalDivider()
                        BreakdownLine("Projected Monthly Surplus", row.projectedSurplusPaise, currency, bold = true)
                    }
                }
            }
            item {
                CashFlowLineChart(baselineRows = state.monthlyForecast, currencyCode = currency)
            }
            item {
                Text(
                    "Note: All future projections are estimates based on your recorded accounts, schedules, and selected forecast mode (${state.forecastMode.label}).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun BreakdownLine(label: String, paise: Long, currency: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            MoneyFormatter.format(paise, currency),
            style = MoneyTextStyleSmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun DateWiseTimelineTab(state: ApexUiState, currency: String) {
    val apex = LocalApexColors.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (state.dailyTimeline.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Timeline,
                    title = "No Scheduled Events in ${state.selectedMonth.toDisplayString()}",
                    subtitle = "Add recurring billers, income sources, or one-time bills to see a day-by-day running cash flow timeline."
                )
            }
        } else {
            items(state.dailyTimeline, key = { "${it.id}_${it.date.toIsoString()}" }) { entry ->
                val isInflow = entry.expectedInflowPaise > 0L
                val amt = if (isInflow) entry.expectedInflowPaise else entry.expectedOutflowPaise
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, apex.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(46.dp)
                        ) {
                            Text("%02d".format(entry.date.day), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(ApexDate.MONTH_SHORT[entry.date.month - 1], style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.title, style = MaterialTheme.typography.titleSmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(entry.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                StatusPill(
                                    entry.status,
                                    when (entry.status) {
                                        "Paid", "Received" -> apex.income
                                        "Overdue" -> apex.expense
                                        else -> apex.pending
                                    }
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "${if (isInflow) "+" else "-"}${MoneyFormatter.format(amt, currency)}",
                                style = MoneyTextStyleSmall,
                                color = if (isInflow) apex.income else apex.expense,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Bal: ${MoneyFormatter.formatCompact(entry.runningBalancePaise, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (entry.runningBalancePaise < 0L) apex.expense else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun WeekWiseTab(state: ApexUiState, currency: String) {
    val apex = LocalApexColors.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(state.weeklyBreakdown, key = { it.weekNumber }) { wk ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (wk.closingBalancePaise < 0) apex.expense else apex.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Week ${wk.weekNumber} (${wk.startDate.toShortString()} – ${wk.endDate.toShortString()})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("Close: ${MoneyFormatter.format(wk.closingBalancePaise, currency)}", style = MoneyTextStyleSmall, color = if (wk.closingBalancePaise < 0) apex.expense else apex.income)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("In: ${MoneyFormatter.formatCompact(wk.expectedIncomePaise, currency)}", style = MaterialTheme.typography.labelSmall, color = apex.income)
                        Text("Out: ${MoneyFormatter.formatCompact(wk.expectedExpensesPaise, currency)}", style = MaterialTheme.typography.labelSmall, color = apex.expense)
                        Text("Pending: ${MoneyFormatter.formatCompact(wk.pendingPaymentsPaise, currency)}", style = MaterialTheme.typography.labelSmall, color = apex.pending)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun MultiMonthRolloverTab(
    state: ApexUiState,
    currency: String,
    onSelectHorizon: (Int) -> Unit
) {
    val apex = LocalApexColors.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(6, 12, 24, 36, 60).forEach { m ->
                    FilterChip(
                        selected = state.forecastHorizonMonths == m,
                        onClick = { onSelectHorizon(m) },
                        label = { Text("${m}M") }
                    )
                }
            }
        }
        items(state.monthlyForecast, key = { it.yearMonth.toIsoString() }) { row ->
            val totalExp = row.recurringBillsPaise + row.oneTimeBillsPaise + row.emiPaise + row.otherExpensesPaise
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (row.hasShortfall) apex.expenseContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, if (row.hasShortfall) apex.expense else apex.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(row.yearMonth.toDisplayString(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (row.hasShortfall) StatusPill("SHORTFALL", apex.expense)
                        else StatusPill("HEALTHY", apex.income)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Open: ${MoneyFormatter.formatCompact(row.openingBalancePaise, currency)}", style = MaterialTheme.typography.labelSmall)
                        Text("Inc: ${MoneyFormatter.formatCompact(row.expectedIncomePaise, currency)}", style = MaterialTheme.typography.labelSmall, color = apex.income)
                        Text("Exp: ${MoneyFormatter.formatCompact(totalExp, currency)}", style = MaterialTheme.typography.labelSmall, color = apex.expense)
                        Text(
                            "Close: ${MoneyFormatter.formatCompact(row.projectedClosingBalancePaise, currency)}",
                            style = MoneyTextStyleSmall,
                            fontSize = 11.sp,
                            color = if (row.hasShortfall) apex.expense else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun WhatIfSimulatorTab(
    state: ApexUiState,
    currency: String,
    onSaveScenario: (String, WhatIfAdjustment) -> Unit,
    onDeleteScenario: (String) -> Unit
) {
    val apex = LocalApexColors.current
    var salaryDeltaK by remember { mutableFloatStateOf(0f) }      // in ₹ thousands (-50k to +100k)
    var newEmiK by remember { mutableFloatStateOf(0f) }           // 0 to 50k
    var expenseCutK by remember { mutableFloatStateOf(0f) }       // 0 to 30k
    var oneTimeBuyK by remember { mutableFloatStateOf(0f) }       // 0 to 200k
    var showSaveDialog by remember { mutableStateOf(false) }

    val adj = WhatIfAdjustment(
        salaryMonthlyDeltaPaise = (salaryDeltaK * 1000L).toLong() * 100L,
        newEmiMonthlyPaise = (newEmiK * 1000L).toLong() * 100L,
        expenseReductionMonthlyPaise = (expenseCutK * 1000L).toLong() * 100L,
        oneTimePurchasePaise = (oneTimeBuyK * 1000L).toLong() * 100L
    )

    val comparison = remember(state.monthlyForecast, adj) {
        ForecastEngine.simulateWhatIf(state.monthlyForecast, adj)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricMiniCard(
                    title = "Monthly Impact",
                    valueText = MoneyFormatter.format(comparison.monthlySavingsDeltaPaise, currency, showPlusSign = true),
                    subtitle = "vs current plan",
                    accentColor = if (comparison.monthlySavingsDeltaPaise >= 0) apex.income else apex.expense,
                    modifier = Modifier.weight(1f)
                )
                MetricMiniCard(
                    title = "${state.forecastHorizonMonths}M Balance Diff",
                    valueText = MoneyFormatter.formatCompact(comparison.endBalanceDeltaPaise, currency),
                    subtitle = "${comparison.simulatedShortfallMonths} shortfall mos",
                    accentColor = if (comparison.endBalanceDeltaPaise >= 0) apex.income else apex.expense,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (comparison.baselineRows.size >= 2) {
            item {
                CashFlowLineChart(
                    baselineRows = comparison.baselineRows,
                    simulatedRows = comparison.simulatedRows,
                    currencyCode = currency
                )
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, apex.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Simulate Financial Changes (Non-Destructive)", style = MaterialTheme.typography.titleMedium)

                    SimSlider("Salary / Income Change", salaryDeltaK, -50f..100f, currency) { salaryDeltaK = it }
                    SimSlider("Add New Loan EMI", newEmiK, 0f..50f, currency) { newEmiK = it }
                    SimSlider("Reduce Monthly Expenses", expenseCutK, 0f..30f, currency) { expenseCutK = it }
                    SimSlider("One-Time Purchase (Next Month)", oneTimeBuyK, 0f..200f, currency) { oneTimeBuyK = it }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { salaryDeltaK = 0f; newEmiK = 0f; expenseCutK = 0f; oneTimeBuyK = 0f },
                            modifier = Modifier.weight(1f)
                        ) { Text("Reset") }
                        Button(
                            onClick = { showSaveDialog = true },
                            modifier = Modifier.weight(1f).testTag("save_scenario_button")
                        ) { Text("Save Scenario") }
                    }
                }
            }
        }

        if (state.forecastScenarios.isNotEmpty()) {
            item { Text("Saved Scenarios", style = MaterialTheme.typography.titleMedium) }
            items(state.forecastScenarios, key = { it.id }) { sc ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, apex.cardBorder),
                    modifier = Modifier.fillMaxWidth().clickable {
                        salaryDeltaK = sc.salaryDeltaPaise / 100_000f
                        newEmiK = sc.newEmiPaise / 100_000f
                        expenseCutK = sc.expenseReductionPaise / 100_000f
                        oneTimeBuyK = sc.oneTimePurchasePaise / 100_000f
                    }
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sc.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Salary ${MoneyFormatter.formatCompact(sc.salaryDeltaPaise, currency)} • EMI ${MoneyFormatter.formatCompact(sc.newEmiPaise, currency)} • One-time ${MoneyFormatter.formatCompact(sc.oneTimePurchasePaise, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteScenario(sc.id) }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Scenario")
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }

    if (showSaveDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save What-If Scenario") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Scenario Name (e.g. New Car EMI)") }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onSaveScenario(name.trim(), adj)
                        showSaveDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SimSlider(
    label: String,
    valueK: Float,
    range: ClosedFloatingPointRange<Float>,
    currency: String,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(
                MoneyFormatter.format((valueK.toLong() * 1000L) * 100L, currency, showPlusSign = range.start < 0),
                style = MoneyTextStyleSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(value = valueK, onValueChange = { onChange(kotlin.math.round(it)) }, valueRange = range)
    }
}
