package com.example.ai

import android.util.Log
import com.example.data.model.Customer
import com.example.data.model.Expense
import com.example.data.model.Invoice
import com.example.data.model.Product
import com.example.data.model.roundMoney
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "BusinessInsightsAI"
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

data class ReorderSuggestion(
    val productId: String,
    val productName: String,
    val currentStock: Long,
    val suggestedQty: Long,
    val urgency: String, // HIGH, MEDIUM, LOW
    val reason: String,
)

data class InsightCardData(
    val title: String,
    val detail: String,
    val category: String, // PROFIT, RISK, GROWTH, UDHAAR
)

data class BusinessInsightsReport(
    val headline: String,
    val reorderSuggestions: List<ReorderSuggestion>,
    val insights: List<InsightCardData>,
    val generatedAt: Long = System.currentTimeMillis(),
)

sealed interface AiInsightsUiState {
    data object Idle : AiInsightsUiState
    data object Loading : AiInsightsUiState
    data class Success(val report: BusinessInsightsReport) : AiInsightsUiState
    data class Error(val message: String) : AiInsightsUiState
}

/**
 * Generates structured retail insights and low-stock reorder guidance using Firebase AI Logic
 * (gemini-4-hydrogen LOW primary + gemini-3.5-flash-lite MINIMAL transient fallback).
 * Sends strictly anonymized aggregate metrics — no customer phones, emails, or PINs.
 */
class BusinessInsightsService {

    private val insightsSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "One crisp sentence summarizing current store health"),
            "reorderSuggestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "productName" to Schema.string(description = "Exact product name from input"),
                        "suggestedQty" to Schema.integer(description = "Recommended restock quantity"),
                        "urgency" to Schema.enumeration(
                            values = listOf("HIGH", "MEDIUM", "LOW"),
                            description = "Restock urgency",
                        ),
                        "reason" to Schema.string(description = "Short reason under 16 words"),
                    ),
                ),
                description = "Up to 6 products needing restock soon",
            ),
            "insights" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Short action title"),
                        "detail" to Schema.string(description = "Concrete store recommendation under 28 words"),
                        "category" to Schema.enumeration(
                            values = listOf("PROFIT", "RISK", "GROWTH", "UDHAAR"),
                            description = "Insight theme",
                        ),
                    ),
                ),
                description = "3 to 5 practical retail insights",
            ),
        ),
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = insightsSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun analyzeStore(
        products: List<Product>,
        invoices: List<Invoice>,
        expenses: List<Expense>,
        customers: List<Customer>,
        currencySymbol: String,
    ): BusinessInsightsReport {
        val now = System.currentTimeMillis()
        val last30DaysMs = now - 30L * 86_400_000L
        val recentInvoices = invoices.filter { it.createdAt >= last30DaysMs }
        val recentExpenses = expenses.filter { it.dateMillis >= last30DaysMs }

        val soldQtyByProduct = mutableMapOf<String, Long>()
        var totalDiscounts = 0.0
        var totalReturns = 0.0
        recentInvoices.forEach { inv ->
            totalDiscounts += inv.discountAmount
            totalReturns += inv.returnAmount
            inv.items.forEach { line ->
                soldQtyByProduct[line.name] = (soldQtyByProduct[line.name] ?: 0L) + line.qty
            }
        }

        val totalSales = recentInvoices.sumOf { it.grandTotal }.roundMoney()
        val totalExp = recentExpenses.sumOf { it.amount }.roundMoney()
        val dueCustomersCount = customers.count { it.dueBalance > 0.009 }
        val totalCustomerDues = customers.sumOf { it.dueBalance }.roundMoney()

        val lowStockLines = products
            .sortedBy { it.stockQty - it.lowStockThreshold }
            .take(12)
            .joinToString("\n") { p ->
                val sold30 = soldQtyByProduct[p.name] ?: 0L
                val variant = listOfNotNull(p.size.takeIf { it.isNotBlank() }, p.color.takeIf { it.isNotBlank() }).joinToString("/")
                "- ${p.name}${if (variant.isNotBlank()) " [$variant]" else ""}: stock=${p.stockQty}, alertAt=${p.lowStockThreshold}, sold30d=$sold30, cost=$currencySymbol${p.costPrice.toInt()}, sell=$currencySymbol${p.sellPrice.toInt()}"
            }

        val topSellers = soldQtyByProduct.entries
            .sortedByDescending { it.value }
            .take(6)
            .joinToString(", ") { "${it.key} (${it.value} sold)" }
            .ifBlank { "None yet" }

        val prompt = """
            You are a concise retail business advisor for an Indian clothing & retail shop using BillStock.
            Analyze these anonymized 30-day store metrics and return practical, actionable JSON insights:
            - Currency: $currencySymbol
            - Total SKUs: ${products.size}, Low-stock SKUs: ${products.count { it.lowStockAlert }}, Out-of-stock SKUs: ${products.count { it.outOfStock }}
            - 30d Invoices: ${recentInvoices.size}, Sales: $currencySymbol$totalSales, Discounts: $currencySymbol${totalDiscounts.roundMoney()}, Returns: $currencySymbol${totalReturns.roundMoney()}
            - 30d Expenses: $currencySymbol$totalExp
            - Pending Customer Dues (Udhaar): $currencySymbol$totalCustomerDues across $dueCustomersCount accounts
            - Top Sellers (30d): $topSellers
            - Inventory Snapshot:
            ${lowStockLines.ifBlank { "- No products added yet" }}
            Suggest restock quantities only for items that genuinely exist in the inventory snapshot (use their exact product name). Keep every tip short, direct, and easy for a busy shop owner to read.
        """.trimIndent()

        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            error("AI returned an empty response. Please try again.")
        }

        val obj = JSONObject(rawJson)
        val headline = obj.optString("headline", "Store summary ready.").trim()
        val productLookup = products.associateBy { it.name.trim().lowercase() }

        val reordersJson = obj.optJSONArray("reorderSuggestions")
        val reorders = buildList {
            if (reordersJson != null) {
                for (i in 0 until reordersJson.length()) {
                    val item = reordersJson.optJSONObject(i) ?: continue
                    val pName = item.optString("productName", "").trim()
                    if (pName.isEmpty()) continue
                    val matched = productLookup[pName.lowercase()]
                    add(
                        ReorderSuggestion(
                            productId = matched?.id.orEmpty(),
                            productName = matched?.name ?: pName,
                            currentStock = matched?.stockQty ?: 0L,
                            suggestedQty = item.optLong("suggestedQty", 10L).coerceAtLeast(1L),
                            urgency = item.optString("urgency", "MEDIUM").uppercase(),
                            reason = item.optString("reason", "Low stock").trim(),
                        )
                    )
                }
            }
        }

        val insightsJson = obj.optJSONArray("insights")
        val insights = buildList {
            if (insightsJson != null) {
                for (i in 0 until insightsJson.length()) {
                    val item = insightsJson.optJSONObject(i) ?: continue
                    val title = item.optString("title", "").trim()
                    val detail = item.optString("detail", "").trim()
                    if (title.isNotEmpty() && detail.isNotEmpty()) {
                        add(
                            InsightCardData(
                                title = title,
                                detail = detail,
                                category = item.optString("category", "GROWTH").uppercase(),
                            )
                        )
                    }
                }
            }
        }

        return BusinessInsightsReport(
            headline = headline,
            reorderSuggestions = reorders,
            insights = insights,
        )
    }
}
