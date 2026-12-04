package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties

enum class VoiceGenderHint {
    MALE,
    FEMALE,
    CHILD,
    NEUTRAL
}

enum class AiVoiceOption(
    val id: String,
    val displayName: String,
    val description: String,
    val ttsPitch: Float,
    val fallbackNoGenderPackPitch: Float,
    val ttsSpeechRate: Float,
    val preferredGenderHint: VoiceGenderHint,
    val stylePrompt: String,
    val samplePreviewText: String
) {
    MALE_VOICE(
        id = "male_voice",
        displayName = "Male Voice (Man)",
        description = "Warm, deep masculine timbre — distinct male profile.",
        ttsPitch = 0.78f,
        fallbackNoGenderPackPitch = 0.66f,
        ttsSpeechRate = 0.95f,
        preferredGenderHint = VoiceGenderHint.MALE,
        stylePrompt = "Use a natural, warm, confident masculine conversational style.",
        samplePreviewText = "Hi there! This is Neon Chat speaking with the Male Voice. Clear, warm, and locked to your preference."
    ),
    FEMALE_VOICE(
        id = "female_voice",
        displayName = "Female Voice",
        description = "Bright, melodic feminine timbre — distinct female profile.",
        ttsPitch = 1.15f,
        fallbackNoGenderPackPitch = 1.24f,
        ttsSpeechRate = 1.03f,
        preferredGenderHint = VoiceGenderHint.FEMALE,
        stylePrompt = "Use a natural, warm, and friendly feminine conversational style.",
        samplePreviewText = "Hello! I'm Neon Chat speaking in the Female Voice. Crisp, bright, and locked to your preference."
    ),
    CHILD_VOICE(
        id = "child_voice",
        displayName = "Child Voice",
        description = "Bright, cheerful youthful voice.",
        ttsPitch = 1.46f,
        fallbackNoGenderPackPitch = 1.48f,
        ttsSpeechRate = 1.05f,
        preferredGenderHint = VoiceGenderHint.CHILD,
        stylePrompt = "Use a cheerful, curious, and easy-to-understand friendly style.",
        samplePreviewText = "Hi! I'm Neon Chat speaking in the Child Voice! Ask me anything fun or interesting!"
    ),
    DEEP_MALE_VOICE(
        id = "deep_male_voice",
        displayName = "Deep Male Voice",
        description = "Rich, deep bass masculine voice.",
        ttsPitch = 0.66f,
        fallbackNoGenderPackPitch = 0.56f,
        ttsSpeechRate = 0.89f,
        preferredGenderHint = VoiceGenderHint.MALE,
        stylePrompt = "Respond in a calm, composed, grounded masculine speaking style.",
        samplePreviewText = "Welcome to Neon Chat. This is the Deep Male Voice, rich and steady for every reply."
    ),
    SOFT_FEMALE_VOICE(
        id = "soft_female_voice",
        displayName = "Soft Female Voice",
        description = "Gentle, airy feminine voice.",
        ttsPitch = 1.22f,
        fallbackNoGenderPackPitch = 1.30f,
        ttsSpeechRate = 0.95f,
        preferredGenderHint = VoiceGenderHint.FEMALE,
        stylePrompt = "Respond in a gentle, clear, and thoughtful feminine speaking style.",
        samplePreviewText = "Hi, this is the Soft Female Voice on Neon Chat. Let's explore your ideas clearly."
    ),
    PROFESSIONAL_VOICE(
        id = "professional_voice",
        displayName = "Professional Voice",
        description = "Crisp, clear studio articulation.",
        ttsPitch = 0.98f,
        fallbackNoGenderPackPitch = 0.98f,
        ttsSpeechRate = 1.02f,
        preferredGenderHint = VoiceGenderHint.NEUTRAL,
        stylePrompt = "Respond in a clear, concise, and professional speaking style.",
        samplePreviewText = "Hello. Neon Chat Professional Voice is active, delivering clear and structured answers."
    ),
    CASUAL_VOICE(
        id = "casual_voice",
        displayName = "Casual Voice",
        description = "Relaxed, upbeat everyday style.",
        ttsPitch = 1.04f,
        fallbackNoGenderPackPitch = 1.04f,
        ttsSpeechRate = 1.06f,
        preferredGenderHint = VoiceGenderHint.NEUTRAL,
        stylePrompt = "Respond in a relaxed, approachable, everyday conversational style.",
        samplePreviewText = "Hey! This is Neon Chat's Casual Voice. Tell me what's on your mind and let's dive in."
    );

    fun hindiSamplePreviewText(): String = when (this) {
        MALE_VOICE -> "नमस्ते! मैं नियॉन चैट की पुरुष आवाज़ बोल रहा हूँ। आपकी भाषा और आवाज़ अब लॉक है।"
        DEEP_MALE_VOICE -> "नमस्ते! यह नियॉन चैट की गहरी पुरुष आवाज़ है, हर जवाब में स्थिर और स्पष्ट।"
        FEMALE_VOICE -> "नमस्ते! मैं नियॉन चैट की महिला आवाज़ बोल रही हूँ। आपकी पसंद अब स्थायी रूप से लॉक है।"
        SOFT_FEMALE_VOICE -> "नमस्ते! यह नियॉन चैट की मधुर महिला आवाज़ है, शांत और स्पष्ट।"
        CHILD_VOICE -> "नमस्ते! मैं नियॉन चैट की यंग आवाज़ बोल रहा हूँ, पूछिए जो पूछना है!"
        PROFESSIONAL_VOICE -> "नमस्ते। नियॉन चैट की प्रोफेशनल आवाज़ सक्रिय है।"
        CASUAL_VOICE -> "नमस्ते! यह नियॉन चैट की कैज़ुअल आवाज़ है। बताइए मैं आपकी क्या मदद कर सकता हूँ?"
    }

    fun urduSamplePreviewText(): String = when (this) {
        MALE_VOICE -> "سلام! میں نیون چیٹ کی مردانہ آواز بول رہا ہوں۔ آپ کی زبان اور آواز اب لاک ہے۔"
        DEEP_MALE_VOICE -> "سلام! یہ نیون چیٹ کی گہری مردانہ آواز ہے، ہر جواب میں واضح اور مستحکم۔"
        FEMALE_VOICE -> "سلام! میں نیون چیٹ کی زنانہ آواز بول رہی ہوں۔ آپ کی پسند مستقل طور پر محفوظ ہے۔"
        SOFT_FEMALE_VOICE -> "سلام! یہ نیون چیٹ کی نرم زنانہ آواز ہے، پرسکون اور واضح۔"
        CHILD_VOICE -> "سلام! میں نیون چیٹ کی نوجوان آواز ہوں، پوچھیے جو پوچھنا ہے!"
        PROFESSIONAL_VOICE -> "سلام۔ نیون چیٹ کی پروفیشنل آواز فعال ہے۔"
        CASUAL_VOICE -> "سلام! یہ نیون چیٹ کی دوستانہ آواز ہے۔ بتائیے میں آپ کی کیا مدد کروں؟"
    }

    val genderCategoryLabel: String
        get() = when (preferredGenderHint) {
            VoiceGenderHint.MALE -> "Male"
            VoiceGenderHint.FEMALE -> "Female"
            VoiceGenderHint.CHILD -> "Youth"
            VoiceGenderHint.NEUTRAL -> "Balanced"
        }

    companion object {
        val DEFAULT_VOICE: AiVoiceOption = PROFESSIONAL_VOICE

        fun fromId(id: String?): AiVoiceOption {
            val normalized = id?.trim()?.lowercase().orEmpty()
            return when (normalized) {
                "male_natural", "man", "male" -> MALE_VOICE
                "child", "kid", "child_voice" -> CHILD_VOICE
                "female", "woman", "female_voice" -> FEMALE_VOICE
                else -> entries.firstOrNull { it.id.equals(normalized, ignoreCase = true) } ?: DEFAULT_VOICE
            }
        }
    }
}

@Keep
@IgnoreExtraProperties
data class VoicePreference(
    val userId: String = "",
    val selectedVoiceId: String = AiVoiceOption.DEFAULT_VOICE.id,
    val autoSpeakResponses: Boolean = false,
    val voiceIdentityConsent: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val selectedVoice: AiVoiceOption
        get() = AiVoiceOption.fromId(selectedVoiceId)
}
