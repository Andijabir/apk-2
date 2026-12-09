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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.backup.SingleFileBackupCodec
import com.example.data.local.CashierFormTemplateEntity
import com.example.data.local.CatalogItemEntity
import com.example.data.local.ClientEntity
import com.example.data.local.OwnerProfileEntity
import com.example.data.model.CatalogItemType
import com.example.data.model.KycStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.TransactionType
import com.example.data.repository.DraftLineItemInput
import com.example.ui.CashierDraftState
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MonoTabularStyle
import com.example.util.formatMoney
import com.example.util.formatQty
import kotlin.math.max

@Composable
fun CashierScreen(
    owner: OwnerProfileEntity,
    draft: CashierDraftState,
    clients: List<ClientEntity>,
    catalogItems: List<CatalogItemEntity>,
    formTemplates: List<CashierFormTemplateEntity>,
    onUpdateDraft: ((CashierDraftState) -> CashierDraftState) -> Unit,
    onAddLineItem: (DraftLineItemInput) -> Unit,
    onUpdateLineItem: (Int, DraftLineItemInput) -> Unit,
    onRemoveLineItem: (Int) -> Unit,
    onApplyTemplate: (CashierFormTemplateEntity) -> Unit,
    onQuickExecuteTemplate: (CashierFormTemplateEntity) -> Unit,
    onAutoFillFromClient: (ClientEntity) -> Unit,
    onSaveFormTemplate: (
        id: Long,
        title: String,
        badgeLabel: String,
        entryType: TransactionType,
        defaultClientId: Long?,
        paymentMethod: PaymentMethod,
        status: PaymentStatus,
        taxRatePercent: Double,
        discountAmount: Double,
        autoPutBackPercent: Double,
        amlNote: String,
        notes: String,
        lineItems: List<DraftLineItemInput>
    ) -> Unit,
    onDeleteFormTemplate: (Long) -> Unit,
    onResetDraft: () -> Unit,
    onCommitDraft: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ledgerColors = LocalLedgerColors.current
    val sym = owner.currencySymbol

    var showCustomItemDialog by remember { mutableStateOf(false) }
    var showCatalogPickerDialog by remember { mutableStateOf(false) }
    var showFormBuilderDialog by remember { mutableStateOf(false) }
    var editingTemplate by remember { mutableStateOf<CashierFormTemplateEntity?>(null) }
    var clientMenuExpanded by remember { mutableStateOf(false) }

    val selectedClient = clients.find { it.id == draft.selectedClientId }
    val subtotal = draft.lineItems.sumOf { it.quantity * it.unitPrice }
    val discount = (draft.discountAmount.toDoubleOrNull() ?: 0.0).coerceIn(0.0, subtotal)
    val taxable = max(0.0, subtotal - discount)
    val taxRate = draft.taxRatePercent.toDoubleOrNull() ?: 0.0
    val taxAmount = if (draft.entryType == TransactionType.SALE_INCOME && taxRate > 0.0) {
        taxable * (taxRate / 100.0)
    } else 0.0
    val totalAmount = taxable + taxAmount
    val costBasis = draft.lineItems.sumOf { it.quantity * it.unitCost }
    val estProfitImpact = when (draft.entryType) {
        TransactionType.SALE_INCOME -> taxable - costBasis
        TransactionType.LOSS, TransactionType.OPERATING_EXPENSE -> -totalAmount
        else -> 0.0
    }
    val autoPutBackPct = (draft.autoPutBackPercent.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
    val autoPutBackAmt = if (draft.entryType == TransactionType.SALE_INCOME && estProfitImpact > 0.0 && autoPutBackPct > 0.0) {
        estProfitImpact * (autoPutBackPct / 100.0)
    } else 0.0

    val threshold = max(100.0, owner.amlReviewThreshold)
    val amlWillFlag = totalAmount >= threshold ||
        (draft.paymentMethod == PaymentMethod.CASH && totalAmount >= threshold * 0.5) ||
        selectedClient?.kycStatus == KycStatus.FLAGGED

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
            // Header + Save Draft as Form / Reset
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("E-Cashier Register", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = if (draft.appliedTemplateTitle.isNotBlank()) {
                            "Auto-filled: ${draft.appliedTemplateTitle}"
                        } else {
                            "Tap a preset form to auto-fill or build custom entry"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                editingTemplate = null
                                showFormBuilderDialog = true
                            },
                            modifier = Modifier.testTag("cashier_save_as_form_btn"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.BookmarkAdd, contentDescription = "Save as Form", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save as Form", maxLines = 1, softWrap = false)
                        }
                        if (draft.lineItems.isNotEmpty() || draft.appliedTemplateTitle.isNotBlank()) {
                            OutlinedButton(
                                onClick = onResetDraft,
                                modifier = Modifier.testTag("cashier_reset_btn"),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Clear", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }

            // E-Cashier Reusable Form Templates Strip (Auto-Fill)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, ledgerColors.silverBorder, MaterialTheme.shapes.large)
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Auto-Fill Forms", style = MaterialTheme.typography.titleMedium)
                        }
                        TextButton(
                            onClick = {
                                editingTemplate = CashierFormTemplateEntity(
                                    id = 0L,
                                    title = "",
                                    badgeLabel = "FORM"
                                )
                                showFormBuilderDialog = true
                            },
                            modifier = Modifier.testTag("new_form_template_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Form", maxLines = 1, softWrap = false)
                        }
                    }
                    if (formTemplates.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(ledgerColors.silverCardMuted)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "Create reusable forms (e.g. Retainer Invoice, Restock, Loss Write-Off, or Sale + Auto Put-Back) to auto-fill the cashier in 1 tap.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            formTemplates.forEach { tpl ->
                                val items = remember(tpl.lineItemsJson) {
                                    SingleFileBackupCodec.decodeTemplateLineItems(tpl.lineItemsJson)
                                }
                                val tplTotal = items.sumOf { it.quantity * it.unitPrice }
                                Column(
                                    modifier = Modifier
                                        .width(196.dp)
                                        .clip(MaterialTheme.shapes.medium)
                                        .background(ledgerColors.silverCardMuted)
                                        .border(1.dp, ledgerColors.silverBorder, MaterialTheme.shapes.medium)
                                        .clickable { onApplyTemplate(tpl) }
                                        .padding(12.dp)
                                        .testTag("form_template_card_${tpl.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(MaterialTheme.shapes.small)
                                                .background(
                                                    if (tpl.entryType == TransactionType.LOSS) ledgerColors.warningYellowBg
                                                    else MaterialTheme.colorScheme.primary
                                                )
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = tpl.badgeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (tpl.entryType == TransactionType.LOSS) ledgerColors.onWarningYellowBg
                                                else MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    editingTemplate = tpl
                                                    showFormBuilderDialog = true
                                                },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit Form", modifier = Modifier.size(15.dp))
                                            }
                                            IconButton(
                                                onClick = { onQuickExecuteTemplate(tpl) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(Icons.Default.Bolt, contentDescription = "1-Tap Checkout", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = tpl.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${tpl.entryType.shortLabel} · ${formatMoney(tplTotal, sym)}",
                                        style = MonoTabularStyle.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (tpl.autoPutBackPercent > 0.0) {
                                        Text(
                                            text = "Auto Put-Back ${formatQty(tpl.autoPutBackPercent)}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ledgerColors.profitInk
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Entry Type Pills
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, ledgerColors.silverBorder, MaterialTheme.shapes.large)
                        .padding(14.dp)
                ) {
                    Text("1. Entry Classification", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TransactionType.entries.forEach { type ->
                            val selected = draft.entryType == type
                            val isLoss = type == TransactionType.LOSS
                            val bg = when {
                                selected && isLoss -> ledgerColors.warningYellow
                                selected -> MaterialTheme.colorScheme.primary
                                isLoss -> ledgerColors.warningYellowBg
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            val fg = when {
                                selected && isLoss -> ledgerColors.onWarningYellowBg
                                selected -> MaterialTheme.colorScheme.onPrimary
                                isLoss -> ledgerColors.onWarningYellowBg
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Box(
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.small)
                                    .background(bg)
                                    .clickable {
                                        onUpdateDraft { it.copy(entryType = type) }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("tx_type_${type.name}")
                            ) {
                                Text(type.label, style = MaterialTheme.typography.labelLarge, color = fg)
                            }
                        }
                    }
                }
            }

            // Client Attribution & Auto-Fill Last Order
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, ledgerColors.silverBorder, MaterialTheme.shapes.large)
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "2. Client / Counterparty",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        if (selectedClient != null) {
                            TextButton(
                                onClick = { onAutoFillFromClient(selectedClient) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("autofill_client_last_btn")
                            ) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Last Order", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Box {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(ledgerColors.silverCardMuted)
                                .border(1.dp, ledgerColors.silverBorder, MaterialTheme.shapes.medium)
                                .clickable { clientMenuExpanded = true }
                                .padding(14.dp)
                                .testTag("cashier_client_picker"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            ) {
                                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = selectedClient?.name ?: "Walk-In / Unassigned",
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                    if (selectedClient != null) {
                                        Text(
                                            text = "${selectedClient.kycStatus.label} · ${selectedClient.companyName.ifBlank { selectedClient.category.label }}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selectedClient.kycStatus == KycStatus.FLAGGED) ledgerColors.warningYellow
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Text(
                                "Select",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        DropdownMenu(
                            expanded = clientMenuExpanded,
                            onDismissRequest = { clientMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Walk-In / Unassigned") },
                                onClick = {
                                    clientMenuExpanded = false
                                    onUpdateDraft { it.copy(selectedClientId = null) }
                                }
                            )
                            clients.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text("${c.name} (${c.kycStatus.label})") },
                                    onClick = {
                                        clientMenuExpanded = false
                                        onUpdateDraft { it.copy(selectedClientId = c.id) }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Line Items Builder
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, ledgerColors.silverBorder, MaterialTheme.shapes.large)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("3. Line Items & Amounts", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showCatalogPickerDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_from_catalog_btn"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Text("+ From Catalog", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = { showCustomItemDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_custom_line_btn"),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                        ) {
                            Text("+ Custom Entry", maxLines = 1, softWrap = false)
                        }
                    }

                    if (draft.lineItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(ledgerColors.silverCardMuted)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = "No line items yet. Add from Supply/Service Catalog or tap + Custom Entry for a direct amount.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        draft.lineItems.forEachIndexed { idx, line ->
                            val catalogRef = line.catalogItemId?.let { cid -> catalogItems.find { it.id == cid } }
                            val stockAfter = if (catalogRef != null && catalogRef.type == CatalogItemType.GOODS &&
                                (draft.entryType == TransactionType.SALE_INCOME || draft.entryType == TransactionType.LOSS)
                            ) {
                                catalogRef.currentStock - line.quantity
                            } else null
                            val lowStockAlert = stockAfter != null && stockAfter <= (catalogRef?.minStockThreshold ?: 0.0)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.small)
                                    .background(if (lowStockAlert) ledgerColors.warningYellowBg else ledgerColors.silverCardMuted)
                                    .border(
                                        1.dp,
                                        if (lowStockAlert) ledgerColors.warningYellow else ledgerColors.silverBorder,
                                        MaterialTheme.shapes.small
                                    )
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = line.itemName,
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Text(
                                        text = formatMoney(line.quantity * line.unitPrice, sym),
                                        style = MonoTabularStyle.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = MaterialTheme.typography.bodyMedium.fontSize
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${formatMoney(line.unitPrice, sym)} ea · Cost ${formatMoney(line.unitCost, sym)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                if (line.quantity > 1.0) {
                                                    onUpdateLineItem(idx, line.copy(quantity = line.quantity - 1.0))
                                                }
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Text("-", style = MaterialTheme.typography.titleMedium)
                                        }
                                        Text(
                                            formatQty(line.quantity),
                                            style = MonoTabularStyle.copy(fontWeight = FontWeight.Bold),
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                        IconButton(
                                            onClick = {
                                                onUpdateLineItem(idx, line.copy(quantity = line.quantity + 1.0))
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Text("+", style = MaterialTheme.typography.titleMedium)
                                        }
                                        IconButton(
                                            onClick = { onRemoveLineItem(idx) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Remove line", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                                if (lowStockAlert && stockAfter != null) {
                                    Text(
                                        text = "Stock warning: ${formatQty(stockAfter)} left after entry",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ledgerColors.onWarningYellowBg
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Payment Rail, Tax, Discount, Auto Put-Back & AML Source of Funds
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, ledgerColors.silverBorder, MaterialTheme.shapes.large)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("4. Settlement, Put-Back & AML Notes", style = MaterialTheme.typography.titleMedium)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaymentMethod.entries.forEach { method ->
                            val selected = draft.paymentMethod == method
                            Box(
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.small)
                                    .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { onUpdateDraft { it.copy(paymentMethod = method) } }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    method.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaymentStatus.entries.forEach { status ->
                            val selected = draft.paymentStatus == status
                            val isOverdue = status == PaymentStatus.OVERDUE
                            val shortStatus = when (status) {
                                PaymentStatus.PAID -> "Paid"
                                PaymentStatus.PENDING -> "Pending"
                                PaymentStatus.OVERDUE -> "Overdue"
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(MaterialTheme.shapes.small)
                                    .background(
                                        when {
                                            selected && isOverdue -> ledgerColors.warningYellow
                                            selected -> MaterialTheme.colorScheme.secondary
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    )
                                    .clickable { onUpdateDraft { it.copy(paymentStatus = status) } }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    shortStatus,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    softWrap = false,
                                    color = when {
                                        selected && isOverdue -> ledgerColors.onWarningYellowBg
                                        selected -> MaterialTheme.colorScheme.onSecondary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = draft.taxRatePercent,
                            onValueChange = { v -> onUpdateDraft { it.copy(taxRatePercent = v) } },
                            label = { Text("Tax %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = draft.discountAmount,
                            onValueChange = { v -> onUpdateDraft { it.copy(discountAmount = v) } },
                            label = { Text("Discount ($sym)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (draft.entryType == TransactionType.SALE_INCOME) {
                        OutlinedTextField(
                            value = draft.autoPutBackPercent,
                            onValueChange = { v -> onUpdateDraft { it.copy(autoPutBackPercent = v) } },
                            label = { Text("Auto Put-Back % of Profit (optional)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedTextField(
                        value = draft.sourceOfFundsNote,
                        onValueChange = { v -> onUpdateDraft { it.copy(sourceOfFundsNote = v) } },
                        label = { Text("Source of Funds / AML Reference") },
                        placeholder = { Text("e.g., Wire ref #8821, invoice contract #04") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = draft.notes,
                        onValueChange = { v -> onUpdateDraft { it.copy(notes = v) } },
                        label = { Text("Notes / Purpose") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Summary & Commit Action
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(if (amlWillFlag) ledgerColors.warningYellowBg else MaterialTheme.colorScheme.surface)
                        .border(
                            1.dp,
                            if (amlWillFlag) ledgerColors.warningYellow else ledgerColors.silverBorder,
                            MaterialTheme.shapes.large
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (amlWillFlag) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = ledgerColors.onWarningYellowBg, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "AML Review Rule Triggered — Will be flagged in compliance dossier",
                                style = MaterialTheme.typography.labelLarge,
                                color = ledgerColors.onWarningYellowBg
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Subtotal / Tax",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            "${formatMoney(subtotal, sym)} + ${formatMoney(taxAmount, sym)}",
                            style = MonoTabularStyle,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Est. Profit Impact",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            formatMoney(estProfitImpact, sym, includeSign = true),
                            style = MonoTabularStyle.copy(fontWeight = FontWeight.Bold),
                            color = if (estProfitImpact < 0) ledgerColors.onWarningYellowBg else ledgerColors.profitInk,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (autoPutBackAmt > 0.0) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Auto Put-Back (${formatQty(autoPutBackPct)}%)",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Text(
                                formatMoney(autoPutBackAmt, sym),
                                style = MonoTabularStyle,
                                color = ledgerColors.reinvestInk,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Total Entry Amount",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            formatMoney(totalAmount, sym),
                            style = MaterialTheme.typography.titleLarge.merge(MonoTabularStyle).copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onCommitDraft,
                        enabled = draft.lineItems.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("commit_cashier_entry_btn")
                    ) {
                        Icon(Icons.Default.ReceiptLong, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Commit ${draft.entryType.shortLabel} Entry", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }

    if (showCustomItemDialog) {
        AddCustomLineItemDialog(
            currencySymbol = sym,
            entryType = draft.entryType,
            onDismiss = { showCustomItemDialog = false },
            onAdd = { item ->
                onAddLineItem(item)
                showCustomItemDialog = false
            }
        )
    }

    if (showCatalogPickerDialog) {
        CatalogLinePickerDialog(
            items = catalogItems,
            currencySymbol = sym,
            onDismiss = { showCatalogPickerDialog = false },
            onSelect = { cat ->
                onAddLineItem(
                    DraftLineItemInput(
                        catalogItemId = cat.id,
                        itemName = cat.name,
                        itemType = cat.type,
                        quantity = 1.0,
                        unitCost = cat.unitCost,
                        unitPrice = cat.unitPrice
                    )
                )
                showCatalogPickerDialog = false
            }
        )
    }

    if (showFormBuilderDialog) {
        FormTemplateEditorDialog(
            initialTemplate = editingTemplate,
            draft = draft,
            clients = clients,
            currencySymbol = sym,
            onDismiss = { showFormBuilderDialog = false },
            onDelete = { id ->
                onDeleteFormTemplate(id)
                showFormBuilderDialog = false
            },
            onSave = { id, title, badge, type, clientId, pm, st, tax, disc, putBack, aml, notes, lines ->
                onSaveFormTemplate(id, title, badge, type, clientId, pm, st, tax, disc, putBack, aml, notes, lines)
                showFormBuilderDialog = false
            }
        )
    }
}

@Composable
private fun AddCustomLineItemDialog(
    currencySymbol: String,
    entryType: TransactionType,
    onDismiss: () -> Unit,
    onAdd: (DraftLineItemInput) -> Unit
) {
    var name by remember {
        mutableStateOf(
            when (entryType) {
                TransactionType.PUT_BACK -> "Reinvested Capital Reserve"
                TransactionType.LOSS -> "Write-off / Loss Entry"
                TransactionType.OPERATING_EXPENSE -> "Operating Expense"
                else -> ""
            }
        )
    }
    var qtyText by remember { mutableStateOf("1") }
    var priceText by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Line Item / Amount") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Description / Service") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Amount ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                }
                if (entryType == TransactionType.SALE_INCOME) {
                    OutlinedTextField(
                        value = costText,
                        onValueChange = { costText = it },
                        label = { Text("Unit Cost ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = qtyText.toDoubleOrNull()?.takeIf { it > 0 } ?: 1.0
                    val price = priceText.toDoubleOrNull() ?: 0.0
                    val cost = costText.toDoubleOrNull() ?: 0.0
                    if (name.isNotBlank() && price > 0.0) {
                        onAdd(
                            DraftLineItemInput(
                                catalogItemId = null,
                                itemName = name.trim(),
                                itemType = CatalogItemType.SERVICE,
                                quantity = qty,
                                unitCost = cost,
                                unitPrice = price
                            )
                        )
                    }
                }
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CatalogLinePickerDialog(
    items: List<CatalogItemEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSelect: (CatalogItemEntity) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick Service or Product") },
        text = {
            if (items.isEmpty()) {
                Text("No items in Supply & Demand Catalog yet. Add items in the Catalog tab or use + Custom.")
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onSelect(item) }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    if (item.type == CatalogItemType.GOODS) "Stock: ${formatQty(item.currentStock)} ${item.unitLabel}"
                                    else "Service (${item.unitLabel})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                formatMoney(item.unitPrice, currencySymbol),
                                style = MonoTabularStyle.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun FormTemplateEditorDialog(
    initialTemplate: CashierFormTemplateEntity?,
    draft: CashierDraftState,
    clients: List<ClientEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onDelete: (Long) -> Unit,
    onSave: (
        id: Long,
        title: String,
        badgeLabel: String,
        entryType: TransactionType,
        defaultClientId: Long?,
        paymentMethod: PaymentMethod,
        status: PaymentStatus,
        taxRatePercent: Double,
        discountAmount: Double,
        autoPutBackPercent: Double,
        amlNote: String,
        notes: String,
        lineItems: List<DraftLineItemInput>
    ) -> Unit
) {
    val isFromDraft = initialTemplate == null
    val initialLines = remember(initialTemplate, draft) {
        if (isFromDraft) {
            draft.lineItems
        } else {
            SingleFileBackupCodec.decodeTemplateLineItems(initialTemplate!!.lineItemsJson).map {
                DraftLineItemInput(
                    catalogItemId = it.catalogItemId,
                    itemName = it.itemName,
                    itemType = runCatching { CatalogItemType.valueOf(it.itemType) }.getOrDefault(CatalogItemType.SERVICE),
                    quantity = it.quantity,
                    unitCost = it.unitCost,
                    unitPrice = it.unitPrice
                )
            }
        }
    }

    var title by remember { mutableStateOf(initialTemplate?.title ?: "") }
    var badge by remember { mutableStateOf(initialTemplate?.badgeLabel ?: "PRESET") }
    var entryType by remember { mutableStateOf(initialTemplate?.entryType ?: draft.entryType) }
    var defaultClientId by remember { mutableStateOf(initialTemplate?.defaultClientId ?: draft.selectedClientId) }
    var paymentMethod by remember { mutableStateOf(initialTemplate?.defaultPaymentMethod ?: draft.paymentMethod) }
    var status by remember { mutableStateOf(initialTemplate?.defaultStatus ?: draft.paymentStatus) }
    var taxText by remember {
        mutableStateOf(
            if (isFromDraft) draft.taxRatePercent
            else initialTemplate!!.defaultTaxRatePercent.toString()
        )
    }
    var discountText by remember {
        mutableStateOf(
            if (isFromDraft) draft.discountAmount
            else initialTemplate!!.defaultDiscountAmount.toString()
        )
    }
    var putBackText by remember {
        mutableStateOf(
            if (isFromDraft) draft.autoPutBackPercent
            else initialTemplate!!.autoPutBackPercent.toString()
        )
    }
    var amlNote by remember {
        mutableStateOf(if (isFromDraft) draft.sourceOfFundsNote else initialTemplate!!.defaultAmlNote)
    }
    var notes by remember {
        mutableStateOf(if (isFromDraft) draft.notes else initialTemplate!!.defaultNotes)
    }
    var templateLines by remember { mutableStateOf(initialLines) }
    var quickItemName by remember { mutableStateOf("") }
    var quickItemAmount by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initialTemplate != null && initialTemplate.id != 0L) "Edit E-Cashier Form" else "Create E-Cashier Form")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Form Name (e.g., Monthly Retainer)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = badge,
                        onValueChange = { badge = it.take(10) },
                        label = { Text("Badge") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = putBackText,
                        onValueChange = { putBackText = it },
                        label = { Text("Put-Back %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TransactionType.entries.forEach { t ->
                        val sel = t == entryType
                        Box(
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { entryType = t }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                t.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = taxText,
                        onValueChange = { taxText = it },
                        label = { Text("Tax %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it },
                        label = { Text("Disc ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = amlNote,
                    onValueChange = { amlNote = it },
                    label = { Text("Default AML / Source Note") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Default Notes") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Preset Items (${templateLines.size})",
                    style = MaterialTheme.typography.labelLarge
                )
                templateLines.forEachIndexed { idx, l ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${l.itemName} (${formatQty(l.quantity)} × ${formatMoney(l.unitPrice, currencySymbol)})",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        IconButton(
                            onClick = { templateLines = templateLines.toMutableList().apply { removeAt(idx) } },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = quickItemName,
                        onValueChange = { quickItemName = it },
                        label = { Text("Item") },
                        singleLine = true,
                        modifier = Modifier.weight(1.5f)
                    )
                    OutlinedTextField(
                        value = quickItemAmount,
                        onValueChange = { quickItemAmount = it },
                        label = { Text(currencySymbol) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            val amt = quickItemAmount.toDoubleOrNull() ?: 0.0
                            if (quickItemName.isNotBlank() && amt > 0.0) {
                                templateLines = templateLines + DraftLineItemInput(
                                    itemName = quickItemName.trim(),
                                    unitPrice = amt
                                )
                                quickItemName = ""
                                quickItemAmount = ""
                            }
                        }
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "Add preset item")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            initialTemplate?.id ?: 0L,
                            title,
                            badge,
                            entryType,
                            defaultClientId,
                            paymentMethod,
                            status,
                            taxText.toDoubleOrNull() ?: 0.0,
                            discountText.toDoubleOrNull() ?: 0.0,
                            putBackText.toDoubleOrNull() ?: 0.0,
                            amlNote,
                            notes,
                            templateLines
                        )
                    }
                }
            ) {
                Text("Save Form")
            }
        },
        dismissButton = {
            Row {
                if (initialTemplate != null && initialTemplate.id != 0L) {
                    TextButton(onClick = { onDelete(initialTemplate.id) }) {
                        Text("Delete")
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
