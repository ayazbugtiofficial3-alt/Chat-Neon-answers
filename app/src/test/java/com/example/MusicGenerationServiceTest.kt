package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ai.MusicGenerationService
import com.example.ai.MusicNotConfiguredException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MusicGenerationServiceTest {

    @Test
    fun `unconfigured placeholder key reports not configured and fails honestly`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val service = MusicGenerationService(context)
        assertFalse(service.isConfigured())

        val result = service.generateMusic("Lo-fi neon synthwave")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is MusicNotConfiguredException)
    }
}
