package com.example.data.backup

import com.example.data.local.CatalogItemEntity
import com.example.data.local.CashierFormTemplateEntity
import com.example.data.local.ClientEntity
import com.example.data.local.OwnerProfileEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionLineItemEntity
import com.example.data.model.CatalogItemType
import com.example.data.model.ClientCategory
import com.example.data.model.KycStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.TransactionType
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class TemplateLineItemDto(
    val catalogItemId: Long? = null,
    val itemName: String,
    val itemType: String = CatalogItemType.SERVICE.name,
    val quantity: Double = 1.0,
    val unitCost: Double = 0.0,
    val unitPrice: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class OwnerProfileDto(
    val businessName: String = "",
    val ownerName: String = "",
    val legalEntityType: String = "",
    val taxId: String = "",
    val address: String = "",
    val phone: String = "",
    val email: String = "",
    val bankName: String = "",
    val bankAccountNumber: String = "",
    val currencySymbol: String = "$",
    val currencyCode: String = "USD",
    val defaultTaxRatePercent: Double = 0.0,
    val amlReviewThreshold: Double = 10000.0,
    val signatoryNote: String = "",
    val updatedAt: Long = 0L
)

@JsonClass(generateAdapter = true)
data class ClientDto(
    val id: Long,
    val name: String,
    val companyName: String = "",
    val category: String = ClientCategory.INDIVIDUAL.name,
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val taxId: String = "",
    val kycStatus: String = KycStatus.PENDING.name,
    val notes: String = "",
    val createdAt: Long = 0L
)

@JsonClass(generateAdapter = true)
data class CatalogItemDto(
    val id: Long,
    val sku: String = "",
    val name: String,
    val type: String = CatalogItemType.SERVICE.name,
    val unitLabel: String = "unit",
    val unitCost: Double = 0.0,
    val unitPrice: Double = 0.0,
    val currentStock: Double = 0.0,
    val minStockThreshold: Double = 5.0,
    val description: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = 0L
)

@JsonClass(generateAdapter = true)
data class CashierFormTemplateDto(
    val id: Long,
    val title: String,
    val badgeLabel: String = "FORM",
    val entryType: String = TransactionType.SALE_INCOME.name,
    val defaultClientId: Long? = null,
    val defaultPaymentMethod: String = PaymentMethod.BANK_TRANSFER.name,
    val defaultStatus: String = PaymentStatus.PAID.name,
    val defaultTaxRatePercent: Double = 0.0,
    val defaultDiscountAmount: Double = 0.0,
    val autoPutBackPercent: Double = 0.0,
    val defaultAmlNote: String = "",
    val defaultNotes: String = "",
    val lineItemsJson: String = "[]",
    val createdAt: Long = 0L
)

@JsonClass(generateAdapter = true)
data class TransactionLineItemDto(
    val id: Long,
    val transactionId: Long,
    val catalogItemId: Long? = null,
    val itemNameSnapshot: String,
    val itemTypeSnapshot: String = CatalogItemType.SERVICE.name,
    val quantity: Double = 1.0,
    val unitCost: Double = 0.0,
    val unitPrice: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class TransactionDto(
    val id: Long,
    val referenceCode: String,
    val timestamp: Long,
    val type: String,
    val clientId: Long? = null,
    val clientNameSnapshot: String = "",
    val paymentMethod: String = PaymentMethod.CASH.name,
    val status: String = PaymentStatus.PAID.name,
    val subtotal: Double = 0.0,
    val taxAmount: Double = 0.0,
    val discountAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val costBasis: Double = 0.0,
    val netProfitImpact: Double = 0.0,
    val sourceOfFundsNote: String = "",
    val notes: String = "",
    val isAmlFlagged: Boolean = false,
    val amlFlagReason: String = "",
    val linkedTemplateTitle: String = "",
    val items: List<TransactionLineItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SilverLedgerBackupBundle(
    val appIdentifier: String = "SilverLedgerPOS",
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val ownerProfile: OwnerProfileDto? = null,
    val clients: List<ClientDto> = emptyList(),
    val catalogItems: List<CatalogItemDto> = emptyList(),
    val formTemplates: List<CashierFormTemplateDto> = emptyList(),
    val transactions: List<TransactionDto> = emptyList()
)

data class BackupPreview(
    val bundle: SilverLedgerBackupBundle,
    val businessName: String,
    val exportedAt: Long,
    val clientCount: Int,
    val catalogCount: Int,
    val formTemplateCount: Int,
    val transactionCount: Int
)

fun OwnerProfileEntity.toDto() = OwnerProfileDto(
    businessName = businessName,
    ownerName = ownerName,
    legalEntityType = legalEntityType,
    taxId = taxId,
    address = address,
    phone = phone,
    email = email,
    bankName = bankName,
    bankAccountNumber = bankAccountNumber,
    currencySymbol = currencySymbol,
    currencyCode = currencyCode,
    defaultTaxRatePercent = defaultTaxRatePercent,
    amlReviewThreshold = amlReviewThreshold,
    signatoryNote = signatoryNote,
    updatedAt = updatedAt
)

fun OwnerProfileDto.toEntity() = OwnerProfileEntity(
    id = 1,
    businessName = businessName,
    ownerName = ownerName,
    legalEntityType = legalEntityType.ifBlank { "Sole Proprietor / Independent" },
    taxId = taxId,
    address = address,
    phone = phone,
    email = email,
    bankName = bankName,
    bankAccountNumber = bankAccountNumber,
    currencySymbol = currencySymbol.ifBlank { "$" },
    currencyCode = currencyCode.ifBlank { "USD" },
    defaultTaxRatePercent = defaultTaxRatePercent,
    amlReviewThreshold = amlReviewThreshold,
    signatoryNote = signatoryNote,
    updatedAt = updatedAt
)

fun ClientEntity.toDto() = ClientDto(
    id = id,
    name = name,
    companyName = companyName,
    category = category.name,
    phone = phone,
    email = email,
    address = address,
    taxId = taxId,
    kycStatus = kycStatus.name,
    notes = notes,
    createdAt = createdAt
)

fun ClientDto.toEntity(overrideId: Long = id) = ClientEntity(
    id = overrideId,
    name = name,
    companyName = companyName,
    category = runCatching { ClientCategory.valueOf(category) }.getOrDefault(ClientCategory.INDIVIDUAL),
    phone = phone,
    email = email,
    address = address,
    taxId = taxId,
    kycStatus = runCatching { KycStatus.valueOf(kycStatus) }.getOrDefault(KycStatus.PENDING),
    notes = notes,
    createdAt = createdAt
)

fun CatalogItemEntity.toDto() = CatalogItemDto(
    id = id,
    sku = sku,
    name = name,
    type = type.name,
    unitLabel = unitLabel,
    unitCost = unitCost,
    unitPrice = unitPrice,
    currentStock = currentStock,
    minStockThreshold = minStockThreshold,
    description = description,
    isActive = isActive,
    createdAt = createdAt
)

fun CatalogItemDto.toEntity(overrideId: Long = id) = CatalogItemEntity(
    id = overrideId,
    sku = sku,
    name = name,
    type = runCatching { CatalogItemType.valueOf(type) }.getOrDefault(CatalogItemType.SERVICE),
    unitLabel = unitLabel,
    unitCost = unitCost,
    unitPrice = unitPrice,
    currentStock = currentStock,
    minStockThreshold = minStockThreshold,
    description = description,
    isActive = isActive,
    createdAt = createdAt
)

fun CashierFormTemplateEntity.toDto() = CashierFormTemplateDto(
    id = id,
    title = title,
    badgeLabel = badgeLabel,
    entryType = entryType.name,
    defaultClientId = defaultClientId,
    defaultPaymentMethod = defaultPaymentMethod.name,
    defaultStatus = defaultStatus.name,
    defaultTaxRatePercent = defaultTaxRatePercent,
    defaultDiscountAmount = defaultDiscountAmount,
    autoPutBackPercent = autoPutBackPercent,
    defaultAmlNote = defaultAmlNote,
    defaultNotes = defaultNotes,
    lineItemsJson = lineItemsJson,
    createdAt = createdAt
)

fun CashierFormTemplateDto.toEntity(overrideId: Long = id, mappedClientId: Long? = defaultClientId) =
    CashierFormTemplateEntity(
        id = overrideId,
        title = title,
        badgeLabel = badgeLabel,
        entryType = runCatching { TransactionType.valueOf(entryType) }.getOrDefault(TransactionType.SALE_INCOME),
        defaultClientId = mappedClientId,
        defaultPaymentMethod = runCatching { PaymentMethod.valueOf(defaultPaymentMethod) }.getOrDefault(PaymentMethod.BANK_TRANSFER),
        defaultStatus = runCatching { PaymentStatus.valueOf(defaultStatus) }.getOrDefault(PaymentStatus.PAID),
        defaultTaxRatePercent = defaultTaxRatePercent,
        defaultDiscountAmount = defaultDiscountAmount,
        autoPutBackPercent = autoPutBackPercent,
        defaultAmlNote = defaultAmlNote,
        defaultNotes = defaultNotes,
        lineItemsJson = lineItemsJson,
        createdAt = createdAt
    )
