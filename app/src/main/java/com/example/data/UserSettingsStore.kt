package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AiVoiceOption
import com.example.model.UserSettingsState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.userSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "neon_chat_user_settings"
)

class UserSettingsStore(private val context: Context) {

    private val syncPrefs by lazy {
        context.getSharedPreferences("neon_chat_user_settings_sync", Context.MODE_PRIVATE)
    }

    private fun scopePrefix(userId: String?): String {
        val clean = userId?.trim()?.takeIf { it.isNotEmpty() } ?: "guest"
        return "usettings_$clean"
    }

    private fun syncKey(uid: String?, field: String) = "${scopePrefix(uid)}_$field"

    private fun voiceModelKey(uid: String?) = stringPreferencesKey("${scopePrefix(uid)}_voice_model")
    private fun selectedVoiceIdKey(uid: String?) = stringPreferencesKey("${scopePrefix(uid)}_selected_voice_id")
    private fun voiceLanguageKey(uid: String?) = stringPreferencesKey("${scopePrefix(uid)}_voice_lang_tag")
    private fun appLanguageKey(uid: String?) = stringPreferencesKey("${scopePrefix(uid)}_app_lang_tag")
    private fun bgConvKey(uid: String?) = booleanPreferencesKey("${scopePrefix(uid)}_bg_conv")
    private fun defaultAssistantKey(uid: String?) = booleanPreferencesKey("${scopePrefix(uid)}_default_assistant")
    private fun dictationHistoryKey(uid: String?) = booleanPreferencesKey("${scopePrefix(uid)}_dictation_history")
    private fun codexVersionKey(uid: String?) = stringPreferencesKey("${scopePrefix(uid)}_codex_version")
    private fun codexSidebarKey(uid: String?) = stringPreferencesKey("${scopePrefix(uid)}_codex_sidebar")
    private fun followUpKey(uid: String?) = stringPreferencesKey("${scopePrefix(uid)}_follow_up")
    private fun visualAnswersKey(uid: String?) = booleanPreferencesKey("${scopePrefix(uid)}_visual_answers")
    private fun homepageSuggKey(uid: String?) = booleanPreferencesKey("${scopePrefix(uid)}_homepage_sugg")
    private fun webSearchKey(uid: String?) = booleanPreferencesKey("${scopePrefix(uid)}_web_search")
    private fun higherIntelKey(uid: String?) = stringPreferencesKey("${scopePrefix(uid)}_higher_intel")
    private fun librarySearchKey(uid: String?) = booleanPreferencesKey("${scopePrefix(uid)}_library_search")
    private fun keepSignedInKey(uid: String?) = booleanPreferencesKey("${scopePrefix(uid)}_keep_signed_in")
    private fun loginAlertsKey(uid: String?) = booleanPreferencesKey("${scopePrefix(uid)}_login_alerts")

    fun hasLocalSettingsSync(userId: String?): Boolean {
        return syncPrefs.getBoolean(syncKey(userId, "has_saved"), false)
    }

    fun getUpdatedAtMsSync(userId: String?): Long {
        return syncPrefs.getLong(syncKey(userId, "updated_at_ms"), 0L)
    }

    fun hasPendingCloudSync(userId: String?): Boolean {
        return syncPrefs.getBoolean(syncKey(userId, "pending_cloud_sync"), false)
    }

    fun markCloudSynced(userId: String?) {
        syncPrefs.edit().putBoolean(syncKey(userId, "pending_cloud_sync"), false).commit()
    }

    fun getSettingsSync(userId: String?): UserSettingsState {
        val cleanUid = userId?.trim()?.takeIf { it.isNotEmpty() } ?: "guest"
        val voiceId = AiVoiceOption.fromId(syncPrefs.getString(syncKey(userId, "selected_voice_id"), null)).id
        val codexThreads = syncPrefs.getString(syncKey(userId, "codex_sidebar"), null) ?: "Show All"
        val followUp = syncPrefs.getString(syncKey(userId, "follow_up"), null) ?: "Steer"
        val bgConv = syncPrefs.getBoolean(syncKey(userId, "bg_conv"), false)
        return UserSettingsState(
            userId = cleanUid,
            voiceModel = syncPrefs.getString(syncKey(userId, "voice_model"), null) ?: "Live",
            selectedVoiceId = voiceId,
            voiceLanguageTag = syncPrefs.getString(syncKey(userId, "voice_lang_tag"), null) ?: "Auto-detect",
            appLanguageTag = syncPrefs.getString(syncKey(userId, "app_lang_tag"), null) ?: "Auto",
            backgroundConversationsEnabled = bgConv,
            backgroundConversations = bgConv,
            useAsDefaultAssistant = syncPrefs.getBoolean(syncKey(userId, "default_assistant"), false),
            dictationHistoryEnabled = syncPrefs.getBoolean(syncKey(userId, "dictation_history"), true),
            codexVersionMode = syncPrefs.getString(syncKey(userId, "codex_version"), null) ?: "Codex v2 (Fast Reasoning)",
            codexThreadsOptionId = codexThreads,
            codexThreadsSidebar = codexThreads,
            codexFollowUpBehaviorId = followUp,
            followUpBehavior = followUp,
            visualAnswersEnabled = syncPrefs.getBoolean(syncKey(userId, "visual_answers"), true),
            homepageSuggestionsEnabled = syncPrefs.getBoolean(syncKey(userId, "homepage_sugg"), true),
            webSearchEnabled = syncPrefs.getBoolean(syncKey(userId, "web_search"), true),
            higherIntelligenceMode = syncPrefs.getString(syncKey(userId, "higher_intel"), null)
                ?: "Gemini 3.5 Flash-Lite (Reasoning Active)",
            librarySearchEnabled = syncPrefs.getBoolean(syncKey(userId, "library_search"), false),
            keepSignedInAcrossRestarts = syncPrefs.getBoolean(syncKey(userId, "keep_signed_in"), true),
            loginVerificationAlerts = syncPrefs.getBoolean(syncKey(userId, "login_alerts"), true)
        )
    }

    fun saveSettingsSync(
        userId: String?,
        state: UserSettingsState,
        updatedAtMs: Long = System.currentTimeMillis(),
        markPendingCloudSync: Boolean = true
    ) {
        syncPrefs.edit()
            .putString(syncKey(userId, "voice_model"), state.voiceModel)
            .putString(syncKey(userId, "selected_voice_id"), AiVoiceOption.fromId(state.selectedVoiceId).id)
            .putString(syncKey(userId, "voice_lang_tag"), state.voiceLanguageTag)
            .putString(syncKey(userId, "app_lang_tag"), state.appLanguageTag)
            .putBoolean(syncKey(userId, "bg_conv"), state.backgroundConversations)
            .putBoolean(syncKey(userId, "default_assistant"), state.useAsDefaultAssistant)
            .putBoolean(syncKey(userId, "dictation_history"), state.dictationHistoryEnabled)
            .putString(syncKey(userId, "codex_version"), state.codexVersionMode)
            .putString(syncKey(userId, "codex_sidebar"), state.codexThreadsSidebar)
            .putString(syncKey(userId, "follow_up"), state.followUpBehavior)
            .putBoolean(syncKey(userId, "visual_answers"), state.visualAnswersEnabled)
            .putBoolean(syncKey(userId, "homepage_sugg"), state.homepageSuggestionsEnabled)
            .putBoolean(syncKey(userId, "web_search"), state.webSearchEnabled)
            .putString(syncKey(userId, "higher_intel"), state.higherIntelligenceMode)
            .putBoolean(syncKey(userId, "library_search"), state.librarySearchEnabled)
            .putBoolean(syncKey(userId, "keep_signed_in"), state.keepSignedInAcrossRestarts)
            .putBoolean(syncKey(userId, "login_alerts"), state.loginVerificationAlerts)
            .putBoolean(syncKey(userId, "has_saved"), true)
            .putLong(syncKey(userId, "updated_at_ms"), updatedAtMs)
            .putBoolean(syncKey(userId, "pending_cloud_sync"), markPendingCloudSync)
            .commit()
    }

    suspend fun getSettings(userId: String?): UserSettingsState {
        if (hasLocalSettingsSync(userId)) {
            return getSettingsSync(userId)
        }
        val prefs = context.userSettingsDataStore.data.map { it }.first()
        val cleanUid = userId?.trim()?.takeIf { it.isNotEmpty() } ?: "guest"
        val storedVoiceId = AiVoiceOption.fromId(prefs[selectedVoiceIdKey(userId)]).id
        val codexThreads = prefs[codexSidebarKey(userId)] ?: "Show All"
        val followUp = prefs[followUpKey(userId)] ?: "Steer"
        val bgConv = prefs[bgConvKey(userId)] ?: false

        val resolved = UserSettingsState(
            userId = cleanUid,
            voiceModel = prefs[voiceModelKey(userId)] ?: "Live",
            selectedVoiceId = storedVoiceId,
            voiceLanguageTag = prefs[voiceLanguageKey(userId)] ?: "Auto-detect",
            appLanguageTag = prefs[appLanguageKey(userId)] ?: "Auto",
            backgroundConversationsEnabled = bgConv,
            backgroundConversations = bgConv,
            useAsDefaultAssistant = prefs[defaultAssistantKey(userId)] ?: false,
            dictationHistoryEnabled = prefs[dictationHistoryKey(userId)] ?: true,
            codexVersionMode = prefs[codexVersionKey(userId)] ?: "Codex v2 (Fast Reasoning)",
            codexThreadsOptionId = codexThreads,
            codexThreadsSidebar = codexThreads,
            codexFollowUpBehaviorId = followUp,
            followUpBehavior = followUp,
            visualAnswersEnabled = prefs[visualAnswersKey(userId)] ?: true,
            homepageSuggestionsEnabled = prefs[homepageSuggKey(userId)] ?: true,
            webSearchEnabled = prefs[webSearchKey(userId)] ?: true,
            higherIntelligenceMode = prefs[higherIntelKey(userId)] ?: "Gemini 3.5 Flash-Lite (Reasoning Active)",
            librarySearchEnabled = prefs[librarySearchKey(userId)] ?: false,
            keepSignedInAcrossRestarts = prefs[keepSignedInKey(userId)] ?: true,
            loginVerificationAlerts = prefs[loginAlertsKey(userId)] ?: true
        )
        if (prefs[voiceModelKey(userId)] != null || prefs[codexVersionKey(userId)] != null) {
            saveSettingsSync(userId, resolved, updatedAtMs = 1L, markPendingCloudSync = false)
        }
        return resolved
    }

    suspend fun saveSettings(
        userId: String?,
        state: UserSettingsState,
        updatedAtMs: Long = System.currentTimeMillis(),
        markPendingCloudSync: Boolean = false
    ) {
        saveSettingsSync(userId, state, updatedAtMs, markPendingCloudSync)
        context.userSettingsDataStore.edit { prefs ->
            prefs[voiceModelKey(userId)] = state.voiceModel
            prefs[selectedVoiceIdKey(userId)] = AiVoiceOption.fromId(state.selectedVoiceId).id
            prefs[voiceLanguageKey(userId)] = state.voiceLanguageTag
            prefs[appLanguageKey(userId)] = state.appLanguageTag
            prefs[bgConvKey(userId)] = state.backgroundConversations
            prefs[defaultAssistantKey(userId)] = state.useAsDefaultAssistant
            prefs[dictationHistoryKey(userId)] = state.dictationHistoryEnabled
            prefs[codexVersionKey(userId)] = state.codexVersionMode
            prefs[codexSidebarKey(userId)] = state.codexThreadsSidebar
            prefs[followUpKey(userId)] = state.followUpBehavior
            prefs[visualAnswersKey(userId)] = state.visualAnswersEnabled
            prefs[homepageSuggKey(userId)] = state.homepageSuggestionsEnabled
            prefs[webSearchKey(userId)] = state.webSearchEnabled
            prefs[higherIntelKey(userId)] = state.higherIntelligenceMode
            prefs[librarySearchKey(userId)] = state.librarySearchEnabled
            prefs[keepSignedInKey(userId)] = state.keepSignedInAcrossRestarts
            prefs[loginAlertsKey(userId)] = state.loginVerificationAlerts
        }
    }
}
