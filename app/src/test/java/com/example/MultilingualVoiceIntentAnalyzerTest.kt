package com.example

import com.example.ai.AppLanguage
import com.example.ai.MultilingualVoiceIntentAnalyzer
import com.example.ai.RealPhotoSearchService
import com.example.ai.VoiceIntentType
import com.example.voice.VoiceOutputManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MultilingualVoiceIntentAnalyzerTest {

    @Test
    fun `enforces Hindi and Urdu only across all scripts including ASCII greetings`() {
        assertEquals(
            AppLanguage.HINDI,
            MultilingualVoiceIntentAnalyzer.detectLanguage("प्रकाश संश्लेषण क्या है समझाओ", AppLanguage.AUTO)
        )
        assertEquals(
            AppLanguage.URDU,
            MultilingualVoiceIntentAnalyzer.detectLanguage("سمندر کی خوبصورت تصویر بناؤ", AppLanguage.AUTO)
        )
        assertEquals(
            AppLanguage.URDU,
            MultilingualVoiceIntentAnalyzer.detectLanguage("مرحبا، ما هو الذكاء الاصطناعي؟", AppLanguage.AUTO)
        )
        assertEquals(
            AppLanguage.HINDI,
            MultilingualVoiceIntentAnalyzer.detectLanguage("Explain how quantum computers work", AppLanguage.AUTO)
        )
        assertEquals(
            AppLanguage.HINDI,
            MultilingualVoiceIntentAnalyzer.detectLanguage("hi, how are you", AppLanguage.AUTO)
        )
    }

    @Test
    fun `detects image generation commands in Hindi Urdu Arabic and English`() {
        val hindiImg = MultilingualVoiceIntentAnalyzer.analyzeFast("एक खूबसूरत सूर्यास्त की तस्वीर बनाओ", AppLanguage.AUTO)
        assertEquals(VoiceIntentType.IMAGE_GENERATION, hindiImg.intent)
        assertEquals(AppLanguage.HINDI, hindiImg.detectedLanguage)

        val urduImg = MultilingualVoiceIntentAnalyzer.analyzeFast("سمندر کی تصویر بناؤ", AppLanguage.AUTO)
        assertEquals(VoiceIntentType.IMAGE_GENERATION, urduImg.intent)
        assertEquals(AppLanguage.URDU, urduImg.detectedLanguage)

        val arabicImg = MultilingualVoiceIntentAnalyzer.analyzeFast("ارسم صورة قطة لطيفة", AppLanguage.AUTO)
        assertEquals(VoiceIntentType.IMAGE_GENERATION, arabicImg.intent)
        assertEquals(AppLanguage.URDU, arabicImg.detectedLanguage)

        val englishPromptImg = MultilingualVoiceIntentAnalyzer.analyzeFast("Generate a futuristic city photo", AppLanguage.AUTO)
        assertEquals(VoiceIntentType.IMAGE_GENERATION, englishPromptImg.intent)
        assertEquals(AppLanguage.HINDI, englishPromptImg.detectedLanguage)

        val dubaiImg = MultilingualVoiceIntentAnalyzer.analyzeFast("Dubai photo create")
        assertEquals(VoiceIntentType.IMAGE_GENERATION, dubaiImg.intent)
        assertEquals("Dubai", MultilingualVoiceIntentAnalyzer.extractCleanVisualSubject("Dubai photo create"))
        val dubaiQueries = RealPhotoSearchService.buildFallbackSearchQueries("Dubai photo create")
        assertTrue(dubaiQueries.any { it.contains("Burj Khalifa", ignoreCase = true) })
        assertTrue(dubaiQueries.contains("Dubai"))

        val ronaldoImg = MultilingualVoiceIntentAnalyzer.analyzeFast("Generate a Cristiano Ronaldo photo")
        assertEquals(VoiceIntentType.IMAGE_GENERATION, ronaldoImg.intent)
        assertEquals("Cristiano Ronaldo", MultilingualVoiceIntentAnalyzer.extractCleanVisualSubject("Generate a Cristiano Ronaldo photo"))

        val carImg = MultilingualVoiceIntentAnalyzer.analyzeFast("Generate a car photo")
        assertEquals(VoiceIntentType.IMAGE_GENERATION, carImg.intent)
        assertEquals("car", MultilingualVoiceIntentAnalyzer.extractCleanVisualSubject("Generate a car photo"))
    }

    @Test
    fun `correctly routes general knowledge questions like Moon visitors`() {
        val moonQ = MultilingualVoiceIntentAnalyzer.analyzeFast("Who has visited the Moon?")
        assertEquals(VoiceIntentType.QUESTION_OR_EDUCATION, moonQ.intent)
    }

    @Test
    fun `does not confuse educational questions about photos with image generation`() {
        val englishEdu = MultilingualVoiceIntentAnalyzer.analyzeFast("Explain what a photo sensor does")
        assertEquals(VoiceIntentType.QUESTION_OR_EDUCATION, englishEdu.intent)

        val hindiEdu = MultilingualVoiceIntentAnalyzer.analyzeFast("प्रकाश संश्लेषण क्या है समझाओ")
        assertEquals(VoiceIntentType.QUESTION_OR_EDUCATION, hindiEdu.intent)

        val urduEdu = MultilingualVoiceIntentAnalyzer.analyzeFast("کشش ثقل کیا ہے؟")
        assertEquals(VoiceIntentType.QUESTION_OR_EDUCATION, urduEdu.intent)

        val arabicGreeting = MultilingualVoiceIntentAnalyzer.analyzeFast("مرحبا كيف حالك")
        assertEquals(VoiceIntentType.GREETING, arabicGreeting.intent)
    }

    @Test
    fun `splits long multilingual sentences cleanly using Hindi Urdu and Arabic punctuation`() {
        val hindiParagraph = "सौर ऊर्जा सूर्य से प्राप्त होती है। यह एक स्वच्छ और नवीकरणीय ऊर्जा स्रोत है। भविष्य में इसका उपयोग और बढ़ेगा।"
        val hindiChunks = VoiceOutputManager.splitIntoChunks(hindiParagraph)
        assertTrue(hindiChunks.isNotEmpty())
        assertTrue(hindiChunks.joinToString(" ").contains("नवीकरणीय"))

        val urduLong = List(12) { "یہ ایک تفصیلی سائنسی وضاحت ہے جو اردو زبان میں لکھی گئی ہے ۔" }.joinToString(" ")
        val urduChunks = VoiceOutputManager.splitIntoChunks(urduLong)
        assertTrue(urduChunks.size >= 2)

        val arabicLong = List(12) { "هل تعرف كيف تعمل الخلايا الشمسية في الفضاء؟ إنها تحول الضوء إلى كهرباء؟" }.joinToString(" ")
        val arabicChunks = VoiceOutputManager.splitIntoChunks(arabicLong)
        assertTrue(arabicChunks.size >= 2)
    }

    @Test
    fun `extracts user name permanently across Hindi Hinglish Urdu and English`() {
        assertEquals(
            "Ayaz Bugti",
            com.example.data.PermanentMemoryStore.extractUserName("My name is Ayaz Bugti")
        )
        assertEquals(
            "Rahul",
            com.example.data.PermanentMemoryStore.extractUserName("Mera naam Rahul hai")
        )
        assertEquals(
            "आयुष",
            com.example.data.PermanentMemoryStore.extractUserName("मेरा नाम आयुष है")
        )
        assertEquals(
            "زید",
            com.example.data.PermanentMemoryStore.extractUserName("میرا نام زید ہے")
        )
        assertEquals(
            null,
            com.example.data.PermanentMemoryStore.extractUserName("Mera naam kya hai?")
        )
    }

    @Test
    fun `detects Hinglish and Hindi video and image triggers`() {
        assertEquals(
            VoiceIntentType.IMAGE_GENERATION,
            MultilingualVoiceIntentAnalyzer.analyzeFast("Taj Mahal ki photo banao").intent
        )
        assertEquals(
            VoiceIntentType.IMAGE_GENERATION,
            MultilingualVoiceIntentAnalyzer.analyzeFast("शेयर बाजार की पिक्चर बना दो").intent
        )
        assertEquals(
            VoiceIntentType.VIDEO_GENERATION,
            MultilingualVoiceIntentAnalyzer.analyzeFast("Dubai drone reel banao").intent
        )
        assertEquals(
            VoiceIntentType.VIDEO_GENERATION,
            MultilingualVoiceIntentAnalyzer.analyzeFast("अंतरिक्ष की वीडियो बनाओ").intent
        )
    }

    @Test
    fun `locks Hindi strictly on Hindi commands and preserves across follow-up turns`() {
        assertEquals(
            AppLanguage.HINDI,
            MultilingualVoiceIntentAnalyzer.detectLanguage("Explain this in Hindi")
        )
        assertEquals(
            AppLanguage.HINDI,
            MultilingualVoiceIntentAnalyzer.detectLanguage("Speak in Hindi please")
        )
        assertEquals(
            AppLanguage.HINDI,
            MultilingualVoiceIntentAnalyzer.detectLanguage("Hindi mein samjhao")
        )

        // Follow-up neutral or English-looking message stays strictly locked to Hindi (never English)
        assertEquals(
            AppLanguage.HINDI,
            MultilingualVoiceIntentAnalyzer.resolveStickyConversationLanguage(
                text = "Tell me more details about gravity",
                selectedSpeechLanguage = AppLanguage.AUTO,
                currentLockedLanguage = AppLanguage.HINDI
            )
        )
        assertEquals(
            AppLanguage.HINDI,
            MultilingualVoiceIntentAnalyzer.resolveStickyConversationLanguage(
                text = "Explain in English now",
                selectedSpeechLanguage = AppLanguage.AUTO,
                currentLockedLanguage = AppLanguage.HINDI
            )
        )

        // Switching explicitly to Urdu locks Urdu, never English
        assertEquals(
            AppLanguage.URDU,
            MultilingualVoiceIntentAnalyzer.resolveStickyConversationLanguage(
                text = "Reply in Urdu",
                selectedSpeechLanguage = AppLanguage.AUTO,
                currentLockedLanguage = AppLanguage.HINDI
            )
        )

        assertEquals("hi-IN", VoiceOutputManager.resolveTargetLocaleTag(AppLanguage.HINDI))
        assertEquals("hi-IN", VoiceOutputManager.resolveTargetLocaleTag(AppLanguage.ENGLISH))
        assertEquals("hi-IN", VoiceOutputManager.resolveTargetLocaleTag(AppLanguage.AUTO))
        assertEquals("ur-PK", VoiceOutputManager.resolveTargetLocaleTag(AppLanguage.URDU))

        // Short & medium Hindi greeting replies stay in 1 contiguous chunk to avoid stuttering
        val greetingChunks = VoiceOutputManager.splitIntoChunks(
            "नमस्ते! मैं बिल्कुल ठीक हूँ। बताइए मैं आपकी क्या मदद कर सकता हूँ?"
        )
        assertEquals(1, greetingChunks.size)
    }

    @Test
    fun `selects distinct Male and Female voices deterministically without random switching`() {
        val hindiVoices = listOf(
            VoiceOutputManager.VoiceDescriptor("hi-in-x-hia-local", "hi", "IN", 400, 200, false),
            VoiceOutputManager.VoiceDescriptor("hi-in-x-hic-local", "hi", "IN", 400, 200, false),
            VoiceOutputManager.VoiceDescriptor("hi-in-x-hid-local", "hi", "IN", 400, 200, false),
            VoiceOutputManager.VoiceDescriptor("hi-in-x-hie-local", "hi", "IN", 400, 200, false)
        )

        val maleForward = VoiceOutputManager.selectBestVoiceDescriptor(
            descriptors = hindiVoices,
            option = com.example.model.AiVoiceOption.MALE_VOICE,
            localeLanguage = "hi",
            localeCountry = "IN"
        )
        val maleReversed = VoiceOutputManager.selectBestVoiceDescriptor(
            descriptors = hindiVoices.reversed(),
            option = com.example.model.AiVoiceOption.MALE_VOICE,
            localeLanguage = "hi",
            localeCountry = "IN"
        )
        val femaleForward = VoiceOutputManager.selectBestVoiceDescriptor(
            descriptors = hindiVoices,
            option = com.example.model.AiVoiceOption.FEMALE_VOICE,
            localeLanguage = "hi",
            localeCountry = "IN"
        )
        val femaleReversed = VoiceOutputManager.selectBestVoiceDescriptor(
            descriptors = hindiVoices.reversed(),
            option = com.example.model.AiVoiceOption.FEMALE_VOICE,
            localeLanguage = "hi",
            localeCountry = "IN"
        )

        assertTrue(maleForward.matchedGenderDistinctly)
        assertTrue(femaleForward.matchedGenderDistinctly)
        assertEquals(maleForward.selectedVoiceName, maleReversed.selectedVoiceName)
        assertEquals(femaleForward.selectedVoiceName, femaleReversed.selectedVoiceName)
        assertTrue(maleForward.selectedVoiceName != femaleForward.selectedVoiceName)
        assertTrue(maleForward.selectedVoiceName.orEmpty().contains("-hid-") || maleForward.selectedVoiceName.orEmpty().contains("-hie-"))
        assertTrue(femaleForward.selectedVoiceName.orEmpty().contains("-hia-") || femaleForward.selectedVoiceName.orEmpty().contains("-hic-"))

        // Verify wide pitch gap between Male and Female voices
        val pitchDiff = kotlin.math.abs(
            com.example.model.AiVoiceOption.FEMALE_VOICE.ttsPitch -
                com.example.model.AiVoiceOption.MALE_VOICE.ttsPitch
        )
        val fallbackPitchDiff = kotlin.math.abs(
            com.example.model.AiVoiceOption.FEMALE_VOICE.fallbackNoGenderPackPitch -
                com.example.model.AiVoiceOption.MALE_VOICE.fallbackNoGenderPackPitch
        )
        assertTrue(pitchDiff >= 0.35f)
        assertTrue(fallbackPitchDiff >= 0.50f)
    }
}
