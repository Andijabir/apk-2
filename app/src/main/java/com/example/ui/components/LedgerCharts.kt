package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogItemType
import com.example.ui.ChartPeriodBucket
import com.example.ui.DashboardMetrics
import com.example.ui.SupplyDemandStat
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MonoTabularStyle
import com.example.util.formatMoney
import com.example.util.formatQty
import kotlin.math.max

enum class ChartVisualType(val label: String) {
    CASHFLOW_BARS("P&L Bars"),
    ALLOCATION_RING("Allocation"),
    SUPPLY_DEMAND("Supply vs Demand"),
    BALANCE_TREND("Cash Trend")
}

@Composable
fun VisualizationLabCard(
    metrics: DashboardMetrics,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val ledgerColors = LocalLedgerColors.current
    var activeChart by remember { mutableIntStateOf(0) }
    val chartTypes = ChartVisualType.entries

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, ledgerColors.silverBorder, MaterialTheme.shapes.large)
            .padding(16.dp)
    ) {
        Text(
            text = "Visual Analytics",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            chartTypes.forEachIndexed { idx, type ->
                val selected = idx == activeChart
                Box(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable { activeChart = idx }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = type.label,
                        style = MaterialTheme.typography.labelLarge,
                        softWrap = false,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        when (chartTypes[activeChart]) {
            ChartVisualType.CASHFLOW_BARS -> CashflowGroupedBarChart(
                buckets = metrics.chartBuckets,
                currencySymbol = currencySymbol
            )
            ChartVisualType.ALLOCATION_RING -> CapitalAllocationDonutChart(
                metrics = metrics,
                currencySymbol = currencySymbol
            )
            ChartVisualType.SUPPLY_DEMAND -> SupplyDemandComparisonChart(
                stats = metrics.supplyDemandStats,
                currencySymbol = currencySymbol
            )
            ChartVisualType.BALANCE_TREND -> CumulativeBalanceAreaChart(
                buckets = metrics.chartBuckets,
                currencySymbol = currencySymbol
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CashflowGroupedBarChart(
    buckets: List<ChartPeriodBucket>,
    currencySymbol: String
) {
    val ledgerColors = LocalLedgerColors.current
    if (buckets.isEmpty()) {
        ChartEmptyPlaceholder("Record sales, put-backs, or losses to visualize cashflow bars.")
        return
    }
    var selectedIdx by remember(buckets) { mutableIntStateOf(buckets.lastIndex) }
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 220f),
        label = "barAnim"
    )
    val maxVal = max(
        1.0,
        buckets.maxOf { max(it.revenue, max(it.putBack, it.lossAndExpense)) }
    )

    Column {
        val active = buckets.getOrNull(selectedIdx) ?: buckets.last()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .background(ledgerColors.silverCardMuted)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(active.label, style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BucketStatMini("Inflow", formatMoney(active.revenue, currencySymbol), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                BucketStatMini("Put Back", formatMoney(active.putBack, currencySymbol), ledgerColors.reinvestInk, Modifier.weight(1f))
                BucketStatMini("Out/Loss", formatMoney(active.lossAndExpense, currencySymbol), ledgerColors.warningYellow, Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(12.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .testTag("chart_cashflow_bars")
                .pointerInput(buckets) {
                    detectTapGestures { offset ->
                        val slotWidth = size.width.toFloat() / buckets.size.coerceAtLeast(1)
                        val tapped = (offset.x / slotWidth).toInt().coerceIn(0, buckets.lastIndex)
                        selectedIdx = tapped
                    }
                }
        ) {
            val slotW = size.width / buckets.size
            val barW = (slotW * 0.22f).coerceIn(6f, 22f)
            val chartH = size.height - 12f

            for (i in 0..3) {
                val yLine = chartH * (i / 3f)
                drawLine(
                    color = ledgerColors.chartGrid.copy(alpha = 0.45f),
                    start = Offset(0f, yLine),
                    end = Offset(size.width, yLine),
                    strokeWidth = 1.dp.toPx()
                )
            }

            buckets.forEachIndexed { idx, bucket ->
                val centerX = slotW * idx + slotW / 2f
                if (idx == selectedIdx) {
                    drawRoundRect(
                        color = ledgerColors.silverCardMuted.copy(alpha = 0.85f),
                        topLeft = Offset(slotW * idx + 4f, 0f),
                        size = Size(slotW - 8f, chartH),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                }

                val revH = ((bucket.revenue / maxVal).toFloat() * chartH * animProgress).coerceAtLeast(if (bucket.revenue > 0) 4f else 0f)
                val pbH = ((bucket.putBack / maxVal).toFloat() * chartH * animProgress).coerceAtLeast(if (bucket.putBack > 0) 4f else 0f)
                val lossH = ((bucket.lossAndExpense / maxVal).toFloat() * chartH * animProgress).coerceAtLeast(if (bucket.lossAndExpense > 0) 4f else 0f)

                drawRoundRect(
                    color = ledgerColors.chartRevenue,
                    topLeft = Offset(centerX - barW * 1.6f, chartH - revH),
                    size = Size(barW, revH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                drawRoundRect(
                    color = ledgerColors.chartPutBack,
                    topLeft = Offset(centerX - barW * 0.5f, chartH - pbH),
                    size = Size(barW, pbH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
                drawRoundRect(
                    color = ledgerColors.chartLoss,
                    topLeft = Offset(centerX + barW * 0.6f, chartH - lossH),
                    size = Size(barW, lossH),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                buckets.first().label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (buckets.size > 1) {
                Text(
                    buckets.last().label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ChartLegendDot("Revenue", ledgerColors.chartRevenue)
            ChartLegendDot("Put Back", ledgerColors.chartPutBack)
            ChartLegendDot("Loss / Outflow", ledgerColors.chartLoss)
        }
    }
}

@Composable
private fun BucketStatMini(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MonoTabularStyle.copy(fontWeight = FontWeight.Bold, fontSize = MaterialTheme.typography.labelLarge.fontSize),
            color = valueColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun CapitalAllocationDonutChart(
    metrics: DashboardMetrics,
    currencySymbol: String
) {
    val ledgerColors = LocalLedgerColors.current
    val slices = listOf(
        Triple("Net Kept", metrics.allocationProfitKept, ledgerColors.profitInk),
        Triple("Put Back", metrics.allocationPutBack, ledgerColors.reinvestInk),
        Triple("COGS & OpEx", metrics.allocationCosts, ledgerColors.chartCost),
        Triple("Losses", metrics.allocationLoss, ledgerColors.warningYellow)
    )
    val total = slices.sumOf { it.second }
    if (total <= 0.0) {
        ChartEmptyPlaceholder("Allocation ring populates once revenue, reinvestments, or losses are recorded.")
        return
    }
    val animProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 200f),
        label = "donutAnim"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_allocation_ring"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier.size(164.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                var startAngle = -90f
                val strokeW = 22.dp.toPx()
                slices.forEach { (_, amount, color) ->
                    val sweep = ((amount / total).toFloat() * 360f) * animProgress
                    if (sweep > 0.5f) {
                        drawArc(
                            color = color,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                        )
                        startAngle += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("TOTAL FLOW", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    formatMoney(total, currencySymbol),
                    style = MonoTabularStyle.copy(fontWeight = FontWeight.Bold, fontSize = MaterialTheme.typography.titleMedium.fontSize),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            slices.forEach { (label, amount, color) ->
                val pct = (amount / total * 100.0).toInt()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(ledgerColors.silverCardMuted)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        "${pct}% · ${formatMoney(amount, currencySymbol)}",
                        style = MonoTabularStyle.copy(fontWeight = FontWeight.SemiBold, fontSize = MaterialTheme.typography.labelLarge.fontSize),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SupplyDemandComparisonChart(
    stats: List<SupplyDemandStat>,
    currencySymbol: String
) {
    val ledgerColors = LocalLedgerColors.current
    val topItems = stats.take(5)
    if (topItems.isEmpty()) {
        ChartEmptyPlaceholder("Add items in Supply & Demand Catalog to compare inventory vs. sales velocity.")
        return
    }
    val maxUnits = max(1.0, topItems.maxOf { max(it.demandUnits, it.item.currentStock) })

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_supply_demand"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        topItems.forEach { stat ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stat.item.name,
                    style = MaterialTheme.typography.labelLarge
                )
                val stockLabel = if (stat.item.type == CatalogItemType.GOODS) {
                    "Sold ${formatQty(stat.demandUnits)} · Stock ${formatQty(stat.item.currentStock)} ${stat.item.unitLabel}"
                } else {
                    "Booked ${formatQty(stat.demandUnits)} · ${formatMoney(stat.demandRevenue, currencySymbol)}"
                }
                Text(
                    text = stockLabel,
                    style = MonoTabularStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                    color = if (stat.isLowStock) ledgerColors.onWarningYellowBg else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                ) {
                    val trackH = 6.dp.toPx()
                    val demandW = ((stat.demandUnits / maxUnits).toFloat() * size.width).coerceAtLeast(4f)
                    drawRoundRect(
                        color = ledgerColors.chartRevenue,
                        topLeft = Offset(0f, 0f),
                        size = Size(demandW, trackH),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    if (stat.item.type == CatalogItemType.GOODS) {
                        val supplyW = ((stat.item.currentStock / maxUnits).toFloat() * size.width).coerceAtLeast(4f)
                        drawRoundRect(
                            color = if (stat.isLowStock) ledgerColors.warningYellow else ledgerColors.chartCost,
                            topLeft = Offset(0f, trackH + 3.dp.toPx()),
                            size = Size(supplyW, trackH),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ChartLegendDot("Demand Sold", ledgerColors.chartRevenue)
            ChartLegendDot("Supply Stock", ledgerColors.chartCost)
            ChartLegendDot("Low Stock Alert", ledgerColors.warningYellow)
        }
    }
}

@Composable
private fun CumulativeBalanceAreaChart(
    buckets: List<ChartPeriodBucket>,
    currencySymbol: String
) {
    val ledgerColors = LocalLedgerColors.current
    if (buckets.size < 2) {
        ChartEmptyPlaceholder("Need at least 2 time buckets to render cumulative balance trajectory.")
        return
    }
    val values = buckets.map { it.netBalanceCumulative }
    val minVal = values.minOrNull() ?: 0.0
    val maxVal = values.maxOrNull() ?: 1.0
    val span = max(1.0, maxVal - minVal)
    val latest = values.last()

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Cumulative Trajectory",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                formatMoney(latest, currencySymbol, includeSign = true),
                style = MonoTabularStyle.copy(fontWeight = FontWeight.Bold),
                color = if (latest < 0) ledgerColors.warningYellow else ledgerColors.profitInk
            )
        }
        Spacer(Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(165.dp)
                .testTag("chart_balance_trend")
        ) {
            val stepX = size.width / (buckets.size - 1).coerceAtLeast(1)
            val usableH = size.height - 16f
            val points = buckets.mapIndexed { idx, bucket ->
                val normY = ((bucket.netBalanceCumulative - minVal) / span).toFloat()
                Offset(
                    x = idx * stepX,
                    y = 8f + usableH * (1f - normY)
                )
            }

            val areaPath = Path().apply {
                moveTo(points.first().x, size.height)
                points.forEach { lineTo(it.x, it.y) }
                lineTo(points.last().x, size.height)
                close()
            }
            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        ledgerColors.chartRevenue.copy(alpha = 0.25f),
                        Color.Transparent
                    )
                )
            )

            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) {
                    lineTo(points[i].x, points[i].y)
                }
            }
            drawPath(
                path = linePath,
                color = ledgerColors.chartRevenue,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )

            points.forEachIndexed { idx, pt ->
                val isDip = idx > 0 && buckets[idx].netBalanceCumulative < buckets[idx - 1].netBalanceCumulative
                drawCircle(
                    color = if (isDip) ledgerColors.warningYellow else ledgerColors.chartRevenue,
                    radius = 4.dp.toPx(),
                    center = pt
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                buckets.first().label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                buckets.last().label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ChartLegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ChartEmptyPlaceholder(tip: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(LocalLedgerColors.current.silverCardMuted)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = tip,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
