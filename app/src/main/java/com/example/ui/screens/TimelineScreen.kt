package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.OwnerProfileEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionWithItems
import com.example.data.model.PaymentStatus
import com.example.data.model.TransactionType
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MonoTabularStyle
import com.example.util.formatDateTime
import com.example.util.formatMoney
import com.example.util.formatQty

private enum class TimelineFilterChip(val label: String) {
    ALL("All"),
    SALE("Sales"),
    PUT_BACK("Put Back"),
    LOSS("Losses"),
    RESTOCK_EXP("Restock/OpEx"),
    AML_ONLY("AML & Overdue")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimelineScreen(
    owner: OwnerProfileEntity,
    transactions: List<TransactionWithItems>,
    initialAmlFilter: Boolean,
    onTogglePaid: (TransactionEntity) -> Unit,
    onMarkOverdue: (TransactionEntity) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val ledgerColors = LocalLedgerColors.current
    val sym = owner.currencySymbol

    var search by remember { mutableStateOf("") }
    var activeFilter by remember(initialAmlFilter) {
        mutableStateOf(if (initialAmlFilter) TimelineFilterChip.AML_ONLY else TimelineFilterChip.ALL)
    }
    var expandedIds by remember { mutableStateOf(setOf<Long>()) }

    val filtered = remember(transactions, search, activeFilter) {
        transactions.filter { pair ->
            val t = pair.transaction
            val matchesFilter = when (activeFilter) {
                TimelineFilterChip.ALL -> true
                TimelineFilterChip.SALE -> t.type == TransactionType.SALE_INCOME
                TimelineFilterChip.PUT_BACK -> t.type == TransactionType.PUT_BACK
                TimelineFilterChip.LOSS -> t.type == TransactionType.LOSS
                TimelineFilterChip.RESTOCK_EXP -> t.type == TransactionType.SUPPLY_RESTOCK || t.type == TransactionType.OPERATING_EXPENSE
                TimelineFilterChip.AML_ONLY -> t.isAmlFlagged || t.status == PaymentStatus.OVERDUE
            }
            val q = search.trim()
            val matchesQuery = q.isEmpty() ||
                t.referenceCode.contains(q, ignoreCase = true) ||
                t.clientNameSnapshot.contains(q, ignoreCase = true) ||
                t.notes.contains(q, ignoreCase = true) ||
                t.sourceOfFundsNote.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val filteredVolume = filtered.sumOf { it.transaction.totalAmount }
    val filteredProfit = filtered.sumOf { it.transaction.netProfitImpact }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column {
                    Text("Chronological Timeline", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${filtered.size} entries · Volume ${formatMoney(filteredVolume, sym)} · Net Profit ${formatMoney(filteredProfit, sym, true)}",
                        style = MonoTabularStyle.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text("Search invoice ref, client, AML note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimelineFilterChip.entries.forEach { chip ->
                        val selected = chip == activeFilter
                        val isAlertChip = chip == TimelineFilterChip.LOSS || chip == TimelineFilterChip.AML_ONLY
                        Box(
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .background(
                                    when {
                                        selected && isAlertChip -> ledgerColors.warningYellow
                                        selected -> MaterialTheme.colorScheme.primary
                                        isAlertChip -> ledgerColors.warningYellowBg
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                )
                                .border(1.dp, ledgerColors.silverBorder, MaterialTheme.shapes.small)
                                .clickable { activeFilter = chip }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("timeline_filter_${chip.name}")
                        ) {
                            Text(
                                text = chip.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = when {
                                    selected && isAlertChip -> ledgerColors.onWarningYellowBg
                                    selected -> MaterialTheme.colorScheme.onPrimary
                                    isAlertChip -> ledgerColors.onWarningYellowBg
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, ledgerColors.silverBorder, MaterialTheme.shapes.large)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.History,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("No timeline records match", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Transactions committed in the E-Cashier appear here in chronological audit order.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filtered, key = { it.transaction.id }) { pair ->
                    val tx = pair.transaction
                    val isFriction = tx.type == TransactionType.LOSS || tx.isAmlFlagged || tx.status == PaymentStatus.OVERDUE
                    val expanded = expandedIds.contains(tx.id)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(if (isFriction) ledgerColors.warningYellowBg else MaterialTheme.colorScheme.surface)
                            .border(
                                1.dp,
                                if (isFriction) ledgerColors.warningYellow else ledgerColors.silverBorder,
                                MaterialTheme.shapes.medium
                            )
                            .clickable {
                                expandedIds = if (expanded) expandedIds - tx.id else expandedIds + tx.id
                            }
                            .padding(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FlowRow(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = tx.type.shortLabel.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isFriction) ledgerColors.onWarningYellowBg else MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = tx.referenceCode,
                                        style = MonoTabularStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (tx.isAmlFlagged) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.Warning,
                                                contentDescription = "AML Flagged",
                                                tint = ledgerColors.onWarningYellowBg,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(Modifier.width(2.dp))
                                            Text(
                                                "AML",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ledgerColors.onWarningYellowBg
                                            )
                                        }
                                    }
                                }
                                Icon(
                                    if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = "Toggle details",
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(
                                        text = tx.clientNameSnapshot.ifBlank { "Counterparty" },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "${formatDateTime(tx.timestamp)} · ${tx.paymentMethod.label} · ${tx.status.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatMoney(tx.totalAmount, sym),
                                        style = MonoTabularStyle.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = MaterialTheme.typography.titleMedium.fontSize
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    if (tx.netProfitImpact != 0.0) {
                                        Text(
                                            text = "P&L ${formatMoney(tx.netProfitImpact, sym, true)}",
                                            style = MonoTabularStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                            color = if (tx.netProfitImpact < 0) ledgerColors.onWarningYellowBg else ledgerColors.profitInk,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = expanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (tx.isAmlFlagged && tx.amlFlagReason.isNotBlank()) {
                                    Text(
                                        text = "AML Flag: ${tx.amlFlagReason}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ledgerColors.onWarningYellowBg
                                    )
                                }
                                if (tx.sourceOfFundsNote.isNotBlank()) {
                                    Text(
                                        text = "Source of Funds: ${tx.sourceOfFundsNote}",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                                if (tx.notes.isNotBlank()) {
                                    Text(
                                        text = "Notes: ${tx.notes}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (tx.linkedTemplateTitle.isNotBlank()) {
                                    Text(
                                        text = "E-Cashier Form: ${tx.linkedTemplateTitle}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                pair.items.forEach { line ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            "• ${line.itemNameSnapshot} × ${formatQty(line.quantity)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                        )
                                        Text(
                                            formatMoney(line.quantity * line.unitPrice, sym),
                                            style = MonoTabularStyle.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onTogglePaid(tx) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (tx.status == PaymentStatus.PAID) "Mark Pending" else "Mark Paid",
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    if (tx.status != PaymentStatus.OVERDUE && tx.type == TransactionType.SALE_INCOME) {
                                        OutlinedButton(
                                            onClick = { onMarkOverdue(tx) },
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text("Overdue", maxLines = 1, softWrap = false)
                                        }
                                    }
                                    IconButton(onClick = { onDeleteTransaction(tx.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete transaction")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
