package com.example.voice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.ai.AppLanguage
import com.example.ai.MultilingualVoiceIntentAnalyzer
import com.example.model.AiVoiceOption
import com.example.model.VoiceGenderHint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "VoiceOutputManager"

sealed interface SpeechPlaybackState {
    data object Idle : SpeechPlaybackState
    data class Speaking(
        val utteranceKey: String,
        val isPreview: Boolean,
        val voiceOption: AiVoiceOption,
        val language: AppLanguage,
        val currentChunk: Int,
        val totalChunks: Int
    ) : SpeechPlaybackState

    data class Paused(
        val utteranceKey: String,
        val isPreview: Boolean,
        val voiceOption: AiVoiceOption,
        val language: AppLanguage,
        val currentChunk: Int,
        val totalChunks: Int
    ) : SpeechPlaybackState

    data class Completed(
        val utteranceKey: String,
        val voiceOption: AiVoiceOption,
        val language: AppLanguage
    ) : SpeechPlaybackState
}

/**
 * Manages Text-To-Speech synthesis for Neon Chat's 6 distinct AI voices across
 * English, Hindi, Urdu, and Arabic, supporting Pause, Resume, Stop, Replay, and Interruption.
 */
class VoiceOutputManager(context: Context) {

    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var pendingSpeakAction: (() -> Unit)? = null

    private val _playbackState = MutableStateFlow<SpeechPlaybackState>(SpeechPlaybackState.Idle)
    val playbackState: StateFlow<SpeechPlaybackState> = _playbackState.asStateFlow()

    private var activeChunks: List<String> = emptyList()
    private var activeChunkIndex: Int = 0
    private var activeUtteranceKey: String = ""
    private var activeIsPreview: Boolean = false
    private var activeVoiceOption: AiVoiceOption = AiVoiceOption.DEFAULT_VOICE
    private var activeLanguage: AppLanguage = AppLanguage.ENGLISH

    // Preserved for instant Replay after completion or Stop
    private var lastMessageKey: String = ""
    private var lastRawText: String = ""

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                tts?.language = Locale.US
                tts?.setOnUtteranceProgressListener(progressListener)
                pendingSpeakAction?.invoke()
                pendingSpeakAction = null
            } else {
                Log.w(TAG, "TextToSpeech initialization returned status $status")
            }
        }
    }

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {}

        override fun onDone(utteranceId: String?) {
            val parts = utteranceId?.split("::") ?: return
            if (parts.size != 2) return
            val key = parts[0]
            val finishedIndex = parts[1].toIntOrNull() ?: return

            if (key != activeUtteranceKey) return
            if (_playbackState.value !is SpeechPlaybackState.Speaking) return

            val nextIndex = finishedIndex + 1
            if (nextIndex < activeChunks.size) {
                activeChunkIndex = nextIndex
                speakCurrentChunk()
            } else {
                val wasPreview = activeIsPreview
                val finishedVoice = activeVoiceOption
                val finishedLang = activeLanguage
                activeChunks = emptyList()
                activeChunkIndex = 0
                activeUtteranceKey = ""
                _playbackState.value = if (wasPreview) {
                    SpeechPlaybackState.Idle
                } else {
                    SpeechPlaybackState.Completed(
                        utteranceKey = key,
                        voiceOption = finishedVoice,
                        language = finishedLang
                    )
                }
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            _playbackState.value = SpeechPlaybackState.Idle
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            Log.w(TAG, "TTS utterance error code=$errorCode for $utteranceId")
            _playbackState.value = SpeechPlaybackState.Idle
        }
    }

    fun previewVoice(voiceOption: AiVoiceOption) {
        speakText(
            text = voiceOption.samplePreviewText,
            utteranceKey = "preview_${voiceOption.id}",
            voiceOption = voiceOption,
            language = AppLanguage.ENGLISH,
            isPreview = true
        )
    }

    fun speakMessage(
        messageId: String,
        rawText: String,
        voiceOption: AiVoiceOption,
        languageHint: AppLanguage = AppLanguage.AUTO
    ) {
        val cleanText = stripMarkdownForSpeech(rawText)
        if (cleanText.isBlank()) return
        lastMessageKey = messageId
        lastRawText = cleanText
        val detectedLang = MultilingualVoiceIntentAnalyzer.detectLanguage(cleanText, languageHint)
        speakText(
            text = cleanText,
            utteranceKey = messageId,
            voiceOption = voiceOption,
            language = detectedLang,
            isPreview = false
        )
    }

    fun replayLast(voiceOption: AiVoiceOption) {
        if (lastMessageKey.isNotBlank() && lastRawText.isNotBlank()) {
            speakMessage(
                messageId = lastMessageKey,
                rawText = lastRawText,
                voiceOption = voiceOption
            )
        }
    }

    private fun speakText(
        text: String,
        utteranceKey: String,
        voiceOption: AiVoiceOption,
        language: AppLanguage,
        isPreview: Boolean
    ) {
        val chunks = splitIntoChunks(text)
        if (chunks.isEmpty()) return

        tts?.stop()
        activeChunks = chunks
        activeChunkIndex = 0
        activeUtteranceKey = utteranceKey
        activeIsPreview = isPreview
        activeVoiceOption = voiceOption
        activeLanguage = language

        val action = {
            applyVoiceProfile(voiceOption, language)
            speakCurrentChunk()
        }

        if (isTtsReady) {
            action()
        } else {
            pendingSpeakAction = action
            _playbackState.value = SpeechPlaybackState.Speaking(
                utteranceKey = utteranceKey,
                isPreview = isPreview,
                voiceOption = voiceOption,
                language = language,
                currentChunk = 0,
                totalChunks = chunks.size
            )
        }
    }

    private fun speakCurrentChunk() {
        val engine = tts ?: return
        if (activeChunkIndex !in activeChunks.indices) {
            _playbackState.value = SpeechPlaybackState.Idle
            return
        }

        _playbackState.value = SpeechPlaybackState.Speaking(
            utteranceKey = activeUtteranceKey,
            isPreview = activeIsPreview,
            voiceOption = activeVoiceOption,
            language = activeLanguage,
            currentChunk = activeChunkIndex,
            totalChunks = activeChunks.size
        )

        val chunkText = activeChunks[activeChunkIndex]
        val utteranceId = "${activeUtteranceKey}::$activeChunkIndex"
        val params = Bundle()
        engine.speak(chunkText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    /**
     * Pauses active speech immediately while preserving chunk position for Resume.
     */
    fun pause() {
        val current = _playbackState.value
        if (current is SpeechPlaybackState.Speaking) {
            tts?.stop()
            _playbackState.value = SpeechPlaybackState.Paused(
                utteranceKey = current.utteranceKey,
                isPreview = current.isPreview,
                voiceOption = current.voiceOption,
                language = current.language,
                currentChunk = activeChunkIndex,
                totalChunks = activeChunks.size
            )
        }
    }

    /**
     * Resumes paused speech from the preserved chunk index.
     */
    fun resume(voiceOverride: AiVoiceOption? = null) {
        val current = _playbackState.value
        if (current is SpeechPlaybackState.Paused && activeChunks.isNotEmpty()) {
            val targetVoice = voiceOverride ?: current.voiceOption
            activeVoiceOption = targetVoice
            if (isTtsReady) {
                applyVoiceProfile(targetVoice, current.language)
                speakCurrentChunk()
            }
        }
    }

    /**
     * Interrupts current speech when user activates the microphone.
     */
    fun interruptForUserSpeech() {
        val current = _playbackState.value
        if (current is SpeechPlaybackState.Speaking) {
            if (current.isPreview) {
                stop()
            } else {
                pause()
            }
        }
    }

    fun stop() {
        pendingSpeakAction = null
        tts?.stop()
        val prevKey = activeUtteranceKey.ifBlank { lastMessageKey }
        val wasPreview = activeIsPreview
        val prevVoice = activeVoiceOption
        val prevLang = activeLanguage
        activeChunks = emptyList()
        activeChunkIndex = 0
        activeUtteranceKey = ""

        _playbackState.value = if (!wasPreview && prevKey.isNotBlank() && lastRawText.isNotBlank()) {
            SpeechPlaybackState.Completed(
                utteranceKey = prevKey,
                voiceOption = prevVoice,
                language = prevLang
            )
        } else {
            SpeechPlaybackState.Idle
        }
    }

    fun dismissCompleted() {
        if (_playbackState.value is SpeechPlaybackState.Completed) {
            _playbackState.value = SpeechPlaybackState.Idle
        }
    }

    fun shutdown() {
        pendingSpeakAction = null
        tts?.stop()
        runCatching { tts?.shutdown() }
        tts = null
        isTtsReady = false
        _playbackState.value = SpeechPlaybackState.Idle
    }

    private fun applyVoiceProfile(option: AiVoiceOption, language: AppLanguage) {
        val engine = tts ?: return
        val resolvedLocale = resolveBestLocale(engine, language)
        runCatching { engine.language = resolvedLocale }

        engine.setPitch(option.ttsPitch)
        engine.setSpeechRate(option.ttsSpeechRate)

        val matchedVoice = selectBestSystemVoice(engine, option, resolvedLocale)
        if (matchedVoice != null) {
            runCatching { engine.voice = matchedVoice }
        }
    }

    private fun resolveBestLocale(engine: TextToSpeech, language: AppLanguage): Locale {
        val candidates: List<Locale> = when (language) {
            AppLanguage.HINDI -> listOf(Locale("hi", "IN"), Locale.US)
            AppLanguage.URDU -> listOf(Locale("ur", "PK"), Locale("ur"), Locale("hi", "IN"), Locale.US)
            AppLanguage.ARABIC -> listOf(Locale("ar", "SA"), Locale("ar"), Locale.US)
            AppLanguage.ENGLISH, AppLanguage.AUTO -> listOf(Locale.US, Locale.UK)
        }

        for (candidate in candidates) {
            val status = runCatching { engine.isLanguageAvailable(candidate) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (status >= TextToSpeech.LANG_AVAILABLE) {
                return candidate
            }
        }
        return Locale.US
    }

    private fun selectBestSystemVoice(engine: TextToSpeech, option: AiVoiceOption, locale: Locale): Voice? {
        val available = runCatching { engine.voices }.getOrNull()?.filter { voice ->
            voice.locale.language == locale.language && !voice.isNetworkConnectionRequired
        }.orEmpty()

        if (available.isEmpty()) return null

        return when (option.preferredGenderHint) {
            VoiceGenderHint.MALE -> available.firstOrNull {
                val n = it.name.lowercase()
                n.contains("male") || n.contains("-m-") || n.contains("iom") || n.contains("iol") || n.contains("sfg")
            } ?: available.firstOrNull()
            VoiceGenderHint.FEMALE -> available.firstOrNull {
                val n = it.name.lowercase()
                n.contains("female") || n.contains("-f-") || n.contains("iob") || n.contains("iof") || n.contains("sfg")
            } ?: available.firstOrNull()
            VoiceGenderHint.NEUTRAL -> available.firstOrNull()
        }
    }

    companion object {
        internal fun stripMarkdownForSpeech(raw: String): String {
            return raw
                .replace(Regex("```[\\s\\S]*?```"), " Code snippet omitted. ")
                .replace(Regex("`([^`]*)`"), "$1")
                .replace(Regex("[*_~#>]+"), " ")
                .replace(Regex("\\[(.*?)]\\((.*?)\\)"), "$1")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        internal fun splitIntoChunks(cleanText: String): List<String> {
            if (cleanText.isBlank()) return emptyList()
            val sentences = cleanText
                .split(Regex("(?<=[.!?।۔؟])\\s+"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            if (sentences.isEmpty()) return listOf(cleanText)

            val chunks = mutableListOf<String>()
            val buffer = StringBuilder()
            for (sentence in sentences) {
                if (buffer.isNotEmpty() && buffer.length + sentence.length > 240) {
                    chunks.add(buffer.toString().trim())
                    buffer.clear()
                }
                if (buffer.isNotEmpty()) buffer.append(' ')
                buffer.append(sentence)
            }
            if (buffer.isNotEmpty()) {
                chunks.add(buffer.toString().trim())
            }
            return chunks
        }
    }
}
