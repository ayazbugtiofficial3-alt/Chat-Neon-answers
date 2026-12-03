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

    private val syncPrefs = context.getSharedPreferences("neon_chat_voice_prefs_sync", Context.MODE_PRIVATE)

    private fun scopePrefix(userId: String?): String {
        val clean = userId?.trim()?.takeIf { it.isNotEmpty() } ?: "guest"
        return "uid_$clean"
    }

    private fun voiceIdKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_voice_id")
    private fun autoSpeakKey(userId: String?) = booleanPreferencesKey("${scopePrefix(userId)}_auto_speak")
    private fun voiceConsentKey(userId: String?) = booleanPreferencesKey("${scopePrefix(userId)}_voice_consent")
    private fun hasSavedVoiceKey(userId: String?) = booleanPreferencesKey("${scopePrefix(userId)}_has_saved")

    private fun syncKey(userId: String?, field: String) = "${scopePrefix(userId)}_$field"

    fun getPreferenceSync(userId: String?): VoicePreference {
        val voiceId = syncPrefs.getString(syncKey(userId, "voice_id"), null)
        val autoSpeak = syncPrefs.getBoolean(syncKey(userId, "auto_speak"), false)
        val consent = syncPrefs.getBoolean(syncKey(userId, "voice_consent"), false)
        return VoicePreference(
            userId = userId ?: "guest",
            selectedVoiceId = AiVoiceOption.fromId(voiceId).id,
            autoSpeakResponses = autoSpeak,
            voiceIdentityConsent = consent
        )
    }

    fun hasLocalPreferenceSync(userId: String?): Boolean {
        return syncPrefs.getBoolean(syncKey(userId, "has_saved"), false)
    }

    fun getUpdatedAtMsSync(userId: String?): Long {
        return syncPrefs.getLong(syncKey(userId, "updated_at_ms"), 0L)
    }

    fun hasPendingCloudSync(userId: String?): Boolean {
        return syncPrefs.getBoolean(syncKey(userId, "pending_cloud_sync"), false)
    }

    fun markCloudSynced(userId: String?) {
        syncPrefs.edit()
            .putBoolean(syncKey(userId, "pending_cloud_sync"), false)
            .commit()
    }

    fun savePreferenceSync(
        userId: String?,
        voice: AiVoiceOption,
        autoSpeakResponses: Boolean,
        voiceIdentityConsent: Boolean,
        updatedAtMs: Long = System.currentTimeMillis(),
        markPendingCloudSync: Boolean = true
    ) {
        syncPrefs.edit()
            .putString(syncKey(userId, "voice_id"), voice.id)
            .putBoolean(syncKey(userId, "auto_speak"), autoSpeakResponses)
            .putBoolean(syncKey(userId, "voice_consent"), voiceIdentityConsent)
            .putBoolean(syncKey(userId, "has_saved"), true)
            .putLong(syncKey(userId, "updated_at_ms"), updatedAtMs)
            .putBoolean(syncKey(userId, "pending_cloud_sync"), markPendingCloudSync)
            .commit()
    }

    suspend fun getPreference(userId: String?): VoicePreference {
        if (hasLocalPreferenceSync(userId)) {
            return getPreferenceSync(userId)
        }
        val prefs = context.voicePreferencesDataStore.data.map { it }.first()
        val voiceId = prefs[voiceIdKey(userId)] ?: AiVoiceOption.DEFAULT_VOICE.id
        val autoSpeak = prefs[autoSpeakKey(userId)] ?: false
        val consent = prefs[voiceConsentKey(userId)] ?: false
        val resolved = VoicePreference(
            userId = userId ?: "guest",
            selectedVoiceId = AiVoiceOption.fromId(voiceId).id,
            autoSpeakResponses = autoSpeak,
            voiceIdentityConsent = consent
        )
        if (prefs[hasSavedVoiceKey(userId)] == true) {
            savePreferenceSync(
                userId = userId,
                voice = resolved.selectedVoice,
                autoSpeakResponses = resolved.autoSpeakResponses,
                voiceIdentityConsent = resolved.voiceIdentityConsent,
                markPendingCloudSync = false
            )
        }
        return resolved
    }

    suspend fun hasLocalPreference(userId: String?): Boolean {
        if (hasLocalPreferenceSync(userId)) return true
        val prefs = context.voicePreferencesDataStore.data.map { it }.first()
        return prefs[hasSavedVoiceKey(userId)] == true
    }

    suspend fun savePreference(
        userId: String?,
        voice: AiVoiceOption,
        autoSpeakResponses: Boolean,
        voiceIdentityConsent: Boolean,
        updatedAtMs: Long = System.currentTimeMillis(),
        markPendingCloudSync: Boolean = false
    ) {
        savePreferenceSync(
            userId = userId,
            voice = voice,
            autoSpeakResponses = autoSpeakResponses,
            voiceIdentityConsent = voiceIdentityConsent,
            updatedAtMs = updatedAtMs,
            markPendingCloudSync = markPendingCloudSync
        )
        context.voicePreferencesDataStore.edit { prefs ->
            prefs[voiceIdKey(userId)] = voice.id
            prefs[autoSpeakKey(userId)] = autoSpeakResponses
            prefs[voiceConsentKey(userId)] = voiceIdentityConsent
            prefs[hasSavedVoiceKey(userId)] = true
        }
    }

    suspend fun clearVoiceIdentityData(userId: String?) {
        syncPrefs.edit()
            .putBoolean(syncKey(userId, "voice_consent"), false)
            .commit()
        context.voicePreferencesDataStore.edit { prefs ->
            prefs[voiceConsentKey(userId)] = false
        }
    }
}
