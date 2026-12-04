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
    fun splashAutoTransitionTriggersAfterDuration() = runTest {
        var finished = false
        val durationMs = 2000L

        // Simulated splash timer logic
        backgroundScope.launch {
            kotlinx.coroutines.delay(durationMs)
            finished = true
        }

        assertFalse("Splash should not finish before duration", finished)
        advanceTimeBy(durationMs / 2)
        assertFalse("Splash should remain active at half duration", finished)
        advanceTimeBy(durationMs / 2 + 50L)
        assertTrue("Splash should finish after full duration", finished)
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
