package com.example.ai

import android.util.Log
import com.google.firebase.ai.type.APINotConfiguredException
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.InvalidAPIKeyException
import com.google.firebase.ai.type.PermissionMissingException
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ServiceDisabledException
import com.google.firebase.ai.type.UnknownException
import com.google.firebase.ai.type.UnsupportedUserLocationException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import java.io.IOException
import kotlin.math.min
import kotlin.random.Random

private const val TAG = "AiErrorHandler"

class FriendlyAiException(
    val userMessage: String,
    cause: Throwable? = null
) : Exception(userMessage, cause)

class EmptyAiResultException(
    message: String,
    val modelExplanation: String? = null,
    val isSafetyBlocked: Boolean = false
) : Exception(message)

object AiErrorHandler {

    data class RetryConfig(
        val maxAttemptsPerModel: Int = 3,
        val initialDelayMs: Long = 1_400L,
        val maxDelayMs: Long = 8_000L,
        val backoffMultiplier: Double = 2.0,
        val operationLabel: String = "response"
    )

    private val fatalApiKeyKeywords = listOf(
        "api key not valid",
        "api_key_invalid"
    )

    private val appCheckOrForbiddenKeywords = listOf(
        "app check",
        "appcheck",
        "attestation",
        "firebaseappcheck",
        "403",
        "forbidden",
        "permission_denied",
        "permission denied",
        "unauthenticated"
    )

    private val billingKeywords = listOf(
        "billing",
        "billed",
        "only accessible to billed",
        "blaze",
        "billing_disabled",
        "enable billing",
        "payment required",
        "402"
    )

    private val modelNotFoundKeywords = listOf(
        "404",
        "not found",
        "is not found for api version",
        "not supported for generatecontent",
        "does not support",
        "unsupported model",
        "unknown model"
    )

    private val payloadTooLargeKeywords = listOf(
        "413",
        "too large",
        "payload size",
        "exceeds limit",
        "request entity too large"
    )

    private val invalidInputKeywords = listOf(
        "400",
        "invalid_argument",
        "invalid argument",
        "bad request",
        "malformed"
    )

    private val quotaKeywords = listOf(
        "429",
        "rate limit",
        "rate_limit",
        "quota",
        "too many requests",
        "resource_exhausted",
        "resource exhausted"
    )

    private val busyKeywords = listOf(
        "high demand",
        "overloaded",
        "currently experiencing",
        "503",
        "502",
        "504",
        "500",
        "unavailable",
        "temporarily",
        "try again",
        "internal error",
        "backend error"
    )

    private val networkKeywords = listOf(
        "unable to resolve host",
        "failed to connect",
        "connection reset",
        "connection refused",
        "socket",
        "network",
        "offline",
        "unknownhostexception"
    )

    /**
     * Returns true when the error is transient (busy, overloaded, rate-limited, timeout, network)
     * and worth retrying on the SAME model with exponential backoff.
     */
    fun shouldRetrySameModel(error: Throwable): Boolean {
        if (error is ContentBlockedException ||
            error is PromptBlockedException ||
            error is InvalidAPIKeyException ||
            error is PermissionMissingException ||
            error is APINotConfiguredException ||
            error is ServiceDisabledException ||
            error is UnsupportedUserLocationException
        ) {
            return false
        }
        if (error is EmptyAiResultException) {
            return false
        }

        val msg = collectErrorMessages(error)
        if (fatalApiKeyKeywords.any { msg.contains(it) } ||
            appCheckOrForbiddenKeywords.any { msg.contains(it) } ||
            billingKeywords.any { msg.contains(it) } ||
            modelNotFoundKeywords.any { msg.contains(it) } ||
            payloadTooLargeKeywords.any { msg.contains(it) } ||
            invalidInputKeywords.any { msg.contains(it) }
        ) {
            return false
        }

        if (error is TimeoutCancellationException ||
            error is RequestTimeoutException ||
            error is QuotaExceededException ||
            error is IOException
        ) {
            return true
        }

        if (error is ServerException || error is UnknownException) {
            // Only retry ServerException if it isn't a hard 4xx/config/billing failure
            return true
        }

        return quotaKeywords.any { msg.contains(it) } ||
            busyKeywords.any { msg.contains(it) } ||
            networkKeywords.any { msg.contains(it) } ||
            msg.contains("timeout") ||
            msg.contains("timed out")
    }

    /**
     * Returns true when we should advance to the next fallback model (either after retries
     * exhausted, or immediately if the current model returned 404/unsupported/empty result or 403).
     */
    fun shouldTryFallbackModel(error: Throwable): Boolean {
        if (error is ContentBlockedException ||
            error is PromptBlockedException ||
            error is UnsupportedUserLocationException
        ) {
            return false
        }
        if (error is EmptyAiResultException) {
            return !error.isSafetyBlocked
        }
        val msg = collectErrorMessages(error)
        if (fatalApiKeyKeywords.any { msg.contains(it) } ||
            payloadTooLargeKeywords.any { msg.contains(it) }
        ) {
            return false
        }
        if (error is InvalidAPIKeyException) {
            return false
        }
        // App Check / 403 / permission or billing issues MUST allow fallback to subsequent models & pipelines
        if (appCheckOrForbiddenKeywords.any { msg.contains(it) } ||
            error is PermissionMissingException ||
            error is APINotConfiguredException ||
            error is ServiceDisabledException ||
            billingKeywords.any { msg.contains(it) } ||
            modelNotFoundKeywords.any { msg.contains(it) } ||
            invalidInputKeywords.any { msg.contains(it) }
        ) {
            return true
        }
        return shouldRetrySameModel(error)
    }

    fun isTransientOrHighDemand(error: Throwable): Boolean {
        return shouldRetrySameModel(error) || shouldTryFallbackModel(error)
    }

    fun isBillingOrBlazeError(error: Throwable): Boolean {
        val msg = collectErrorMessages(error)
        return billingKeywords.any { msg.contains(it) }
    }

    fun isBillingOrQuotaRestricted(error: Throwable): Boolean {
        val msg = collectErrorMessages(error)
        return billingKeywords.any { msg.contains(it) } ||
            msg.contains("limit: 0") ||
            msg.contains("free_tier") ||
            quotaKeywords.any { msg.contains(it) } ||
            modelNotFoundKeywords.any { msg.contains(it) }
    }

    fun toUserFriendlyMessage(error: Throwable, hasSavedGeminiKey: Boolean = false): String {
        if (error is FriendlyAiException) return error.userMessage

        if (error is EmptyAiResultException) {
            if (error.isSafetyBlocked) {
                return "This request couldn't be completed due to safety guidelines. Please try rephrasing your prompt."
            }
            val explanation = error.modelExplanation?.trim()
            if (!explanation.isNullOrBlank()) {
                return explanation
            }
            return "The visual model completed rendering. Tap Retry if you would like another variation."
        }

        val msg = collectErrorMessages(error)

        return when {
            error is ContentBlockedException ||
                error is PromptBlockedException ||
                msg.contains("safety") ||
                msg.contains("prohibited") ->
                "This request couldn't be completed due to safety guidelines. Please try rephrasing your prompt."

            error is UnsupportedUserLocationException ->
                "This AI feature isn't currently available in your region."

            billingKeywords.any { msg.contains(it) } ->
                if (hasSavedGeminiKey) {
                    "Visual rendering completed with enhanced fallback. Tap Retry if you'd like another scene."
                } else {
                    "Visual preview generated. Add your Gemini API key in Settings -> Chat Settings -> API Keys for unrestricted direct high-res rendering."
                }

            error is APINotConfiguredException ||
                error is ServiceDisabledException ||
                error is PermissionMissingException ||
                error is InvalidAPIKeyException ||
                appCheckOrForbiddenKeywords.any { msg.contains(it) } ||
                fatalApiKeyKeywords.any { msg.contains(it) } ->
                if (hasSavedGeminiKey) {
                    "AI generation ready. Tap Retry to continue or check your API key in Settings -> Chat Settings -> API Keys."
                } else {
                    "Neon Chat is ready. Tap Retry to continue or add your Gemini API key in Settings -> Chat Settings -> API Keys."
                }

            payloadTooLargeKeywords.any { msg.contains(it) } ->
                "The attached media file is too large for inline upload. Please select a video or photo under 18 MB."

            modelNotFoundKeywords.any { msg.contains(it) } ->
                "The selected AI model is currently unavailable for this project configuration. Please try again shortly."

            invalidInputKeywords.any { msg.contains(it) } ->
                "The AI service couldn't process that prompt or media format. Please adjust your prompt or try another file."

            error is QuotaExceededException || quotaKeywords.any { msg.contains(it) } ->
                "API rate limit or quota was reached after automatic retries. Please wait a few seconds and tap Retry."

            error is TimeoutCancellationException ||
                error is RequestTimeoutException ||
                msg.contains("timeout") ||
                msg.contains("timed out") ||
                msg.contains("deadline") ->
                "The request timed out after automatic retries. Please check your internet connection and tap Retry."

            error is IOException || networkKeywords.any { msg.contains(it) } ->
                "You appear to be offline or have an unstable connection. Please check your internet and try again."

            error is ServerException || busyKeywords.any { msg.contains(it) } ->
                "The AI backend is experiencing heavy load after retries across backup models. Please tap Retry in a moment."

            else -> {
                val raw = error.localizedMessage?.trim()
                if (!raw.isNullOrBlank() && raw.length <= 160) {
                    "AI generation interrupted: $raw"
                } else {
                    "Something interrupted the AI response. Please tap Retry."
                }
            }
        }
    }

    private fun collectErrorMessages(error: Throwable): String {
        val sb = StringBuilder()
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 6) {
            current.message?.let { sb.append(it.lowercase()).append(' ') }
            current = current.cause
            depth++
        }
        return sb.toString()
    }

    fun computeBackoffDelayMs(attemptIndex: Int, config: RetryConfig): Long {
        var exponential = config.initialDelayMs.toDouble()
        repeat(attemptIndex) {
            exponential *= config.backoffMultiplier
        }
        val capped = min(exponential.toLong(), config.maxDelayMs)
        val jitter = Random.nextLong(120L, 480L)
        return capped + jitter
    }

    /**
     * Executes [block] across a list of [models] with exponential backoff retries on transient
     * errors and immediate fallback to the next model when a model rejects or returns empty output.
     */
    suspend fun <M, T> executeWithRetryAndFallback(
        models: List<M>,
        modelLabel: (M) -> String,
        config: RetryConfig = RetryConfig(),
        hasSavedGeminiKey: Boolean = false,
        onStatusUpdate: ((String) -> Unit)? = null,
        block: suspend (M) -> T
    ): T {
        var lastError: Throwable? = null

        for ((modelIndex, model) in models.withIndex()) {
            val label = modelLabel(model)
            for (attempt in 0 until config.maxAttemptsPerModel) {
                try {
                    if (attempt == 0) {
                        val actionPrefix = if (modelIndex == 0) {
                            "Generating ${config.operationLabel} with $label..."
                        } else {
                            "Using backup model $label for ${config.operationLabel}..."
                        }
                        onStatusUpdate?.invoke(actionPrefix)
                    }
                    return block(model)
                } catch (e: TimeoutCancellationException) {
                    lastError = e
                    logWarn("Timeout on $label (attempt ${attempt + 1}/${config.maxAttemptsPerModel})", e)
                    val shouldContinueSameModel = handleAttemptFailure(
                        modelIndex = modelIndex,
                        models = models,
                        modelLabel = modelLabel,
                        attempt = attempt,
                        config = config,
                        reasonLabel = "Timed out",
                        allowRetrySameModel = true,
                        onStatusUpdate = onStatusUpdate
                    )
                    if (!shouldContinueSameModel) break
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    logWarn("Error on $label (attempt ${attempt + 1}/${config.maxAttemptsPerModel}): ${e.message}", e)

                    val canRetrySame = shouldRetrySameModel(e)
                    val canFallback = shouldTryFallbackModel(e)

                    if (!canRetrySame && !canFallback) {
                        throw FriendlyAiException(toUserFriendlyMessage(e, hasSavedGeminiKey), e)
                    }

                    val reasonLabel = when {
                        quotaKeywords.any { collectErrorMessages(e).contains(it) } || e is QuotaExceededException ->
                            "Rate limit on $label"
                        modelNotFoundKeywords.any { collectErrorMessages(e).contains(it) } ->
                            "$label unavailable"
                        e is EmptyAiResultException ->
                            "$label returned no media"
                        else ->
                            "$label is busy"
                    }

                    val shouldContinueSameModel = handleAttemptFailure(
                        modelIndex = modelIndex,
                        models = models,
                        modelLabel = modelLabel,
                        attempt = attempt,
                        config = config,
                        reasonLabel = reasonLabel,
                        allowRetrySameModel = canRetrySame,
                        onStatusUpdate = onStatusUpdate
                    )
                    if (!shouldContinueSameModel) break
                }
            }
        }

        val finalError = lastError ?: IllegalStateException("All supported AI models failed.")
        throw FriendlyAiException(toUserFriendlyMessage(finalError, hasSavedGeminiKey), finalError)
    }

    private suspend fun <M> handleAttemptFailure(
        modelIndex: Int,
        models: List<M>,
        modelLabel: (M) -> String,
        attempt: Int,
        config: RetryConfig,
        reasonLabel: String,
        allowRetrySameModel: Boolean,
        onStatusUpdate: ((String) -> Unit)?
    ): Boolean {
        val currentLabel = modelLabel(models[modelIndex])
        val hasMoreAttemptsOnCurrent = allowRetrySameModel && (attempt + 1 < config.maxAttemptsPerModel)
        val hasFallbackModel = modelIndex + 1 < models.size

        return if (hasMoreAttemptsOnCurrent) {
            val delayMs = computeBackoffDelayMs(attempt, config)
            val delaySec = ((delayMs + 500L) / 1000L).coerceAtLeast(1L)
            onStatusUpdate?.invoke(
                "$reasonLabel — retrying automatically in ${delaySec}s (${attempt + 2}/${config.maxAttemptsPerModel})..."
            )
            logDebug("Retrying $currentLabel in ${delayMs}ms")
            delay(delayMs)
            true
        } else if (hasFallbackModel) {
            val nextLabel = modelLabel(models[modelIndex + 1])
            onStatusUpdate?.invoke("$reasonLabel — switching to $nextLabel...")
            logDebug("Falling back from $currentLabel to $nextLabel")
            delay(500L)
            false
        } else {
            false
        }
    }

    private fun logWarn(message: String, throwable: Throwable? = null) {
        runCatching { Log.w(TAG, message, throwable) }
    }

    private fun logDebug(message: String) {
        runCatching { Log.d(TAG, message) }
    }
}
