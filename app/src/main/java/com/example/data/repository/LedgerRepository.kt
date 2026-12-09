package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.backup.BackupPreview
import com.example.data.backup.SilverLedgerBackupBundle
import com.example.data.backup.SingleFileBackupCodec
import com.example.data.backup.TransactionDto
import com.example.data.backup.TransactionLineItemDto
import com.example.data.backup.toDto
import com.example.data.backup.toEntity
import com.example.data.local.CashierFormTemplateEntity
import com.example.data.local.CatalogItemEntity
import com.example.data.local.ClientEntity
import com.example.data.local.OwnerProfileEntity
import com.example.data.local.SilverLedgerDatabase
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionLineItemEntity
import com.example.data.local.TransactionWithItems
import com.example.data.model.CatalogItemType
import com.example.data.model.KycStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

data class DraftLineItemInput(
    val catalogItemId: Long? = null,
    val itemName: String,
    val itemType: CatalogItemType = CatalogItemType.SERVICE,
    val quantity: Double = 1.0,
    val unitCost: Double = 0.0,
    val unitPrice: Double = 0.0
)

data class CommitEntryRequest(
    val type: TransactionType,
    val client: ClientEntity?,
    val paymentMethod: PaymentMethod,
    val status: PaymentStatus,
    val taxRatePercent: Double,
    val discountAmount: Double,
    val autoPutBackPercent: Double,
    val sourceOfFundsNote: String,
    val notes: String,
    val linkedTemplateTitle: String = "",
    val lineItems: List<DraftLineItemInput>,
    val customTimestamp: Long = System.currentTimeMillis()
)

data class CommitResult(
    val primaryTxId: Long,
    val referenceCode: String,
    val autoPutBackCreated: Boolean,
    val isAmlFlagged: Boolean
)

class LedgerRepository(private val db: SilverLedgerDatabase) {

    private val ownerDao = db.ownerProfileDao()
    private val clientDao = db.clientDao()
    private val catalogDao = db.catalogDao()
    private val templateDao = db.cashierFormTemplateDao()
    private val txDao = db.transactionDao()

    val ownerProfile: Flow<OwnerProfileEntity> = ownerDao.observeOwnerProfile().map {
        it ?: OwnerProfileEntity()
    }
    val clients: Flow<List<ClientEntity>> = clientDao.observeAllClients()
    val catalogItems: Flow<List<CatalogItemEntity>> = catalogDao.observeActiveCatalog()
    val formTemplates: Flow<List<CashierFormTemplateEntity>> = templateDao.observeTemplates()
    val transactionsWithItems: Flow<List<TransactionWithItems>> = txDao.observeAllTransactionsWithItems()

    suspend fun getOwnerProfileOnce(): OwnerProfileEntity {
        return ownerDao.getOwnerProfileOnce() ?: OwnerProfileEntity().also {
            ownerDao.upsertOwnerProfile(it)
        }
    }

    suspend fun saveOwnerProfile(profile: OwnerProfileEntity) {
        ownerDao.upsertOwnerProfile(profile.copy(id = 1, updatedAt = System.currentTimeMillis()))
    }

    suspend fun saveClient(client: ClientEntity): Long {
        return if (client.id == 0L) {
            clientDao.insertClient(client)
        } else {
            clientDao.updateClient(client)
            client.id
        }
    }

    suspend fun deleteClient(client: ClientEntity) {
        clientDao.deleteClient(client)
    }

    suspend fun saveCatalogItem(item: CatalogItemEntity): Long {
        return if (item.id == 0L) {
            catalogDao.insertCatalogItem(item)
        } else {
            catalogDao.updateCatalogItem(item)
            item.id
        }
    }

    suspend fun deleteCatalogItem(id: Long) {
        catalogDao.deleteCatalogItemById(id)
    }

    suspend fun restockCatalogItem(
        item: CatalogItemEntity,
        addedQuantity: Double,
        totalPurchaseCost: Double,
        paymentMethod: PaymentMethod,
        recordLedgerEntry: Boolean
    ) {
        db.withTransaction {
            catalogDao.adjustStock(item.id, addedQuantity)
            if (recordLedgerEntry && totalPurchaseCost > 0.0) {
                val owner = getOwnerProfileOnce()
                val ref = generateReferenceCode(TransactionType.SUPPLY_RESTOCK)
                val (flagged, reason) = evaluateAml(
                    totalAmount = totalPurchaseCost,
                    paymentMethod = paymentMethod,
                    client = null,
                    owner = owner
                )
                val txId = txDao.insertTransaction(
                    TransactionEntity(
                        referenceCode = ref,
                        timestamp = System.currentTimeMillis(),
                        type = TransactionType.SUPPLY_RESTOCK,
                        clientId = null,
                        clientNameSnapshot = "Supplier Restock",
                        paymentMethod = paymentMethod,
                        status = PaymentStatus.PAID,
                        subtotal = totalPurchaseCost,
                        taxAmount = 0.0,
                        discountAmount = 0.0,
                        totalAmount = totalPurchaseCost,
                        costBasis = totalPurchaseCost,
                        netProfitImpact = 0.0,
                        sourceOfFundsNote = "Operating working capital",
                        notes = "Restocked +${addedQuantity} ${item.unitLabel} of ${item.name}",
                        isAmlFlagged = flagged,
                        amlFlagReason = reason
                    )
                )
                txDao.insertLineItems(
                    listOf(
                        TransactionLineItemEntity(
                            transactionId = txId,
                            catalogItemId = item.id,
                            itemNameSnapshot = item.name,
                            itemTypeSnapshot = item.type,
                            quantity = addedQuantity,
                            unitCost = if (addedQuantity > 0.0) totalPurchaseCost / addedQuantity else 0.0,
                            unitPrice = item.unitPrice
                        )
                    )
                )
            }
        }
    }

    suspend fun saveFormTemplate(template: CashierFormTemplateEntity): Long {
        return templateDao.insertTemplate(template)
    }

    suspend fun deleteFormTemplate(id: Long) {
        templateDao.deleteTemplateById(id)
    }

    suspend fun getLatestTransactionForClient(clientId: Long): TransactionWithItems? {
        return txDao.getLatestTransactionForClient(clientId)
    }

    suspend fun updateTransactionStatus(tx: TransactionEntity, newStatus: PaymentStatus) {
        txDao.updateTransaction(tx.copy(status = newStatus))
    }

    suspend fun deleteTransaction(id: Long) {
        txDao.deleteTransactionById(id)
    }

    suspend fun commitCashierEntry(request: CommitEntryRequest): CommitResult {
        return db.withTransaction {
            val owner = getOwnerProfileOnce()
            val subtotal = request.lineItems.sumOf { it.quantity * it.unitPrice }
            val costBasis = request.lineItems.sumOf { it.quantity * it.unitCost }
            val safeDiscount = request.discountAmount.coerceIn(0.0, subtotal)
            val taxableBase = max(0.0, subtotal - safeDiscount)
            val taxAmount = if (request.type == TransactionType.SALE_INCOME && request.taxRatePercent > 0.0) {
                taxableBase * (request.taxRatePercent / 100.0)
            } else {
                0.0
            }
            val totalAmount = taxableBase + taxAmount

            val netProfitImpact = when (request.type) {
                TransactionType.SALE_INCOME -> taxableBase - costBasis
                TransactionType.LOSS -> -totalAmount
                TransactionType.OPERATING_EXPENSE -> -totalAmount
                TransactionType.PUT_BACK -> 0.0
                TransactionType.SUPPLY_RESTOCK -> 0.0
            }

            val (isAmlFlagged, amlReason) = evaluateAml(
                totalAmount = totalAmount,
                paymentMethod = request.paymentMethod,
                client = request.client,
                owner = owner
            )

            val refCode = generateReferenceCode(request.type)
            val txId = txDao.insertTransaction(
                TransactionEntity(
                    referenceCode = refCode,
                    timestamp = request.customTimestamp,
                    type = request.type,
                    clientId = request.client?.id,
                    clientNameSnapshot = request.client?.name ?: when (request.type) {
                        TransactionType.PUT_BACK -> "Internal Capital Reserve"
                        TransactionType.SUPPLY_RESTOCK -> "Supplier / Inventory"
                        TransactionType.OPERATING_EXPENSE -> "Operating Vendor"
                        TransactionType.LOSS -> "Shrinkage / Write-Off"
                        TransactionType.SALE_INCOME -> "Walk-In Client"
                    },
                    paymentMethod = request.paymentMethod,
                    status = request.status,
                    subtotal = subtotal,
                    taxAmount = taxAmount,
                    discountAmount = safeDiscount,
                    totalAmount = totalAmount,
                    costBasis = costBasis,
                    netProfitImpact = netProfitImpact,
                    sourceOfFundsNote = request.sourceOfFundsNote.trim(),
                    notes = request.notes.trim(),
                    isAmlFlagged = isAmlFlagged,
                    amlFlagReason = amlReason,
                    linkedTemplateTitle = request.linkedTemplateTitle
                )
            )

            val lineEntities = request.lineItems.map { line ->
                TransactionLineItemEntity(
                    transactionId = txId,
                    catalogItemId = line.catalogItemId,
                    itemNameSnapshot = line.itemName,
                    itemTypeSnapshot = line.itemType,
                    quantity = line.quantity,
                    unitCost = line.unitCost,
                    unitPrice = line.unitPrice
                )
            }
            if (lineEntities.isNotEmpty()) {
                txDao.insertLineItems(lineEntities)
            }

            // Adjust physical goods stock when linked to catalog items
            request.lineItems.forEach { line ->
                val catId = line.catalogItemId
                if (catId != null && line.itemType == CatalogItemType.GOODS) {
                    val stockDelta = when (request.type) {
                        TransactionType.SALE_INCOME, TransactionType.LOSS -> -line.quantity
                        TransactionType.SUPPLY_RESTOCK -> line.quantity
                        else -> 0.0
                    }
                    if (stockDelta != 0.0) {
                        catalogDao.adjustStock(catId, stockDelta)
                    }
                }
            }

            // Optional automatic Put-Back allocation from profitable sales
            var autoPutBackCreated = false
            if (
                request.type == TransactionType.SALE_INCOME &&
                request.autoPutBackPercent > 0.0 &&
                netProfitImpact > 0.0
            ) {
                val putBackAmount = netProfitImpact * (request.autoPutBackPercent / 100.0)
                if (putBackAmount > 0.0) {
                    val putBackRef = generateReferenceCode(TransactionType.PUT_BACK)
                    val putBackId = txDao.insertTransaction(
                        TransactionEntity(
                            referenceCode = putBackRef,
                            timestamp = request.customTimestamp + 1L,
                            type = TransactionType.PUT_BACK,
                            clientId = null,
                            clientNameSnapshot = "Reinvestment Reserve",
                            paymentMethod = request.paymentMethod,
                            status = PaymentStatus.PAID,
                            subtotal = putBackAmount,
                            taxAmount = 0.0,
                            discountAmount = 0.0,
                            totalAmount = putBackAmount,
                            costBasis = 0.0,
                            netProfitImpact = 0.0,
                            sourceOfFundsNote = "Auto-allocated ${request.autoPutBackPercent}% of profit from $refCode",
                            notes = "Automatic Put-Back rule (${request.linkedTemplateTitle.ifBlank { "Cashier" }})",
                            isAmlFlagged = false,
                            amlFlagReason = "",
                            linkedTemplateTitle = request.linkedTemplateTitle
                        )
                    )
                    txDao.insertLineItems(
                        listOf(
                            TransactionLineItemEntity(
                                transactionId = putBackId,
                                catalogItemId = null,
                                itemNameSnapshot = "Auto Put-Back (${request.autoPutBackPercent}% profit)",
                                itemTypeSnapshot = CatalogItemType.SERVICE,
                                quantity = 1.0,
                                unitCost = 0.0,
                                unitPrice = putBackAmount
                            )
                        )
                    )
                    autoPutBackCreated = true
                }
            }

            CommitResult(
                primaryTxId = txId,
                referenceCode = refCode,
                autoPutBackCreated = autoPutBackCreated,
                isAmlFlagged = isAmlFlagged
            )
        }
    }

    private fun evaluateAml(
        totalAmount: Double,
        paymentMethod: PaymentMethod,
        client: ClientEntity?,
        owner: OwnerProfileEntity
    ): Pair<Boolean, String> {
        val reasons = mutableListOf<String>()
        val threshold = max(100.0, owner.amlReviewThreshold)
        if (totalAmount >= threshold) {
            reasons.add("Amount meets/exceeds AML threshold (${owner.currencySymbol}${String.format(Locale.US, "%,.2f", threshold)})")
        }
        if (paymentMethod == PaymentMethod.CASH && totalAmount >= threshold * 0.5) {
            reasons.add("High-value cash settlement (>=50% AML threshold)")
        }
        if (client?.kycStatus == KycStatus.FLAGGED) {
            reasons.add("Client KYC status marked AML Flagged")
        }
        return (reasons.isNotEmpty()) to reasons.joinToString("; ")
    }

    private fun generateReferenceCode(type: TransactionType): String {
        val prefix = when (type) {
            TransactionType.SALE_INCOME -> "INV"
            TransactionType.PUT_BACK -> "PBK"
            TransactionType.LOSS -> "LOS"
            TransactionType.SUPPLY_RESTOCK -> "STK"
            TransactionType.OPERATING_EXPENSE -> "EXP"
        }
        val stamp = SimpleDateFormat("yyMMdd-HHmmss", Locale.US).format(Date())
        val suffix = (100..999).random()
        return "$prefix-$stamp-$suffix"
    }

    suspend fun exportBackupJson(): String {
        val owner = getOwnerProfileOnce()
        val clients = clientDao.getAllClientsOnce()
        val catalog = catalogDao.getAllCatalogOnce()
        val templates = templateDao.getAllTemplatesOnce()
        val txs = txDao.getAllTransactionsWithItemsOnce()

        val bundle = SilverLedgerBackupBundle(
            appIdentifier = "SilverLedgerPOS",
            schemaVersion = 1,
            exportedAt = System.currentTimeMillis(),
            ownerProfile = owner.toDto(),
            clients = clients.map { it.toDto() },
            catalogItems = catalog.map { it.toDto() },
            formTemplates = templates.map { it.toDto() },
            transactions = txs.map { pair ->
                val t = pair.transaction
                TransactionDto(
                    id = t.id,
                    referenceCode = t.referenceCode,
                    timestamp = t.timestamp,
                    type = t.type.name,
                    clientId = t.clientId,
                    clientNameSnapshot = t.clientNameSnapshot,
                    paymentMethod = t.paymentMethod.name,
                    status = t.status.name,
                    subtotal = t.subtotal,
                    taxAmount = t.taxAmount,
                    discountAmount = t.discountAmount,
                    totalAmount = t.totalAmount,
                    costBasis = t.costBasis,
                    netProfitImpact = t.netProfitImpact,
                    sourceOfFundsNote = t.sourceOfFundsNote,
                    notes = t.notes,
                    isAmlFlagged = t.isAmlFlagged,
                    amlFlagReason = t.amlFlagReason,
                    linkedTemplateTitle = t.linkedTemplateTitle,
                    items = pair.items.map { item ->
                        TransactionLineItemDto(
                            id = item.id,
                            transactionId = item.transactionId,
                            catalogItemId = item.catalogItemId,
                            itemNameSnapshot = item.itemNameSnapshot,
                            itemTypeSnapshot = item.itemTypeSnapshot.name,
                            quantity = item.quantity,
                            unitCost = item.unitCost,
                            unitPrice = item.unitPrice
                        )
                    }
                )
            }
        )
        return SingleFileBackupCodec.encodeBundle(bundle)
    }

    suspend fun importBackup(preview: BackupPreview, replaceExisting: Boolean): Int {
        val bundle = preview.bundle
        return db.withTransaction {
            if (replaceExisting) {
                txDao.clearAllLineItems()
                txDao.clearAllTransactions()
                templateDao.clearAllTemplates()
                catalogDao.clearAllCatalog()
                clientDao.clearAllClients()
                bundle.ownerProfile?.let { ownerDao.upsertOwnerProfile(it.toEntity()) }
            } else {
                val currentOwner = ownerDao.getOwnerProfileOnce()
                if (currentOwner == null || currentOwner.businessName.isBlank()) {
                    bundle.ownerProfile?.let { ownerDao.upsertOwnerProfile(it.toEntity()) }
                }
            }

            val clientIdMap = mutableMapOf<Long, Long>()
            bundle.clients.forEach { dto ->
                val newId = clientDao.insertClient(dto.toEntity(overrideId = if (replaceExisting) dto.id else 0L))
                clientIdMap[dto.id] = newId
            }

            val catalogIdMap = mutableMapOf<Long, Long>()
            bundle.catalogItems.forEach { dto ->
                val newId = catalogDao.insertCatalogItem(dto.toEntity(overrideId = if (replaceExisting) dto.id else 0L))
                catalogIdMap[dto.id] = newId
            }

            bundle.formTemplates.forEach { dto ->
                val mappedClient = dto.defaultClientId?.let { clientIdMap[it] ?: it }
                val remappedLineItems = SingleFileBackupCodec.decodeTemplateLineItems(dto.lineItemsJson)
                    .map { item ->
                        item.copy(catalogItemId = item.catalogItemId?.let { catalogIdMap[it] ?: it })
                    }
                templateDao.insertTemplate(
                    dto.toEntity(
                        overrideId = if (replaceExisting) dto.id else 0L,
                        mappedClientId = mappedClient
                    ).copy(
                        lineItemsJson = SingleFileBackupCodec.encodeTemplateLineItems(remappedLineItems)
                    )
                )
            }

            val existingRefs = if (replaceExisting) {
                emptySet()
            } else {
                txDao.getAllTransactionsWithItemsOnce().map { it.transaction.referenceCode }.toSet()
            }

            var importedTxCount = 0
            bundle.transactions.forEach { dto ->
                if (!replaceExisting && existingRefs.contains(dto.referenceCode)) {
                    return@forEach
                }
                val mappedClient = dto.clientId?.let { clientIdMap[it] ?: it }
                val newTxId = txDao.insertTransaction(
                    TransactionEntity(
                        id = if (replaceExisting) dto.id else 0L,
                        referenceCode = dto.referenceCode,
                        timestamp = dto.timestamp,
                        type = runCatching { TransactionType.valueOf(dto.type) }.getOrDefault(TransactionType.SALE_INCOME),
                        clientId = mappedClient,
                        clientNameSnapshot = dto.clientNameSnapshot,
                        paymentMethod = runCatching { PaymentMethod.valueOf(dto.paymentMethod) }.getOrDefault(PaymentMethod.CASH),
                        status = runCatching { PaymentStatus.valueOf(dto.status) }.getOrDefault(PaymentStatus.PAID),
                        subtotal = dto.subtotal,
                        taxAmount = dto.taxAmount,
                        discountAmount = dto.discountAmount,
                        totalAmount = dto.totalAmount,
                        costBasis = dto.costBasis,
                        netProfitImpact = dto.netProfitImpact,
                        sourceOfFundsNote = dto.sourceOfFundsNote,
                        notes = dto.notes,
                        isAmlFlagged = dto.isAmlFlagged,
                        amlFlagReason = dto.amlFlagReason,
                        linkedTemplateTitle = dto.linkedTemplateTitle
                    )
                )
                val lineItems = dto.items.map { itemDto ->
                    TransactionLineItemEntity(
                        id = if (replaceExisting) itemDto.id else 0L,
                        transactionId = newTxId,
                        catalogItemId = itemDto.catalogItemId?.let { catalogIdMap[it] ?: it },
                        itemNameSnapshot = itemDto.itemNameSnapshot,
                        itemTypeSnapshot = runCatching { CatalogItemType.valueOf(itemDto.itemTypeSnapshot) }.getOrDefault(CatalogItemType.SERVICE),
                        quantity = itemDto.quantity,
                        unitCost = itemDto.unitCost,
                        unitPrice = itemDto.unitPrice
                    )
                }
                if (lineItems.isNotEmpty()) {
                    txDao.insertLineItems(lineItems)
                }
                importedTxCount++
            }
            importedTxCount
        }
    }
}
