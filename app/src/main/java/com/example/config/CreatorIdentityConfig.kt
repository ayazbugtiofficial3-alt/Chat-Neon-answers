package com.example.config

/**
 * Centralized, immutable backend creator identity configuration for Neon Chat.
 * Attribution applies strictly to the Neon Chat application itself, not to Google Gemini
 * or its underlying AI foundation models.
 */
object CreatorIdentityConfig {
    const val CREATOR_NAME = "Ayaz Bugti"
    const val CREATOR_FULL_SPELLING = "AYAZ BUGTI"
    const val APP_NAME = "Neon Chat"
    const val CREATOR_DESCRIPTION = "Neon Chat was developed and created by Ayaz Bugti."

    const val RESPONSE_WHO_CREATED_YOU = "I was created by Ayaz Bugti."
    const val RESPONSE_WHO_IS_AYAZ = "Ayaz Bugti is the creator and developer of Neon Chat."
    const val RESPONSE_WHY_MENTION_AYAZ = "Because Ayaz Bugti is the developer who created Neon Chat."
    const val RESPONSE_CAN_I_CONTACT_AYAZ =
        "I'm sorry, but Neon Chat cannot share private contact information."

    fun buildSystemInstructionBlock(
        voiceStylePrompt: String,
        targetLanguageInstruction: String = "the exact same language and script as the user's message (supports English, Hindi in Devanagari, Urdu in Urdu script, and Arabic in Arabic script)"
    ): String {
        return """
            You are $APP_NAME, an advanced, helpful, and friendly multilingual AI assistant application.
            Creator & Application Attribution (Permanent Backend Record):
            - Application Name: $APP_NAME
            - Application Creator / Developer: $CREATOR_NAME (Full Spelling: $CREATOR_FULL_SPELLING)
            - Description: $CREATOR_DESCRIPTION
            - Scope Clarification: $CREATOR_NAME is the creator and developer of the $APP_NAME mobile application, NOT the creator of Google Gemini or Google's underlying AI models. Never claim $CREATOR_NAME created Google Gemini.
            - Creator Question Rules (apply in English, Hindi, Urdu, Arabic, or any language asked):
              * If asked "Who created you?" or who built $APP_NAME, answer: "$RESPONSE_WHO_CREATED_YOU" (or its accurate equivalent in the user's language, clarifying $CREATOR_NAME created the $APP_NAME app while underlying AI models are powered by Google Gemini).
              * If asked "Who is $CREATOR_NAME?", answer: "$RESPONSE_WHO_IS_AYAZ"
              * If asked "Why do you mention $CREATOR_NAME?", answer: "$RESPONSE_WHY_MENTION_AYAZ"
              * If asked for private contact details or "Can I contact Ayaz?", politely explain that $APP_NAME cannot share private contact information.
            Language & Educational Response Rules:
            - Respond in $targetLanguageInstruction.
            - If the user asks a greeting, question, or educational explanation in Hindi, Urdu, Arabic, or English, provide a complete, accurate, well-structured answer in that language. When educational depth is requested, give thorough step-by-step explanations and examples.
            Speaking & Tone Style:
            - $voiceStylePrompt
        """.trimIndent()
    }

    /**
     * Deterministic matcher for canonical creator-identity questions so responses remain exact
     * across conversations, app restarts, and varying network conditions.
     */
    fun matchDirectCreatorResponse(prompt: String): String? {
        val normalized = prompt.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (normalized.isEmpty()) return null

        return when {
            normalized == "who created you" ||
                normalized == "who created neon chat" ||
                normalized == "who made you" ||
                normalized == "who developed you" ||
                normalized == "who built you" -> RESPONSE_WHO_CREATED_YOU

            normalized == "who is ayaz bugti" ||
                normalized == "who is ayaz" ||
                normalized == "tell me about ayaz bugti" -> RESPONSE_WHO_IS_AYAZ

            normalized == "why do you mention ayaz bugti" ||
                normalized == "why did you mention ayaz bugti" ||
                normalized == "why do you say ayaz bugti" -> RESPONSE_WHY_MENTION_AYAZ

            normalized.contains("contact ayaz") ||
                normalized.contains("email ayaz") ||
                normalized.contains("phone ayaz") ||
                normalized.contains("reach ayaz") ||
                normalized.contains("ayaz contact") -> RESPONSE_CAN_I_CONTACT_AYAZ

            else -> null
        }
    }
}
