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
        description = "Warm, clear masculine voice.",
        ttsPitch = 0.88f,
        fallbackNoGenderPackPitch = 0.74f,
        ttsSpeechRate = 0.98f,
        preferredGenderHint = VoiceGenderHint.MALE,
        stylePrompt = "Use a natural, warm, confident masculine conversational style.",
        samplePreviewText = "Hi there! This is Neon Chat speaking with the Man voice. Ready whenever you are."
    ),
    FEMALE_VOICE(
        id = "female_voice",
        displayName = "Female Voice",
        description = "Natural, bright feminine voice.",
        ttsPitch = 1.06f,
        fallbackNoGenderPackPitch = 1.12f,
        ttsSpeechRate = 1.02f,
        preferredGenderHint = VoiceGenderHint.FEMALE,
        stylePrompt = "Use a natural, warm, and friendly conversational style.",
        samplePreviewText = "Hello! I'm Neon Chat speaking in the Female Voice. How can I help you today?"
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
        description = "Calm, deep resonant masculine voice.",
        ttsPitch = 0.74f,
        fallbackNoGenderPackPitch = 0.62f,
        ttsSpeechRate = 0.92f,
        preferredGenderHint = VoiceGenderHint.MALE,
        stylePrompt = "Respond in a calm, composed, grounded speaking style.",
        samplePreviewText = "Welcome to Neon Chat. This is the Deep Male Voice, calm and ready to help."
    ),
    SOFT_FEMALE_VOICE(
        id = "soft_female_voice",
        displayName = "Soft Female Voice",
        description = "Gentle, soothing feminine voice.",
        ttsPitch = 1.14f,
        fallbackNoGenderPackPitch = 1.20f,
        ttsSpeechRate = 0.95f,
        preferredGenderHint = VoiceGenderHint.FEMALE,
        stylePrompt = "Respond in a gentle, clear, and thoughtful speaking style.",
        samplePreviewText = "Hi, this is the Soft Female Voice on Neon Chat. Let's explore your ideas clearly."
    ),
    PROFESSIONAL_VOICE(
        id = "professional_voice",
        displayName = "Professional Voice",
        description = "Crisp, clear studio articulation.",
        ttsPitch = 0.98f,
        fallbackNoGenderPackPitch = 0.98f,
        ttsSpeechRate = 1.03f,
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
        ttsSpeechRate = 1.08f,
        preferredGenderHint = VoiceGenderHint.NEUTRAL,
        stylePrompt = "Respond in a relaxed, approachable, everyday conversational style.",
        samplePreviewText = "Hey! This is Neon Chat's Casual Voice. Tell me what's on your mind and let's dive in."
    );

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
