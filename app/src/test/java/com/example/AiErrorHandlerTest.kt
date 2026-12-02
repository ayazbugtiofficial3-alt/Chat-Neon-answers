package com.example

import com.example.ai.AiErrorHandler
import com.example.ai.FriendlyAiException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AiErrorHandlerTest {

    @Test
    fun `high demand and transient errors are detected as retryable`() {
        assertTrue(
            AiErrorHandler.isTransientOrHighDemand(
                RuntimeException("This model is currently experiencing high demand. Please try again later.")
            )
        )
        assertTrue(AiErrorHandler.isTransientOrHighDemand(RuntimeException("503 Service Unavailable")))
        assertTrue(AiErrorHandler.isTransientOrHighDemand(RuntimeException("429 Too Many Requests")))
        assertTrue(AiErrorHandler.isTransientOrHighDemand(IOException("Connection reset")))
    }

    @Test
    fun `non-transient client errors are not retried`() {
        assertFalse(
            AiErrorHandler.isTransientOrHighDemand(
                IllegalArgumentException("Unsupported image format")
            )
        )
    }

    @Test
    fun `retries primary model with backoff and succeeds on second attempt`() = runTest {
        val attempts = mutableListOf<String>()
        val config = AiErrorHandler.RetryConfig(
            maxAttemptsPerModel = 2,
            initialDelayMs = 10L,
            maxDelayMs = 50L
        )

        val result = AiErrorHandler.executeWithRetryAndFallback(
            models = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite"),
            modelLabel = { it },
            config = config
        ) { model ->
            attempts.add(model)
            if (attempts.size == 1) {
                throw RuntimeException("This model is currently experiencing high demand. Please try again later.")
            }
            "Success from $model"
        }

        assertEquals("Success from gemini-3.8-flash", result)
        assertEquals(listOf("gemini-3.8-flash", "gemini-3.8-flash"), attempts)
    }

    @Test
    fun `falls back to supported backup model when primary fails with high demand`() = runTest {
        val attempts = mutableListOf<String>()
        val statusUpdates = mutableListOf<String>()
        val config = AiErrorHandler.RetryConfig(
            maxAttemptsPerModel = 2,
            initialDelayMs = 10L,
            maxDelayMs = 50L
        )

        val result = AiErrorHandler.executeWithRetryAndFallback(
            models = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite"),
            modelLabel = { it },
            config = config,
            onStatusUpdate = { statusUpdates.add(it) }
        ) { model ->
            attempts.add(model)
            if (model == "gemini-3.8-flash") {
                throw RuntimeException("This model is currently experiencing high demand. Please try again later.")
            }
            "Recovered via $model"
        }

        assertEquals("Recovered via gemini-3.5-flash-lite", result)
        assertEquals(
            listOf("gemini-3.8-flash", "gemini-3.8-flash", "gemini-3.5-flash-lite"),
            attempts
        )
        assertTrue(statusUpdates.any { it.contains("Switching to backup Gemini model") })
    }

    @Test
    fun `surfaces clean user-friendly error when all models fail`() = runTest {
        val config = AiErrorHandler.RetryConfig(
            maxAttemptsPerModel = 2,
            initialDelayMs = 10L,
            maxDelayMs = 50L
        )

        var caught: FriendlyAiException? = null
        try {
            AiErrorHandler.executeWithRetryAndFallback(
                models = listOf("gemini-3.8-flash", "gemini-3.5-flash-lite"),
                modelLabel = { it },
                config = config
            ) {
                throw RuntimeException("This model is currently experiencing high demand. Please try again later.")
            }
        } catch (e: FriendlyAiException) {
            caught = e
        }

        assertEquals(
            "Our AI models are busy at the moment. Please tap retry in a few seconds.",
            caught?.userMessage
        )
    }
}
