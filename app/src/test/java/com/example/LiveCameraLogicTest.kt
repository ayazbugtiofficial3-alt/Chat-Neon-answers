package com.example

import com.example.ui.camera.LiveCameraThrottler
import com.example.ui.camera.LiveVisionParsedResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveCameraLogicTest {

    @Test
    fun parseLiveVisionResponse_extractsObjectAndSpokenReplyCleanly() {
        val raw = """
            OBJECT: Red Fuji Apple
            REPLY: That looks like a fresh red apple, naturally rich in **fiber** and vitamin C!
        """.trimIndent()

        val parsed = LiveCameraThrottler.parseLiveVisionResponse(raw, previousLabel = null)

        assertEquals("Red Fuji Apple", parsed.detectedLabel)
        assertEquals(
            "That looks like a fresh red apple, naturally rich in fiber and vitamin C!",
            parsed.spokenText
        )
        assertTrue(parsed.hasNewChange)
    }

    @Test
    fun parseLiveVisionResponse_respectsSameTokenWithoutFalseChange() {
        val raw = """
            OBJECT: SAME
            REPLY: Still looking at the same wristwatch.
        """.trimIndent()

        val parsed = LiveCameraThrottler.parseLiveVisionResponse(
            rawText = raw,
            previousLabel = "Silver Wristwatch"
        )

        assertEquals("Silver Wristwatch", parsed.detectedLabel)
        assertFalse(parsed.hasNewChange)
    }

    @Test
    fun passiveFrameThrottler_blocksWhileSpeakingAnalyzingOrTooSoon() {
        assertFalse(
            LiveCameraThrottler.shouldTriggerPassiveAnalysis(
                isActive = true,
                isAnalyzing = false,
                isSpeaking = true,
                isUserAsking = false,
                nowMs = 10_000L,
                lastAnalysisMs = 1_000L
            )
        )
        assertFalse(
            LiveCameraThrottler.shouldTriggerPassiveAnalysis(
                isActive = true,
                isAnalyzing = true,
                isSpeaking = false,
                isUserAsking = false,
                nowMs = 10_000L,
                lastAnalysisMs = 1_000L
            )
        )
        assertFalse(
            LiveCameraThrottler.shouldTriggerPassiveAnalysis(
                isActive = true,
                isAnalyzing = false,
                isSpeaking = false,
                isUserAsking = false,
                nowMs = 3_000L,
                lastAnalysisMs = 1_000L,
                minIntervalMs = 2_600L
            )
        )
        assertTrue(
            LiveCameraThrottler.shouldTriggerPassiveAnalysis(
                isActive = true,
                isAnalyzing = false,
                isSpeaking = false,
                isUserAsking = false,
                nowMs = 4_000L,
                lastAnalysisMs = 1_000L,
                minIntervalMs = 2_600L
            )
        )
    }

    @Test
    fun shouldSpeakPassiveResult_speaksImmediatelyForNewObjectAndAvoidsImmediateRepeat() {
        val apple = LiveVisionParsedResult("Red Apple", "I see a red apple.", hasNewChange = true)
        assertTrue(
            LiveCameraThrottler.shouldSpeakPassiveResult(
                parsed = apple,
                lastSpokenLabel = null,
                lastSpokenText = null,
                lastSpokenAtMs = 0L,
                nowMs = 2_000L
            )
        )

        // Repeating same object quickly stays quiet
        val appleAgain = LiveVisionParsedResult("Red Apple!", "I see a red apple.", hasNewChange = false)
        assertFalse(
            LiveCameraThrottler.shouldSpeakPassiveResult(
                parsed = appleAgain,
                lastSpokenLabel = "Red Apple",
                lastSpokenText = "I see a red apple.",
                lastSpokenAtMs = 2_000L,
                nowMs = 5_000L
            )
        )

        // Switching to a watch speaks right away
        val watch = LiveVisionParsedResult("Luxury Watch", "Now I see a metallic wristwatch.", hasNewChange = true)
        assertTrue(
            LiveCameraThrottler.shouldSpeakPassiveResult(
                parsed = watch,
                lastSpokenLabel = "Red Apple",
                lastSpokenText = "I see a red apple.",
                lastSpokenAtMs = 2_000L,
                nowMs = 5_000L
            )
        )
    }
}
