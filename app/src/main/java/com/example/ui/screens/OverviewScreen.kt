package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.OwnerProfileEntity
import com.example.data.model.TimePeriod
import com.example.ui.DashboardMetrics
import com.example.ui.components.VisualizationLabCard
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MonoTabularStyle
import com.example.util.formatMoney

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OverviewScreen(
    owner: OwnerProfileEntity,
    metrics: DashboardMetrics,
    selectedPeriod: TimePeriod,
    onSelectPeriod: (TimePeriod) -> Unit,
    onNavigateToCashier: () -> Unit,
    onNavigateToOwnerInfo: () -> Unit,
    onNavigateToExports: () -> Unit,
    onNavigateToCatalog: () -> Unit,
    onNavigateToAmlTimeline: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ledgerColors = LocalLedgerColors.current
    val sym = owner.currencySymbol

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Architectural Metallic Masthead — Spacious Mobile-First Layout (Zero Cropping)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .border(1.dp, ledgerColors.silverBorder, MaterialTheme.shapes.large)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_silver_ledger_banner_1796786742609),
                        contentDescription = "SilverLedger architectural metallic backdrop",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .alpha(0.22f)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.86f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_silverledger_logo_1796789757997),
                                contentDescription = "SilverLedger logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .border(1.dp, ledgerColors.silverBorder, MaterialTheme.shapes.small)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = owner.businessName.ifBlank {
                                        owner.ownerName.ifBlank { "SilverLedger" }
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (owner.taxId.isNotBlank()) {
                                        "${owner.legalEntityType} · Tax ${owner.taxId}"
                                    } else {
                                        "Offline Cashier, Supply & Compliance Ledger"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Column {
                            Text(
                                text = "NET CASH POSITION",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = formatMoney(metrics.netCashPosition, sym, includeSign = true),
                                style = MaterialTheme.typography.displayLarge.merge(MonoTabularStyle).copy(fontSize = 30.sp, lineHeight = 36.sp),
                                color = if (metrics.netCashPosition < 0) ledgerColors.warningYellow
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onNavigateToCashier,
                                modifier = Modifier.testTag("overview_open_cashier_btn"),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open E-Cashier", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = onNavigateToOwnerInfo,
                                modifier = Modifier.testTag("overview_owner_info_btn"),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("My Info", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            // Setup nudge when "Information on Me" isn't filled yet
            if (owner.businessName.isBlank() && owner.ownerName.isBlank()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(ledgerColors.warningYellowBg)
                            .border(1.dp, ledgerColors.warningYellow, MaterialTheme.shapes.medium)
                            .clickable { onNavigateToOwnerInfo() }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.AccountBalance,
                            contentDescription = "Complete Owner Profile",
                            tint = ledgerColors.onWarningYellowBg
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Complete \"Information on Me\"",
                                style = MaterialTheme.typography.titleMedium,
                                color = ledgerColors.onWarningYellowBg
                            )
                            Text(
                                text = "Add your Business Name, Tax ID, Bank Account & AML Threshold for official PDF/CSV exports.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ledgerColors.onWarningYellowBg
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = ledgerColors.onWarningYellowBg
                        )
                    }
                }
            }

            // Period Selector Strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimePeriod.entries.forEach { period ->
                        val selected = period == selectedPeriod
                        Box(
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surface
                                )
                                .border(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else ledgerColors.silverBorder,
                                    MaterialTheme.shapes.small
                                )
                                .clickable { onSelectPeriod(period) }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("period_chip_${period.name}")
                        ) {
                            Text(
                                text = period.label,
                                style = MaterialTheme.typography.labelLarge,
                                softWrap = false,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 4 Core Financial Metrics: Net Profit, Put Back, Total Loss, OpEx & Stock
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            title = "Net Profit",
                            value = formatMoney(metrics.netProfit, sym, includeSign = true),
                            subtitle = "Rev ${formatMoney(metrics.grossRevenue, sym)}",
                            icon = Icons.Default.TrendingUp,
                            isWarning = metrics.netProfit < 0.0,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Put Back",
                            value = formatMoney(metrics.totalPutBack, sym),
                            subtitle = "Reinvested capital",
                            icon = Icons.Default.SaveAlt,
                            isWarning = false,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            title = "Total Loss",
                            value = formatMoney(metrics.totalLoss, sym),
                            subtitle = if (metrics.totalLoss > 0) "Write-offs recorded" else "Zero shrinkage",
                            icon = Icons.Default.Warning,
                            isWarning = metrics.totalLoss > 0.0,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "OpEx & Stock",
                            value = formatMoney(metrics.totalExpenses + metrics.totalRestockSpend, sym),
                            subtitle = "Supply ${formatMoney(metrics.totalRestockSpend, sym)}",
                            icon = Icons.Default.Inventory2,
                            isWarning = false,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Signal Yellow Friction / Compliance Alert Strip ("doesn't get along")
            if (metrics.lowStockCount > 0 || metrics.amlFlaggedCount > 0 || metrics.overdueCount > 0) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(ledgerColors.warningYellowBg)
                            .border(1.dp, ledgerColors.warningYellow, MaterialTheme.shapes.medium)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = "Attention required",
                                tint = ledgerColors.onWarningYellowBg,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Operational & Compliance Alerts",
                                style = MaterialTheme.typography.titleMedium,
                                color = ledgerColors.onWarningYellowBg
                            )
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (metrics.lowStockCount > 0) {
                                AlertPill(
                                    label = "${metrics.lowStockCount} Low Stock",
                                    onClick = onNavigateToCatalog
                                )
                            }
                            if (metrics.amlFlaggedCount > 0) {
                                AlertPill(
                                    label = "${metrics.amlFlaggedCount} AML Flagged",
                                    onClick = onNavigateToAmlTimeline
                                )
                            }
                            if (metrics.overdueCount > 0) {
                                AlertPill(
                                    label = "${metrics.overdueCount} Overdue",
                                    onClick = onNavigateToAmlTimeline
                                )
                            }
                        }
                    }
                }
            }

            // 4 Interactive Visualizations
            item {
                VisualizationLabCard(
                    metrics = metrics,
                    currencySymbol = sym
                )
            }

            // Quick Actions Bar (Wrapped comfortably so text never crops)
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onNavigateToExports,
                        modifier = Modifier.testTag("overview_exports_btn"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tax, Bank & AML Export", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = onNavigateToCatalog,
                        modifier = Modifier.testTag("overview_catalog_btn"),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Supply & Demand", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    isWarning: Boolean,
    modifier: Modifier = Modifier
) {
    val ledgerColors = LocalLedgerColors.current
    val bgColor = if (isWarning) ledgerColors.warningYellowBg else MaterialTheme.colorScheme.surface
    val borderColor = if (isWarning) ledgerColors.warningYellow else ledgerColors.silverBorder
    val titleColor = if (isWarning) ledgerColors.onWarningYellowBg else MaterialTheme.colorScheme.onSurfaceVariant
    val valueColor = if (isWarning) ledgerColors.onWarningYellowBg else MaterialTheme.colorScheme.onSurface

    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(bgColor)
            .border(1.dp, borderColor, MaterialTheme.shapes.medium)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = titleColor,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = titleColor,
                modifier = Modifier.size(16.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.merge(MonoTabularStyle).copy(
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            ),
            color = valueColor
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelMedium,
            color = titleColor.copy(alpha = 0.85f)
        )
    }
}

@Composable
private fun AlertPill(
    label: String,
    onClick: () -> Unit
) {
    val ledgerColors = LocalLedgerColors.current
    Box(
        modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .background(ledgerColors.warningYellow)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            softWrap = false,
            color = Color(0xFF1A1500)
        )
    }
}
