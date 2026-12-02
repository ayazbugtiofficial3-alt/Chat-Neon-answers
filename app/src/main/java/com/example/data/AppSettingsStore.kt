package com.example.data

import android.content.Context
import com.example.model.AppGeneralSettings
import com.example.model.CodexConnection
import com.example.model.CustomDictionaryTerm
import com.example.model.DictationHistoryItem
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class AppSettingsStore(private val context: Context) {

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()
    private val adapter = moshi.adapter(AppGeneralSettings::class.java)

    private val prefs by lazy {
        context.getSharedPreferences("neon_chat_app_settings", Context.MODE_PRIVATE)
    }

    private fun storageKey(userId: String?): String {
        val clean = userId?.trim()?.takeIf { it.isNotEmpty() } ?: "guest"
        return "settings_uid_$clean"
    }

    fun getSettingsSync(userId: String?): AppGeneralSettings {
        val raw = prefs.getString(storageKey(userId), null) ?: return AppGeneralSettings.DEFAULT.copy(userId = userId ?: "guest")
        return try {
            adapter.fromJson(raw)?.copy(userId = userId ?: "guest") ?: AppGeneralSettings.DEFAULT.copy(userId = userId ?: "guest")
        } catch (e: Exception) {
            AppGeneralSettings.DEFAULT.copy(userId = userId ?: "guest")
        }
    }

    suspend fun getSettings(userId: String?): AppGeneralSettings {
        return getSettingsSync(userId)
    }

    suspend fun saveSettings(userId: String?, settings: AppGeneralSettings) {
        val clean = settings.copy(userId = userId ?: "guest")
        val json = adapter.toJson(clean)
        prefs.edit().putString(storageKey(userId), json).apply()
    }

    suspend fun addReferencePhoto(userId: String?, uri: String): AppGeneralSettings {
        val current = getSettingsSync(userId)
        if (current.referencePhotoUris.contains(uri)) return current
        val updated = current.copy(referencePhotoUris = current.referencePhotoUris + uri)
        saveSettings(userId, updated)
        return updated
    }

    suspend fun removeReferencePhoto(userId: String?, uri: String): AppGeneralSettings {
        val current = getSettingsSync(userId)
        val updated = current.copy(referencePhotoUris = current.referencePhotoUris.filterNot { it == uri })
        saveSettings(userId, updated)
        return updated
    }

    suspend fun addConnection(userId: String?, connection: CodexConnection): AppGeneralSettings {
        val current = getSettingsSync(userId)
        val filtered = current.savedConnections.filterNot { it.id == connection.id }
        val updated = current.copy(savedConnections = filtered + connection)
        saveSettings(userId, updated)
        return updated
    }

    suspend fun removeConnection(userId: String?, connectionId: String): AppGeneralSettings {
        val current = getSettingsSync(userId)
        val updated = current.copy(savedConnections = current.savedConnections.filterNot { it.id == connectionId })
        saveSettings(userId, updated)
        return updated
    }

    suspend fun addDictionaryTerm(userId: String?, term: CustomDictionaryTerm): AppGeneralSettings {
        val current = getSettingsSync(userId)
        val filtered = current.customDictionary.filterNot { it.id == term.id }
        val updated = current.copy(customDictionary = filtered + term)
        saveSettings(userId, updated)
        return updated
    }

    suspend fun removeDictionaryTerm(userId: String?, termId: String): AppGeneralSettings {
        val current = getSettingsSync(userId)
        val updated = current.copy(customDictionary = current.customDictionary.filterNot { it.id == termId })
        saveSettings(userId, updated)
        return updated
    }

    suspend fun addDictationHistoryItem(userId: String?, item: DictationHistoryItem): AppGeneralSettings {
        val current = getSettingsSync(userId)
        val updated = current.copy(dictationHistory = listOf(item) + current.dictationHistory.take(49))
        saveSettings(userId, updated)
        return updated
    }

    suspend fun clearDictationHistory(userId: String?): AppGeneralSettings {
        val current = getSettingsSync(userId)
        val updated = current.copy(dictationHistory = emptyList())
        saveSettings(userId, updated)
        return updated
    }
}
