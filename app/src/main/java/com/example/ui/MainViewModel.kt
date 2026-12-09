package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.backup.BackupPreview
import com.example.data.backup.SingleFileBackupCodec
import com.example.data.backup.TemplateLineItemDto
import com.example.data.local.CashierFormTemplateEntity
import com.example.data.local.CatalogItemEntity
import com.example.data.local.ClientEntity
import com.example.data.local.OwnerProfileEntity
import com.example.data.local.SilverLedgerDatabase
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionWithItems
import com.example.data.model.CatalogItemType
import com.example.data.model.ExportFormat
import com.example.data.model.ExportPurpose
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.TimePeriod
import com.example.data.model.TransactionType
import com.example.data.repository.CommitEntryRequest
import com.example.data.repository.DraftLineItemInput
import com.example.data.repository.LedgerRepository
import com.example.export.DocumentExportEngine
import com.example.export.ExportInput
import com.example.util.formatDateShort
import com.example.util.formatMonthBucket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

data class ChartPeriodBucket(
    val label: String,
    val revenue: Double,
    val putBack: Double,
    val lossAndExpense: Double,
    val netBalanceCumulative: Double
)

data class SupplyDemandStat(
    val item: CatalogItemEntity,
    val demandUnits: Double,
    val demandRevenue: Double,
    val isLowStock: Boolean
)

data class DashboardMetrics(
    val grossRevenue: Double = 0.0,
    val netProfit: Double = 0.0,
    val totalPutBack: Double = 0.0,
    val totalLoss: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val totalRestockSpend: Double = 0.0,
    val netCashPosition: Double = 0.0,
    val lowStockCount: Int = 0,
    val amlFlaggedCount: Int = 0,
    val overdueCount: Int = 0,
    val chartBuckets: List<ChartPeriodBucket> = emptyList(),
    val supplyDemandStats: List<SupplyDemandStat> = emptyList(),
    val allocationProfitKept: Double = 0.0,
    val allocationPutBack: Double = 0.0,
    val allocationCosts: Double = 0.0,
    val allocationLoss: Double = 0.0
)

data class CashierDraftState(
    val entryType: TransactionType = TransactionType.SALE_INCOME,
    val selectedClientId: Long? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.BANK_TRANSFER,
    val paymentStatus: PaymentStatus = PaymentStatus.PAID,
    val taxRatePercent: String = "0",
    val discountAmount: String = "0",
    val autoPutBackPercent: String = "0",
    val sourceOfFundsNote: String = "",
    val notes: String = "",
    val appliedTemplateTitle: String = "",
    val lineItems: List<DraftLineItemInput> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val db = SilverLedgerDatabase.getInstance(application)
    private val repository = LedgerRepository(db)

    val ownerProfile: StateFlow<OwnerProfileEntity> = repository.ownerProfile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OwnerProfileEntity())

    val clients: StateFlow<List<ClientEntity>> = repository.clients
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val catalogItems: StateFlow<List<CatalogItemEntity>> = repository.catalogItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val formTemplates: StateFlow<List<CashierFormTemplateEntity>> = repository.formTemplates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactions: StateFlow<List<TransactionWithItems>> = repository.transactionsWithItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedPeriod = MutableStateFlow(TimePeriod.DAY_30)
    val selectedPeriod: StateFlow<TimePeriod> = _selectedPeriod.asStateFlow()

    private val _cashierDraft = MutableStateFlow(CashierDraftState())
    val cashierDraft: StateFlow<CashierDraftState> = _cashierDraft.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _pendingBackupPreview = MutableStateFlow<BackupPreview?>(null)
    val pendingBackupPreview: StateFlow<BackupPreview?> = _pendingBackupPreview.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        transactions,
        catalogItems,
        _selectedPeriod
    ) { allTxs, catalog, period ->
        computeDashboardMetrics(allTxs, catalog, period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardMetrics())

    init {
        viewModelScope.launch {
            val owner = repository.getOwnerProfileOnce()
            if (owner.defaultTaxRatePercent > 0.0) {
                _cashierDraft.update {
                    if (it.taxRatePercent == "0") {
                        it.copy(taxRatePercent = formatPlainNumber(owner.defaultTaxRatePercent))
                    } else it
                }
            }
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun setPeriod(period: TimePeriod) {
        _selectedPeriod.value = period
    }

    // --- Owner Profile ("Information on Me") ---
    fun saveOwnerProfile(profile: OwnerProfileEntity) {
        viewModelScope.launch {
            repository.saveOwnerProfile(profile)
            _statusBanner.value = "Owner business profile saved."
        }
    }

    // --- Clients CRM ---
    fun saveClient(client: ClientEntity) {
        viewModelScope.launch {
            repository.saveClient(client)
            _statusBanner.value = "Client \"${client.name}\" saved."
        }
    }

    fun deleteClient(client: ClientEntity) {
        viewModelScope.launch {
            repository.deleteClient(client)
            _statusBanner.value = "Client removed."
        }
    }

    // --- Supply & Demand Catalog ---
    fun saveCatalogItem(item: CatalogItemEntity) {
        viewModelScope.launch {
            repository.saveCatalogItem(item)
            _statusBanner.value = "Catalog item \"${item.name}\" saved."
        }
    }

    fun deleteCatalogItem(id: Long) {
        viewModelScope.launch {
            repository.deleteCatalogItem(id)
            _statusBanner.value = "Catalog item removed."
        }
    }

    fun restockItem(
        item: CatalogItemEntity,
        addedQty: Double,
        totalPurchaseCost: Double,
        paymentMethod: PaymentMethod,
        recordLedgerEntry: Boolean
    ) {
        viewModelScope.launch {
            repository.restockCatalogItem(
                item = item,
                addedQuantity = addedQty,
                totalPurchaseCost = totalPurchaseCost,
                paymentMethod = paymentMethod,
                recordLedgerEntry = recordLedgerEntry
            )
            _statusBanner.value = "Restocked +${addedQty} ${item.unitLabel} of ${item.name}."
        }
    }

    // --- E-Cashier Draft & Auto-Fill Form Templates ---
    fun updateDraft(transform: (CashierDraftState) -> CashierDraftState) {
        _cashierDraft.update(transform)
    }

    fun addLineItemToDraft(item: DraftLineItemInput) {
        _cashierDraft.update { current ->
            val existingIdx = current.lineItems.indexOfFirst {
                it.catalogItemId != null && it.catalogItemId == item.catalogItemId &&
                    it.unitPrice == item.unitPrice
            }
            val updatedList = if (existingIdx >= 0) {
                current.lineItems.toMutableList().apply {
                    val prev = this[existingIdx]
                    this[existingIdx] = prev.copy(quantity = prev.quantity + item.quantity)
                }
            } else {
                current.lineItems + item
            }
            current.copy(lineItems = updatedList)
        }
    }

    fun updateLineItemAt(index: Int, updated: DraftLineItemInput) {
        _cashierDraft.update { current ->
            val list = current.lineItems.toMutableList()
            if (index in list.indices) {
                list[index] = updated
            }
            current.copy(lineItems = list)
        }
    }

    fun removeLineItemAt(index: Int) {
        _cashierDraft.update { current ->
            val list = current.lineItems.toMutableList()
            if (index in list.indices) {
                list.removeAt(index)
            }
            current.copy(lineItems = list)
        }
    }

    fun resetCashierDraft() {
        val defaultTax = ownerProfile.value.defaultTaxRatePercent
        _cashierDraft.value = CashierDraftState(
            taxRatePercent = formatPlainNumber(defaultTax)
        )
    }

    fun applyFormTemplate(template: CashierFormTemplateEntity) {
        val decodedItems = SingleFileBackupCodec.decodeTemplateLineItems(template.lineItemsJson)
            .map { dto ->
                DraftLineItemInput(
                    catalogItemId = dto.catalogItemId,
                    itemName = dto.itemName,
                    itemType = runCatching { CatalogItemType.valueOf(dto.itemType) }
                        .getOrDefault(CatalogItemType.SERVICE),
                    quantity = dto.quantity,
                    unitCost = dto.unitCost,
                    unitPrice = dto.unitPrice
                )
            }
        _cashierDraft.value = CashierDraftState(
            entryType = template.entryType,
            selectedClientId = template.defaultClientId,
            paymentMethod = template.defaultPaymentMethod,
            paymentStatus = template.defaultStatus,
            taxRatePercent = formatPlainNumber(template.defaultTaxRatePercent),
            discountAmount = formatPlainNumber(template.defaultDiscountAmount),
            autoPutBackPercent = formatPlainNumber(template.autoPutBackPercent),
            sourceOfFundsNote = template.defaultAmlNote,
            notes = template.defaultNotes,
            appliedTemplateTitle = template.title,
            lineItems = decodedItems
        )
        _statusBanner.value = "Auto-filled cashier from form \"${template.title}\"."
    }

    fun quickExecuteTemplate(template: CashierFormTemplateEntity) {
        applyFormTemplate(template)
        commitCashierDraft()
    }

    fun autoFillFromClientLastOrder(client: ClientEntity) {
        viewModelScope.launch {
            val latest = repository.getLatestTransactionForClient(client.id)
            if (latest == null) {
                _cashierDraft.update { it.copy(selectedClientId = client.id) }
                _statusBanner.value = "Selected ${client.name} (no prior orders to auto-fill yet)."
                return@launch
            }
            val tx = latest.transaction
            val mappedItems = latest.items.map { item ->
                DraftLineItemInput(
                    catalogItemId = item.catalogItemId,
                    itemName = item.itemNameSnapshot,
                    itemType = item.itemTypeSnapshot,
                    quantity = item.quantity,
                    unitCost = item.unitCost,
                    unitPrice = item.unitPrice
                )
            }
            _cashierDraft.update {
                it.copy(
                    entryType = tx.type,
                    selectedClientId = client.id,
                    paymentMethod = tx.paymentMethod,
                    paymentStatus = PaymentStatus.PAID,
                    discountAmount = formatPlainNumber(tx.discountAmount),
                    sourceOfFundsNote = tx.sourceOfFundsNote,
                    notes = tx.notes,
                    appliedTemplateTitle = "Last order (${tx.referenceCode})",
                    lineItems = mappedItems
                )
            }
            _statusBanner.value = "Auto-filled from ${client.name}'s last order (${tx.referenceCode})."
        }
    }

    fun saveFormTemplate(
        id: Long = 0L,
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
    ) {
        viewModelScope.launch {
            val encodedItems = SingleFileBackupCodec.encodeTemplateLineItems(
                lineItems.map {
                    TemplateLineItemDto(
                        catalogItemId = it.catalogItemId,
                        itemName = it.itemName,
                        itemType = it.itemType.name,
                        quantity = it.quantity,
                        unitCost = it.unitCost,
                        unitPrice = it.unitPrice
                    )
                }
            )
            repository.saveFormTemplate(
                CashierFormTemplateEntity(
                    id = id,
                    title = title.trim(),
                    badgeLabel = badgeLabel.trim().ifBlank { "FORM" }.uppercase(Locale.US),
                    entryType = entryType,
                    defaultClientId = defaultClientId,
                    defaultPaymentMethod = paymentMethod,
                    defaultStatus = status,
                    defaultTaxRatePercent = taxRatePercent,
                    defaultDiscountAmount = discountAmount,
                    autoPutBackPercent = autoPutBackPercent.coerceIn(0.0, 100.0),
                    defaultAmlNote = amlNote.trim(),
                    defaultNotes = notes.trim(),
                    lineItemsJson = encodedItems
                )
            )
            _statusBanner.value = "E-Cashier form \"$title\" saved."
        }
    }

    fun deleteFormTemplate(id: Long) {
        viewModelScope.launch {
            repository.deleteFormTemplate(id)
            _statusBanner.value = "E-Cashier form deleted."
        }
    }

    fun commitCashierDraft() {
        val draft = _cashierDraft.value
        if (draft.lineItems.isEmpty()) {
            _statusBanner.value = "Add at least one line item or amount before committing."
            return
        }
        viewModelScope.launch {
            val client = draft.selectedClientId?.let { cid -> clients.value.find { it.id == cid } }
            val result = repository.commitCashierEntry(
                CommitEntryRequest(
                    type = draft.entryType,
                    client = client,
                    paymentMethod = draft.paymentMethod,
                    status = draft.paymentStatus,
                    taxRatePercent = draft.taxRatePercent.toDoubleOrNull() ?: 0.0,
                    discountAmount = draft.discountAmount.toDoubleOrNull() ?: 0.0,
                    autoPutBackPercent = draft.autoPutBackPercent.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0,
                    sourceOfFundsNote = draft.sourceOfFundsNote,
                    notes = draft.notes,
                    linkedTemplateTitle = draft.appliedTemplateTitle,
                    lineItems = draft.lineItems
                )
            )
            resetCashierDraft()
            _statusBanner.value = buildString {
                append("Recorded ${result.referenceCode}")
                if (result.autoPutBackCreated) append(" + Auto Put-Back")
                if (result.isAmlFlagged) append(" [AML Flagged]")
            }
        }
    }

    // --- Timeline Actions ---
    fun toggleTransactionPaidStatus(tx: TransactionEntity) {
        val next = when (tx.status) {
            PaymentStatus.PAID -> PaymentStatus.PENDING
            PaymentStatus.PENDING -> PaymentStatus.PAID
            PaymentStatus.OVERDUE -> PaymentStatus.PAID
        }
        viewModelScope.launch {
            repository.updateTransactionStatus(tx, next)
            _statusBanner.value = "${tx.referenceCode} marked ${next.label}."
        }
    }

    fun markTransactionOverdue(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.updateTransactionStatus(tx, PaymentStatus.OVERDUE)
            _statusBanner.value = "${tx.referenceCode} marked Overdue."
        }
    }

    fun deleteTransaction(id: Long) {
        viewModelScope.launch {
            repository.deleteTransaction(id)
            _statusBanner.value = "Ledger entry deleted."
        }
    }

    // --- PDF & CSV Export ---
    fun exportReportToUri(
        uri: Uri,
        purpose: ExportPurpose,
        format: ExportFormat,
        period: TimePeriod
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val filteredTxs = filterByPeriod(transactions.value, period)
                    val periodLabel = when (period) {
                        TimePeriod.ALL -> "All Recorded History"
                        else -> {
                            val days = period.days ?: 30
                            val start = System.currentTimeMillis() - days * 86_400_000L
                            "${formatDateShort(start)} - ${formatDateShort(System.currentTimeMillis())} (${period.label})"
                        }
                    }
                    val input = ExportInput(
                        purpose = purpose,
                        owner = ownerProfile.value,
                        clients = clients.value,
                        catalog = catalogItems.value,
                        transactions = filteredTxs,
                        periodLabel = periodLabel
                    )
                    val resolver = getApplication<Application>().contentResolver
                    resolver.openOutputStream(uri)?.use { stream ->
                        when (format) {
                            ExportFormat.PDF -> DocumentExportEngine.writePdf(input, stream)
                            ExportFormat.CSV -> DocumentExportEngine.writeCsv(input, stream)
                        }
                    } ?: throw IllegalStateException("Unable to open output stream for selected file.")
                }
            }
            _isBusy.value = false
            _statusBanner.value = result.fold(
                onSuccess = { "${purpose.title} (${format.name}) exported successfully." },
                onFailure = { "Export failed: ${it.localizedMessage ?: "Unknown error"}" }
            )
        }
    }

    // --- Single-File JSON Backup & Import ---
    fun exportSingleFileBackupToUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val json = repository.exportBackupJson()
                    val resolver = getApplication<Application>().contentResolver
                    resolver.openOutputStream(uri)?.use { stream ->
                        stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                            writer.write(json)
                        }
                    } ?: throw IllegalStateException("Unable to write backup file.")
                }
            }
            _isBusy.value = false
            _statusBanner.value = result.fold(
                onSuccess = { "Single-file JSON backup exported successfully." },
                onFailure = { "Backup export failed: ${it.localizedMessage ?: "Unknown error"}" }
            )
        }
    }

    fun inspectBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val resolver = getApplication<Application>().contentResolver
                    val content = resolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    } ?: throw IllegalStateException("Unable to read selected file.")
                    SingleFileBackupCodec.decodeAndPreview(content).getOrThrow()
                }
            }
            _isBusy.value = false
            result.fold(
                onSuccess = { _pendingBackupPreview.value = it },
                onFailure = { _statusBanner.value = "Invalid backup file: ${it.localizedMessage}" }
            )
        }
    }

    fun dismissBackupPreview() {
        _pendingBackupPreview.value = null
    }

    fun confirmImportBackup(preview: BackupPreview, replaceExisting: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            _pendingBackupPreview.value = null
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    repository.importBackup(preview, replaceExisting)
                }
            }
            _isBusy.value = false
            _statusBanner.value = result.fold(
                onSuccess = { importedCount ->
                    val mode = if (replaceExisting) "restored" else "merged"
                    "Backup $mode: $importedCount transactions, ${preview.clientCount} clients, ${preview.formTemplateCount} forms."
                },
                onFailure = { "Import failed: ${it.localizedMessage ?: "Unknown error"}" }
            )
        }
    }

    private fun filterByPeriod(
        allTxs: List<TransactionWithItems>,
        period: TimePeriod
    ): List<TransactionWithItems> {
        val days = period.days ?: return allTxs
        val cutoff = System.currentTimeMillis() - days * 86_400_000L
        return allTxs.filter { it.transaction.timestamp >= cutoff }
    }

    private fun computeDashboardMetrics(
        allTxs: List<TransactionWithItems>,
        catalog: List<CatalogItemEntity>,
        period: TimePeriod
    ): DashboardMetrics {
        val filtered = filterByPeriod(allTxs, period).sortedBy { it.transaction.timestamp }
        val sales = filtered.filter { it.transaction.type == TransactionType.SALE_INCOME }
        val putBacks = filtered.filter { it.transaction.type == TransactionType.PUT_BACK }
        val losses = filtered.filter { it.transaction.type == TransactionType.LOSS }
        val expenses = filtered.filter { it.transaction.type == TransactionType.OPERATING_EXPENSE }
        val restocks = filtered.filter { it.transaction.type == TransactionType.SUPPLY_RESTOCK }

        val grossRevenue = sales.sumOf { it.transaction.subtotal - it.transaction.discountAmount }
        val cogs = sales.sumOf { it.transaction.costBasis }
        val netProfit = filtered.sumOf { it.transaction.netProfitImpact }
        val totalPutBack = putBacks.sumOf { it.transaction.totalAmount }
        val totalLoss = losses.sumOf { it.transaction.totalAmount }
        val totalExpenses = expenses.sumOf { it.transaction.totalAmount }
        val totalRestockSpend = restocks.sumOf { it.transaction.totalAmount }

        val paidInflows = sales.filter { it.transaction.status == PaymentStatus.PAID }.sumOf { it.transaction.totalAmount }
        val cashOutflows = totalExpenses + totalRestockSpend + totalLoss
        val netCashPosition = paidInflows - cashOutflows

        val lowStockCount = catalog.count {
            it.type == CatalogItemType.GOODS && it.currentStock <= it.minStockThreshold
        }
        val amlFlaggedCount = filtered.count { it.transaction.isAmlFlagged }
        val overdueCount = allTxs.count { it.transaction.status == PaymentStatus.OVERDUE }

        // Build chronological buckets for Charts
        val bucketFormatter = when (period) {
            TimePeriod.DAY_7, TimePeriod.DAY_30 -> SimpleDateFormat("MM/dd", Locale.US)
            TimePeriod.DAY_90 -> SimpleDateFormat("MMM dd", Locale.US)
            TimePeriod.YEAR_1, TimePeriod.ALL -> SimpleDateFormat("MMM yy", Locale.US)
        }
        val grouped = filtered.groupBy {
            if (period == TimePeriod.YEAR_1 || period == TimePeriod.ALL) {
                formatMonthBucket(it.transaction.timestamp)
            } else {
                bucketFormatter.format(Date(it.transaction.timestamp))
            }
        }
        var runningBalance = 0.0
        val buckets = grouped.entries.toList().takeLast(12).map { (label, list) ->
            val rev = list.filter { it.transaction.type == TransactionType.SALE_INCOME }
                .sumOf { it.transaction.totalAmount }
            val pb = list.filter { it.transaction.type == TransactionType.PUT_BACK }
                .sumOf { it.transaction.totalAmount }
            val lossExp = list.filter {
                it.transaction.type == TransactionType.LOSS ||
                    it.transaction.type == TransactionType.OPERATING_EXPENSE ||
                    it.transaction.type == TransactionType.SUPPLY_RESTOCK
            }.sumOf { it.transaction.totalAmount }
            runningBalance += (rev - lossExp)
            ChartPeriodBucket(
                label = label,
                revenue = rev,
                putBack = pb,
                lossAndExpense = lossExp,
                netBalanceCumulative = runningBalance
            )
        }

        // Supply vs Demand per catalog item
        val demandQtyMap = mutableMapOf<Long, Double>()
        val demandRevMap = mutableMapOf<Long, Double>()
        sales.forEach { txPair ->
            txPair.items.forEach { line ->
                val cid = line.catalogItemId
                if (cid != null) {
                    demandQtyMap[cid] = (demandQtyMap[cid] ?: 0.0) + line.quantity
                    demandRevMap[cid] = (demandRevMap[cid] ?: 0.0) + (line.quantity * line.unitPrice)
                }
            }
        }
        val supplyDemandStats = catalog.map { item ->
            SupplyDemandStat(
                item = item,
                demandUnits = demandQtyMap[item.id] ?: 0.0,
                demandRevenue = demandRevMap[item.id] ?: 0.0,
                isLowStock = item.type == CatalogItemType.GOODS && item.currentStock <= item.minStockThreshold
            )
        }.sortedByDescending { it.demandUnits }

        val profitKept = max(0.0, netProfit - totalPutBack)
        return DashboardMetrics(
            grossRevenue = grossRevenue,
            netProfit = netProfit,
            totalPutBack = totalPutBack,
            totalLoss = totalLoss,
            totalExpenses = totalExpenses,
            totalRestockSpend = totalRestockSpend,
            netCashPosition = netCashPosition,
            lowStockCount = lowStockCount,
            amlFlaggedCount = amlFlaggedCount,
            overdueCount = overdueCount,
            chartBuckets = buckets,
            supplyDemandStats = supplyDemandStats,
            allocationProfitKept = profitKept,
            allocationPutBack = totalPutBack,
            allocationCosts = cogs + totalExpenses + totalRestockSpend,
            allocationLoss = totalLoss
        )
    }

    private fun formatPlainNumber(value: Double): String {
        return if (value % 1.0 == 0.0) value.toLong().toString()
        else String.format(Locale.US, "%.2f", value)
    }
}
