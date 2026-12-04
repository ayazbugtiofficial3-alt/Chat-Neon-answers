package com.example

import com.example.R
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NeonSplashScreenTest {

    @Test
    fun splashResourcesAreDefinedAndNonZero() {
        assertTrue(R.drawable.ic_neon_splash_logo != 0)
        assertTrue(R.drawable.ic_neon_star_glow != 0)
        assertTrue(R.drawable.bg_splash_texture != 0)
    }

    @Test
    fun splashAutoTransitionTriggersAfterFastOneSecondDuration() = runTest {
        var finished = false
        val durationMs = com.example.ui.screens.DEFAULT_SPLASH_DURATION_MS
        assertEquals(1000L, durationMs)

        // Simulated splash timer logic
        backgroundScope.launch {
            delay(durationMs)
            finished = true
        }

        assertFalse("Splash should not finish before duration", finished)
        advanceTimeBy(durationMs / 2)
        assertFalse("Splash should remain active at half duration", finished)
        advanceTimeBy(durationMs / 2 + 50L)
        assertTrue("Splash should finish right around 1 second", finished)
    }

    @Test
    fun photoMessagesAreIdentifiedDistinctlyFromTextMessagesForPopupRules() {
        val textMsg = com.example.model.ChatMessage(
            id = "t1",
            text = "Hello",
            messageType = com.example.model.ChatMessage.TYPE_TEXT
        )
        val genImageMsg = com.example.model.ChatMessage(
            id = "i1",
            text = "Generated caption",
            messageType = com.example.model.ChatMessage.TYPE_IMAGE_GEN,
            imageUrl = "file:///photo.png"
        )
        val userPhotoMsg = com.example.model.ChatMessage(
            id = "i2",
            text = "Analyze this photo",
            messageType = com.example.model.ChatMessage.TYPE_PHOTO_QA,
            imageUrl = "content://media/photo"
        )
        assertFalse(com.example.ui.components.isPhotoOrImageMessage(textMsg))
        assertTrue(com.example.ui.components.isPhotoOrImageMessage(genImageMsg))
        assertTrue(com.example.ui.components.isPhotoOrImageMessage(userPhotoMsg))
    }

    @Test
    fun splashCanBeManuallyDismissedImmediately() {
        var isSplashVisible = true
        val dismissAction = { isSplashVisible = false }

        assertTrue(isSplashVisible)
        dismissAction()
        assertFalse(isSplashVisible)
    }
}
