package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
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
private const val SPEECH_LOUDNESS_GAIN_MB = 950 // +9.5 dB boost for loud, crisp speech clarity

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
 * Manages Text-To-Speech synthesis for Neon Chat's distinct AI voices (Man, Female, Child,
 * Deep Male, Soft Female, Professional, Casual) with accurate gender/persona voice selection,
 * LoudnessEnhancer gain boost, AudioAttributes speech routing, and Pause/Resume/Stop/Replay.
 */
class VoiceOutputManager(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    private var audioSessionId: Int = 0
    private var loudnessEnhancer: LoudnessEnhancer? = null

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

    private data class VoiceSelection(
        val voice: Voice?,
        val matchedGenderDistinctly: Boolean
    )

    init {
        initAudioEffects()
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                configureTtsAudioAttributes()
                tts?.language = Locale.US
                tts?.setOnUtteranceProgressListener(progressListener)
                pendingSpeakAction?.invoke()
                pendingSpeakAction = null
            } else {
                Log.w(TAG, "TextToSpeech initialization returned status $status")
            }
        }
    }

    private fun initAudioEffects() {
        runCatching {
            val sessionId = audioManager?.generateAudioSessionId() ?: AudioManager.ERROR
            if (sessionId > 0 && sessionId != AudioManager.ERROR) {
                audioSessionId = sessionId
                loudnessEnhancer = LoudnessEnhancer(sessionId).apply {
                    setTargetGain(SPEECH_LOUDNESS_GAIN_MB)
                    enabled = true
                }
            }
        }.onFailure {
            Log.d(TAG, "LoudnessEnhancer not supported on this device/emulator: ${it.message}")
        }
    }

    private fun configureTtsAudioAttributes() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        runCatching { tts?.setAudioAttributes(attrs) }
    }

    private fun requestSpeechAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val focusReq = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAcceptsDelayedFocusGain(false)
                    .build()
                audioFocusRequest = focusReq
                am.requestAudioFocus(focusReq)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
            }
        }
    }

    private fun abandonSpeechAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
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
                abandonSpeechAudioFocus()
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
            abandonSpeechAudioFocus()
            _playbackState.value = SpeechPlaybackState.Idle
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            Log.w(TAG, "TTS utterance error code=$errorCode for $utteranceId")
            abandonSpeechAudioFocus()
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
            requestSpeechAudioFocus()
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
            abandonSpeechAudioFocus()
            _playbackState.value = SpeechPlaybackState.Idle
            return
        }

        // Re-apply active voice & pitch before speaking chunk to guarantee profile consistency
        applyVoiceProfile(activeVoiceOption, activeLanguage)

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
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
            if (audioSessionId > 0) {
                putInt(TextToSpeech.Engine.KEY_PARAM_SESSION_ID, audioSessionId)
            }
        }
        runCatching { loudnessEnhancer?.enabled = true }
        engine.speak(chunkText, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
    }

    /**
     * Pauses active speech immediately while preserving chunk position for Resume.
     */
    fun pause() {
        val current = _playbackState.value
        if (current is SpeechPlaybackState.Speaking) {
            tts?.stop()
            abandonSpeechAudioFocus()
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
                requestSpeechAudioFocus()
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
        abandonSpeechAudioFocus()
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
        abandonSpeechAudioFocus()
        runCatching {
            loudnessEnhancer?.enabled = false
            loudnessEnhancer?.release()
        }
        loudnessEnhancer = null
        runCatching { tts?.shutdown() }
        tts = null
        isTtsReady = false
        _playbackState.value = SpeechPlaybackState.Idle
    }

    private fun applyVoiceProfile(option: AiVoiceOption, language: AppLanguage) {
        val engine = tts ?: return
        val resolvedLocale = resolveBestLocale(engine, language)
        val selection = selectBestSystemVoice(engine, option, resolvedLocale)

        // Apply voice / locale FIRST so pitch and rate aren't reset by engine state changes
        if (selection.voice != null) {
            runCatching { engine.voice = selection.voice }
        } else {
            runCatching { engine.language = resolvedLocale }
        }

        val targetPitch = if (selection.matchedGenderDistinctly) {
            option.ttsPitch
        } else {
            option.fallbackNoGenderPackPitch
        }
        engine.setPitch(targetPitch.coerceIn(0.55f, 1.75f))
        engine.setSpeechRate(option.ttsSpeechRate.coerceIn(0.75f, 1.35f))
    }

    private fun resolveBestLocale(engine: TextToSpeech, language: AppLanguage): Locale {
        val candidates: List<Locale> = when (language) {
            AppLanguage.HINDI -> listOf(Locale("hi", "IN"), Locale.US)
            AppLanguage.URDU -> listOf(Locale("ur", "PK"), Locale("ur"), Locale("hi", "IN"), Locale.US)
            AppLanguage.ARABIC -> listOf(Locale("ar", "SA"), Locale("ar"), Locale.US)
            AppLanguage.ENGLISH, AppLanguage.AUTO -> listOf(Locale.US, Locale.UK)
        }

        for (candidate in candidates) {
            val status = runCatching { engine.isLanguageAvailable(candidate) }
                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (status >= TextToSpeech.LANG_AVAILABLE) {
                return candidate
            }
        }
        return Locale.US
    }

    private fun selectBestSystemVoice(
        engine: TextToSpeech,
        option: AiVoiceOption,
        locale: Locale
    ): VoiceSelection {
        val allVoices = runCatching { engine.voices }.getOrNull().orEmpty()
        val offlineMatchingLocale = allVoices.filter { voice ->
            voice.locale.language == locale.language && !voice.isNetworkConnectionRequired
        }
        val pool = if (offlineMatchingLocale.isNotEmpty()) {
            offlineMatchingLocale
        } else {
            allVoices.filter { it.locale.language == locale.language }
        }

        if (pool.isEmpty()) return VoiceSelection(null, matchedGenderDistinctly = false)

        val sortedByQuality = pool.sortedByDescending { it.quality }

        return when (option.preferredGenderHint) {
            VoiceGenderHint.MALE -> {
                val maleVoice = sortedByQuality.firstOrNull { isLikelyMaleVoice(it.name) }
                if (maleVoice != null) {
                    VoiceSelection(maleVoice, matchedGenderDistinctly = true)
                } else {
                    // No dedicated male voice pack installed -> keep neutral/default voice and use strong lower pitch
                    VoiceSelection(sortedByQuality.firstOrNull(), matchedGenderDistinctly = false)
                }
            }
            VoiceGenderHint.FEMALE -> {
                val femaleVoice = sortedByQuality.firstOrNull { isLikelyFemaleVoice(it.name) }
                if (femaleVoice != null) {
                    VoiceSelection(femaleVoice, matchedGenderDistinctly = true)
                } else {
                    VoiceSelection(sortedByQuality.firstOrNull(), matchedGenderDistinctly = false)
                }
            }
            VoiceGenderHint.CHILD -> {
                // Child voices should never start from a bass male voice; prefer higher-register female/light voice + 1.46x pitch
                val brightBase = sortedByQuality.firstOrNull { isLikelyFemaleVoice(it.name) }
                    ?: sortedByQuality.firstOrNull { !isLikelyMaleVoice(it.name) }
                    ?: sortedByQuality.firstOrNull()
                VoiceSelection(brightBase, matchedGenderDistinctly = false)
            }
            VoiceGenderHint.NEUTRAL -> {
                val preferred = sortedByQuality.firstOrNull { v ->
                    v.locale.country.equals(locale.country, ignoreCase = true)
                } ?: sortedByQuality.firstOrNull()
                VoiceSelection(preferred, matchedGenderDistinctly = true)
            }
        }
    }

    private fun isLikelyMaleVoice(rawName: String): Boolean {
        val n = rawName.lowercase()
        if (isExplicitFemaleToken(n)) return false
        return n.contains("#male") ||
            n.contains("male") ||
            n.contains("-m-") ||
            n.contains("_m_") ||
            n.contains("-iom-") ||
            n.contains("-iol-") ||
            n.contains("-tpd-") ||
            n.contains("-iog-") ||
            n.contains("-rjs-") ||
            n.contains("-dma-")
    }

    private fun isLikelyFemaleVoice(rawName: String): Boolean {
        val n = rawName.lowercase()
        if (isExplicitMaleToken(n)) return false
        return isExplicitFemaleToken(n)
    }

    private fun isExplicitMaleToken(n: String): Boolean {
        return (n.contains("#male") || n.contains("-m-") || n.contains("_m_") ||
            n.contains("-iom-") || n.contains("-iol-") || n.contains("-tpd-") || n.contains("-iog-")) &&
            !n.contains("female")
    }

    private fun isExplicitFemaleToken(n: String): Boolean {
        return n.contains("female") ||
            n.contains("#female") ||
            n.contains("-f-") ||
            n.contains("_f_") ||
            n.contains("-sfg-") ||
            n.contains("-iob-") ||
            n.contains("-iof-") ||
            n.contains("-tpf-") ||
            n.contains("-slp-")
    }

    companion object {
        internal fun stripMarkdownForSpeech(raw: String): String {
            return raw
                .replace(Regex("```[\\s\\S]*?```"), " Code snippet omitted. ")
                .replace(Regex("`([^`]*)`"), "$1")
                .replace(Regex("https?://\\S+"), " ")
                .replace(Regex("\\[(.*?)]\\((.*?)\\)"), "$1")
                .replace(Regex("^\\s*[-*•]+\\s+", RegexOption.MULTILINE), "")
                .replace(Regex("[*_~#>|]+"), " ")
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
