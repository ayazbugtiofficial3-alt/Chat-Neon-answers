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

    private fun scopePrefix(userId: String?): String {
        val clean = userId?.trim()?.takeIf { it.isNotEmpty() } ?: "guest"
        return "usettings_$clean"
    }

    private fun voiceModelKey(uid: String?) = stringPreferencesKey("${scopePrefix(uid)}_voice_model")
    private fun selectedVoiceIdKey(uid: String?) = stringPreferencesKey("${scopePrefix(uid)}_selected_voice_id")
    private fun voiceLanguageKey(uid: String?) = stringPreferencesKey("${scopePrefix(uid)}_voice_lang_tag")
    private fun bgConvKey(uid: String?) = booleanPreferencesKey("${scopePrefix(uid)}_bg_conv")
    private fun defaultAssistantKey(uid: String?) = booleanPreferencesKey("${scopePrefix(uid)}_default_assistant")
    private fun dictationHistoryKey(uid: String?) = booleanPreferencesKey("${scopePrefix(uid)}_dictation_history")
    private fun codexSidebarKey(uid: String?) = stringPreferencesKey("${scopePrefix(uid)}_codex_sidebar")
    private fun followUpKey(uid: String?) = stringPreferencesKey("${scopePrefix(uid)}_follow_up")
    private fun visualAnswersKey(uid: String?) = booleanPreferencesKey("${scopePrefix(uid)}_visual_answers")
    private fun homepageSuggKey(uid: String?) = booleanPreferencesKey("${scopePrefix(uid)}_homepage_sugg")
    private fun webSearchKey(uid: String?) = booleanPreferencesKey("${scopePrefix(uid)}_web_search")
    private fun higherIntelKey(uid: String?) = stringPreferencesKey("${scopePrefix(uid)}_higher_intel")
    private fun librarySearchKey(uid: String?) = booleanPreferencesKey("${scopePrefix(uid)}_library_search")

    suspend fun getSettings(userId: String?): UserSettingsState {
        val prefs = context.userSettingsDataStore.data.map { it }.first()
        val cleanUid = userId ?: "guest"
        val storedVoiceId = AiVoiceOption.fromId(prefs[selectedVoiceIdKey(userId)]).id

        return UserSettingsState(
            userId = cleanUid,
            voiceModel = prefs[voiceModelKey(userId)] ?: "Live",
            selectedVoiceId = storedVoiceId,
            voiceLanguageTag = prefs[voiceLanguageKey(userId)] ?: "Auto-detect",
            backgroundConversationsEnabled = prefs[bgConvKey(userId)] ?: false,
            backgroundConversations = prefs[bgConvKey(userId)] ?: false,
            useAsDefaultAssistant = prefs[defaultAssistantKey(userId)] ?: false,
            dictationHistoryEnabled = prefs[dictationHistoryKey(userId)] ?: true,
            codexThreadsOptionId = prefs[codexSidebarKey(userId)] ?: "Show All",
            codexThreadsSidebar = prefs[codexSidebarKey(userId)] ?: "Show All",
            codexFollowUpBehaviorId = prefs[followUpKey(userId)] ?: "Steer",
            followUpBehavior = prefs[followUpKey(userId)] ?: "Steer",
            visualAnswersEnabled = prefs[visualAnswersKey(userId)] ?: true,
            homepageSuggestionsEnabled = prefs[homepageSuggKey(userId)] ?: true,
            webSearchEnabled = prefs[webSearchKey(userId)] ?: true,
            higherIntelligenceMode = prefs[higherIntelKey(userId)] ?: "Gemini 3.5 Flash-Lite (Reasoning Active)",
            librarySearchEnabled = prefs[librarySearchKey(userId)] ?: false
        )
    }

    suspend fun saveSettings(userId: String?, state: UserSettingsState) {
        context.userSettingsDataStore.edit { prefs ->
            prefs[voiceModelKey(userId)] = state.voiceModel
            prefs[selectedVoiceIdKey(userId)] = AiVoiceOption.fromId(state.selectedVoiceId).id
            prefs[voiceLanguageKey(userId)] = state.voiceLanguageTag
            prefs[bgConvKey(userId)] = state.backgroundConversations
            prefs[defaultAssistantKey(userId)] = state.useAsDefaultAssistant
            prefs[dictationHistoryKey(userId)] = state.dictationHistoryEnabled
            prefs[codexSidebarKey(userId)] = state.codexThreadsSidebar
            prefs[followUpKey(userId)] = state.followUpBehavior
            prefs[visualAnswersKey(userId)] = state.visualAnswersEnabled
            prefs[homepageSuggKey(userId)] = state.homepageSuggestionsEnabled
            prefs[webSearchKey(userId)] = state.webSearchEnabled
            prefs[higherIntelKey(userId)] = state.higherIntelligenceMode
            prefs[librarySearchKey(userId)] = state.librarySearchEnabled
        }
    }
}
