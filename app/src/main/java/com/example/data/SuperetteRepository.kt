package com.example.data

import android.content.Context
import com.example.data.local.AuditLogEntity
import com.example.data.local.CreditTransactionEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.InvoiceLineEntity
import com.example.data.local.PriceHistoryEntity
import com.example.data.local.ProductEntity
import com.example.data.local.StoreConfigEntity
import com.example.data.local.SuperetteDao
import com.example.data.local.SuperetteDatabase
import com.example.data.local.toDomain
import com.example.model.AuditLog
import com.example.model.CartItem
import com.example.model.CreditTransaction
import com.example.model.Customer
import com.example.model.Invoice
import com.example.model.OverpaymentAction
import com.example.model.PriceHistory
import com.example.model.Product
import com.example.model.RepaymentMethod
import com.example.model.StoreConfig
import com.example.model.StoreConstants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class SuperetteRepository(
    private val dao: SuperetteDao,
) {
    constructor(context: Context) : this(
        SuperetteDatabase.getInstance(context).superetteDao()
    )

    private fun newId(): String = UUID.randomUUID().toString()

    fun observeStoreConfig(): Flow<StoreConfig?> =
        dao.observeStoreConfig().map { it?.toDomain() }

    fun observeProducts(): Flow<List<Product>> =
        dao.observeProducts().map { list -> list.map { it.toDomain() } }

    fun observePriceHistory(): Flow<List<PriceHistory>> =
        dao.observePriceHistory().map { list -> list.map { it.toDomain() } }

    fun observeCustomers(): Flow<List<Customer>> =
        dao.observeCustomers().map { list -> list.map { it.toDomain() } }

    fun observeInvoices(): Flow<List<Invoice>> =
        dao.observeInvoices().map { list -> list.map { it.toDomain() } }

    fun observeCreditTransactions(): Flow<List<CreditTransaction>> =
        dao.observeCreditTransactions().map { list -> list.map { it.toDomain() } }

    fun observeAuditLogs(): Flow<List<AuditLog>> =
        dao.observeAuditLogs().map { list -> list.map { it.toDomain() } }

    suspend fun saveStoreConfig(
        storeName: String,
        region: String,
        defaultCreditLimitDa: Double,
        overdueDaysThreshold: Long,
        ownerPin: String,
        existingConfig: StoreConfig?,
    ): Result<Unit> {
        return try {
            val trimmedName = storeName.trim()
            val trimmedRegion = region.trim()
            val trimmedPin = ownerPin.trim()
            require(trimmedName.isNotEmpty() && trimmedName.length <= 100) { "اسم السبيرة مطلوب (1-100 حرف)." }
            require(trimmedRegion.length <= 100) { "اسم المنطقة طويل جداً." }
            require(defaultCreditLimitDa in 0.0..10_000_000.0) { "حد الدين غير صالح." }
            require(overdueDaysThreshold in 1L..365L) { "عدد أيام التأخير يجب أن يكون بين 1 و 365." }
            require(trimmedPin.length in 4..12) { "رمز تأكيد صاحب المحل يجب أن يكون من 4 إلى 12 حرفاً." }

            val now = System.currentTimeMillis()
            dao.upsertStoreConfig(
                StoreConfigEntity(
                    id = "main",
                    storeName = trimmedName,
                    region = trimmedRegion,
                    defaultCreditLimitDa = defaultCreditLimitDa,
                    overdueDaysThreshold = overdueDaysThreshold,
                    ownerPin = trimmedPin,
                    createdAt = existingConfig?.createdAt ?: now,
                    updatedAt = now,
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addProduct(
        barcode: String,
        nameAr: String,
        nameFr: String,
        category: String,
        purchasePriceDa: Double,
        sellingPriceDa: Double,
        quantity: Double,
        lowStockThreshold: Double,
        unit: String,
    ): Result<Product> {
        return try {
            val cleanBarcode = barcode.trim()
            val cleanNameAr = nameAr.trim()
            val cleanNameFr = nameFr.trim()
            val cleanCategory = category.trim().ifEmpty { "مواد غذائية" }
            val cleanUnit = unit.trim().ifEmpty { "قطعة" }

            require(cleanBarcode.length in 3..40) { "الباركود يجب أن يكون بين 3 و 40 حرفاً." }
            require(cleanNameAr.isNotEmpty() && cleanNameAr.length <= 140) { "اسم المنتج مطلوب." }
            require(cleanNameFr.length <= 140) { "الاسم الفرنسي طويل جداً." }
            require(purchasePriceDa >= 0.0 && sellingPriceDa >= 0.0) { "الأسعار لا يمكن أن تكون سالبة." }
            require(quantity >= 0.0 && lowStockThreshold >= 0.0) { "الكمية لا يمكن أن تكون سالبة." }

            val now = System.currentTimeMillis()
            val isInternal = StoreConstants.isInternalBarcode(cleanBarcode)
            val entity = ProductEntity(
                id = newId(),
                barcode = cleanBarcode,
                nameAr = cleanNameAr,
                nameFr = cleanNameFr,
                category = cleanCategory,
                purchasePriceDa = purchasePriceDa,
                sellingPriceDa = sellingPriceDa,
                quantity = quantity,
                lowStockThreshold = lowStockThreshold,
                unit = cleanUnit,
                weighedOrInternal = isInternal,
                createdAt = now,
                updatedAt = now,
            )
            dao.insertProduct(entity)
            Result.success(entity.toDomain())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateProduct(
        existing: Product,
        barcode: String,
        nameAr: String,
        nameFr: String,
        category: String,
        purchasePriceDa: Double,
        sellingPriceDa: Double,
        quantity: Double,
        lowStockThreshold: Double,
        unit: String,
    ): Result<Unit> {
        return try {
            require(existing.id.isNotBlank()) { "معرف المنتج مفقود." }
            val cleanBarcode = barcode.trim()
            val cleanNameAr = nameAr.trim()
            val cleanNameFr = nameFr.trim()
            val cleanCategory = category.trim().ifEmpty { "مواد غذائية" }
            val cleanUnit = unit.trim().ifEmpty { "قطعة" }

            require(cleanBarcode.length in 3..40) { "الباركود غير صالح." }
            require(cleanNameAr.isNotEmpty() && cleanNameAr.length <= 140) { "اسم المنتج مطلوب." }
            require(purchasePriceDa >= 0.0 && sellingPriceDa >= 0.0) { "الأسعار لا يمكن أن تكون سالبة." }
            require(quantity >= 0.0 && lowStockThreshold >= 0.0) { "الكمية لا يمكن أن تكون سالبة." }

            val now = System.currentTimeMillis()
            val isInternal = StoreConstants.isInternalBarcode(cleanBarcode)
            val updatedEntity = ProductEntity(
                id = existing.id,
                barcode = cleanBarcode,
                nameAr = cleanNameAr,
                nameFr = cleanNameFr,
                category = cleanCategory,
                purchasePriceDa = purchasePriceDa,
                sellingPriceDa = sellingPriceDa,
                quantity = quantity,
                lowStockThreshold = lowStockThreshold,
                unit = cleanUnit,
                weighedOrInternal = isInternal,
                createdAt = existing.createdAt,
                updatedAt = now,
            )

            val priceChanged = existing.purchasePriceDa != purchasePriceDa ||
                existing.sellingPriceDa != sellingPriceDa
            val historyEntity = if (priceChanged) {
                PriceHistoryEntity(
                    id = newId(),
                    productId = existing.id,
                    productName = cleanNameAr,
                    barcode = cleanBarcode,
                    oldPurchasePriceDa = existing.purchasePriceDa,
                    newPurchasePriceDa = purchasePriceDa,
                    oldSellingPriceDa = existing.sellingPriceDa,
                    newSellingPriceDa = sellingPriceDa,
                    changedAt = now,
                )
            } else null

            dao.updateProductWithHistory(updatedEntity, historyEntity)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteProductWithOwnerConfirmation(
        product: Product,
        reason: String,
    ): Result<Unit> {
        return try {
            require(product.id.isNotBlank()) { "معرف المنتج غير صالح." }
            val now = System.currentTimeMillis()
            val log = AuditLogEntity(
                id = newId(),
                logType = "DELETE_PRODUCT",
                targetName = product.displayTitle.take(140),
                details = "حذف منتج (${product.barcode}) بتأكيد صاحب المحل. السبب: ${reason.ifBlank { "غير محدد" }}".take(1000),
                confirmedByOwner = true,
                createdAt = now,
            )
            dao.deleteProductWithLog(product.id, log)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun upsertCustomer(
        existing: Customer?,
        name: String,
        phone: String,
        creditLimitDa: Double,
    ): Result<Customer> {
        return try {
            val cleanName = name.trim()
            val cleanPhone = phone.trim()
            require(cleanName.isNotEmpty() && cleanName.length <= 100) { "اسم الزبون مطلوب." }
            require(cleanPhone.length <= 30) { "رقم الهاتف طويل جداً." }
            require(creditLimitDa in 0.0..10_000_000.0) { "حد الدين غير صالح." }

            val now = System.currentTimeMillis()
            val entity = CustomerEntity(
                id = existing?.id ?: newId(),
                name = cleanName,
                phone = cleanPhone,
                debtBalanceDa = existing?.debtBalanceDa ?: 0.0,
                creditLimitDa = creditLimitDa,
                lastTransactionAt = existing?.lastTransactionAt ?: now,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )
            dao.upsertCustomer(entity)
            Result.success(entity.toDomain())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun checkoutInvoice(
        cartItems: List<CartItem>,
        paymentMethod: String,
        customer: Customer?,
    ): Result<Invoice> {
        return try {
            require(cartItems.isNotEmpty()) { "الفاتورة فارغة." }
            require(paymentMethod == "CASH" || paymentMethod == "CREDIT") { "طريقة دفع غير صالحة." }
            if (paymentMethod == "CREDIT") {
                requireNotNull(customer) { "يجب اختيار الزبون لتسجيل الفاتورة بالدين." }
                require(customer.id.isNotBlank()) { "معرف الزبون غير صالح." }
            }

            val now = System.currentTimeMillis()
            val totalDa = cartItems.sumOf { it.lineTotalDa }
            val dayKey = StoreConstants.todayDayKey(Date(now))
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now))
            val invoiceNumber = "INV-$stamp"
            val preview = cartItems.joinToString(" | ") {
                "${it.product.nameAr} ×${StoreConstants.formatQty(it.quantity)}"
            }.take(1000)

            val invoiceId = newId()
            val invoiceEntity = InvoiceEntity(
                id = invoiceId,
                invoiceNumber = invoiceNumber,
                paymentMethod = paymentMethod,
                customerId = if (paymentMethod == "CREDIT") customer?.id.orEmpty() else "",
                customerName = if (paymentMethod == "CREDIT") customer?.name.orEmpty() else "",
                totalDa = totalDa,
                itemCount = cartItems.size.toLong(),
                itemsPreview = preview,
                dayKey = dayKey,
                createdAt = now,
            )

            val lineEntities = cartItems.map { item ->
                InvoiceLineEntity(
                    id = newId(),
                    invoiceId = invoiceId,
                    productId = item.product.id,
                    barcode = item.product.barcode,
                    productName = item.product.displayTitle.take(140),
                    unit = item.product.unit,
                    quantity = item.quantity,
                    unitPriceDa = item.product.sellingPriceDa,
                    lineTotalDa = item.lineTotalDa,
                )
            }

            val stockUpdates = cartItems.map { item ->
                item.product.id to (item.product.quantity - item.quantity).coerceAtLeast(0.0)
            }

            val creditTx = if (paymentMethod == "CREDIT" && customer != null) {
                val newBalance = customer.debtBalanceDa + totalDa
                CreditTransactionEntity(
                    id = newId(),
                    customerId = customer.id,
                    customerName = customer.name,
                    txType = "DEBT",
                    amountDa = totalDa,
                    balanceAfterDa = newBalance,
                    paymentMethod = "INVOICE",
                    itemsNote = preview.take(500),
                    invoiceId = invoiceId,
                    dayKey = dayKey,
                    createdAt = now,
                )
            } else null

            dao.checkoutInvoiceAtomic(
                invoice = invoiceEntity,
                lines = lineEntities,
                stockUpdates = stockUpdates,
                creditTx = creditTx,
                customerIdForCredit = customer?.id,
                newCustomerBalance = creditTx?.balanceAfterDa,
                now = now,
            )

            Result.success(invoiceEntity.toDomain())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordManualDebt(
        customer: Customer,
        amountDa: Double,
        itemsNote: String,
    ): Result<Double> {
        return try {
            require(customer.id.isNotBlank()) { "معرف الزبون غير صالح." }
            require(amountDa > 0.0 && amountDa <= 10_000_000.0) { "المبلغ غير صالح." }

            val now = System.currentTimeMillis()
            val newBalance = customer.debtBalanceDa + amountDa
            val tx = CreditTransactionEntity(
                id = newId(),
                customerId = customer.id,
                customerName = customer.name,
                txType = "DEBT",
                amountDa = amountDa,
                balanceAfterDa = newBalance,
                paymentMethod = "INVOICE",
                itemsNote = itemsNote.trim().take(500),
                invoiceId = "",
                dayKey = StoreConstants.todayDayKey(Date(now)),
                createdAt = now,
            )
            dao.applyCreditTxAtomic(customer.id, newBalance, tx, now)
            Result.success(newBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordDebtPayment(
        customer: Customer,
        paidAmountDa: Double,
        repaymentMethod: RepaymentMethod,
        overpaymentAction: OverpaymentAction,
        note: String,
    ): Result<Double> {
        return try {
            require(customer.id.isNotBlank()) { "معرف الزبون غير صالح." }
            require(paidAmountDa > 0.0 && paidAmountDa <= 10_000_000.0) { "المبلغ المدفوع غير صالح." }

            val currentDebt = customer.debtBalanceDa
            val excess = (paidAmountDa - currentDebt).coerceAtLeast(0.0)
            val effectiveBalance = when {
                excess > 0.0 && overpaymentAction == OverpaymentAction.RETURN_CHANGE -> 0.0
                else -> currentDebt - paidAmountDa
            }
            val recordedPaymentAmount = if (excess > 0.0 && overpaymentAction == OverpaymentAction.RETURN_CHANGE && currentDebt > 0.0) {
                currentDebt
            } else {
                paidAmountDa
            }

            val now = System.currentTimeMillis()
            val noteText = buildString {
                if (note.isNotBlank()) append(note.trim())
                if (excess > 0.0) {
                    if (isNotEmpty()) append(" — ")
                    if (overpaymentAction == OverpaymentAction.KEEP_AS_ADVANCE) {
                        append("تم حفظ فائض ${StoreConstants.formatDa(excess)} كرصيد مسبق")
                    } else {
                        append("تم إرجاع الباقي ${StoreConstants.formatDa(excess)} للزبون")
                    }
                }
            }.take(500)

            val tx = CreditTransactionEntity(
                id = newId(),
                customerId = customer.id,
                customerName = customer.name,
                txType = "PAYMENT",
                amountDa = recordedPaymentAmount,
                balanceAfterDa = effectiveBalance,
                paymentMethod = repaymentMethod.code,
                itemsNote = noteText,
                invoiceId = "",
                dayKey = StoreConstants.todayDayKey(Date(now)),
                createdAt = now,
            )
            dao.applyCreditTxAtomic(customer.id, effectiveBalance, tx, now)
            Result.success(effectiveBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCreditTxWithOwnerConfirmation(
        tx: CreditTransaction,
        customer: Customer?,
        reason: String,
    ): Result<Unit> {
        return try {
            require(tx.id.isNotBlank()) { "معرف العملية غير صالح." }
            val now = System.currentTimeMillis()
            val adjustedBalance = if (customer != null && customer.id.isNotBlank()) {
                val delta = when (tx.txType) {
                    "DEBT" -> -tx.amountDa
                    "PAYMENT" -> tx.amountDa
                    else -> 0.0
                }
                customer.debtBalanceDa + delta
            } else null

            val log = AuditLogEntity(
                id = newId(),
                logType = "DELETE_CREDIT",
                targetName = "${tx.customerName} (${StoreConstants.formatDa(tx.amountDa)})".take(140),
                details = "حذف عملية ${tx.txType} بتأكيد صاحب المحل. السبب: ${reason.ifBlank { "غير محدد" }}".take(1000),
                confirmedByOwner = true,
                createdAt = now,
            )
            dao.deleteCreditTxWithLog(
                txId = tx.id,
                customerId = customer?.id,
                adjustedBalance = adjustedBalance,
                log = log,
                now = now,
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logEscalation(
        title: String,
        details: String,
    ): Result<Unit> {
        return try {
            val cleanTitle = title.trim()
            val cleanDetails = details.trim()
            require(cleanTitle.isNotEmpty() && cleanTitle.length <= 140) { "عنوان التصعيد مطلوب." }
            require(cleanDetails.isNotEmpty() && cleanDetails.length <= 1000) { "تفاصيل التصعيد مطلوبة." }

            dao.insertAuditLog(
                AuditLogEntity(
                    id = newId(),
                    logType = "ESCALATION",
                    targetName = cleanTitle,
                    details = cleanDetails,
                    confirmedByOwner = false,
                    createdAt = System.currentTimeMillis(),
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
