package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ai.AppLanguage
import com.example.model.AppThemeMode
import com.example.model.ButtonColorTarget
import com.example.model.ThemeColorPreference
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.colorPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "neon_chat_color_preferences"
)

/**
 * Persistent preference store for:
 * 1) Global App Theme Mode (Light Theme, White Theme, Black Theme) — never reset on login or restart
 * 2) Per-user / guest isolated button colors and preferred speech/response language
 */
class ColorPreferencesStore(private val context: Context) {

    private val fastThemePrefs by lazy {
        context.getSharedPreferences("neon_app_theme_fast", Context.MODE_PRIVATE)
    }

    private val fastColorPrefs by lazy {
        context.getSharedPreferences("neon_chat_button_colors_sync", Context.MODE_PRIVATE)
    }

    private fun scopePrefix(userId: String?): String {
        val clean = userId?.trim()?.takeIf { it.isNotEmpty() } ?: "guest"
        return "uid_$clean"
    }

    private fun sendColorKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_send_color")
    private fun plusColorKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_plus_color")
    private fun chatBubbleColorKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_chat_bubble_color")
    private fun signInColorKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_signin_color")
    private fun signOutColorKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_signout_color")
    private fun playAudioColorKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_play_audio_color")
    private fun mainActionColorKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_main_action_color")
    private fun preferredLanguageKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_preferred_language")

    private fun syncKey(userId: String?, suffix: String) = "${scopePrefix(userId)}_$suffix"

    private val appThemeModeKey = stringPreferencesKey("global_app_theme_mode")

    fun getAppThemeModeSync(): AppThemeMode {
        val raw = fastThemePrefs.getString("global_app_theme_mode", null)
        return AppThemeMode.fromId(raw, AppThemeMode.LIGHT)
    }

    suspend fun getAppThemeMode(): AppThemeMode {
        val prefs = context.colorPreferencesDataStore.data.map { it }.first()
        val fromDataStore = prefs[appThemeModeKey]
        val resolved = if (fromDataStore != null) {
            AppThemeMode.fromId(fromDataStore, AppThemeMode.LIGHT)
        } else {
            getAppThemeModeSync()
        }
        fastThemePrefs.edit().putString("global_app_theme_mode", resolved.id).commit()
        return resolved
    }

    suspend fun saveAppThemeMode(mode: AppThemeMode) {
        fastThemePrefs.edit().putString("global_app_theme_mode", mode.id).commit()
        context.colorPreferencesDataStore.edit { prefs ->
            prefs[appThemeModeKey] = mode.id
        }
    }

    fun getThemeUpdatedAtMsSync(userId: String?): Long {
        return fastColorPrefs.getLong(syncKey(userId, "theme_updated_at_ms"), 0L)
    }

    fun hasPendingThemeCloudSync(userId: String?): Boolean {
        return fastColorPrefs.getBoolean(syncKey(userId, "theme_pending_cloud_sync"), false)
    }

    fun markThemeCloudSynced(userId: String?) {
        fastColorPrefs.edit()
            .putBoolean(syncKey(userId, "theme_pending_cloud_sync"), false)
            .commit()
    }

    fun getThemePreferenceSync(userId: String?): ThemeColorPreference {
        return ThemeColorPreference(
            userId = userId ?: "guest",
            sendButtonColor = fastColorPrefs.getString(syncKey(userId, "send_color"), null)
                ?: ButtonColorTarget.SEND_BUTTON.defaultChoice.id,
            plusButtonColor = fastColorPrefs.getString(syncKey(userId, "plus_color"), null)
                ?: ButtonColorTarget.PLUS_BUTTON.defaultChoice.id,
            chatBubbleColor = fastColorPrefs.getString(syncKey(userId, "chat_bubble_color"), null)
                ?: ButtonColorTarget.CHAT_BUBBLES.defaultChoice.id,
            googleSignInButtonColor = fastColorPrefs.getString(syncKey(userId, "signin_color"), null)
                ?: ButtonColorTarget.GOOGLE_SIGN_IN_BUTTON.defaultChoice.id,
            signOutButtonColor = fastColorPrefs.getString(syncKey(userId, "signout_color"), null)
                ?: ButtonColorTarget.SIGN_OUT_BUTTON.defaultChoice.id,
            playAudioButtonColor = fastColorPrefs.getString(syncKey(userId, "play_audio_color"), null)
                ?: ButtonColorTarget.PLAY_AUDIO_BUTTON.defaultChoice.id,
            mainActionButtonsColor = fastColorPrefs.getString(syncKey(userId, "main_action_color"), null)
                ?: ButtonColorTarget.MAIN_ACTION_BUTTONS.defaultChoice.id
        ).sanitized(userId ?: "guest")
    }

    fun saveThemePreferenceSync(
        userId: String?,
        preference: ThemeColorPreference,
        updatedAtMs: Long = System.currentTimeMillis(),
        markPendingCloudSync: Boolean = true
    ) {
        val clean = preference.sanitized(userId ?: "guest")
        fastColorPrefs.edit()
            .putString(syncKey(userId, "send_color"), clean.sendButtonColor)
            .putString(syncKey(userId, "plus_color"), clean.plusButtonColor)
            .putString(syncKey(userId, "chat_bubble_color"), clean.chatBubbleColor)
            .putString(syncKey(userId, "signin_color"), clean.googleSignInButtonColor)
            .putString(syncKey(userId, "signout_color"), clean.signOutButtonColor)
            .putString(syncKey(userId, "play_audio_color"), clean.playAudioButtonColor)
            .putString(syncKey(userId, "main_action_color"), clean.mainActionButtonsColor)
            .putLong(syncKey(userId, "theme_updated_at_ms"), updatedAtMs)
            .putBoolean(syncKey(userId, "theme_pending_cloud_sync"), markPendingCloudSync)
            .commit()
    }

    suspend fun getThemePreference(userId: String?): ThemeColorPreference {
        if (getThemeUpdatedAtMsSync(userId) > 0L) {
            return getThemePreferenceSync(userId)
        }
        val prefs = context.colorPreferencesDataStore.data.map { it }.first()
        val hasLegacyKeys = prefs[sendColorKey(userId)] != null ||
            prefs[plusColorKey(userId)] != null ||
            prefs[chatBubbleColorKey(userId)] != null ||
            prefs[signInColorKey(userId)] != null ||
            prefs[signOutColorKey(userId)] != null ||
            prefs[playAudioColorKey(userId)] != null ||
            prefs[mainActionColorKey(userId)] != null
        if (!hasLegacyKeys) {
            return getThemePreferenceSync(userId)
        }
        val resolved = ThemeColorPreference(
            userId = userId ?: "guest",
            sendButtonColor = prefs[sendColorKey(userId)] ?: ButtonColorTarget.SEND_BUTTON.defaultChoice.id,
            plusButtonColor = prefs[plusColorKey(userId)] ?: ButtonColorTarget.PLUS_BUTTON.defaultChoice.id,
            chatBubbleColor = prefs[chatBubbleColorKey(userId)] ?: ButtonColorTarget.CHAT_BUBBLES.defaultChoice.id,
            googleSignInButtonColor = prefs[signInColorKey(userId)] ?: ButtonColorTarget.GOOGLE_SIGN_IN_BUTTON.defaultChoice.id,
            signOutButtonColor = prefs[signOutColorKey(userId)] ?: ButtonColorTarget.SIGN_OUT_BUTTON.defaultChoice.id,
            playAudioButtonColor = prefs[playAudioColorKey(userId)] ?: ButtonColorTarget.PLAY_AUDIO_BUTTON.defaultChoice.id,
            mainActionButtonsColor = prefs[mainActionColorKey(userId)] ?: ButtonColorTarget.MAIN_ACTION_BUTTONS.defaultChoice.id
        ).sanitized(userId ?: "guest")
        saveThemePreferenceSync(userId, resolved, updatedAtMs = 1L)
        return resolved
    }

    suspend fun saveThemePreference(
        userId: String?,
        preference: ThemeColorPreference,
        updatedAtMs: Long = System.currentTimeMillis()
    ) {
        val clean = preference.sanitized(userId ?: "guest")
        saveThemePreferenceSync(userId, clean, updatedAtMs)
        context.colorPreferencesDataStore.edit { prefs ->
            prefs[sendColorKey(userId)] = clean.sendButtonColor
            prefs[plusColorKey(userId)] = clean.plusButtonColor
            prefs[chatBubbleColorKey(userId)] = clean.chatBubbleColor
            prefs[signInColorKey(userId)] = clean.googleSignInButtonColor
            prefs[signOutColorKey(userId)] = clean.signOutButtonColor
            prefs[playAudioColorKey(userId)] = clean.playAudioButtonColor
            prefs[mainActionColorKey(userId)] = clean.mainActionButtonsColor
        }
    }

    fun getPreferredLanguageSync(userId: String?): AppLanguage {
        val raw = fastColorPrefs.getString(syncKey(userId, "preferred_language"), null)
        val parsed = AppLanguage.entries.firstOrNull { it.name == raw } ?: AppLanguage.HINDI
        return com.example.ai.MultilingualVoiceIntentAnalyzer.sanitizeAllowedLanguage(parsed)
    }

    fun savePreferredLanguageSync(userId: String?, language: AppLanguage) {
        val sanitized = com.example.ai.MultilingualVoiceIntentAnalyzer.sanitizeAllowedLanguage(language)
        fastColorPrefs.edit()
            .putString(syncKey(userId, "preferred_language"), sanitized.name)
            .commit()
    }

    suspend fun getPreferredLanguage(userId: String?): AppLanguage {
        val syncLang = getPreferredLanguageSync(userId)
        val prefs = context.colorPreferencesDataStore.data.map { it }.first()
        val raw = prefs[preferredLanguageKey(userId)]
        val resolved = if (raw != null) {
            val parsed = AppLanguage.entries.firstOrNull { it.name == raw } ?: syncLang
            com.example.ai.MultilingualVoiceIntentAnalyzer.sanitizeAllowedLanguage(parsed)
        } else {
            syncLang
        }
        savePreferredLanguageSync(userId, resolved)
        return resolved
    }

    suspend fun savePreferredLanguage(userId: String?, language: AppLanguage) {
        val sanitized = com.example.ai.MultilingualVoiceIntentAnalyzer.sanitizeAllowedLanguage(language)
        savePreferredLanguageSync(userId, sanitized)
        context.colorPreferencesDataStore.edit { prefs ->
            prefs[preferredLanguageKey(userId)] = sanitized.name
        }
    }
}
