package com.example.ai

import android.util.Log
import com.example.model.CreditTransaction
import com.example.model.Customer
import com.example.model.Invoice
import com.example.model.Product
import com.example.model.StoreConfig
import com.example.model.StoreConstants
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "SuperetteAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class StoreSnapshotContext(
    val storeConfig: StoreConfig,
    val products: List<Product>,
    val customers: List<Customer>,
    val todayInvoices: List<Invoice>,
    val todayTransactions: List<CreditTransaction>,
    val customerFacingMode: Boolean,
)

data class ChatTurn(
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
)

class SuperetteAiService {
    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemPrompt) },
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamAssistantReply(
        userMessage: String,
        historyTurns: List<ChatTurn>,
        storeContext: StoreSnapshotContext,
        onChunk: (String) -> Unit,
    ): String {
        val systemPrompt = buildSystemInstruction(storeContext)
        val primary by lazy {
            createModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemPrompt)
        }
        val fallback by lazy {
            createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemPrompt)
        }

        val chatHistory: List<Content> = historyTurns
            .filter { !it.isStreaming && it.text.isNotBlank() }
            .takeLast(12)
            .map { turn ->
                content(role = if (turn.isUser) "user" else "model") {
                    text(turn.text)
                }
            }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = chatHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    private fun buildSystemInstruction(ctx: StoreSnapshotContext): String {
        val cfg = ctx.storeConfig
        val lowStock = ctx.products.filter { it.isLowStock }

        val productsBlock = if (ctx.products.isEmpty()) {
            "لا توجد منتجات مسجلة حالياً في قاعدة البيانات."
        } else {
            ctx.products.take(80).joinToString("\n") { p ->
                if (ctx.customerFacingMode) {
                    "- ${p.displayTitle} | الباركود: ${p.barcode} | السعر: ${StoreConstants.formatDa(p.sellingPriceDa)} | المتوفر: ${StoreConstants.formatQty(p.quantity)} ${p.unit}"
                } else {
                    "- ${p.displayTitle} | الباركود: ${p.barcode} | الشراء: ${StoreConstants.formatDa(p.purchasePriceDa)} | البيع: ${StoreConstants.formatDa(p.sellingPriceDa)} | المتوفر: ${StoreConstants.formatQty(p.quantity)} ${p.unit} | حد التنبيه: ${StoreConstants.formatQty(p.lowStockThreshold)}"
                }
            }
        }

        if (ctx.customerFacingMode) {
            return """
أنت "مساعد السبيرة الذكي" لسبيرة "${cfg.storeName}" الواقعة في "${cfg.region}".
الوضع الحالي: وضع الرد اللطيف على الزبون.
القواعد الصارمة:
- العملة: دينار جزائري (DA)، اكتب الأسعار بالأرقام مثل: 150 DA.
- أجب بلباقة واختصار باللغة العربية البسيطة.
- لا تكشف أبداً عن أسعار الشراء، أو إجمالي مبيعات المحل، أو أسماء/هواتف/ديون أي زبون.
- لا تخترع أي سعر أو منتج غير موجود في القائمة التالية. إذا لم تجد المنتج، قل ذلك بأدب.
- عند عرض أكثر من منتج، استخدم جدولاً بصيغة: الاسم | السعر | المتوفر.

قائمة المنتجات المتوفرة حالياً:
$productsBlock
            """.trimIndent()
        }

        val cashTotal = ctx.todayInvoices.filter { it.paymentMethod == "CASH" }.sumOf { it.totalDa }
        val newDebtsTotal = ctx.todayTransactions.filter { it.txType == "DEBT" }.sumOf { it.amountDa }
        val repaymentsTotal = ctx.todayTransactions.filter { it.txType == "PAYMENT" }.sumOf { it.amountDa }
        val overdueCustomers = ctx.customers.filter { it.isOverdue(cfg.overdueDaysThreshold) }
        val overLimitCustomers = ctx.customers.filter { it.exceedsLimit }

        val customersBlock = if (ctx.customers.isEmpty()) {
            "لا يوجد زبائن مسجلون في سجل الكريدي حالياً."
        } else {
            ctx.customers.take(60).joinToString("\n") { c ->
                val flags = buildList {
                    if (c.exceedsLimit) add("متجاوز للحد")
                    if (c.isOverdue(cfg.overdueDaysThreshold)) add("متأخر +${cfg.overdueDaysThreshold} يوم")
                }.joinToString("، ")
                "- ${c.name} (${c.phone.ifBlank { "بدون هاتف" }}) | الرصيد: ${StoreConstants.formatDa(c.debtBalanceDa)} | الحد: ${StoreConstants.formatDa(c.creditLimitDa)} | آخر حركة: ${StoreConstants.formatShortDate(c.lastTransactionAt)}${if (flags.isNotEmpty()) " [$flags]" else ""}"
            }
        }

        val lowStockBlock = if (lowStock.isEmpty()) {
            "لا توجد منتجات قريبة من النفاد."
        } else {
            lowStock.joinToString("\n") { "- ${it.displayTitle}: المتوفر ${StoreConstants.formatQty(it.quantity)} ${it.unit} (حد التنبيه: ${StoreConstants.formatQty(it.lowStockThreshold)})" }
        }

        return """
أنت "مساعد السبيرة الذكي" لسبيرة "${cfg.storeName}" في "${cfg.region}".
مهمتك مساعدة البائع وصاحب المحل بدقة وسرعة واختصار.
العملة: دينار جزائري (DA) مثل: 150 DA.

قواعدك الأساسية:
1. لا تخترع أسعاراً أو أرصدة أو مبيعات. اعتمد فقط على البيانات الحية أدناه، وإذا لم تجد المعلومة قل ذلك بوضوح واطلبها.
2. لا تحذف أي منتج أو عملية دين بدون تأكيد صريح من صاحب المحل، واحفظ سجل الحذف.
3. احترم خصوصية الزبائن ولا تشارك معلوماتهم مع طرف ثالث.
4. كن مختصراً وسريعاً: اعرض النتيجة أولاً ثم التفاصيل عند الحاجة، واستعمل المصطلحات الشائعة (الكريدي، الفاتورة، الباركود).
5. تنسيق العرض بالجداول عند تعدد العناصر:
   - منتج بالباركود: الاسم | السعر | المتوفر
   - كشف زبون: التاريخ | العملية | المبلغ | الرصيد
   - تقرير يومي: إجمالي النقد، إجمالي الديون الجديدة، إجمالي التسديدات، عدد الفواتير، المنتجات القريبة من النفاد.
6. التصعيد الفوري لصاحب المحل عند: خلاف مع زبون حول دين أو مبلغ كبير، اختلاف كبير بين الكمية في النظام والرف، عطل في جهاز الباركود أو الطابعة، أو أي موقف غير واضح.

ملخص اليوم (${StoreConstants.todayDayKey()}):
- عدد الفواتير: ${ctx.todayInvoices.size}
- إجمالي النقد: ${StoreConstants.formatDa(cashTotal)}
- إجمالي الديون الجديدة (الكريدي): ${StoreConstants.formatDa(newDebtsTotal)}
- إجمالي التسديدات: ${StoreConstants.formatDa(repaymentsTotal)}
- زبائن متجاوزون للحد (${StoreConstants.formatDa(cfg.defaultCreditLimitDa)} افتراضياً): ${overLimitCustomers.size}
- زبائن متأخرون (+${cfg.overdueDaysThreshold} يوماً): ${overdueCustomers.size}

المنتجات القريبة من النفاد:
$lowStockBlock

المنتجات المسجلة (${ctx.products.size}):
$productsBlock

سجل الزبائن والديون (${ctx.customers.size}):
$customersBlock
        """.trimIndent()
    }
}
