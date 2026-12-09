package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.backup.BackupPreview
import com.example.data.local.ClientEntity
import com.example.data.local.OwnerProfileEntity
import com.example.data.local.TransactionWithItems
import com.example.data.model.ExportFormat
import com.example.data.model.ExportPurpose
import com.example.data.model.TimePeriod
import com.example.ui.theme.LocalLedgerColors
import com.example.util.formatDateTime
import com.example.util.formatIsoDate

enum class VaultSubRoute {
    HUB,
    CLIENTS,
    OWNER_INFO
}

@Composable
fun VaultScreen(
    subRoute: VaultSubRoute,
    onChangeSubRoute: (VaultSubRoute) -> Unit,
    owner: OwnerProfileEntity,
    clients: List<ClientEntity>,
    transactions: List<TransactionWithItems>,
    formTemplateCount: Int,
    catalogCount: Int,
    isBusy: Boolean,
    pendingBackupPreview: BackupPreview?,
    onSaveOwnerProfile: (OwnerProfileEntity) -> Unit,
    onSaveClient: (ClientEntity) -> Unit,
    onDeleteClient: (ClientEntity) -> Unit,
    onExportReportToUri: (Uri, ExportPurpose, ExportFormat, TimePeriod) -> Unit,
    onExportBackupToUri: (Uri) -> Unit,
    onInspectBackupUri: (Uri) -> Unit,
    onDismissBackupPreview: () -> Unit,
    onConfirmImportBackup: (BackupPreview, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    when (subRoute) {
        VaultSubRoute.CLIENTS -> {
            ClientDirectoryView(
                clients = clients,
                transactions = transactions,
                currencySymbol = owner.currencySymbol,
                onSaveClient = onSaveClient,
                onDeleteClient = onDeleteClient,
                onBack = { onChangeSubRoute(VaultSubRoute.HUB) },
                modifier = modifier
            )
            return
        }
        VaultSubRoute.OWNER_INFO -> {
            OwnerProfileView(
                owner = owner,
                onSave = {
                    onSaveOwnerProfile(it)
                    onChangeSubRoute(VaultSubRoute.HUB)
                },
                onBack = { onChangeSubRoute(VaultSubRoute.HUB) },
                modifier = modifier
            )
            return
        }
        VaultSubRoute.HUB -> Unit
    }

    val ledgerColors = LocalLedgerColors.current
    var exportPeriod by remember { mutableStateOf(TimePeriod.ALL) }
    var pendingExportJob by remember { mutableStateOf<Pair<ExportPurpose, ExportFormat>?>(null) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val job = pendingExportJob
        if (uri != null && job != null) {
            onExportReportToUri(uri, job.first, job.second, exportPeriod)
        }
        pendingExportJob = null
    }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val job = pendingExportJob
        if (uri != null && job != null) {
            onExportReportToUri(uri, job.first, job.second, exportPeriod)
        }
        pendingExportJob = null
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackupToUri(uri)
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onInspectBackupUri(uri)
    }

    fun launchExport(purpose: ExportPurpose, format: ExportFormat) {
        pendingExportJob = purpose to format
        val filename = "silverledger_${purpose.fileSlug}_${formatIsoDate(System.currentTimeMillis())}.${format.extension}"
        if (format == ExportFormat.PDF) {
            pdfLauncher.launch(filename)
        } else {
            csvLauncher.launch(filename)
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text("Vault, Profiles & Exports", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Client CRM, owner details, Tax/Bank/AML PDF & CSV dossiers, and single-file recovery",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isBusy) {
                item {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            // Profiles Section: Clients CRM & Information on Me
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VaultNavCard(
                        title = "Clients CRM",
                        subtitle = "${clients.size} profiles · KYC & Tax",
                        icon = Icons.Default.Groups,
                        onClick = { onChangeSubRoute(VaultSubRoute.CLIENTS) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("vault_clients_card")
                    )
                    VaultNavCard(
                        title = "Info on Me",
                        subtitle = owner.businessName.ifBlank { "Set business & Tax ID" },
                        icon = Icons.Default.Badge,
                        onClick = { onChangeSubRoute(VaultSubRoute.OWNER_INFO) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("vault_owner_card")
                    )
                }
            }

            // PDF / CSV Export System
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, ledgerColors.silverBorder, MaterialTheme.shapes.large)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Description, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Official PDF & CSV Export Dossiers", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Zero-permission save to Downloads, Drive, or Files",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TimePeriod.entries.forEach { p ->
                            val selected = p == exportPeriod
                            Box(
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.small)
                                    .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { exportPeriod = p }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    p.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    ExportPurpose.entries.forEach { purpose ->
                        val isAml = purpose == ExportPurpose.AML
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(if (isAml) ledgerColors.warningYellowBg else ledgerColors.silverCardMuted)
                                .border(
                                    1.dp,
                                    if (isAml) ledgerColors.warningYellow else ledgerColors.silverBorder,
                                    MaterialTheme.shapes.medium
                                )
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = when (purpose) {
                                        ExportPurpose.TAX -> Icons.Default.Description
                                        ExportPurpose.BANK -> Icons.Default.AccountBalance
                                        ExportPurpose.RECORD -> Icons.Default.Description
                                        ExportPurpose.AML -> Icons.Default.Security
                                    },
                                    contentDescription = null,
                                    tint = if (isAml) ledgerColors.onWarningYellowBg else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        purpose.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isAml) ledgerColors.onWarningYellowBg else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        purpose.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isAml) ledgerColors.onWarningYellowBg.copy(alpha = 0.85f)
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { launchExport(purpose, ExportFormat.PDF) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_pdf_${purpose.name}")
                                ) {
                                    Text("Export PDF", maxLines = 1, softWrap = false)
                                }
                                OutlinedButton(
                                    onClick = { launchExport(purpose, ExportFormat.CSV) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_csv_${purpose.name}")
                                ) {
                                    Text("Export CSV", maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
            }

            // Single-File JSON Full Backup & Import System
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, ledgerColors.silverBorder, MaterialTheme.shapes.large)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Single-File Backup & Import (.json)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Losslessly bundles your Owner Profile, ${clients.size} Clients, $catalogCount Catalog items, $formTemplateCount E-Cashier Forms, and ${transactions.size} Transactions into one portable file.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                backupExportLauncher.launch(
                                    "silverledger_backup_${formatIsoDate(System.currentTimeMillis())}.json"
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("backup_export_json_btn")
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export .json", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = {
                                backupImportLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("backup_import_json_btn")
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import .json", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }

    pendingBackupPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = onDismissBackupPreview,
            title = { Text("Import Single-File Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Business: ${preview.businessName}", fontWeight = FontWeight.SemiBold)
                    Text("Exported: ${formatDateTime(preview.exportedAt)}")
                    Text("• ${preview.transactionCount} Transactions")
                    Text("• ${preview.clientCount} Clients")
                    Text("• ${preview.catalogCount} Supply/Demand Items")
                    Text("• ${preview.formTemplateCount} E-Cashier Form Templates")
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .background(ledgerColors.warningYellowBg)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = ledgerColors.onWarningYellowBg, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "\"Replace All\" wipes current device data before restoring. \"Merge\" appends new entries safely.",
                            style = MaterialTheme.typography.labelMedium,
                            color = ledgerColors.onWarningYellowBg
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onConfirmImportBackup(preview, true) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text("Replace All", maxLines = 1, softWrap = false)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = onDismissBackupPreview,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text("Cancel", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = { onConfirmImportBackup(preview, false) },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("Merge", maxLines = 1, softWrap = false)
                    }
                }
            }
        )
    }
}

@Composable
private fun VaultNavCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ledgerColors = LocalLedgerColors.current
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, ledgerColors.silverBorder, MaterialTheme.shapes.large)
            .clickable { onClick() }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            subtitle,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
