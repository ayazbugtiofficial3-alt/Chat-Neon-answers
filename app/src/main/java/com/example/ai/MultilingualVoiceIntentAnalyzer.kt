package com.example.ai

enum class AppLanguage(
    val displayLabel: String,
    val nativeLabel: String,
    val bcp47Tag: String?,
    val instructionName: String
) {
    AUTO("Auto", "Auto", null, "the exact same language and script as the user's message"),
    ENGLISH("English", "English", "en-US", "English"),
    HINDI(
        "Hindi",
        "हिन्दी",
        "hi-IN",
        "Hindi strictly in Devanagari script (हिन्दी). Keep the entire response in natural spoken Hindi and do NOT switch into English sentences mid-response or on follow-up replies"
    ),
    URDU("Urdu", "اردو", "ur-PK", "Urdu (Perso-Arabic Urdu script)"),
    ARABIC("Arabic", "العربية", "ar-SA", "Arabic (Arabic script)")
}

enum class VoiceIntentType {
    IMAGE_GENERATION,
    VIDEO_GENERATION,
    GREETING,
    QUESTION_OR_EDUCATION
}

data class VoiceIntentResult(
    val intent: VoiceIntentType,
    val detectedLanguage: AppLanguage,
    val imagePrompt: String = ""
)

/**
 * Deterministic multilingual language & intent analyzer for English, Hindi, Urdu, and Arabic,
 * paired with Gemini semantic classification for colloquial spoken commands.
 */
object MultilingualVoiceIntentAnalyzer {

    private val urduSpecificRegex = Regex("[ٹڈڑںےہھگچپژک]")
    private val arabicScriptRegex = Regex("[\\u0600-\\u06FF]")
    private val devanagariRegex = Regex("[\\u0900-\\u097F]")

    // Imperative image creation verbs across English, Hindi (script + Roman), Urdu (script + Roman), Arabic
    private val imageCreationVerbs = listOf(
        // English
        "generate", "create", "draw", "paint", "sketch", "render", "design", "illustrate", "make me", "make a", "make an",
        // Hindi Devanagari
        "बनाओ", "बनाएं", "बनाइये", "बनाये", "बना दो", "बनाकर दो", "तैयार करो", "ड्रॉ करो", "पेंट करो", "जेनरेट करो", "दिखाओ",
        // Urdu script
        "بناؤ", "بنائیں", "بنا دو", "بنا دیں", "بنا کر دو", "بنا کر دکھاؤ", "تیار کرو", "تخلیق کرو", "ڈرا کرو",
        // Roman Hindi / Urdu
        "banao", "banaye", "banaiye", "bana do", "bana dein", "bana kr do", "bana kar do", "dikhao", "draw karo", "generate karo",
        // Arabic
        "ارسم", "أرسم", "اصنع", "انشئ", "أنشئ", "ولد", "ولّد", "صمم", "اعمل", "توليد", "إنشاء", "انشاء", "ارسم لي", "اصنع لي"
    )

    // Visual asset nouns across English, Hindi, Urdu, Arabic
    private val imageTargetNouns = listOf(
        // English
        "image", "photo", "picture", "pic", "pics", "photograph", "snapshot", "painting", "drawing", "artwork", "illustration", "wallpaper", "portrait", "sketch", "poster",
        // Hindi
        "तस्वीर", "फोटो", "चित्र", "इमेज", "पिक्चर", "पेंटिंग", "ड्राइंग", "स्केच", "वॉलपेपर", "दृश्य",
        // Urdu
        "تصویر", "فوٹو", "امیج", "پینٹنگ", "خاکہ", "منظر", "وال پیپر",
        // Roman Hindi / Urdu
        "tasveer", "tasvir", "taswir", "chitra", "photo", "pic", "image", "picture", "painting", "sketch", "wallpaper",
        // Arabic
        "صورة", "صور", "رسمة", "لوحة", "منظر", "تصميم", "خلفية", "بورتريه"
    )

    // Video creation target nouns across English, Hindi, Urdu, Arabic
    private val videoTargetNouns = listOf(
        // English
        "video", "clip", "animation", "animated scene", "short film", "movie", "reel", "motion clip",
        // Hindi
        "वीडियो", "विडिओ", "क्लिप", "एनीमेशन", "रील",
        // Urdu
        "ویڈیو", "کلپ", "اینیمیشن", "ریل",
        // Roman Hindi / Urdu
        "video", "reel",
        // Arabic
        "فيديو", "مقطع", "مقطع فيديو", "رسوم متحركة"
    )

    // Phrases indicating the user is asking *about* images/videos rather than ordering generation
    private val educationalQuestionGuards = listOf(
        "what is", "how does", "why does", "explain", "how do i", "difference between",
        "क्या है", "क्या होता है", "कैसे काम", "समझाओ",
        "کیا ہے", "کیسے بنتا", "وضاحت",
        "ما هي", "ما هو", "كيف تعمل", "اشرح"
    )

    private val romanHindiMarkers = setOf(
        "hindi", "kya", "kaise", "kyun", "samjhao", "batao", "bataiye", "bataye", "banao",
        "tasveer", "mujhe", "ek", "aur", "hai", "hain", "hoon", "mein", "karo", "bolo",
        "kaisa", "kaisi", "kaha", "kahan", "kab", "kaun", "aap", "tum", "mera", "meri",
        "mere", "hum", "chahiye", "samajh", "accha", "theek", "acha", "namaste", "shukriya"
    )

    private val romanUrduMarkers = setOf(
        "kya", "kaisay", "kyun", "samjhao", "batao", "banao", "tasveer", "mujhe",
        "aik", "shukriya", "assalam", "khuda"
    )

    private val greetingsList = listOf(
        "hello", "hi", "hey", "good morning", "good evening",
        "नमस्ते", "प्रणाम", "हेलो", "नमस्कार", "namaste",
        "السلام علیکم", "سلام", "ہیلو", "آداب", "assalamualaikum", "salam",
        "مرحبا", "أهلا", "اهلا", "السلام عليكم", "صباح الخير", "مساء الخير", "marhaba"
    )

    private val explicitHindiRequestPhrases = listOf(
        "in hindi", "speak hindi", "speak in hindi", "talk in hindi", "chat in hindi",
        "reply in hindi", "answer in hindi", "explain in hindi", "hindi mein", "hindi me",
        "hindi mai", "hindi main", "hindi only", "use hindi",
        "हिन्दी में", "हिंदी में", "हिन्दी बोलो", "हिंदी बोलो", "हिंदी में बात", "हिन्दी में बात"
    )

    private val explicitEnglishRequestPhrases = listOf(
        "in english", "speak english", "speak in english", "talk in english", "switch to english",
        "reply in english", "answer in english", "explain in english", "english mein", "english me",
        "english only", "अंग्रेजी में", "इंग्लिश में"
    )

    private val explicitUrduRequestPhrases = listOf(
        "in urdu", "speak urdu", "speak in urdu", "reply in urdu", "answer in urdu",
        "explain in urdu", "urdu mein", "urdu me", "اردو میں"
    )

    private val explicitArabicRequestPhrases = listOf(
        "in arabic", "speak arabic", "speak in arabic", "reply in arabic", "answer in arabic",
        "explain in arabic", "arabic mein", "بالعربية", "بالعربي"
    )

    fun detectExplicitLanguageRequest(text: String): AppLanguage? {
        val clean = text.trim()
        if (clean.isEmpty()) return null
        val lower = clean.lowercase()
        return when {
            explicitHindiRequestPhrases.any { lower.contains(it) || clean.contains(it) } -> AppLanguage.HINDI
            explicitUrduRequestPhrases.any { lower.contains(it) || clean.contains(it) } -> AppLanguage.URDU
            explicitArabicRequestPhrases.any { lower.contains(it) || clean.contains(it) } -> AppLanguage.ARABIC
            explicitEnglishRequestPhrases.any { lower.contains(it) || clean.contains(it) } -> AppLanguage.ENGLISH
            else -> null
        }
    }

    fun detectLanguage(text: String, userSelectedLanguage: AppLanguage = AppLanguage.AUTO): AppLanguage {
        if (userSelectedLanguage != AppLanguage.AUTO) {
            return userSelectedLanguage
        }
        detectExplicitLanguageRequest(text)?.let { return it }
        if (devanagariRegex.containsMatchIn(text)) {
            return AppLanguage.HINDI
        }
        if (arabicScriptRegex.containsMatchIn(text)) {
            return if (urduSpecificRegex.containsMatchIn(text) ||
                text.contains("کی") || text.contains("کے") || text.contains("ہیں") || text.contains("اور") || text.contains("بناؤ")
            ) {
                AppLanguage.URDU
            } else {
                AppLanguage.ARABIC
            }
        }
        val lower = text.lowercase()
        val words = lower.split(Regex("[\\s,.;:!?\"']+")).filter { it.isNotBlank() }.toSet()
        if (words.any { it in romanUrduMarkers } && (words.contains("aik") || words.contains("kaisay") || words.contains("assalam"))) {
            return AppLanguage.URDU
        }
        if (words.any { it in romanHindiMarkers }) {
            return AppLanguage.HINDI
        }
        return AppLanguage.ENGLISH
    }

    /**
     * Resolves and locks the active response/TTS language across turns so speaking Hindi or
     * requesting Hindi keeps replies strictly locked to Hindi (hi-IN) until the user changes
     * language in Settings or explicitly asks to switch languages.
     */
    fun resolveStickyConversationLanguage(
        text: String,
        selectedSpeechLanguage: AppLanguage,
        currentLockedLanguage: AppLanguage?
    ): AppLanguage {
        if (selectedSpeechLanguage != AppLanguage.AUTO) {
            return selectedSpeechLanguage
        }
        detectExplicitLanguageRequest(text)?.let { return it }
        val turnDetected = detectLanguage(text, AppLanguage.AUTO)
        if (turnDetected == AppLanguage.HINDI) {
            return AppLanguage.HINDI
        }
        if (currentLockedLanguage == AppLanguage.HINDI) {
            return AppLanguage.HINDI
        }
        return turnDetected
    }

    fun analyzeFast(text: String, selectedLanguage: AppLanguage = AppLanguage.AUTO): VoiceIntentResult {
        val clean = text.trim()
        val lower = clean.lowercase()
        val detectedLang = detectLanguage(clean, selectedLanguage)

        val isEducationalAboutMedia = educationalQuestionGuards.any { lower.contains(it) || clean.contains(it) }
        val hasVerb = imageCreationVerbs.any { lower.contains(it.lowercase()) || clean.contains(it) }
        val hasImageNoun = imageTargetNouns.any { lower.contains(it.lowercase()) || clean.contains(it) }
        val hasVideoNoun = videoTargetNouns.any { lower.contains(it.lowercase()) || clean.contains(it) }

        val strongVideoDirect = listOf(
            "वीडियो बना", "विडिओ बना", "रील बना",
            "video bana", "reel bana", "generate video", "create video", "make a video"
        )
        if (!isEducationalAboutMedia && ((hasVerb && hasVideoNoun && !hasImageNoun) || strongVideoDirect.any { lower.contains(it) || clean.contains(it) })) {
            return VoiceIntentResult(
                intent = VoiceIntentType.VIDEO_GENERATION,
                detectedLanguage = detectedLang,
                imagePrompt = clean
            )
        }

        if (!isEducationalAboutMedia && hasVerb && hasImageNoun) {
            return VoiceIntentResult(
                intent = VoiceIntentType.IMAGE_GENERATION,
                detectedLanguage = detectedLang,
                imagePrompt = clean
            )
        }

        // Direct strong Arabic/Hindi/Urdu/English shorthand like "draw a dragon" or "ارسم قطة" or "फोटो बना"
        val strongVisualStarts = listOf(
            "draw ", "paint ", "sketch ", "generate an image", "create an image", "generate image", "create image",
            "create a photo", "generate a photo", "make a photo",
            "photo bana", "tasveer bana", "image bana", "picture bana",
            "ارسم ", "أرسم ", "اصنع صورة", "ولد صورة", "ولّد صورة",
            "تصویر بنا", "فوٹو بنا", "तस्वीर बना", "फोटो बना", "चित्र बना", "इमेज बना", "पिक्चर बना"
        )
        if (!isEducationalAboutMedia && strongVisualStarts.any { lower.startsWith(it) || lower.contains(it) || clean.contains(it) }) {
            return VoiceIntentResult(
                intent = VoiceIntentType.IMAGE_GENERATION,
                detectedLanguage = detectedLang,
                imagePrompt = clean
            )
        }

        val isShortGreeting = clean.length <= 32 && greetingsList.any { lower.contains(it.lowercase()) || clean.contains(it) }
        if (isShortGreeting) {
            return VoiceIntentResult(
                intent = VoiceIntentType.GREETING,
                detectedLanguage = detectedLang
            )
        }

        return VoiceIntentResult(
            intent = VoiceIntentType.QUESTION_OR_EDUCATION,
            detectedLanguage = detectedLang
        )
    }

    /**
     * Checks whether this text contains visual clues worth running through Gemini's semantic classifier
     * before dispatching as plain text chat.
     */
    fun mightBeImplicitImageCommand(text: String): Boolean {
        val lower = text.lowercase()
        return imageCreationVerbs.any { lower.contains(it.lowercase()) || text.contains(it) } ||
            imageTargetNouns.any { lower.contains(it.lowercase()) || text.contains(it) } ||
            videoTargetNouns.any { lower.contains(it.lowercase()) || text.contains(it) }
    }

    /**
     * Strips conversational command verbs and filler nouns (e.g. "Dubai photo create" -> "Dubai")
     * so image generation & visual search focus strictly on the real subject.
     */
    fun extractCleanVisualSubject(rawPrompt: String): String {
        val stopWords = setOf(
            "create", "generate", "make", "draw", "paint", "sketch", "render", "design", "show",
            "give", "find", "get", "me", "a", "an", "the", "of", "for", "with", "please", "pls",
            "photo", "photos", "image", "images", "picture", "pictures", "pic", "pics",
            "photograph", "photographs", "wallpaper", "banao", "bana", "do", "ki", "ka", "ke", "ek"
        )
        val tokens = rawPrompt.trim()
            .split(Regex("\\s+"))
            .filter { token ->
                val cleanToken = token.lowercase().trim(',', '.', '!', '?', '"', '\'')
                cleanToken.isNotEmpty() && !stopWords.contains(cleanToken)
            }
        return tokens.joinToString(" ").trim()
    }
}
