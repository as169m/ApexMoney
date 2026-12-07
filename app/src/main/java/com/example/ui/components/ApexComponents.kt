package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.common.ApexYearMonth
import com.example.core.common.MoneyFormatter
import com.example.core.database.WorkspaceEntity
import com.example.core.forecasting.MonthlyForecastRow
import com.example.core.insights.FinancialInsight
import com.example.core.insights.InsightSeverity
import com.example.ui.theme.LocalApexColors
import com.example.ui.theme.MoneyTextStyleLarge
import com.example.ui.theme.MoneyTextStyleMedium
import com.example.ui.theme.MoneyTextStyleSmall
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceTopBar(
    activeWorkspace: WorkspaceEntity?,
    onOpenWorkspaceSwitcher: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenCalendar: () -> Unit
) {
    TopAppBar(
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenWorkspaceSwitcher)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("workspace_switcher_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (activeWorkspace?.type == "BUSINESS") MaterialTheme.colorScheme.secondary
                            else MaterialTheme.colorScheme.primary
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (activeWorkspace?.type == "BUSINESS") Icons.Filled.Storefront else Icons.Filled.AccountBalanceWallet,
                        contentDescription = "Workspace Type",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = activeWorkspace?.name ?: "ApexMoney",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Switch Workspace",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = if (activeWorkspace?.type == "BUSINESS") "Business Ledger & GST" else "Personal Finance",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        actions = {
            IconButton(onClick = onOpenCalendar, modifier = Modifier.testTag("top_calendar_button")) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = "Financial Calendar")
            }
            IconButton(onClick = onOpenSearch, modifier = Modifier.testTag("top_search_button")) {
                Icon(Icons.Filled.Search, contentDescription = "Global Search")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
        )
    )
}

@Composable
fun MonthSelectorBar(
    selectedMonth: ApexYearMonth,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalApexColors.current.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onPrevious, modifier = Modifier.testTag("month_prev_button")) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous Month")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = selectedMonth.toDisplayString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                val current = ApexYearMonth.current()
                val tag = when {
                    selectedMonth == current -> "Current Month"
                    selectedMonth > current -> "Future Projection"
                    else -> "Historical Record"
                }
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selectedMonth > current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.testTag("month_next_button")) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next Month")
            }
        }
    }
}

@Composable
fun ApexHeroBalanceCard(
    label: String,
    balancePaise: Long,
    currencyCode: String,
    leftLabel: String,
    leftValuePaise: Long,
    rightLabel: String,
    rightValuePaise: Long,
    badgeText: String,
    isBusiness: Boolean = false,
    modifier: Modifier = Modifier
) {
    val startColor = if (isBusiness) Color(0xFF1E1B4B) else LocalApexColors.current.heroStart
    val endColor = if (isBusiness) Color(0xFF5B21B6) else LocalApexColors.current.heroEnd

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(startColor, endColor)))
            .padding(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.8f)
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = MoneyFormatter.format(balancePaise, currencyCode, showDecimals = true),
                style = MoneyTextStyleLarge,
                color = Color.White
            )
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.16f))
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = leftLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = MoneyFormatter.format(leftValuePaise, currencyCode),
                        style = MoneyTextStyleMedium,
                        color = Color(0xFF86EFAC)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = rightLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = MoneyFormatter.format(rightValuePaise, currencyCode),
                        style = MoneyTextStyleMedium,
                        color = Color(0xFFFCA5A5)
                    )
                }
            }
        }
    }
}

@Composable
fun MetricMiniCard(
    title: String,
    valueText: String,
    subtitle: String? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalApexColors.current.cardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = title, tint = accentColor, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = valueText,
                style = MoneyTextStyleMedium,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    testTagName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTagName),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalApexColors.current.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun InsightBannerCard(
    insight: FinancialInsight,
    onAction: (() -> Unit)? = null
) {
    val apex = LocalApexColors.current
    val (bg, fg, icon) = when (insight.severity) {
        InsightSeverity.CRITICAL -> Triple(apex.expenseContainer, apex.expense, Icons.Filled.Warning)
        InsightSeverity.WARNING -> Triple(apex.pendingContainer, apex.pending, Icons.Filled.NotificationsActive)
        InsightSeverity.POSITIVE -> Triple(apex.incomeContainer, apex.income, Icons.Filled.TrendingUp)
        InsightSeverity.INFO -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary, Icons.Filled.Lightbulb)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = insight.title, tint = fg, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(insight.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(2.dp))
                Text(insight.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (insight.actionLabel != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(insight.actionLabel, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun StatusPill(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalApexColors.current.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

/**
 * Custom Canvas grouped bar chart: Income vs Expenses across upcoming/selected months.
 */
@Composable
fun IncomeExpenseBarChart(
    rows: List<MonthlyForecastRow>,
    currencyCode: String,
    modifier: Modifier = Modifier
) {
    val apex = LocalApexColors.current
    val slice = rows.take(6)
    if (slice.isEmpty()) return

    val maxVal = slice.maxOf {
        maxOf(it.expectedIncomePaise, it.recurringBillsPaise + it.oneTimeBillsPaise + it.emiPaise + it.otherExpensesPaise)
    }.coerceAtLeast(100L)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, apex.cardBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Income vs Outflow (6M)", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LegendDot("Income", apex.income)
                    LegendDot("Expense", apex.expense)
                }
            }
            Spacer(Modifier.height(14.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
            ) {
                val groupWidth = size.width / slice.size
                val barWidth = (groupWidth * 0.28f).coerceAtMost(24.dp.toPx())
                val gap = 4.dp.toPx()

                slice.forEachIndexed { i, row ->
                    val centerX = groupWidth * i + groupWidth / 2f
                    val incH = (row.expectedIncomePaise.toFloat() / maxVal.toFloat()) * (size.height - 10f)
                    val expTotal = row.recurringBillsPaise + row.oneTimeBillsPaise + row.emiPaise + row.otherExpensesPaise
                    val expH = (expTotal.toFloat() / maxVal.toFloat()) * (size.height - 10f)

                    drawRoundRect(
                        color = apex.income,
                        topLeft = Offset(centerX - barWidth - gap / 2f, size.height - incH),
                        size = Size(barWidth, incH.coerceAtLeast(4f)),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = apex.expense,
                        topLeft = Offset(centerX + gap / 2f, size.height - expH),
                        size = Size(barWidth, expH.coerceAtLeast(4f)),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                slice.forEach { row ->
                    Text(
                        text = row.yearMonth.toShortString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * Custom Canvas Donut chart for Expense Category Breakdown.
 */
@Composable
fun CategoryDonutChart(
    categoryTotals: Map<String, Long>,
    currencyCode: String,
    modifier: Modifier = Modifier
) {
    val apex = LocalApexColors.current
    val sorted = categoryTotals.entries.sortedByDescending { it.value }.take(5)
    val total = sorted.sumOf { it.value }.coerceAtLeast(1L)
    val palette = listOf(
        Color(0xFF2563EB),
        Color(0xFF7C3AED),
        Color(0xFF16A34A),
        Color(0xFFF59E0B),
        Color(0xFFDC2626)
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, apex.cardBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Expense Breakdown", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            if (sorted.isEmpty()) {
                Text(
                    "Record expenses to see category distribution.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(116.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                            var startAngle = -90f
                            sorted.forEachIndexed { idx, entry ->
                                val sweep = (entry.value.toFloat() / total.toFloat()) * 360f
                                drawArc(
                                    color = palette[idx % palette.size],
                                    startAngle = startAngle,
                                    sweepAngle = sweep.coerceAtLeast(2f),
                                    useCenter = false,
                                    style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Butt)
                                )
                                startAngle += sweep
                            }
                        }
                        Text(
                            text = MoneyFormatter.formatCompact(total, currencyCode),
                            style = MoneyTextStyleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        sorted.forEachIndexed { idx, entry ->
                            val pct = ((entry.value * 100L) / total).toInt()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(palette[idx % palette.size])
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = entry.key,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${MoneyFormatter.formatCompact(entry.value, currencyCode)} ($pct%)",
                                    style = MoneyTextStyleSmall,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Custom Canvas line chart showing projected balance trajectory (and optional simulated comparison line).
 */
@Composable
fun CashFlowLineChart(
    baselineRows: List<MonthlyForecastRow>,
    simulatedRows: List<MonthlyForecastRow>? = null,
    currencyCode: String,
    modifier: Modifier = Modifier
) {
    val apex = LocalApexColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val baseSlice = baselineRows.take(12)
    val simSlice = simulatedRows?.take(12)
    if (baseSlice.size < 2) return

    val allVals = baseSlice.map { it.projectedClosingBalancePaise } +
        (simSlice?.map { it.projectedClosingBalancePaise } ?: emptyList()) + listOf(0L)
    val minV = allVals.minOrNull() ?: 0L
    val maxV = allVals.maxOrNull()?.coerceAtLeast(minV + 100L) ?: 100L
    val span = (maxV - minV).coerceAtLeast(1L).toFloat()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, apex.cardBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Projected Balance Curve", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendDot("Baseline", primaryColor)
                    if (simSlice != null) LegendDot("Simulated", secondaryColor)
                }
            }
            Spacer(Modifier.height(12.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp)
            ) {
                fun yFor(v: Long): Float = size.height - ((v - minV).toFloat() / span) * (size.height - 16f) - 8f

                // Zero reference line
                val zeroY = yFor(0L)
                drawLine(
                    color = apex.expense.copy(alpha = 0.45f),
                    start = Offset(0f, zeroY),
                    end = Offset(size.width, zeroY),
                    strokeWidth = 2f
                )

                fun drawSeries(rows: List<MonthlyForecastRow>, color: Color) {
                    val path = Path()
                    val stepX = size.width / (rows.size - 1).coerceAtLeast(1)
                    rows.forEachIndexed { idx, row ->
                        val x = idx * stepX
                        val y = yFor(row.projectedClosingBalancePaise)
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        drawCircle(
                            color = if (row.hasShortfall) apex.expense else color,
                            radius = 4.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                    drawPath(path, color = color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                }

                drawSeries(baseSlice, primaryColor)
                if (simSlice != null && simSlice.size >= 2) {
                    drawSeries(simSlice, secondaryColor)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(baseSlice.first().yearMonth.toShortString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("End: ${MoneyFormatter.formatCompact(baseSlice.last().projectedClosingBalancePaise, currencyCode)}", style = MoneyTextStyleSmall)
                Text(baseSlice.last().yearMonth.toShortString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Deterministic visual QR-code style canvas for UPI payment collection cards.
 */
@Composable
fun UpiQrMatrixCanvas(upiUri: String, modifier: Modifier = Modifier) {
    val hashBytes = upiUri.toByteArray()
    Box(
        modifier = modifier
            .size(180.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .padding(14.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val grid = 21
            val cell = size.width / grid
            fun drawFinder(startR: Int, startC: Int) {
                for (r in 0 until 7) {
                    for (c in 0 until 7) {
                        val isBorder = r == 0 || r == 6 || c == 0 || c == 6
                        val isCenter = r in 2..4 && c in 2..4
                        if (isBorder || isCenter) {
                            drawRect(
                                color = Color(0xFF0F172A),
                                topLeft = Offset((startC + c) * cell, (startR + r) * cell),
                                size = Size(cell, cell)
                            )
                        }
                    }
                }
            }
            drawFinder(0, 0)
            drawFinder(0, grid - 7)
            drawFinder(grid - 7, 0)

            var seed = 31
            hashBytes.forEach { b -> seed = seed * 37 + (b.toInt() and 0xFF) }
            for (r in 0 until grid) {
                for (c in 0 until grid) {
                    val inFinder = (r < 8 && c < 8) || (r < 8 && c >= grid - 8) || (r >= grid - 8 && c < 8)
                    if (!inFinder) {
                        val bit = abs((seed xor (r * 97 + c * 53))) % 3 != 0
                        if (bit) {
                            drawRect(
                                color = Color(0xFF0F172A),
                                topLeft = Offset(c * cell, r * cell),
                                size = Size(cell, cell)
                            )
                        }
                    }
                }
            }
        }
    }
}
