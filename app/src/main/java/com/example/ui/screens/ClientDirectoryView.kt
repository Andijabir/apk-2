package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.example.data.local.ClientEntity
import com.example.data.local.TransactionWithItems
import com.example.data.model.ClientCategory
import com.example.data.model.KycStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.TransactionType
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.MonoTabularStyle
import com.example.util.formatDateShort
import com.example.util.formatMoney

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClientDirectoryView(
    clients: List<ClientEntity>,
    transactions: List<TransactionWithItems>,
    currencySymbol: String,
    onSaveClient: (ClientEntity) -> Unit,
    onDeleteClient: (ClientEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val ledgerColors = LocalLedgerColors.current

    var search by remember { mutableStateOf("") }
    var editingClient by remember { mutableStateOf<ClientEntity?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var detailClient by remember { mutableStateOf<ClientEntity?>(null) }

    val filteredClients = remember(clients, search) {
        val q = search.trim()
        if (q.isEmpty()) clients
        else clients.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.companyName.contains(q, ignoreCase = true) ||
                it.taxId.contains(q, ignoreCase = true) ||
                it.email.contains(q, ignoreCase = true)
        }
    }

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
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onBack, modifier = Modifier.testTag("clients_back_btn")) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Client Directory", style = MaterialTheme.typography.headlineMedium)
                                Text(
                                    "${clients.size} profiles · KYC & lifetime ledger",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = {
                                editingClient = null
                                showEditDialog = true
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("clients_add_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text("Search name, company, Tax ID, email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (filteredClients.isEmpty()) {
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
                        Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("No clients added yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Store client contact details, Tax IDs, and KYC verification status for fast invoicing and AML compliance.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredClients, key = { it.id }) { client ->
                    val clientTxs = remember(transactions, client.id) {
                        transactions.filter { it.transaction.clientId == client.id }
                    }
                    val totalSpend = clientTxs.filter { it.transaction.type == TransactionType.SALE_INCOME }
                        .sumOf { it.transaction.totalAmount }
                    val outstanding = clientTxs.filter {
                        it.transaction.type == TransactionType.SALE_INCOME && it.transaction.status != PaymentStatus.PAID
                    }.sumOf { it.transaction.totalAmount }
                    val isFlaggedOrDue = client.kycStatus == KycStatus.FLAGGED || outstanding > 0.0

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(if (client.kycStatus == KycStatus.FLAGGED) ledgerColors.warningYellowBg else MaterialTheme.colorScheme.surface)
                            .border(
                                1.dp,
                                if (isFlaggedOrDue) ledgerColors.warningYellow else ledgerColors.silverBorder,
                                MaterialTheme.shapes.medium
                            )
                            .clickable { detailClient = client }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(client.name, style = MaterialTheme.typography.titleMedium)
                                val sub = listOfNotNull(
                                    client.companyName.takeIf { it.isNotBlank() },
                                    client.category.label,
                                    client.taxId.takeIf { it.isNotBlank() }?.let { "Tax $it" }
                                ).joinToString(" · ")
                                Text(
                                    sub,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.small)
                                        .background(
                                            if (client.kycStatus == KycStatus.FLAGGED) ledgerColors.warningYellow
                                            else ledgerColors.silverCardMuted
                                        )
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        client.kycStatus.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (client.kycStatus == KycStatus.FLAGGED) ledgerColors.onWarningYellowBg
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingClient = client
                                        showEditDialog = true
                                    }
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit client")
                                }
                            }
                        }

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "Lifetime: ${formatMoney(totalSpend, currencySymbol)} (${clientTxs.size} tx)",
                                style = MonoTabularStyle.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize)
                            )
                            if (outstanding > 0.0) {
                                Text(
                                    "Due: ${formatMoney(outstanding, currencySymbol)}",
                                    style = MonoTabularStyle.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = MaterialTheme.typography.bodyMedium.fontSize
                                    ),
                                    color = ledgerColors.onWarningYellowBg
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        ClientEditorDialog(
            initial = editingClient,
            onDismiss = { showEditDialog = false },
            onDelete = { c ->
                onDeleteClient(c)
                showEditDialog = false
            },
            onSave = { c ->
                onSaveClient(c)
                showEditDialog = false
            }
        )
    }

    detailClient?.let { c ->
        val clientTxs = transactions.filter { it.transaction.clientId == c.id }
        val lifetimeProfit = clientTxs.sumOf { it.transaction.netProfitImpact }
        AlertDialog(
            onDismissRequest = { detailClient = null },
            title = { Text(c.name) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (c.companyName.isNotBlank()) Text("Company: ${c.companyName}")
                    if (c.taxId.isNotBlank()) Text("Tax ID: ${c.taxId}")
                    if (c.phone.isNotBlank()) Text("Phone: ${c.phone}")
                    if (c.email.isNotBlank()) Text("Email: ${c.email}")
                    if (c.address.isNotBlank()) Text("Address: ${c.address}")
                    Text("KYC Status: ${c.kycStatus.label}", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Profit Generated: ${formatMoney(lifetimeProfit, currencySymbol, true)}",
                        style = MonoTabularStyle.copy(fontWeight = FontWeight.Bold)
                    )
                    if (c.notes.isNotBlank()) Text("Notes: ${c.notes}")
                    Spacer(Modifier.height(6.dp))
                    Text("Recent Activity (${clientTxs.size})", style = MaterialTheme.typography.titleMedium)
                    if (clientTxs.isEmpty()) {
                        Text("No transactions linked to this client yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        clientTxs.take(10).forEach { pair ->
                            val t = pair.transaction
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${formatDateShort(t.timestamp)} · ${t.referenceCode}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    formatMoney(t.totalAmount, currencySymbol),
                                    style = MonoTabularStyle,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { detailClient = null }) { Text("Close") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClientEditorDialog(
    initial: ClientEntity?,
    onDismiss: () -> Unit,
    onDelete: (ClientEntity) -> Unit,
    onSave: (ClientEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var company by remember { mutableStateOf(initial?.companyName ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: ClientCategory.INDIVIDUAL) }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var email by remember { mutableStateOf(initial?.email ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var taxId by remember { mutableStateOf(initial?.taxId ?: "") }
    var kycStatus by remember { mutableStateOf(initial?.kycStatus ?: KycStatus.VERIFIED) }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Client Profile" else "Edit Client") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Client Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company / Organization") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ClientCategory.entries.forEach { cat ->
                        val sel = cat == category
                        Box(
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { category = cat }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                cat.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                OutlinedTextField(value = taxId, onValueChange = { taxId = it }, label = { Text("Client Tax ID / Reg No.") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Billing Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("KYC / AML Status", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KycStatus.entries.forEach { kyc ->
                        val sel = kyc == kycStatus
                        Box(
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { kycStatus = kyc }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                kyc.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Compliance / Relationship Notes") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            (initial ?: ClientEntity(name = name.trim())).copy(
                                name = name.trim(),
                                companyName = company.trim(),
                                category = category,
                                phone = phone.trim(),
                                email = email.trim(),
                                address = address.trim(),
                                taxId = taxId.trim(),
                                kycStatus = kycStatus,
                                notes = notes.trim()
                            )
                        )
                    }
                }
            ) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save Client")
            }
        },
        dismissButton = {
            Row {
                if (initial != null) {
                    IconButton(onClick = { onDelete(initial) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete client")
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
