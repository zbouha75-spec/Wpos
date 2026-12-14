package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SuperetteDao {
    @Query("SELECT * FROM store_config WHERE id = 'main' LIMIT 1")
    fun observeStoreConfig(): Flow<StoreConfigEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStoreConfig(config: StoreConfigEntity)

    @Query("SELECT * FROM products ORDER BY nameAr ASC")
    fun observeProducts(): Flow<List<ProductEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("UPDATE products SET quantity = :newQuantity, updatedAt = :updatedAt WHERE id = :productId")
    suspend fun updateProductStock(productId: String, newQuantity: Double, updatedAt: Long)

    @Query("DELETE FROM products WHERE id = :productId")
    suspend fun deleteProductById(productId: String)

    @Query("SELECT * FROM price_history ORDER BY changedAt DESC")
    fun observePriceHistory(): Flow<List<PriceHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPriceHistory(entry: PriceHistoryEntity)

    @Query("SELECT * FROM customers ORDER BY debtBalanceDa DESC")
    fun observeCustomers(): Flow<List<CustomerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomer(customer: CustomerEntity)

    @Query("UPDATE customers SET debtBalanceDa = :newBalance, lastTransactionAt = :txAt, updatedAt = :updatedAt WHERE id = :customerId")
    suspend fun updateCustomerBalance(customerId: String, newBalance: Double, txAt: Long, updatedAt: Long)

    @Query("SELECT * FROM invoices ORDER BY createdAt DESC")
    fun observeInvoices(): Flow<List<InvoiceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoice(invoice: InvoiceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoiceLines(lines: List<InvoiceLineEntity>)

    @Query("SELECT * FROM credit_transactions ORDER BY createdAt DESC")
    fun observeCreditTransactions(): Flow<List<CreditTransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCreditTransaction(tx: CreditTransactionEntity)

    @Query("DELETE FROM credit_transactions WHERE id = :txId")
    suspend fun deleteCreditTxById(txId: String)

    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Transaction
    suspend fun updateProductWithHistory(
        updated: ProductEntity,
        history: PriceHistoryEntity?,
    ) {
        updateProduct(updated)
        if (history != null) {
            insertPriceHistory(history)
        }
    }

    @Transaction
    suspend fun deleteProductWithLog(
        productId: String,
        log: AuditLogEntity,
    ) {
        deleteProductById(productId)
        insertAuditLog(log)
    }

    @Transaction
    suspend fun checkoutInvoiceAtomic(
        invoice: InvoiceEntity,
        lines: List<InvoiceLineEntity>,
        stockUpdates: List<Pair<String, Double>>,
        creditTx: CreditTransactionEntity?,
        customerIdForCredit: String?,
        newCustomerBalance: Double?,
        now: Long,
    ) {
        insertInvoice(invoice)
        insertInvoiceLines(lines)
        for ((prodId, nextQty) in stockUpdates) {
            updateProductStock(prodId, nextQty, now)
        }
        if (creditTx != null && customerIdForCredit != null && newCustomerBalance != null) {
            updateCustomerBalance(customerIdForCredit, newCustomerBalance, now, now)
            insertCreditTransaction(creditTx)
        }
    }

    @Transaction
    suspend fun applyCreditTxAtomic(
        customerId: String,
        newBalance: Double,
        tx: CreditTransactionEntity,
        now: Long,
    ) {
        updateCustomerBalance(customerId, newBalance, now, now)
        insertCreditTransaction(tx)
    }

    @Transaction
    suspend fun deleteCreditTxWithLog(
        txId: String,
        customerId: String?,
        adjustedBalance: Double?,
        log: AuditLogEntity,
        now: Long,
    ) {
        deleteCreditTxById(txId)
        if (customerId != null && adjustedBalance != null) {
            updateCustomerBalance(customerId, adjustedBalance, now, now)
        }
        insertAuditLog(log)
    }
}
