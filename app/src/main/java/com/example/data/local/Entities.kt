package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.data.model.CatalogItemType
import com.example.data.model.ClientCategory
import com.example.data.model.KycStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.TransactionType

@Entity(tableName = "owner_profile")
data class OwnerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val businessName: String = "",
    val ownerName: String = "",
    val legalEntityType: String = "Sole Proprietor / Independent",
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
    val signatoryNote: String = "Certified accurate from offline operational ledger.",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "clients")
data class ClientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val companyName: String = "",
    val category: ClientCategory = ClientCategory.INDIVIDUAL,
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val taxId: String = "",
    val kycStatus: KycStatus = KycStatus.PENDING,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "catalog_items")
data class CatalogItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sku: String = "",
    val name: String,
    val type: CatalogItemType = CatalogItemType.SERVICE,
    val unitLabel: String = "unit",
    val unitCost: Double = 0.0,
    val unitPrice: Double = 0.0,
    val currentStock: Double = 0.0,
    val minStockThreshold: Double = 5.0,
    val description: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cashier_form_templates")
data class CashierFormTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val badgeLabel: String = "FORM",
    val entryType: TransactionType = TransactionType.SALE_INCOME,
    val defaultClientId: Long? = null,
    val defaultPaymentMethod: PaymentMethod = PaymentMethod.BANK_TRANSFER,
    val defaultStatus: PaymentStatus = PaymentStatus.PAID,
    val defaultTaxRatePercent: Double = 0.0,
    val defaultDiscountAmount: Double = 0.0,
    val autoPutBackPercent: Double = 0.0,
    val defaultAmlNote: String = "",
    val defaultNotes: String = "",
    val lineItemsJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    indices = [Index(value = ["timestamp"]), Index(value = ["clientId"])]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val referenceCode: String,
    val timestamp: Long = System.currentTimeMillis(),
    val type: TransactionType,
    val clientId: Long? = null,
    val clientNameSnapshot: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val status: PaymentStatus = PaymentStatus.PAID,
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
    val linkedTemplateTitle: String = ""
)

@Entity(
    tableName = "transaction_line_items",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["transactionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["transactionId"]), Index(value = ["catalogItemId"])]
)
data class TransactionLineItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: Long = 0,
    val catalogItemId: Long? = null,
    val itemNameSnapshot: String,
    val itemTypeSnapshot: CatalogItemType = CatalogItemType.SERVICE,
    val quantity: Double = 1.0,
    val unitCost: Double = 0.0,
    val unitPrice: Double = 0.0
)

data class TransactionWithItems(
    @Embedded val transaction: TransactionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "transactionId"
    )
    val items: List<TransactionLineItemEntity>
)
