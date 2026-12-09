package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.data.model.CatalogItemType
import com.example.data.model.ClientCategory
import com.example.data.model.KycStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.TransactionType

class LedgerTypeConverters {
    @TypeConverter fun fromCatalogItemType(v: CatalogItemType): String = v.name
    @TypeConverter fun toCatalogItemType(v: String): CatalogItemType = CatalogItemType.valueOf(v)

    @TypeConverter fun fromTransactionType(v: TransactionType): String = v.name
    @TypeConverter fun toTransactionType(v: String): TransactionType = TransactionType.valueOf(v)

    @TypeConverter fun fromPaymentMethod(v: PaymentMethod): String = v.name
    @TypeConverter fun toPaymentMethod(v: String): PaymentMethod = PaymentMethod.valueOf(v)

    @TypeConverter fun fromPaymentStatus(v: PaymentStatus): String = v.name
    @TypeConverter fun toPaymentStatus(v: String): PaymentStatus = PaymentStatus.valueOf(v)

    @TypeConverter fun fromClientCategory(v: ClientCategory): String = v.name
    @TypeConverter fun toClientCategory(v: String): ClientCategory = ClientCategory.valueOf(v)

    @TypeConverter fun fromKycStatus(v: KycStatus): String = v.name
    @TypeConverter fun toKycStatus(v: String): KycStatus = KycStatus.valueOf(v)
}

@Database(
    entities = [
        OwnerProfileEntity::class,
        ClientEntity::class,
        CatalogItemEntity::class,
        CashierFormTemplateEntity::class,
        TransactionEntity::class,
        TransactionLineItemEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(LedgerTypeConverters::class)
abstract class SilverLedgerDatabase : RoomDatabase() {
    abstract fun ownerProfileDao(): OwnerProfileDao
    abstract fun clientDao(): ClientDao
    abstract fun catalogDao(): CatalogDao
    abstract fun cashierFormTemplateDao(): CashierFormTemplateDao
    abstract fun transactionDao(): LedgerTransactionDao

    companion object {
        @Volatile
        private var INSTANCE: SilverLedgerDatabase? = null

        fun getInstance(context: Context): SilverLedgerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SilverLedgerDatabase::class.java,
                    "silver_ledger.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
