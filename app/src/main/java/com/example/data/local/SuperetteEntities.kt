package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.AuditLog
import com.example.model.CreditTransaction
import com.example.model.Customer
import com.example.model.Invoice
import com.example.model.InvoiceLine
import com.example.model.PriceHistory
import com.example.model.Product
import com.example.model.StoreConfig

@Entity(tableName = "store_config")
data class StoreConfigEntity(
    @PrimaryKey val id: String = "main",
    val storeName: String,
    val region: String,
    val defaultCreditLimitDa: Double,
    val overdueDaysThreshold: Long,
    val ownerPin: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
    val barcode: String,
    val nameAr: String,
    val nameFr: String,
    val category: String,
    val purchasePriceDa: Double,
    val sellingPriceDa: Double,
    val quantity: Double,
    val lowStockThreshold: Double,
    val unit: String,
    val weighedOrInternal: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "price_history")
data class PriceHistoryEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val productName: String,
    val barcode: String,
    val oldPurchasePriceDa: Double,
    val newPurchasePriceDa: Double,
    val oldSellingPriceDa: Double,
    val newSellingPriceDa: Double,
    val changedAt: Long,
)

@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String,
    val debtBalanceDa: Double,
    val creditLimitDa: Double,
    val lastTransactionAt: Long,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "invoices")
data class InvoiceEntity(
    @PrimaryKey val id: String,
    val invoiceNumber: String,
    val paymentMethod: String,
    val customerId: String,
    val customerName: String,
    val totalDa: Double,
    val itemCount: Long,
    val itemsPreview: String,
    val dayKey: String,
    val createdAt: Long,
)

@Entity(tableName = "invoice_lines")
data class InvoiceLineEntity(
    @PrimaryKey val id: String,
    val invoiceId: String,
    val productId: String,
    val barcode: String,
    val productName: String,
    val unit: String,
    val quantity: Double,
    val unitPriceDa: Double,
    val lineTotalDa: Double,
)

@Entity(tableName = "credit_transactions")
data class CreditTransactionEntity(
    @PrimaryKey val id: String,
    val customerId: String,
    val customerName: String,
    val txType: String,
    val amountDa: Double,
    val balanceAfterDa: Double,
    val paymentMethod: String,
    val itemsNote: String,
    val invoiceId: String,
    val dayKey: String,
    val createdAt: Long,
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val logType: String,
    val targetName: String,
    val details: String,
    val confirmedByOwner: Boolean,
    val createdAt: Long,
)

fun StoreConfigEntity.toDomain() = StoreConfig(
    id = id,
    storeName = storeName,
    region = region,
    defaultCreditLimitDa = defaultCreditLimitDa,
    overdueDaysThreshold = overdueDaysThreshold,
    ownerPin = ownerPin,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun ProductEntity.toDomain() = Product(
    id = id,
    barcode = barcode,
    nameAr = nameAr,
    nameFr = nameFr,
    category = category,
    purchasePriceDa = purchasePriceDa,
    sellingPriceDa = sellingPriceDa,
    quantity = quantity,
    lowStockThreshold = lowStockThreshold,
    unit = unit,
    weighedOrInternal = weighedOrInternal,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun PriceHistoryEntity.toDomain() = PriceHistory(
    id = id,
    productId = productId,
    productName = productName,
    barcode = barcode,
    oldPurchasePriceDa = oldPurchasePriceDa,
    newPurchasePriceDa = newPurchasePriceDa,
    oldSellingPriceDa = oldSellingPriceDa,
    newSellingPriceDa = newSellingPriceDa,
    changedAt = changedAt,
)

fun CustomerEntity.toDomain() = Customer(
    id = id,
    name = name,
    phone = phone,
    debtBalanceDa = debtBalanceDa,
    creditLimitDa = creditLimitDa,
    lastTransactionAt = lastTransactionAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun InvoiceEntity.toDomain() = Invoice(
    id = id,
    invoiceNumber = invoiceNumber,
    paymentMethod = paymentMethod,
    customerId = customerId,
    customerName = customerName,
    totalDa = totalDa,
    itemCount = itemCount,
    itemsPreview = itemsPreview,
    dayKey = dayKey,
    createdAt = createdAt,
)

fun InvoiceLineEntity.toDomain() = InvoiceLine(
    id = id,
    invoiceId = invoiceId,
    productId = productId,
    barcode = barcode,
    productName = productName,
    unit = unit,
    quantity = quantity,
    unitPriceDa = unitPriceDa,
    lineTotalDa = lineTotalDa,
)

fun CreditTransactionEntity.toDomain() = CreditTransaction(
    id = id,
    customerId = customerId,
    customerName = customerName,
    txType = txType,
    amountDa = amountDa,
    balanceAfterDa = balanceAfterDa,
    paymentMethod = paymentMethod,
    itemsNote = itemsNote,
    invoiceId = invoiceId,
    dayKey = dayKey,
    createdAt = createdAt,
)

fun AuditLogEntity.toDomain() = AuditLog(
    id = id,
    logType = logType,
    targetName = targetName,
    details = details,
    confirmedByOwner = confirmedByOwner,
    createdAt = createdAt,
)
