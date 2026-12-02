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

object AiErrorHandler {

    data class RetryConfig(
        val maxAttemptsPerModel: Int = 3,
        val initialDelayMs: Long = 1_000L,
        val maxDelayMs: Long = 8_000L,
        val backoffMultiplier: Double = 2.0
    )

    fun isTransientOrHighDemand(error: Throwable): Boolean {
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

        if (error is ServerException ||
            error is QuotaExceededException ||
            error is RequestTimeoutException ||
            error is UnknownException ||
            error is TimeoutCancellationException ||
            error is IOException
        ) {
            return true
        }

        val msg = collectErrorMessages(error)
        val transientKeywords = listOf(
            "high demand",
            "overloaded",
            "currently experiencing",
            "unavailable",
            "temporarily",
            "try again",
            "resource exhausted",
            "resource_exhausted",
            "rate limit",
            "quota",
            "too many requests",
            "429",
            "500",
            "502",
            "503",
            "504",
            "timeout",
            "timed out",
            "connection",
            "network"
        )
        return transientKeywords.any { msg.contains(it) }
    }

    fun toUserFriendlyMessage(error: Throwable): String {
        if (error is FriendlyAiException) return error.userMessage

        val msg = collectErrorMessages(error)

        return when {
            error is ContentBlockedException || error is PromptBlockedException ->
                "This request couldn't be completed due to safety guidelines. Please try rephrasing your prompt."

            error is UnsupportedUserLocationException ->
                "This AI feature isn't currently available in your region."

            error is APINotConfiguredException ||
                error is ServiceDisabledException ||
                error is PermissionMissingException ||
                error is InvalidAPIKeyException ->
                "Neon AI is temporarily unavailable while finishing service configuration. Please try again shortly."

            error is QuotaExceededException ||
                msg.contains("429") ||
                msg.contains("rate limit") ||
                msg.contains("quota") ||
                msg.contains("too many requests") ||
                msg.contains("resource_exhausted") ||
                msg.contains("resource exhausted") ->
                "Neon AI is receiving a lot of requests right now. Please wait a few seconds and try again."

            error is ServerException ||
                msg.contains("high demand") ||
                msg.contains("overloaded") ||
                msg.contains("503") ||
                msg.contains("unavailable") ||
                msg.contains("try again later") ->
                "Our AI models are busy at the moment. Please tap retry in a few seconds."

            error is TimeoutCancellationException ||
                error is RequestTimeoutException ||
                msg.contains("timeout") ||
                msg.contains("timed out") ->
                "That request took a little too long. Please check your connection and try again."

            error is IOException ||
                msg.contains("network") ||
                msg.contains("unable to resolve host") ||
                msg.contains("failed to connect") ->
                "You appear to be offline or have an unstable connection. Please check your internet and try again."

            else ->
                "Something interrupted the AI response. Please try again."
        }
    }

    private fun collectErrorMessages(error: Throwable): String {
        val sb = StringBuilder()
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 5) {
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
        val jitter = Random.nextLong(0L, 350L)
        return capped + jitter
    }

    /**
     * Executes [block] across a list of [models] with exponential backoff retries on each model
     * before falling back to the next supported model.
     */
    suspend fun <M, T> executeWithRetryAndFallback(
        models: List<M>,
        modelLabel: (M) -> String,
        config: RetryConfig = RetryConfig(),
        onStatusUpdate: ((String) -> Unit)? = null,
        block: suspend (M) -> T
    ): T {
        var lastError: Throwable? = null

        for ((modelIndex, model) in models.withIndex()) {
            val label = modelLabel(model)
            for (attempt in 0 until config.maxAttemptsPerModel) {
                try {
                    return block(model)
                } catch (e: TimeoutCancellationException) {
                    lastError = e
                    logWarn("Timeout on model $label (attempt ${attempt + 1})", e)
                    if (!handleAttemptFailure(modelIndex, models.size, attempt, config, label, onStatusUpdate)) {
                        break
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    logWarn("Error on model $label (attempt ${attempt + 1}): ${e.message}", e)
                    if (!isTransientOrHighDemand(e)) {
                        throw FriendlyAiException(toUserFriendlyMessage(e), e)
                    }
                    if (!handleAttemptFailure(modelIndex, models.size, attempt, config, label, onStatusUpdate)) {
                        break
                    }
                }
            }
        }

        val finalError = lastError ?: IllegalStateException("All AI models failed.")
        throw FriendlyAiException(toUserFriendlyMessage(finalError), finalError)
    }

    private suspend fun handleAttemptFailure(
        modelIndex: Int,
        totalModels: Int,
        attempt: Int,
        config: RetryConfig,
        currentModelLabel: String,
        onStatusUpdate: ((String) -> Unit)?
    ): Boolean {
        val hasMoreAttemptsOnCurrent = attempt + 1 < config.maxAttemptsPerModel
        val hasFallbackModel = modelIndex + 1 < totalModels

        return if (hasMoreAttemptsOnCurrent) {
            val delayMs = computeBackoffDelayMs(attempt, config)
            onStatusUpdate?.invoke("High demand — retrying automatically...")
            logDebug("Retrying $currentModelLabel in ${delayMs}ms")
            delay(delayMs)
            true
        } else if (hasFallbackModel) {
            onStatusUpdate?.invoke("Switching to backup Gemini model...")
            logDebug("Falling back from $currentModelLabel to next supported model")
            delay(400L)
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
