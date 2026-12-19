package com.example.data.ai

import android.util.Log
import com.example.domain.NewsArticle
import com.example.domain.NewsCategory
import com.example.domain.ReliabilityTag
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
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
import org.json.JSONObject

private const val TAG = "BilingualAiTranslator"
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
    "deadline exceeded"
)

data class BilingualSummaryResult(
    val headlineDari: String,
    val headlinePashto: String,
    val summaryDari: String,
    val summaryPashto: String,
    val categoryId: String,
    val reliabilityTag: ReliabilityTag
)

class BilingualAiTranslator {

    private val responseSchema = Schema.obj(
        properties = mapOf(
            "headlineDari" to Schema.string(description = "Concise, faithful headline in Afghanistan Dari (Persian)"),
            "headlinePashto" to Schema.string(description = "Concise, faithful headline in natural Pashto"),
            "summaryDari" to Schema.string(description = "Original 3-4 sentence neutral news summary in Dari based strictly on the provided source text"),
            "summaryPashto" to Schema.string(description = "Original 3-4 sentence neutral news summary in Pashto based strictly on the provided source text"),
            "categoryId" to Schema.enumeration(
                values = NewsCategory.selectableCategories.map { it.id },
                description = "Exact matching Afghan News category slug"
            ),
            "reliabilityTag" to Schema.enumeration(
                values = ReliabilityTag.entries.map { it.name },
                description = "VERIFIED for attributed facts, DEVELOPING for ongoing reports, ALLEGATION for unconfirmed claims, OPINION for commentary"
            )
        )
    )

    private val editorialInstruction = content {
        text(
            """
            You are a neutral, senior bilingual journalist for Afghan News.
            Translate and write an ORIGINAL concise summary in BOTH:
            1) Dari (Afghanistan Persian - natural Afghan newsroom vocabulary, NOT Iranian slang)
            2) Pashto (standard Afghan newsroom Pashto)

            Strict Integrity Rules:
            - Use ONLY facts explicitly present in the supplied headline, excerpt, and publisher metadata.
            - NEVER invent statistics, quotations, dates, names, locations, or events.
            - Do NOT reproduce the source verbatim; paraphrase clearly with neutral attribution (e.g., "به گزارش ...", "د ... په وینا").
            - Clearly distinguish verified facts, developing stories, allegations/claims, and opinions.
            - Return raw JSON matching the required schema.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = this@BilingualAiTranslator.responseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = editorialInstruction
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = editorialInstruction
        )
    }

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
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateBilingualSummary(article: NewsArticle): Result<BilingualSummaryResult> {
        val prompt = buildString {
            appendLine("Publisher: ${article.publisher}")
            appendLine("Source Language: ${article.sourceLanguage}")
            appendLine("Original Headline: ${article.titleOriginal}")
            appendLine("Source Excerpt: ${article.rawExcerpt.ifBlank { "(No excerpt provided in RSS feed — summarize strictly from headline without adding facts.)" }}")
            appendLine("Suggested Category: ${article.categoryId}")
        }

        return try {
            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty response."))
            }

            val json = JSONObject(jsonString)
            val result = BilingualSummaryResult(
                headlineDari = json.getString("headlineDari").trim(),
                headlinePashto = json.getString("headlinePashto").trim(),
                summaryDari = json.getString("summaryDari").trim(),
                summaryPashto = json.getString("summaryPashto").trim(),
                categoryId = json.optString("categoryId", article.categoryId)
                    .lowercase()
                    .takeIf { slug -> NewsCategory.selectableCategories.any { it.id == slug } }
                    ?: article.categoryId,
                reliabilityTag = ReliabilityTag.fromRaw(json.optString("reliabilityTag", article.reliabilityTag.name))
            )
            Result.success(result)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Bilingual summary timed out after fallback", e)
            Result.failure(Exception("Translation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Bilingual summary generation failed", e)
            Result.failure(e)
        }
    }
}
