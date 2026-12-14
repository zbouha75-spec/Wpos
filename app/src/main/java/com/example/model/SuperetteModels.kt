package com.example.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class StoreConfig(
    val id: String = "main",
    val storeName: String = "سبيرة البركة",
    val region: String = "الجزائر",
    val defaultCreditLimitDa: Double = 5000.0,
    val overdueDaysThreshold: Long = 15L,
    val ownerPin: String = "1234",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class Product(
    val id: String = "",
    val barcode: String = "",
    val nameAr: String = "",
    val nameFr: String = "",
    val category: String = "مواد غذائية",
    val purchasePriceDa: Double = 0.0,
    val sellingPriceDa: Double = 0.0,
    val quantity: Double = 0.0,
    val lowStockThreshold: Double = 5.0,
    val unit: String = "قطعة",
    val weighedOrInternal: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val displayTitle: String
        get() = if (nameFr.isNotBlank()) "$nameAr / $nameFr" else nameAr

    val isLowStock: Boolean
        get() = quantity <= lowStockThreshold
}

data class PriceHistory(
    val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val barcode: String = "",
    val oldPurchasePriceDa: Double = 0.0,
    val newPurchasePriceDa: Double = 0.0,
    val oldSellingPriceDa: Double = 0.0,
    val newSellingPriceDa: Double = 0.0,
    val changedAt: Long = System.currentTimeMillis(),
)

data class Customer(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val debtBalanceDa: Double = 0.0,
    val creditLimitDa: Double = 5000.0,
    val lastTransactionAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val exceedsLimit: Boolean
        get() = creditLimitDa > 0.0 && debtBalanceDa > creditLimitDa

    fun isOverdue(thresholdDays: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (debtBalanceDa <= 0.0) return false
        val refTime = if (lastTransactionAt > 0L) lastTransactionAt else updatedAt
        if (refTime <= 0L) return false
        val daysElapsed = (nowMillis - refTime) / (1000L * 60L * 60L * 24L)
        return daysElapsed >= thresholdDays
    }
}

data class Invoice(
    val id: String = "",
    val invoiceNumber: String = "",
    val paymentMethod: String = "CASH",
    val customerId: String = "",
    val customerName: String = "",
    val totalDa: Double = 0.0,
    val itemCount: Long = 0L,
    val itemsPreview: String = "",
    val dayKey: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

data class InvoiceLine(
    val id: String = "",
    val invoiceId: String = "",
    val productId: String = "",
    val barcode: String = "",
    val productName: String = "",
    val unit: String = "قطعة",
    val quantity: Double = 0.0,
    val unitPriceDa: Double = 0.0,
    val lineTotalDa: Double = 0.0,
)

data class CreditTransaction(
    val id: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val txType: String = "DEBT",
    val amountDa: Double = 0.0,
    val balanceAfterDa: Double = 0.0,
    val paymentMethod: String = "INVOICE",
    val itemsNote: String = "",
    val invoiceId: String = "",
    val dayKey: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

data class AuditLog(
    val id: String = "",
    val logType: String = "ESCALATION",
    val targetName: String = "",
    val details: String = "",
    val confirmedByOwner: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

data class CartItem(
    val product: Product,
    val quantity: Double,
) {
    val lineTotalDa: Double
        get() = product.sellingPriceDa * quantity
}

enum class OverpaymentAction {
    KEEP_AS_ADVANCE,
    RETURN_CHANGE,
}

enum class RepaymentMethod(val code: String, val labelAr: String) {
    CASH("CASH", "نقداً"),
    CIB_EDAHABIA("CIB_EDAHABIA", "بطاقة ذهبية / CIB"),
    BARIDIMOB("BARIDIMOB", "بريدي موب"),
}

object StoreConstants {
    val PRODUCT_CATEGORIES = listOf(
        "مواد غذائية",
        "مشروبات",
        "ألبان وأجبان",
        "مخبوزات وحلويات",
        "منظفات ومستلزمات",
        "خضر وفواكه",
        "تعبئة واتصالات",
        "أخرى"
    )

    val PRODUCT_UNITS = listOf(
        "قطعة",
        "كغ",
        "لتر",
        "علبة",
        "كيس",
        "قارورة"
    )

    fun isInternalBarcode(barcode: String): Boolean {
        val prefix = barcode.trim().take(3).toIntOrNull() ?: return false
        return prefix in 200..299
    }

    fun formatDa(amount: Double): String {
        val rounded = (amount * 100.0).roundToLong() / 100.0
        return if (abs(rounded - rounded.roundToLong()) < 0.005) {
            "${rounded.roundToLong()} DA"
        } else {
            String.format(Locale.US, "%.2f DA", rounded)
        }
    }

    fun formatQty(qty: Double): String {
        return if (abs(qty - qty.roundToLong()) < 0.005) {
            qty.roundToLong().toString()
        } else {
            String.format(Locale.US, "%.2f", qty)
        }
    }

    fun todayDayKey(now: Date = Date()): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now)
    }

    fun formatDateTime(millis: Long): String {
        if (millis <= 0L) return "الآن"
        return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(millis))
    }

    fun formatShortDate(millis: Long): String {
        if (millis <= 0L) return "اليوم"
        return SimpleDateFormat("dd/MM HH:mm", Locale.US).format(Date(millis))
    }
}
