package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OwnerProfileDao {
    @Query("SELECT * FROM owner_profile WHERE id = 1")
    fun observeOwnerProfile(): Flow<OwnerProfileEntity?>

    @Query("SELECT * FROM owner_profile WHERE id = 1")
    suspend fun getOwnerProfileOnce(): OwnerProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOwnerProfile(profile: OwnerProfileEntity)
}

@Dao
interface ClientDao {
    @Query("SELECT * FROM clients ORDER BY name ASC")
    fun observeAllClients(): Flow<List<ClientEntity>>

    @Query("SELECT * FROM clients ORDER BY id ASC")
    suspend fun getAllClientsOnce(): List<ClientEntity>

    @Query("SELECT * FROM clients WHERE id = :id")
    suspend fun getClientById(id: Long): ClientEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClient(client: ClientEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClients(clients: List<ClientEntity>)

    @Update
    suspend fun updateClient(client: ClientEntity)

    @Delete
    suspend fun deleteClient(client: ClientEntity)

    @Query("DELETE FROM clients")
    suspend fun clearAllClients()
}

@Dao
interface CatalogDao {
    @Query("SELECT * FROM catalog_items WHERE isActive = 1 ORDER BY name ASC")
    fun observeActiveCatalog(): Flow<List<CatalogItemEntity>>

    @Query("SELECT * FROM catalog_items ORDER BY id ASC")
    suspend fun getAllCatalogOnce(): List<CatalogItemEntity>

    @Query("SELECT * FROM catalog_items WHERE id = :id")
    suspend fun getItemById(id: Long): CatalogItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCatalogItem(item: CatalogItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCatalogItems(items: List<CatalogItemEntity>)

    @Update
    suspend fun updateCatalogItem(item: CatalogItemEntity)

    @Query("UPDATE catalog_items SET currentStock = currentStock + :delta WHERE id = :itemId")
    suspend fun adjustStock(itemId: Long, delta: Double)

    @Query("DELETE FROM catalog_items WHERE id = :id")
    suspend fun deleteCatalogItemById(id: Long)

    @Query("DELETE FROM catalog_items")
    suspend fun clearAllCatalog()
}

@Dao
interface CashierFormTemplateDao {
    @Query("SELECT * FROM cashier_form_templates ORDER BY createdAt DESC")
    fun observeTemplates(): Flow<List<CashierFormTemplateEntity>>

    @Query("SELECT * FROM cashier_form_templates ORDER BY id ASC")
    suspend fun getAllTemplatesOnce(): List<CashierFormTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplate(template: CashierFormTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplates(templates: List<CashierFormTemplateEntity>)

    @Query("DELETE FROM cashier_form_templates WHERE id = :id")
    suspend fun deleteTemplateById(id: Long)

    @Query("DELETE FROM cashier_form_templates")
    suspend fun clearAllTemplates()
}

@Dao
interface LedgerTransactionDao {
    @Transaction
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    fun observeAllTransactionsWithItems(): Flow<List<TransactionWithItems>>

    @Transaction
    @Query("SELECT * FROM transactions ORDER BY timestamp ASC, id ASC")
    suspend fun getAllTransactionsWithItemsOnce(): List<TransactionWithItems>

    @Transaction
    @Query("SELECT * FROM transactions WHERE clientId = :clientId ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestTransactionForClient(clientId: Long): TransactionWithItems?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(tx: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLineItems(items: List<TransactionLineItemEntity>)

    @Update
    suspend fun updateTransaction(tx: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Long)

    @Query("DELETE FROM transaction_line_items")
    suspend fun clearAllLineItems()

    @Query("DELETE FROM transactions")
    suspend fun clearAllTransactions()
}
