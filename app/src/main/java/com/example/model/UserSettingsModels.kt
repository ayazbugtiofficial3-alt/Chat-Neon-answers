package com.example.model

import androidx.annotation.Keep
import com.example.ai.AppLanguage
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class CodexConnection(
    val id: String = "",
    val name: String = "",
    val deviceId: String = "",
    val status: String = "Connected",
    val pairedAt: String = "",
    val hostOrUrl: String = "",
    val isConnected: Boolean = true
)

enum class CodexThreadsOption(val id: String, val displayName: String) {
    SHOW_ALL("Show All", "Show All"),
    ACTIVE_ONLY("Active Only", "Active Only"),
    HIDDEN("Hidden", "Hidden");
    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: SHOW_ALL
    }
}

enum class CodexFollowUpBehavior(val id: String, val displayName: String) {
    STEER("Steer", "Steer"),
    DIRECT("Direct", "Direct"),
    BALANCED("Balanced", "Balanced");
    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: STEER
    }
}

@Keep
@IgnoreExtraProperties
data class ReferencePhotoItem(
    val id: String = "",
    val uriString: String = "",
    val title: String = "",
    val addedAt: String = ""
)

@Keep
@IgnoreExtraProperties
data class CustomDictionaryTerm(
    val id: String = "",
    val term: String = "",
    val pronunciationOrDefinition: String = ""
)

@Keep
@IgnoreExtraProperties
data class DictationHistoryItem(
    val id: String = "",
    val text: String = "",
    val language: String = "",
    val timestamp: String = ""
)

@Keep
@IgnoreExtraProperties
data class AppGeneralSettings(
    val userId: String = "guest",
    val voiceModel: String = "Live",
    
    // Voice settings properties & aliases
    val selectedVoiceId: String = AiVoiceOption.DEFAULT_VOICE.id,
    val voiceLanguageTag: String = "Auto-detect",
    val backgroundConversationsEnabled: Boolean = false,
    val backgroundConversations: Boolean = false,
    val useAsDefaultAssistant: Boolean = false,
    val dictationHistoryEnabled: Boolean = true,
    
    // Codex settings properties & aliases
    val codexVersionMode: String = "Codex v2 (Fast Reasoning)",
    val codexThreadsOptionId: String = "Show All",
    val codexThreadsSidebar: String = "Show All",
    val codexFollowUpBehaviorId: String = "Steer",
    val followUpBehavior: String = "Steer",
    val savedConnections: List<CodexConnection> = listOf(
        CodexConnection(id = "c1", name = "Desktop Studio Node", deviceId = "NODE-9042", status = "Active", pairedAt = "2026-12-01", hostOrUrl = "https://node.codex.local", isConnected = true)
    ),
    val connections: List<CodexConnection> = listOf(
        CodexConnection(id = "c1", name = "Desktop Studio Node", deviceId = "NODE-9042", status = "Active", pairedAt = "2026-12-01", hostOrUrl = "https://node.codex.local", isConnected = true)
    ),
    
    // General settings properties & aliases
    val appLanguageTag: String = "हिन्दी",
    val referencePhotoUris: List<String> = emptyList(),
    val referencePhotos: List<ReferencePhotoItem> = emptyList(),
    val visualAnswersEnabled: Boolean = true,
    val homepageSuggestionsEnabled: Boolean = true,
    val webSearchEnabled: Boolean = true,
    val higherIntelligenceEnabled: Boolean = true,
    val higherIntelligenceMode: String = "Gemini 3.5 Flash-Lite (Reasoning Active)",
    val librarySearchEnabled: Boolean = false,
    val keepSignedInAcrossRestarts: Boolean = true,
    val loginVerificationAlerts: Boolean = true,
    
    val customDictionary: List<CustomDictionaryTerm> = emptyList(),
    val dictationHistory: List<DictationHistoryItem> = emptyList(),
    val updatedAt: Timestamp? = null
) {
    val codexThreadsOption: CodexThreadsOption
        get() = CodexThreadsOption.fromId(codexThreadsOptionId)

    val codexFollowUpBehavior: CodexFollowUpBehavior
        get() = CodexFollowUpBehavior.fromId(codexFollowUpBehaviorId)

    val selectedVoice: AiVoiceOption
        get() = AiVoiceOption.fromId(selectedVoiceId)

    val voiceLanguage: AppLanguage
        get() = AppLanguage.entries.firstOrNull { it.nativeLabel == voiceLanguageTag || it.displayLabel == voiceLanguageTag }
            ?.let { com.example.ai.MultilingualVoiceIntentAnalyzer.sanitizeAllowedLanguage(it) }
            ?: AppLanguage.HINDI

    val appLanguage: AppLanguage
        get() = AppLanguage.entries.firstOrNull { it.nativeLabel == appLanguageTag || it.displayLabel == appLanguageTag }
            ?.let { com.example.ai.MultilingualVoiceIntentAnalyzer.sanitizeAllowedLanguage(it) }
            ?: AppLanguage.HINDI

    companion object {
        val DEFAULT = AppGeneralSettings()
    }
}

typealias UserSettingsState = AppGeneralSettings
