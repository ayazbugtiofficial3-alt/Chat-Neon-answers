package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties

enum class VoiceGenderHint {
    MALE,
    FEMALE,
    NEUTRAL
}

enum class AiVoiceOption(
    val id: String,
    val displayName: String,
    val description: String,
    val ttsPitch: Float,
    val ttsSpeechRate: Float,
    val preferredGenderHint: VoiceGenderHint,
    val stylePrompt: String,
    val samplePreviewText: String
) {
    MALE_VOICE(
        id = "male_voice",
        displayName = "Male Voice",
        description = "Natural and friendly masculine voice.",
        ttsPitch = 0.94f,
        ttsSpeechRate = 1.0f,
        preferredGenderHint = VoiceGenderHint.MALE,
        stylePrompt = "Use a natural, warm, friendly masculine conversational style.",
        samplePreviewText = "Hi there! I'm Neon Chat with the Male Voice. Ask me anything whenever you're ready."
    ),
    FEMALE_VOICE(
        id = "female_voice",
        displayName = "Female Voice",
        description = "Natural and friendly feminine voice.",
        ttsPitch = 1.12f,
        ttsSpeechRate = 1.02f,
        preferredGenderHint = VoiceGenderHint.FEMALE,
        stylePrompt = "Use a natural, warm, and friendly conversational style.",
        samplePreviewText = "Hello! I'm Neon Chat speaking in the Female Voice. How can I help you today?"
    ),
    DEEP_MALE_VOICE(
        id = "deep_male_voice",
        displayName = "Deep Male Voice",
        description = "Calm, deep masculine voice.",
        ttsPitch = 0.72f,
        ttsSpeechRate = 0.92f,
        preferredGenderHint = VoiceGenderHint.MALE,
        stylePrompt = "Respond in a calm, composed, grounded speaking style.",
        samplePreviewText = "Welcome to Neon Chat. This is the Deep Male Voice, calm and ready to help."
    ),
    SOFT_FEMALE_VOICE(
        id = "soft_female_voice",
        displayName = "Soft Female Voice",
        description = "Gentle and clear feminine voice.",
        ttsPitch = 1.18f,
        ttsSpeechRate = 0.94f,
        preferredGenderHint = VoiceGenderHint.FEMALE,
        stylePrompt = "Respond in a gentle, clear, and thoughtful speaking style.",
        samplePreviewText = "Hi, this is the Soft Female Voice on Neon Chat. Let's explore your ideas clearly."
    ),
    PROFESSIONAL_VOICE(
        id = "professional_voice",
        displayName = "Professional Voice",
        description = "Clear and professional speaking style.",
        ttsPitch = 1.0f,
        ttsSpeechRate = 1.04f,
        preferredGenderHint = VoiceGenderHint.NEUTRAL,
        stylePrompt = "Respond in a clear, concise, and professional speaking style.",
        samplePreviewText = "Hello. Neon Chat Professional Voice is active, delivering clear and structured answers."
    ),
    CASUAL_VOICE(
        id = "casual_voice",
        displayName = "Casual Voice",
        description = "Relaxed and conversational speaking style.",
        ttsPitch = 1.05f,
        ttsSpeechRate = 1.08f,
        preferredGenderHint = VoiceGenderHint.NEUTRAL,
        stylePrompt = "Respond in a relaxed, approachable, everyday conversational style.",
        samplePreviewText = "Hey! This is Neon Chat's Casual Voice. Tell me what's on your mind and let's dive in."
    );

    companion object {
        val DEFAULT_VOICE: AiVoiceOption = PROFESSIONAL_VOICE

        fun fromId(id: String?): AiVoiceOption {
            return entries.firstOrNull { it.id == id } ?: DEFAULT_VOICE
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
