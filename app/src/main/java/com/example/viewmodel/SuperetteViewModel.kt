package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ChatTurn
import com.example.ai.StoreSnapshotContext
import com.example.ai.SuperetteAiService
import com.example.data.SuperetteRepository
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
import com.example.model.UiState
import com.google.firebase.ai.type.QuotaExceededException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ScanLookupResult {
    data object Idle : ScanLookupResult
    data class Found(val product: Product, val addedToCart: Boolean, val stockWarning: String? = null) : ScanLookupResult
    data class NotFound(val barcode: String) : ScanLookupResult
}

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data object Streaming : AiUiState
    data class Error(val message: String) : AiUiState
}

class SuperetteViewModel(
    private val repository: SuperetteRepository,
    private val aiService: SuperetteAiService,
) : ViewModel() {

    private companion object {
        const val TAG = "SuperetteVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private fun <T> Flow<T>.toUiStateFlow(errorLabel: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, errorLabel, error)
                emit(UiState.Error(error.localizedMessage ?: errorLabel))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading,
            )

    val storeConfigState: StateFlow<UiState<StoreConfig?>> =
        repository.observeStoreConfig()
            .toUiStateFlow("تعذر تحميل إعدادات السبيرة")

    val productsState: StateFlow<UiState<List<Product>>> =
        repository.observeProducts()
            .toUiStateFlow("تعذر تحميل قائمة المنتجات")

    val priceHistoryState: StateFlow<UiState<List<PriceHistory>>> =
        repository.observePriceHistory()
            .toUiStateFlow("تعذر تحميل سجل تغير الأسعار")

    val customersState: StateFlow<UiState<List<Customer>>> =
        repository.observeCustomers()
            .toUiStateFlow("تعذر تحميل سجل الزبائن")

    val invoicesState: StateFlow<UiState<List<Invoice>>> =
        repository.observeInvoices()
            .toUiStateFlow("تعذر تحميل الفواتير")

    val creditTxState: StateFlow<UiState<List<CreditTransaction>>> =
        repository.observeCreditTransactions()
            .toUiStateFlow("تعذر تحميل حركات الكريدي")

    val auditLogsState: StateFlow<UiState<List<AuditLog>>> =
        repository.observeAuditLogs()
            .toUiStateFlow("تعذر تحميل سجل الحذف والتصعيد")

    private val _cartItems = MutableStateFlow<List<CartItem>>(emptyList())
    val cartItems: StateFlow<List<CartItem>> = _cartItems.asStateFlow()

    private val _scanLookup = MutableStateFlow<ScanLookupResult>(ScanLookupResult.Idle)
    val scanLookup: StateFlow<ScanLookupResult> = _scanLookup.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _isActionBusy = MutableStateFlow(false)
    val isActionBusy: StateFlow<Boolean> = _isActionBusy.asStateFlow()

    private val _chatTurns = MutableStateFlow<List<ChatTurn>>(emptyList())
    val chatTurns: StateFlow<List<ChatTurn>> = _chatTurns.asStateFlow()

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _customerFacingMode = MutableStateFlow(false)
    val customerFacingMode: StateFlow<Boolean> = _customerFacingMode.asStateFlow()

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun clearScanLookup() {
        _scanLookup.value = ScanLookupResult.Idle
    }

    fun setCustomerFacingMode(enabled: Boolean) {
        _customerFacingMode.value = enabled
    }

    fun currentProducts(): List<Product> =
        (productsState.value as? UiState.Success)?.data ?: emptyList()

    fun currentCustomers(): List<Customer> =
        (customersState.value as? UiState.Success)?.data ?: emptyList()

    fun currentStoreConfig(): StoreConfig =
        (storeConfigState.value as? UiState.Success)?.data ?: StoreConfig()

    fun scanOrLookupBarcode(rawBarcode: String, autoAddToCart: Boolean = true) {
        val clean = rawBarcode.trim()
        if (clean.isEmpty()) return
        val match = currentProducts().firstOrNull { it.barcode.equals(clean, ignoreCase = true) }
        if (match == null) {
            _scanLookup.value = ScanLookupResult.NotFound(clean)
            return
        }
        if (!autoAddToCart) {
            _scanLookup.value = ScanLookupResult.Found(match, addedToCart = false)
            return
        }
        val existingQtyInCart = _cartItems.value.firstOrNull { it.product.id == match.id }?.quantity ?: 0.0
        val step = if (match.unit == "كغ" || match.unit == "لتر") 1.0 else 1.0
        val requestedTotal = existingQtyInCart + step
        if (match.quantity <= 0.0) {
            _scanLookup.value = ScanLookupResult.Found(
                product = match,
                addedToCart = false,
                stockWarning = "تنبيه: الكمية المتوفرة من ${match.nameAr} هي 0 ${match.unit}!",
            )
            return
        }
        if (requestedTotal > match.quantity) {
            _scanLookup.value = ScanLookupResult.Found(
                product = match,
                addedToCart = false,
                stockWarning = "الكمية المطلوبة (${StoreConstants.formatQty(requestedTotal)}) تتجاوز المتوفر (${StoreConstants.formatQty(match.quantity)} ${match.unit}).",
            )
            return
        }
        addProductToCart(match, step)
        _scanLookup.value = ScanLookupResult.Found(product = match, addedToCart = true)
    }

    fun addProductToCart(product: Product, quantityToAdd: Double = 1.0) {
        if (product.quantity <= 0.0) {
            _bannerMessage.value = "المنتج ${product.nameAr} غير متوفر في المخزون (0 ${product.unit})."
            return
        }
        val current = _cartItems.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == product.id }
        if (idx >= 0) {
            val newQty = current[idx].quantity + quantityToAdd
            if (newQty > product.quantity) {
                _bannerMessage.value = "الكمية المتوفرة من ${product.nameAr} هي ${StoreConstants.formatQty(product.quantity)} ${product.unit} فقط."
                return
            }
            current[idx] = current[idx].copy(product = product, quantity = newQty)
        } else {
            if (quantityToAdd > product.quantity) {
                _bannerMessage.value = "الكمية المتوفرة من ${product.nameAr} هي ${StoreConstants.formatQty(product.quantity)} ${product.unit} فقط."
                return
            }
            current.add(CartItem(product = product, quantity = quantityToAdd))
        }
        _cartItems.value = current
    }

    fun updateCartItemQuantity(productId: String, newQuantity: Double) {
        val current = _cartItems.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == productId }
        if (idx < 0) return
        if (newQuantity <= 0.0) {
            current.removeAt(idx)
            _cartItems.value = current
            return
        }
        val product = current[idx].product
        if (newQuantity > product.quantity) {
            _bannerMessage.value = "لا يمكن تجاوز المتوفر (${StoreConstants.formatQty(product.quantity)} ${product.unit})."
            return
        }
        current[idx] = current[idx].copy(quantity = newQuantity)
        _cartItems.value = current
    }

    fun clearCart() {
        _cartItems.value = emptyList()
    }

    fun saveStoreConfig(
        storeName: String,
        region: String,
        defaultCreditLimitDa: Double,
        overdueDaysThreshold: Long,
        ownerPin: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val existing = (storeConfigState.value as? UiState.Success)?.data
            val res = repository.saveStoreConfig(
                storeName = storeName,
                region = region,
                defaultCreditLimitDa = defaultCreditLimitDa,
                overdueDaysThreshold = overdueDaysThreshold,
                ownerPin = ownerPin,
                existingConfig = existing,
            )
            _isActionBusy.value = false
            res.onSuccess {
                _bannerMessage.value = "تم حفظ إعدادات السبيرة بنجاح."
                onComplete(true)
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "تعذر حفظ الإعدادات."
                onComplete(false)
            }
        }
    }

    fun findDuplicateBarcodeProduct(barcode: String, ignoreProductId: String? = null): Product? {
        val clean = barcode.trim()
        return currentProducts().firstOrNull {
            it.barcode.equals(clean, ignoreCase = true) && it.id != ignoreProductId
        }
    }

    fun addProduct(
        barcode: String,
        nameAr: String,
        nameFr: String,
        category: String,
        purchasePriceDa: Double,
        sellingPriceDa: Double,
        quantity: Double,
        lowStockThreshold: Double,
        unit: String,
        addToCartAfterSave: Boolean = false,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val res = repository.addProduct(
                barcode = barcode,
                nameAr = nameAr,
                nameFr = nameFr,
                category = category,
                purchasePriceDa = purchasePriceDa,
                sellingPriceDa = sellingPriceDa,
                quantity = quantity,
                lowStockThreshold = lowStockThreshold,
                unit = unit,
            )
            _isActionBusy.value = false
            res.onSuccess { saved ->
                _bannerMessage.value = "تمت إضافة ${saved.nameAr} بسعر ${StoreConstants.formatDa(saved.sellingPriceDa)}."
                if (addToCartAfterSave && saved.quantity > 0.0) {
                    addProductToCart(saved, 1.0)
                    _scanLookup.value = ScanLookupResult.Found(saved, addedToCart = true)
                }
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "تعذر حفظ المنتج."
            }
        }
    }

    fun updateProduct(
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
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val res = repository.updateProduct(
                existing = existing,
                barcode = barcode,
                nameAr = nameAr,
                nameFr = nameFr,
                category = category,
                purchasePriceDa = purchasePriceDa,
                sellingPriceDa = sellingPriceDa,
                quantity = quantity,
                lowStockThreshold = lowStockThreshold,
                unit = unit,
            )
            _isActionBusy.value = false
            res.onSuccess {
                val priceChanged = existing.sellingPriceDa != sellingPriceDa ||
                    existing.purchasePriceDa != purchasePriceDa
                _bannerMessage.value = if (priceChanged) {
                    "تم تحديث المنتج وتسجيل تعديل السعر في السجل."
                } else {
                    "تم تحديث بيانات ${nameAr.trim()}."
                }
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "تعذر تحديث المنتج."
            }
        }
    }

    fun deleteProductWithOwnerPin(
        product: Product,
        enteredPin: String,
        reason: String,
        onSuccess: () -> Unit,
        onInvalidPin: () -> Unit,
    ) {
        val expectedPin = currentStoreConfig().ownerPin
        if (enteredPin.trim() != expectedPin) {
            onInvalidPin()
            return
        }
        viewModelScope.launch {
            _isActionBusy.value = true
            val res = repository.deleteProductWithOwnerConfirmation(product, reason)
            _isActionBusy.value = false
            res.onSuccess {
                _bannerMessage.value = "تم حذف ${product.nameAr} وحفظ العملية في سجل الحذف."
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "تعذر حذف المنتج."
            }
        }
    }

    fun checkoutCash(onComplete: (Invoice) -> Unit = {}) {
        val items = _cartItems.value
        if (items.isEmpty()) return
        viewModelScope.launch {
            _isActionBusy.value = true
            val res = repository.checkoutInvoice(
                cartItems = items,
                paymentMethod = "CASH",
                customer = null,
            )
            _isActionBusy.value = false
            res.onSuccess { inv ->
                _cartItems.value = emptyList()
                _scanLookup.value = ScanLookupResult.Idle
                _bannerMessage.value = "تمت الفاتورة نقداً: ${StoreConstants.formatDa(inv.totalDa)}"
                onComplete(inv)
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "تعذر إتمام البيع."
            }
        }
    }

    fun checkoutCredit(
        customer: Customer,
        onComplete: (Invoice) -> Unit = {},
    ) {
        val items = _cartItems.value
        if (items.isEmpty()) return
        viewModelScope.launch {
            _isActionBusy.value = true
            val res = repository.checkoutInvoice(
                cartItems = items,
                paymentMethod = "CREDIT",
                customer = customer,
            )
            _isActionBusy.value = false
            res.onSuccess { inv ->
                val newBal = customer.debtBalanceDa + inv.totalDa
                val overAlert = if (customer.creditLimitDa > 0.0 && newBal > customer.creditLimitDa) {
                    " (تنبيه: تجاوز حد الدين ${StoreConstants.formatDa(customer.creditLimitDa)})"
                } else ""
                _cartItems.value = emptyList()
                _scanLookup.value = ScanLookupResult.Idle
                _bannerMessage.value = "سُجّل دين ${StoreConstants.formatDa(inv.totalDa)} على ${customer.name} • الرصيد: ${StoreConstants.formatDa(newBal)}$overAlert"
                onComplete(inv)
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "تعذر تسجيل الفاتورة بالدين."
            }
        }
    }

    fun upsertCustomer(
        existing: Customer?,
        name: String,
        phone: String,
        creditLimitDa: Double,
        onSuccess: (Customer) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val res = repository.upsertCustomer(existing, name, phone, creditLimitDa)
            _isActionBusy.value = false
            res.onSuccess { saved ->
                _bannerMessage.value = if (existing == null) {
                    "تم فتح سجل الزبون: ${saved.name}"
                } else {
                    "تم تحديث بيانات ${saved.name}"
                }
                onSuccess(saved)
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "تعذر حفظ بيانات الزبون."
            }
        }
    }

    fun recordManualDebt(
        customer: Customer,
        amountDa: Double,
        itemsNote: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val res = repository.recordManualDebt(customer, amountDa, itemsNote)
            _isActionBusy.value = false
            res.onSuccess { newBalance ->
                val alert = if (customer.creditLimitDa > 0.0 && newBalance > customer.creditLimitDa) {
                    " • تنبيه: تجاوز الحد المسموح!"
                } else ""
                _bannerMessage.value = "سُجّل دين ${StoreConstants.formatDa(amountDa)} • الرصيد الجديد: ${StoreConstants.formatDa(newBalance)}$alert"
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "تعذر تسجيل الدين."
            }
        }
    }

    fun recordDebtPayment(
        customer: Customer,
        paidAmountDa: Double,
        repaymentMethod: RepaymentMethod,
        overpaymentAction: OverpaymentAction,
        note: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val res = repository.recordDebtPayment(
                customer = customer,
                paidAmountDa = paidAmountDa,
                repaymentMethod = repaymentMethod,
                overpaymentAction = overpaymentAction,
                note = note,
            )
            _isActionBusy.value = false
            res.onSuccess { newBalance ->
                _bannerMessage.value = "تم تسديد ${StoreConstants.formatDa(paidAmountDa)} (${repaymentMethod.labelAr}) • الرصيد المتبقي: ${StoreConstants.formatDa(newBalance)}"
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "تعذر تسجيل التسديد."
            }
        }
    }

    fun deleteCreditTxWithOwnerPin(
        tx: CreditTransaction,
        enteredPin: String,
        reason: String,
        onSuccess: () -> Unit,
        onInvalidPin: () -> Unit,
    ) {
        if (enteredPin.trim() != currentStoreConfig().ownerPin) {
            onInvalidPin()
            return
        }
        val customer = currentCustomers().firstOrNull { it.id == tx.customerId }
        viewModelScope.launch {
            _isActionBusy.value = true
            val res = repository.deleteCreditTxWithOwnerConfirmation(tx, customer, reason)
            _isActionBusy.value = false
            res.onSuccess {
                _bannerMessage.value = "تم حذف عملية الكريدي وحفظها في سجل الحذف."
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "تعذر حذف العملية."
            }
        }
    }

    fun submitEscalation(title: String, details: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isActionBusy.value = true
            val res = repository.logEscalation(title, details)
            _isActionBusy.value = false
            res.onSuccess {
                _bannerMessage.value = "تم تسجيل الإحالة لصاحب المحل بنجاح."
                onSuccess()
            }.onFailure { err ->
                _bannerMessage.value = err.localizedMessage ?: "تعذر إرسال التصعيد."
            }
        }
    }

    fun sendAssistantMessage(prompt: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty() || _aiState.value == AiUiState.Loading || _aiState.value == AiUiState.Streaming) {
            return
        }
        val historyBefore = _chatTurns.value
        val placeholderList = historyBefore + ChatTurn(isUser = true, text = cleanPrompt)
        _chatTurns.value = placeholderList
        _aiState.value = AiUiState.Loading

        val todayKey = StoreConstants.todayDayKey()
        val invoices = (invoicesState.value as? UiState.Success)?.data.orEmpty().filter { it.dayKey == todayKey }
        val txs = (creditTxState.value as? UiState.Success)?.data.orEmpty().filter { it.dayKey == todayKey }

        val ctx = StoreSnapshotContext(
            storeConfig = currentStoreConfig(),
            products = currentProducts(),
            customers = currentCustomers(),
            todayInvoices = invoices,
            todayTransactions = txs,
            customerFacingMode = _customerFacingMode.value,
        )

        viewModelScope.launch {
            try {
                val reply = aiService.streamAssistantReply(
                    userMessage = cleanPrompt,
                    historyTurns = historyBefore,
                    storeContext = ctx,
                ) { partial ->
                    _aiState.value = AiUiState.Streaming
                    _chatTurns.value = placeholderList + ChatTurn(
                        isUser = false,
                        text = partial,
                        isStreaming = true,
                    )
                }
                if (reply.isNotBlank()) {
                    _chatTurns.value = placeholderList + ChatTurn(
                        isUser = false,
                        text = reply,
                        isStreaming = false,
                    )
                    _aiState.value = AiUiState.Idle
                } else {
                    _aiState.value = AiUiState.Error("لم يُرجع المساعد الذكي أي رد. حاول مرة أخرى.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI streaming timed out", e)
                _aiState.value = AiUiState.Error("انتهت مهلة الاتصال بالمساعد الذكي. يرجى المحاولة مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: QuotaExceededException) {
                Log.e(TAG, "AI quota exceeded", e)
                _aiState.value = AiUiState.Error("تم تجاوز حصة الطلبات مؤقتاً. أعد المحاولة بعد قليل.")
            } catch (e: Exception) {
                Log.e(TAG, "AI generation failed", e)
                _aiState.value = AiUiState.Error(e.localizedMessage ?: "تعذر الاتصال بالمساعد الذكي.")
            }
        }
    }

    fun clearChat() {
        _chatTurns.value = emptyList()
        _aiState.value = AiUiState.Idle
    }
}
