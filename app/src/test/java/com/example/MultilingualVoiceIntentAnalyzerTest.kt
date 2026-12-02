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
    fun `detects Hindi Urdu Arabic and English scripts accurately`() {
        assertEquals(
            AppLanguage.HINDI,
            MultilingualVoiceIntentAnalyzer.detectLanguage("प्रकाश संश्लेषण क्या है समझाओ")
        )
        assertEquals(
            AppLanguage.URDU,
            MultilingualVoiceIntentAnalyzer.detectLanguage("سمندر کی خوبصورت تصویر بناؤ")
        )
        assertEquals(
            AppLanguage.ARABIC,
            MultilingualVoiceIntentAnalyzer.detectLanguage("مرحبا، ما هو الذكاء الاصطناعي؟")
        )
        assertEquals(
            AppLanguage.ENGLISH,
            MultilingualVoiceIntentAnalyzer.detectLanguage("Explain how quantum computers work")
        )
    }

    @Test
    fun `detects image generation commands in Hindi Urdu Arabic and English`() {
        val hindiImg = MultilingualVoiceIntentAnalyzer.analyzeFast("एक खूबसूरत सूर्यास्त की तस्वीर बनाओ")
        assertEquals(VoiceIntentType.IMAGE_GENERATION, hindiImg.intent)
        assertEquals(AppLanguage.HINDI, hindiImg.detectedLanguage)

        val urduImg = MultilingualVoiceIntentAnalyzer.analyzeFast("سمندر کی تصویر بناؤ")
        assertEquals(VoiceIntentType.IMAGE_GENERATION, urduImg.intent)
        assertEquals(AppLanguage.URDU, urduImg.detectedLanguage)

        val arabicImg = MultilingualVoiceIntentAnalyzer.analyzeFast("ارسم صورة قطة لطيفة")
        assertEquals(VoiceIntentType.IMAGE_GENERATION, arabicImg.intent)
        assertEquals(AppLanguage.ARABIC, arabicImg.detectedLanguage)

        val englishImg = MultilingualVoiceIntentAnalyzer.analyzeFast("Generate a futuristic city photo")
        assertEquals(VoiceIntentType.IMAGE_GENERATION, englishImg.intent)
        assertEquals(AppLanguage.ENGLISH, englishImg.detectedLanguage)

        val dubaiImg = MultilingualVoiceIntentAnalyzer.analyzeFast("Dubai photo create")
        assertEquals(VoiceIntentType.IMAGE_GENERATION, dubaiImg.intent)
        assertEquals("Dubai", MultilingualVoiceIntentAnalyzer.extractCleanVisualSubject("Dubai photo create"))
        val dubaiQueries = RealPhotoSearchService.buildFallbackSearchQueries("Dubai photo create")
        assertTrue(dubaiQueries.any { it.contains("Burj Khalifa", ignoreCase = true) })
        assertTrue(dubaiQueries.contains("Dubai"))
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
}
