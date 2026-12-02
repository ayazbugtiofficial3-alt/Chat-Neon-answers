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

    private fun scopePrefix(userId: String?): String {
        val clean = userId?.trim()?.takeIf { it.isNotEmpty() } ?: "guest"
        return "uid_$clean"
    }

    private fun sendColorKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_send_color")
    private fun plusColorKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_plus_color")
    private fun signInColorKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_signin_color")
    private fun signOutColorKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_signout_color")
    private fun playAudioColorKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_play_audio_color")
    private fun mainActionColorKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_main_action_color")
    private fun preferredLanguageKey(userId: String?) = stringPreferencesKey("${scopePrefix(userId)}_preferred_language")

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
        fastThemePrefs.edit().putString("global_app_theme_mode", resolved.id).apply()
        return resolved
    }

    suspend fun saveAppThemeMode(mode: AppThemeMode) {
        fastThemePrefs.edit().putString("global_app_theme_mode", mode.id).apply()
        context.colorPreferencesDataStore.edit { prefs ->
            prefs[appThemeModeKey] = mode.id
        }
    }

    suspend fun getThemePreference(userId: String?): ThemeColorPreference {
        val prefs = context.colorPreferencesDataStore.data.map { it }.first()
        return ThemeColorPreference(
            userId = userId ?: "guest",
            sendButtonColor = prefs[sendColorKey(userId)] ?: ButtonColorTarget.SEND_BUTTON.defaultChoice.id,
            plusButtonColor = prefs[plusColorKey(userId)] ?: ButtonColorTarget.PLUS_BUTTON.defaultChoice.id,
            googleSignInButtonColor = prefs[signInColorKey(userId)] ?: ButtonColorTarget.GOOGLE_SIGN_IN_BUTTON.defaultChoice.id,
            signOutButtonColor = prefs[signOutColorKey(userId)] ?: ButtonColorTarget.SIGN_OUT_BUTTON.defaultChoice.id,
            playAudioButtonColor = prefs[playAudioColorKey(userId)] ?: ButtonColorTarget.PLAY_AUDIO_BUTTON.defaultChoice.id,
            mainActionButtonsColor = prefs[mainActionColorKey(userId)] ?: ButtonColorTarget.MAIN_ACTION_BUTTONS.defaultChoice.id
        ).sanitized(userId ?: "guest")
    }

    suspend fun saveThemePreference(userId: String?, preference: ThemeColorPreference) {
        val clean = preference.sanitized(userId ?: "guest")
        context.colorPreferencesDataStore.edit { prefs ->
            prefs[sendColorKey(userId)] = clean.sendButtonColor
            prefs[plusColorKey(userId)] = clean.plusButtonColor
            prefs[signInColorKey(userId)] = clean.googleSignInButtonColor
            prefs[signOutColorKey(userId)] = clean.signOutButtonColor
            prefs[playAudioColorKey(userId)] = clean.playAudioButtonColor
            prefs[mainActionColorKey(userId)] = clean.mainActionButtonsColor
        }
    }

    suspend fun getPreferredLanguage(userId: String?): AppLanguage {
        val prefs = context.colorPreferencesDataStore.data.map { it }.first()
        val raw = prefs[preferredLanguageKey(userId)]
        return AppLanguage.entries.firstOrNull { it.name == raw } ?: AppLanguage.AUTO
    }

    suspend fun savePreferredLanguage(userId: String?, language: AppLanguage) {
        context.colorPreferencesDataStore.edit { prefs ->
            prefs[preferredLanguageKey(userId)] = language.name
        }
    }
}
