package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AiVoiceOption
import com.example.model.VoicePreference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.voicePreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "neon_chat_voice_preferences"
)

/**
 * Local DataStore cache isolated per user ID (or guest) so selected voices restore
 * immediately upon app restart even before network sync completes.
 */
class VoicePreferencesStore(private val context: Context) {

    private fun scopePrefix(userId: String?): String {
        val clean = userId?.trim()?.takeIf { it.isNotEmpty() } ?: "guest"
        return "uid_$clean"
    }

    private fun voiceIdKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_voice_id")
    private fun autoSpeakKey(userId: String?) = booleanPreferencesKey("${scopePrefix(userId)}_auto_speak")
    private fun voiceConsentKey(userId: String?) = booleanPreferencesKey("${scopePrefix(userId)}_voice_consent")
    private fun hasSavedVoiceKey(userId: String?) = booleanPreferencesKey("${scopePrefix(userId)}_has_saved")

    suspend fun getPreference(userId: String?): VoicePreference {
        val prefs = context.voicePreferencesDataStore.data.map { it }.first()
        val voiceId = prefs[voiceIdKey(userId)] ?: AiVoiceOption.DEFAULT_VOICE.id
        val autoSpeak = prefs[autoSpeakKey(userId)] ?: false
        val consent = prefs[voiceConsentKey(userId)] ?: false
        return VoicePreference(
            userId = userId ?: "guest",
            selectedVoiceId = AiVoiceOption.fromId(voiceId).id,
            autoSpeakResponses = autoSpeak,
            voiceIdentityConsent = consent
        )
    }

    suspend fun hasLocalPreference(userId: String?): Boolean {
        val prefs = context.voicePreferencesDataStore.data.map { it }.first()
        return prefs[hasSavedVoiceKey(userId)] == true
    }

    suspend fun savePreference(
        userId: String?,
        voice: AiVoiceOption,
        autoSpeakResponses: Boolean,
        voiceIdentityConsent: Boolean
    ) {
        context.voicePreferencesDataStore.edit { prefs ->
            prefs[voiceIdKey(userId)] = voice.id
            prefs[autoSpeakKey(userId)] = autoSpeakResponses
            prefs[voiceConsentKey(userId)] = voiceIdentityConsent
            prefs[hasSavedVoiceKey(userId)] = true
        }
    }

    suspend fun clearVoiceIdentityData(userId: String?) {
        context.voicePreferencesDataStore.edit { prefs ->
            prefs[voiceConsentKey(userId)] = false
        }
    }
}
