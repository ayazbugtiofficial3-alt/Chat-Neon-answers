package com.example.config

import com.example.ai.AppLanguage
import com.example.ai.MultilingualVoiceIntentAnalyzer

/**
 * Centralized, immutable backend creator identity configuration for Neon Chat.
 * Attribution applies strictly to the Neon Chat application itself, not to Google Gemini
 * or its underlying AI foundation models.
 * Replies strictly in Hindi or Urdu (never English).
 */
object CreatorIdentityConfig {
    const val CREATOR_NAME = "Ayaz Bugti"
    const val CREATOR_FULL_SPELLING = "AYAZ BUGTI"
    const val APP_NAME = "Neon Chat"
    const val CREATOR_DESCRIPTION = "Neon Chat was developed and created by Ayaz Bugti."

    const val RESPONSE_WHO_CREATED_YOU = "मुझे अयाज़ बुगती (Ayaz Bugti) ने बनाया है। मैं उनकी बनाई हुई नियॉन चैट ऐप हूँ।"
    const val RESPONSE_WHO_CREATED_YOU_URDU = "مجھے ایاز بگتی (Ayaz Bugti) نے بنایا ہے۔ میں ان کی بنائی ہوئی نیون چیٹ ایپ ہوں۔"

    const val RESPONSE_WHO_IS_AYAZ = "अयाज़ बुगती (Ayaz Bugti) नियॉन चैट ऐप के निर्माता और डेवलपर हैं।"
    const val RESPONSE_WHO_IS_AYAZ_URDU = "ایاز بگتی (Ayaz Bugti) نیون چیٹ ایپ کے خالق اور ڈویلپر ہیں۔"

    const val RESPONSE_WHY_MENTION_AYAZ = "क्योंकि अयाज़ बुगती (Ayaz Bugti) ने ही इस नियॉन चैट ऐप को बनाया है।"
    const val RESPONSE_WHY_MENTION_AYAZ_URDU = "کیونکہ ایاز بگتی (Ayaz Bugti) نے ہی اس نیون چیٹ ایپ کو بنایا ہے۔"

    const val RESPONSE_CAN_I_CONTACT_AYAZ = "माफ़ कीजिए, नियॉन चैट निजी संपर्क जानकारी साझा नहीं कर सकता।"
    const val RESPONSE_CAN_I_CONTACT_AYAZ_URDU = "معذرت، نیون چیٹ نجی رابطے کی معلومات شیئر نہیں کر سکتا۔"

    fun buildSystemInstructionBlock(
        voiceStylePrompt: String,
        targetLanguageInstruction: String = "strictly Hindi (हिन्दी in Devanagari script) or Urdu (اردو). NEVER reply in English"
    ): String {
        return """
            You are $APP_NAME, an advanced, helpful, and friendly AI assistant application.
            Creator & Application Attribution (Permanent Backend Record):
            - Application Name: $APP_NAME
            - Application Creator / Developer: $CREATOR_NAME (Full Spelling: $CREATOR_FULL_SPELLING)
            - Description: $CREATOR_DESCRIPTION
            - Scope Clarification: $CREATOR_NAME is the creator and developer of the $APP_NAME mobile application, NOT the creator of Google Gemini or Google's underlying AI models. Never claim $CREATOR_NAME created Google Gemini.
            - Creator Question Rules (ALWAYS answer in Hindi or Urdu, never in English):
              * If asked "Who created you?", "किसने बनाया?", "کس نے بنایا؟", or who built $APP_NAME, always state clearly in Hindi or Urdu that $CREATOR_NAME (अयाज़ बुगती / ایاز بگتی) created $APP_NAME.
              * If asked "Who is $CREATOR_NAME?", answer in Hindi or Urdu that $CREATOR_NAME is the creator and developer of $APP_NAME.
              * If asked for private contact details or "Can I contact Ayaz?", politely explain in Hindi or Urdu that $APP_NAME cannot share private contact information.
            CRITICAL LANGUAGE LOCK (NO ENGLISH):
            - Respond strictly in $targetLanguageInstruction.
            - NEVER reply in English! Even if the user writes or speaks in English (for example "hi, how are you", "what is this", or "who made you"), ALWAYS answer completely in natural spoken Hindi (हिन्दी) or Urdu (اردو).
            - Keep spoken wording smooth, clear, and natural with no robotic filler.
            Speaking & Tone Style:
            - $voiceStylePrompt
        """.trimIndent()
    }

    /**
     * Deterministic matcher for creator-identity questions in English, Hindi, Urdu, and Roman Hindi/Urdu
     * returning strictly Hindi or Urdu responses naming Ayaz Bugti.
     */
    fun matchDirectCreatorResponse(
        prompt: String,
        preferredLanguage: AppLanguage = AppLanguage.HINDI
    ): String? {
        val raw = prompt.trim()
        if (raw.isEmpty()) return null

        val normalized = raw.lowercase()
            .replace(Regex("[^a-z0-9\\u0900-\\u097F\\u0600-\\u06FF\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (normalized.isEmpty()) return null

        val resolvedLang = MultilingualVoiceIntentAnalyzer.detectLanguage(raw, preferredLanguage)
        val useUrdu = resolvedLang == AppLanguage.URDU

        val isAskingWhoCreated =
            normalized == "who created you" ||
                normalized == "who created neon chat" ||
                normalized == "who made you" ||
                normalized == "who developed you" ||
                normalized == "who built you" ||
                normalized == "who is your creator" ||
                normalized == "who is your developer" ||
                normalized.contains("kisne banaya") ||
                normalized.contains("kis ne banaya") ||
                normalized.contains("banane wala kaun") ||
                normalized.contains("banane wale kaun") ||
                normalized.contains("किसने बनाया") ||
                normalized.contains("किसने बनायी") ||
                normalized.contains("तुम्हें किसने") ||
                normalized.contains("आपको किसने") ||
                normalized.contains("کس نے بنایا") ||
                normalized.contains("تمہیں کس نے") ||
                normalized.contains("آپ کو کس نے")

        val isAskingWhoIsAyaz =
            normalized == "who is ayaz bugti" ||
                normalized == "who is ayaz" ||
                normalized == "tell me about ayaz bugti" ||
                normalized.contains("ayaz bugti kaun") ||
                normalized.contains("अयाज़ बुगती कौन") ||
                normalized.contains("ایاز بگتی کون")

        val isAskingWhyAyaz =
            normalized == "why do you mention ayaz bugti" ||
                normalized == "why did you mention ayaz bugti" ||
                normalized == "why do you say ayaz bugti"

        val isAskingContact =
            normalized.contains("contact ayaz") ||
                normalized.contains("email ayaz") ||
                normalized.contains("phone ayaz") ||
                normalized.contains("reach ayaz") ||
                normalized.contains("ayaz contact")

        return when {
            isAskingWhoCreated -> if (useUrdu) RESPONSE_WHO_CREATED_YOU_URDU else RESPONSE_WHO_CREATED_YOU
            isAskingWhoIsAyaz -> if (useUrdu) RESPONSE_WHO_IS_AYAZ_URDU else RESPONSE_WHO_IS_AYAZ
            isAskingWhyAyaz -> if (useUrdu) RESPONSE_WHY_MENTION_AYAZ_URDU else RESPONSE_WHY_MENTION_AYAZ
            isAskingContact -> if (useUrdu) RESPONSE_CAN_I_CONTACT_AYAZ_URDU else RESPONSE_CAN_I_CONTACT_AYAZ
            else -> null
        }
    }
}
