package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.VoicePreferencesStore
import com.example.model.AiVoiceOption
import com.example.voice.VoiceOutputManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VoicePersistenceAndOutputTest {

    @Test
    fun `seven unique AI voices are defined`() {
        val voices = AiVoiceOption.entries
        assertEquals(7, voices.size)
        assertEquals(7, voices.map { it.id }.toSet().size)
        assertEquals(
            listOf(
                "Male Voice (Man)",
                "Female Voice",
                "Child Voice",
                "Deep Male Voice",
                "Soft Female Voice",
                "Professional Voice",
                "Casual Voice"
            ),
            voices.map { it.displayName }
        )
    }

    @Test
    fun `voice preferences persist per user across store reloads and stay isolated`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store1 = VoicePreferencesStore(context)

        // New users start with default voice
        assertEquals(AiVoiceOption.DEFAULT_VOICE, store1.getPreference("new_user_1").selectedVoice)

        // Save separate voices for Alice, Bob, and Guest
        store1.savePreference("alice_uid", AiVoiceOption.DEEP_MALE_VOICE, autoSpeakResponses = true, voiceIdentityConsent = true)
        store1.savePreference("bob_uid", AiVoiceOption.SOFT_FEMALE_VOICE, autoSpeakResponses = false, voiceIdentityConsent = false)
        store1.savePreference(null, AiVoiceOption.CASUAL_VOICE, autoSpeakResponses = true, voiceIdentityConsent = false)

        // Simulate app restart with fresh VoicePreferencesStore instance
        val store2 = VoicePreferencesStore(context)
        val alicePref = store2.getPreference("alice_uid")
        val bobPref = store2.getPreference("bob_uid")
        val guestPref = store2.getPreference(null)

        assertEquals(AiVoiceOption.DEEP_MALE_VOICE, alicePref.selectedVoice)
        assertTrue(alicePref.autoSpeakResponses)
        assertTrue(alicePref.voiceIdentityConsent)

        assertEquals(AiVoiceOption.SOFT_FEMALE_VOICE, bobPref.selectedVoice)
        assertFalse(bobPref.autoSpeakResponses)
        assertFalse(bobPref.voiceIdentityConsent)

        assertEquals(AiVoiceOption.CASUAL_VOICE, guestPref.selectedVoice)
    }

    @Test
    fun `markdown stripping and sentence chunking support pause and resume`() {
        val raw = "**Neon Chat** was built by *Ayaz Bugti*. Check `code`!\n\nLet's explore science together."
        val cleaned = VoiceOutputManager.stripMarkdownForSpeech(raw)
        assertFalse(cleaned.contains("**"))
        assertFalse(cleaned.contains("`"))

        val chunks = VoiceOutputManager.splitIntoChunks(cleaned)
        assertTrue(chunks.isNotEmpty())
        assertTrue(chunks.joinToString(" ").contains("Ayaz Bugti"))
    }

    @Test
    fun `synchronous voice lock survives immediate restart and tracks pending cloud sync`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store1 = VoicePreferencesStore(context)
        store1.savePreferenceSync(
            userId = "sync_user",
            voice = AiVoiceOption.MALE_VOICE,
            autoSpeakResponses = true,
            voiceIdentityConsent = false,
            updatedAtMs = 123456L,
            markPendingCloudSync = true
        )

        val store2 = VoicePreferencesStore(context)
        val restored = store2.getPreferenceSync("sync_user")
        assertEquals(AiVoiceOption.MALE_VOICE, restored.selectedVoice)
        assertTrue(restored.autoSpeakResponses)
        assertTrue(store2.hasLocalPreferenceSync("sync_user"))
        assertTrue(store2.hasPendingCloudSync("sync_user"))

        store2.markCloudSynced("sync_user")
        assertFalse(store2.hasPendingCloudSync("sync_user"))
    }
}
