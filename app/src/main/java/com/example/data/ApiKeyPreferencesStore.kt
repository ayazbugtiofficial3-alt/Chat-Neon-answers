package com.example.data

import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ApiKeyConfig(
    val geminiApiKey: String = "",
    val musicApiKey: String = "",
    val musicApiUrl: String = ""
) {
    val hasValidGeminiKey: Boolean
        get() = ApiKeyPreferencesStore.isLikelyValidGeminiKey(geminiApiKey)

    val effectiveMusicKey: String
        get() = when {
            ApiKeyPreferencesStore.isLikelyValidMusicKey(musicApiKey) -> musicApiKey
            ApiKeyPreferencesStore.isLikelyValidMusicKey(BuildConfig.MUSIC_API_KEY) ->
                ApiKeyPreferencesStore.normalizeKey(BuildConfig.MUSIC_API_KEY)
            else -> ""
        }

    val effectiveMusicUrl: String
        get() {
            val saved = musicApiUrl.trim()
            if (saved.startsWith("https://")) return saved
            return BuildConfig.MUSIC_API_URL.trim()
        }

    val hasValidMusicKey: Boolean
        get() = ApiKeyPreferencesStore.isLikelyValidMusicKey(effectiveMusicKey)

    val isMusicConfigured: Boolean
        get() {
            val url = effectiveMusicUrl
            if (url.isBlank() || !url.startsWith("https://")) return false
            val usesDefaultHf = url.contains("huggingface.co", ignoreCase = true)
            return if (usesDefaultHf) hasValidMusicKey else true
        }
}

/**
 * Synchronous, durable API key store backed by SharedPreferences (.commit()) and reactive StateFlow.
 * Eliminates stale state or missing keys across image, video storyboard, chat, and music generation.
 */
class ApiKeyPreferencesStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "neon_chat_api_keys",
        Context.MODE_PRIVATE
    )

    private val _config = MutableStateFlow(loadSync())
    val config: StateFlow<ApiKeyConfig> = _config.asStateFlow()

    fun loadSync(): ApiKeyConfig {
        val prefsGemini = normalizeKey(prefs.getString(KEY_GEMINI_API_KEY, "").orEmpty())
        val resolvedGemini = if (isLikelyValidGeminiKey(prefsGemini)) {
            prefsGemini
        } else {
            val envGemini = normalizeKey(
                readBuildConfigField("GEMINI_API_KEY").ifBlank { readBuildConfigField("GOOGLE_API_KEY") }
            )
            if (isLikelyValidGeminiKey(envGemini)) envGemini else ""
        }
        val savedMusic = normalizeKey(prefs.getString(KEY_MUSIC_API_KEY, "").orEmpty())
        val savedMusicUrl = prefs.getString(KEY_MUSIC_API_URL, "").orEmpty().trim()
        return ApiKeyConfig(
            geminiApiKey = resolvedGemini,
            musicApiKey = savedMusic,
            musicApiUrl = savedMusicUrl
        )
    }

    private fun readBuildConfigField(fieldName: String): String {
        return runCatching {
            val field = BuildConfig::class.java.getField(fieldName)
            (field.get(null) as? String).orEmpty()
        }.getOrDefault("")
    }

    fun getCurrentConfig(): ApiKeyConfig = _config.value

    fun saveGeminiApiKey(rawKey: String): Result<ApiKeyConfig> {
        val cleaned = normalizeKey(rawKey)
        val validationError = validateGeminiKeyError(cleaned)
        if (validationError != null) {
            return Result.failure(IllegalArgumentException(validationError))
        }
        val committed = prefs.edit()
            .putString(KEY_GEMINI_API_KEY, cleaned)
            .commit()
        if (!committed) {
            return Result.failure(IllegalStateException("Unable to persist Gemini API key to storage."))
        }
        val updated = loadSync()
        _config.value = updated
        return Result.success(updated)
    }

    fun saveMusicApiKey(rawKey: String, customUrl: String? = null): Result<ApiKeyConfig> {
        val cleaned = normalizeKey(rawKey)
        val cleanedUrl = customUrl?.trim().orEmpty()
        val hasCustomServer = cleanedUrl.startsWith("https://") &&
            !cleanedUrl.contains("huggingface.co", ignoreCase = true)

        if (!hasCustomServer) {
            val validationError = validateMusicKeyError(cleaned)
            if (validationError != null) {
                return Result.failure(IllegalArgumentException(validationError))
            }
        }
        if (cleanedUrl.isNotBlank() && !cleanedUrl.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("Music API URL must start with https://"))
        }

        val editor = prefs.edit()
        if (cleaned.isNotBlank()) {
            editor.putString(KEY_MUSIC_API_KEY, cleaned)
        }
        if (customUrl != null) {
            editor.putString(KEY_MUSIC_API_URL, cleanedUrl)
        }
        val committed = editor.commit()
        if (!committed) {
            return Result.failure(IllegalStateException("Unable to persist Music API key to storage."))
        }
        val updated = loadSync()
        _config.value = updated
        return Result.success(updated)
    }

    fun clearGeminiApiKey(): ApiKeyConfig {
        prefs.edit().remove(KEY_GEMINI_API_KEY).commit()
        val updated = loadSync()
        _config.value = updated
        return updated
    }

    fun clearMusicApiKey(): ApiKeyConfig {
        prefs.edit().remove(KEY_MUSIC_API_KEY).remove(KEY_MUSIC_API_URL).commit()
        val updated = loadSync()
        _config.value = updated
        return updated
    }

    companion object {
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_MUSIC_API_KEY = "music_api_key"
        private const val KEY_MUSIC_API_URL = "music_api_url"

        private val PLACEHOLDERS = setOf(
            "MY_GEMINI_API_KEY",
            "GEMINI_API_KEY",
            "MY_MUSIC_API_KEY",
            "MUSIC_API_KEY",
            "YOUR_API_KEY",
            "API_KEY",
            "REPLACE_ME"
        )

        fun normalizeKey(raw: String): String {
            var value = raw
                .replace("\u200B", "")
                .replace("\uFEFF", "")
                .replace("\u00A0", " ")
                .trim()
                .replace("\r", "")
                .replace("\n", "")
                .trim('"', '\'')
                .trim()
            if (value.startsWith("Bearer ", ignoreCase = true)) {
                value = value.substring(7).trim()
            }
            if (value.startsWith("x-goog-api-key:", ignoreCase = true)) {
                value = value.substringAfter(':').trim()
            }
            return value
        }

        fun validateGeminiKeyError(key: String): String? {
            if (key.isBlank()) return "Please enter an API key."
            if (PLACEHOLDERS.contains(key.uppercase())) return "Please enter your actual API key (not a placeholder)."
            if (key.any { it.isWhitespace() }) return "API key cannot contain spaces."
            if (key.length < 16) return "API key looks too short — please paste the full key."
            return null
        }

        fun validateMusicKeyError(key: String): String? {
            if (key.isBlank()) return "Please enter a Music API key (e.g., Hugging Face token)."
            if (PLACEHOLDERS.contains(key.uppercase())) return "Please enter your actual Music API key (not a placeholder)."
            if (key.any { it.isWhitespace() }) return "API key cannot contain spaces."
            if (key.length < 10) return "Music API key looks too short — please paste the full token."
            return null
        }

        fun isLikelyValidGeminiKey(raw: String): Boolean {
            val cleaned = normalizeKey(raw)
            return validateGeminiKeyError(cleaned) == null
        }

        fun isLikelyValidMusicKey(raw: String): Boolean {
            val cleaned = normalizeKey(raw)
            return validateMusicKeyError(cleaned) == null
        }

        fun maskKey(raw: String): String {
            val clean = normalizeKey(raw)
            if (clean.length <= 8) return if (clean.isEmpty()) "" else "••••••••"
            return "${clean.take(4)}••••••${clean.takeLast(4)}"
        }
    }
}
