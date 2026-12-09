package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CatalogItemEntity
import com.example.data.local.OwnerProfileEntity
import com.example.data.model.CatalogItemType
import com.example.data.model.PaymentMethod
import com.example.ui.SupplyDemandStat
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MonoTabularStyle
import com.example.util.formatMoney
import com.example.util.formatQty
import kotlin.math.max

private enum class CatalogFilter(val label: String) {
    ALL("All"),
    SERVICES("Services"),
    GOODS("Physical Goods"),
    LOW_STOCK("Low Supply")
}

@Composable
fun CatalogScreen(
    owner: OwnerProfileEntity,
    stats: List<SupplyDemandStat>,
    onSaveItem: (CatalogItemEntity) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onRestockItem: (CatalogItemEntity, Double, Double, PaymentMethod, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val ledgerColors = LocalLedgerColors.current
    val sym = owner.currencySymbol
    var filter by remember { mutableStateOf(CatalogFilter.ALL) }
    var search by remember { mutableStateOf("") }
    var editingItem by remember { mutableStateOf<CatalogItemEntity?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var restockTarget by remember { mutableStateOf<CatalogItemEntity?>(null) }

    val filteredStats = remember(stats, filter, search) {
        stats.filter { stat ->
            val matchesFilter = when (filter) {
                CatalogFilter.ALL -> true
                CatalogFilter.SERVICES -> stat.item.type == CatalogItemType.SERVICE
                CatalogFilter.GOODS -> stat.item.type == CatalogItemType.GOODS
                CatalogFilter.LOW_STOCK -> stat.isLowStock
            }
            val q = search.trim()
            val matchesQuery = q.isEmpty() ||
                stat.item.name.contains(q, ignoreCase = true) ||
                stat.item.sku.contains(q, ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val totalStockCostValue = stats.filter { it.item.type == CatalogItemType.GOODS }
        .sumOf { max(0.0, it.item.currentStock) * it.item.unitCost }
    val totalDemandUnits = stats.sumOf { it.demandUnits }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Supply & Demand",
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                editingItem = null
                                showEditDialog = true
                            },
                            modifier = Modifier.testTag("catalog_add_item_btn"),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add", maxLines = 1, softWrap = false)
                        }
                    }
                    Text(
                        text = "Inventory value ${formatMoney(totalStockCostValue, sym)} · Total demand ${formatQty(totalDemandUnits)} units",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text("Search services, goods, or SKU") },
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
                    CatalogFilter.entries.forEach { f ->
                        val selected = f == filter
                        val isLow = f == CatalogFilter.LOW_STOCK
                        Box(
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .background(
                                    when {
                                        selected && isLow -> ledgerColors.warningYellow
                                        selected -> MaterialTheme.colorScheme.primary
                                        isLow -> ledgerColors.warningYellowBg
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                )
                                .border(1.dp, ledgerColors.silverBorder, MaterialTheme.shapes.small)
                                .clickable { filter = f }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = f.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = when {
                                    selected && isLow -> ledgerColors.onWarningYellowBg
                                    selected -> MaterialTheme.colorScheme.onPrimary
                                    isLow -> ledgerColors.onWarningYellowBg
                                    else -> MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }

            if (filteredStats.isEmpty()) {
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
                            Icons.Default.Inventory2,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("No catalog items found", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Add your services (hourly consulting, packages) or physical goods to track supply levels, profit margins, and demand.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredStats, key = { it.item.id }) { stat ->
                    val item = stat.item
                    val marginPct = if (item.unitPrice > 0.0) {
                        ((item.unitPrice - item.unitCost) / item.unitPrice * 100.0).toInt()
                    } else 0
                    val bgColor = if (stat.isLowStock) ledgerColors.warningYellowBg else MaterialTheme.colorScheme.surface
                    val borderColor = if (stat.isLowStock) ledgerColors.warningYellow else ledgerColors.silverBorder

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.large)
                            .background(bgColor)
                            .border(1.dp, borderColor, MaterialTheme.shapes.large)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (stat.isLowStock) {
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            Icons.Default.Warning,
                                            contentDescription = "Low Stock",
                                            tint = ledgerColors.onWarningYellowBg,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    "${item.type.label}${if (item.sku.isNotBlank()) " · SKU ${item.sku}" else ""} · Margin ${marginPct}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (stat.isLowStock) ledgerColors.onWarningYellowBg
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        editingItem = item
                                        showEditDialog = true
                                    }
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit item")
                                }
                                IconButton(onClick = { onDeleteItem(item.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete item")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    "Sell ${formatMoney(item.unitPrice, sym)} / ${item.unitLabel}",
                                    style = MonoTabularStyle.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = MaterialTheme.typography.bodyMedium.fontSize
                                    )
                                )
                                Text(
                                    "Unit cost ${formatMoney(item.unitCost, sym)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "Demand",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "${formatQty(stat.demandUnits)} ${item.unitLabel}",
                                    style = MonoTabularStyle.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = MaterialTheme.typography.bodyMedium.fontSize
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        if (item.type == CatalogItemType.GOODS) {
                            val ratio = (item.currentStock / max(1.0, item.minStockThreshold * 3.0)).toFloat().coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { ratio },
                                color = if (stat.isLowStock) ledgerColors.warningYellow else MaterialTheme.colorScheme.primary,
                                trackColor = ledgerColors.silverCardMuted,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(MaterialTheme.shapes.small)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Supply: ${formatQty(item.currentStock)} ${item.unitLabel} (Min ${formatQty(item.minStockThreshold)})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (stat.isLowStock) ledgerColors.onWarningYellowBg
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                OutlinedButton(
                                    onClick = { restockTarget = item },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("+ Restock", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        CatalogItemEditorDialog(
            initial = editingItem,
            currencySymbol = sym,
            onDismiss = { showEditDialog = false },
            onSave = { item ->
                onSaveItem(item)
                showEditDialog = false
            }
        )
    }

    restockTarget?.let { target ->
        RestockItemDialog(
            item = target,
            currencySymbol = sym,
            onDismiss = { restockTarget = null },
            onConfirm = { qty, totalCost, method, recordTx ->
                onRestockItem(target, qty, totalCost, method, recordTx)
                restockTarget = null
            }
        )
    }
}

@Composable
private fun CatalogItemEditorDialog(
    initial: CatalogItemEntity?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (CatalogItemEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var sku by remember { mutableStateOf(initial?.sku ?: "") }
    var type by remember { mutableStateOf(initial?.type ?: CatalogItemType.SERVICE) }
    var unitLabel by remember { mutableStateOf(initial?.unitLabel ?: "hrs") }
    var unitCost by remember { mutableStateOf(initial?.unitCost?.toString() ?: "0") }
    var unitPrice by remember { mutableStateOf(initial?.unitPrice?.toString() ?: "") }
    var stock by remember { mutableStateOf(initial?.currentStock?.toString() ?: "0") }
    var minStock by remember { mutableStateOf(initial?.minStockThreshold?.toString() ?: "5") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Catalog Item" else "Edit Catalog Item") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CatalogItemType.entries.forEach { t ->
                        val sel = t == type
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(MaterialTheme.shapes.small)
                                .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    type = t
                                    if (initial == null) {
                                        unitLabel = if (t == CatalogItemType.SERVICE) "hrs" else "pcs"
                                    }
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                t.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Item / Service Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = sku,
                        onValueChange = { sku = it },
                        label = { Text("SKU") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unitLabel,
                        onValueChange = { unitLabel = it },
                        label = { Text("Unit") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = unitCost,
                        onValueChange = { unitCost = it },
                        label = { Text("Cost ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unitPrice,
                        onValueChange = { unitPrice = it },
                        label = { Text("Price ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (type == CatalogItemType.GOODS) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = stock,
                            onValueChange = { stock = it },
                            label = { Text("Stock") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = minStock,
                            onValueChange = { minStock = it },
                            label = { Text("Min Alert") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            (initial ?: CatalogItemEntity(name = name.trim())).copy(
                                name = name.trim(),
                                sku = sku.trim(),
                                type = type,
                                unitLabel = unitLabel.trim().ifBlank { "unit" },
                                unitCost = unitCost.toDoubleOrNull() ?: 0.0,
                                unitPrice = unitPrice.toDoubleOrNull() ?: 0.0,
                                currentStock = stock.toDoubleOrNull() ?: 0.0,
                                minStockThreshold = minStock.toDoubleOrNull() ?: 5.0
                            )
                        )
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun RestockItemDialog(
    item: CatalogItemEntity,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (Double, Double, PaymentMethod, Boolean) -> Unit
) {
    var qtyText by remember { mutableStateOf("10") }
    var costText by remember { mutableStateOf((item.unitCost * 10.0).toString()) }
    var recordLedger by remember { mutableStateOf(true) }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.BANK_TRANSFER) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restock ${item.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = {
                        qtyText = it
                        val q = it.toDoubleOrNull() ?: 0.0
                        costText = (q * item.unitCost).toString()
                    },
                    label = { Text("Quantity Added (${item.unitLabel})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it },
                    label = { Text("Total Restock Cost ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { recordLedger = !recordLedger }
                ) {
                    Checkbox(checked = recordLedger, onCheckedChange = { recordLedger = it })
                    Text("Log as Supply Restock entry in Timeline", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = qtyText.toDoubleOrNull() ?: 0.0
                    val cost = costText.toDoubleOrNull() ?: 0.0
                    if (qty > 0.0) {
                        onConfirm(qty, cost, paymentMethod, recordLedger)
                    }
                }
            ) {
                Text("Confirm Restock")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
