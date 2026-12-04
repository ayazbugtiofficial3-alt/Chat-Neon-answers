package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
 * Manages Text-To-Speech synthesis for Neon Chat's distinct AI voices (Man, Female, Child,
 * Deep Male, Soft Female, Professional, Casual) with accurate gender/persona voice selection,
 * LoudnessEnhancer gain boost, AudioAttributes speech routing, and Pause/Resume/Stop/Replay.
 */
class VoiceOutputManager(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var audioFocusRequest: AudioFocusRequest? = null

    private var tts: TextToSpeech? = null
    private var isTtsReady = false
    private var pendingSpeakAction: (() -> Unit)? = null

    private val _playbackState = MutableStateFlow<SpeechPlaybackState>(SpeechPlaybackState.Idle)
    val playbackState: StateFlow<SpeechPlaybackState> = _playbackState.asStateFlow()

    private var activeChunks: List<String> = emptyList()
    private var activeChunkIndex: Int = 0
    private var activeUtteranceKey: String = ""
    private var activeGeneration: Long = 0L
    private var activeIsPreview: Boolean = false
    private var activeVoiceOption: AiVoiceOption = AiVoiceOption.DEFAULT_VOICE
    private var activeLanguage: AppLanguage = AppLanguage.HINDI
    private var appliedVoiceName: String? = null
    private var appliedLocaleTag: String? = null

    // Preserved for instant Replay after completion or Stop
    private var lastMessageKey: String = ""
    private var lastRawText: String = ""
    private var lastLanguageHint: AppLanguage = AppLanguage.HINDI

    // Pins the resolved Voice.name per (AiVoiceOption.id, languageCode) so chunks and consecutive
    // replies never alternate randomly between male and female voices from TTS HashSet order.
    private val pinnedVoiceByProfile = mutableMapOf<Pair<String, String>, String>()

    private data class VoiceSelection(
        val voice: Voice?,
        val matchedGenderDistinctly: Boolean
    )

    data class VoiceDescriptor(
        val name: String,
        val localeLanguage: String,
        val localeCountry: String,
        val quality: Int,
        val latency: Int,
        val isNetworkConnectionRequired: Boolean,
        val features: Set<String> = emptySet()
    )

    data class VoiceSelectionResult(
        val selectedVoiceName: String?,
        val matchedGenderDistinctly: Boolean
    )

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isTtsReady = true
                configureTtsAudioAttributes()
                val defaultHindi = Locale.forLanguageTag("hi-IN")
                runCatching { tts?.language = defaultHindi }
                appliedLocaleTag = defaultHindi.toLanguageTag()
                tts?.setOnUtteranceProgressListener(progressListener)
                mainHandler.post {
                    pendingSpeakAction?.invoke()
                    pendingSpeakAction = null
                }
            } else {
                Log.w(TAG, "TextToSpeech initialization returned status $status")
            }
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
        override fun onStart(utteranceId: String?) {
            val parts = utteranceId?.split("::") ?: return
            if (parts.size != 3) return
            val gen = parts[0].toLongOrNull() ?: return
            val key = parts[1]
            val startedIndex = parts[2].toIntOrNull() ?: return

            mainHandler.post {
                if (gen != activeGeneration || key != activeUtteranceKey) return@post
                if (_playbackState.value !is SpeechPlaybackState.Speaking) return@post
                activeChunkIndex = startedIndex
                _playbackState.value = SpeechPlaybackState.Speaking(
                    utteranceKey = activeUtteranceKey,
                    isPreview = activeIsPreview,
                    voiceOption = activeVoiceOption,
                    language = activeLanguage,
                    currentChunk = startedIndex,
                    totalChunks = activeChunks.size
                )
            }
        }

        override fun onDone(utteranceId: String?) {
            val parts = utteranceId?.split("::") ?: return
            if (parts.size != 3) return
            val gen = parts[0].toLongOrNull() ?: return
            val key = parts[1]
            val finishedIndex = parts[2].toIntOrNull() ?: return

            mainHandler.post {
                if (gen != activeGeneration || key != activeUtteranceKey) return@post
                if (_playbackState.value !is SpeechPlaybackState.Speaking) return@post

                if (finishedIndex >= activeChunks.lastIndex) {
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
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            val gen = utteranceId?.substringBefore("::")?.toLongOrNull()
            mainHandler.post {
                if (gen != null && gen != activeGeneration) return@post
                abandonSpeechAudioFocus()
                _playbackState.value = SpeechPlaybackState.Idle
            }
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
            Log.w(TAG, "TTS utterance error code=$errorCode for $utteranceId")
            val gen = utteranceId?.substringBefore("::")?.toLongOrNull()
            mainHandler.post {
                if (gen != null && gen != activeGeneration) return@post
                abandonSpeechAudioFocus()
                _playbackState.value = SpeechPlaybackState.Idle
            }
        }
    }

    fun previewVoice(
        voiceOption: AiVoiceOption,
        language: AppLanguage = AppLanguage.HINDI
    ) {
        val previewLanguage = if (language == AppLanguage.URDU) AppLanguage.URDU else AppLanguage.HINDI
        val sampleText = if (previewLanguage == AppLanguage.URDU) {
            voiceOption.urduSamplePreviewText()
        } else {
            voiceOption.hindiSamplePreviewText()
        }
        speakText(
            text = sampleText,
            utteranceKey = "preview_${voiceOption.id}",
            voiceOption = voiceOption,
            language = previewLanguage,
            isPreview = true
        )
    }

    fun speakMessage(
        messageId: String,
        rawText: String,
        voiceOption: AiVoiceOption,
        languageHint: AppLanguage = AppLanguage.HINDI
    ) {
        val cleanText = stripMarkdownForSpeech(rawText)
        if (cleanText.isBlank()) return
        lastMessageKey = messageId
        lastRawText = cleanText
        lastLanguageHint = languageHint
        val resolvedLang = MultilingualVoiceIntentAnalyzer.resolveStickyConversationLanguage(
            text = cleanText,
            selectedSpeechLanguage = languageHint,
            currentLockedLanguage = activeLanguage
        )
        speakText(
            text = cleanText,
            utteranceKey = messageId,
            voiceOption = voiceOption,
            language = resolvedLang,
            isPreview = false
        )
    }

    /**
     * Speaks real-time Live Camera descriptions and Google Search answers immediately
     * using the locked voice & Hindi/Urdu language profile without overwriting the last chat replay message.
     */
    fun speakLiveCameraReply(
        rawText: String,
        voiceOption: AiVoiceOption,
        languageHint: AppLanguage = AppLanguage.HINDI
    ) {
        val cleanText = stripMarkdownForSpeech(rawText)
        if (cleanText.isBlank()) return
        val resolvedLang = MultilingualVoiceIntentAnalyzer.resolveStickyConversationLanguage(
            text = cleanText,
            selectedSpeechLanguage = languageHint,
            currentLockedLanguage = activeLanguage
        )
        speakText(
            text = cleanText,
            utteranceKey = "live_cam_${System.currentTimeMillis()}",
            voiceOption = voiceOption,
            language = resolvedLang,
            isPreview = false
        )
    }

    fun replayLast(
        voiceOption: AiVoiceOption,
        languageHint: AppLanguage = lastLanguageHint
    ) {
        if (lastMessageKey.isNotBlank() && lastRawText.isNotBlank()) {
            speakMessage(
                messageId = lastMessageKey,
                rawText = lastRawText,
                voiceOption = voiceOption,
                languageHint = languageHint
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

        val lockedLang = MultilingualVoiceIntentAnalyzer.resolveStickyConversationLanguage(
            text = text,
            selectedSpeechLanguage = language,
            currentLockedLanguage = activeLanguage
        )
        val gen = ++activeGeneration
        pendingSpeakAction = null
        tts?.stop()
        activeChunks = chunks
        activeChunkIndex = 0
        activeUtteranceKey = utteranceKey
        activeIsPreview = isPreview
        activeVoiceOption = voiceOption
        activeLanguage = lockedLang

        val action = {
            if (gen == activeGeneration) {
                requestSpeechAudioFocus()
                applyVoiceProfile(voiceOption, lockedLang)
                enqueueChunksFrom(startIndex = 0, generation = gen)
            }
        }

        if (isTtsReady) {
            action()
        } else {
            pendingSpeakAction = action
            _playbackState.value = SpeechPlaybackState.Speaking(
                utteranceKey = utteranceKey,
                isPreview = isPreview,
                voiceOption = voiceOption,
                language = lockedLang,
                currentChunk = 0,
                totalChunks = chunks.size
            )
        }
    }

    private fun enqueueChunksFrom(startIndex: Int, generation: Long) {
        val engine = tts ?: return
        if (startIndex !in activeChunks.indices) {
            abandonSpeechAudioFocus()
            _playbackState.value = SpeechPlaybackState.Idle
            return
        }

        activeChunkIndex = startIndex
        _playbackState.value = SpeechPlaybackState.Speaking(
            utteranceKey = activeUtteranceKey,
            isPreview = activeIsPreview,
            voiceOption = activeVoiceOption,
            language = activeLanguage,
            currentChunk = startIndex,
            totalChunks = activeChunks.size
        )

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
        }

        for (index in startIndex until activeChunks.size) {
            val queueMode = if (index == startIndex) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val utteranceId = "$generation::${activeUtteranceKey}::$index"
            engine.speak(activeChunks[index], queueMode, params, utteranceId)
        }
    }

    /**
     * Pauses active speech immediately while preserving chunk position for Resume.
     */
    fun pause() {
        val current = _playbackState.value
        if (current is SpeechPlaybackState.Speaking) {
            activeGeneration++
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
            activeLanguage = current.language
            val gen = ++activeGeneration
            if (isTtsReady) {
                requestSpeechAudioFocus()
                applyVoiceProfile(targetVoice, current.language)
                enqueueChunksFrom(startIndex = activeChunkIndex.coerceIn(activeChunks.indices), generation = gen)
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
        activeGeneration++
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
        activeGeneration++
        pendingSpeakAction = null
        mainHandler.removeCallbacksAndMessages(null)
        tts?.stop()
        abandonSpeechAudioFocus()
        runCatching { tts?.shutdown() }
        tts = null
        isTtsReady = false
        appliedVoiceName = null
        appliedLocaleTag = null
        _playbackState.value = SpeechPlaybackState.Idle
    }

    private fun applyVoiceProfile(option: AiVoiceOption, language: AppLanguage) {
        val engine = tts ?: return
        val resolvedLocale = resolveBestLocale(engine, language)
        val selection = selectBestSystemVoice(engine, option, resolvedLocale)
        val desiredLocaleTag = resolvedLocale.toLanguageTag()

        // Avoid calling engine.language when setting a matching Voice object, and skip
        // redundant assignments so Google TTS never resets its synthesis pipeline mid-speech.
        if (selection.voice != null &&
            selection.voice.locale.language.equals(resolvedLocale.language, ignoreCase = true)
        ) {
            if (appliedVoiceName != selection.voice.name) {
                runCatching { engine.voice = selection.voice }
                appliedVoiceName = selection.voice.name
                appliedLocaleTag = desiredLocaleTag
            }
        } else if (appliedLocaleTag != desiredLocaleTag || appliedVoiceName != null) {
            runCatching { engine.language = resolvedLocale }
            appliedVoiceName = null
            appliedLocaleTag = desiredLocaleTag
        }

        val targetPitch = if (selection.matchedGenderDistinctly) {
            option.ttsPitch
        } else {
            option.fallbackNoGenderPackPitch
        }
        engine.setPitch(targetPitch.coerceIn(0.50f, 1.75f))
        engine.setSpeechRate(option.ttsSpeechRate.coerceIn(0.75f, 1.35f))
    }

    private fun resolveBestLocale(engine: TextToSpeech, language: AppLanguage): Locale {
        // Strict Hindi & Urdu lock: never fall back to English (Locale.US)
        val candidates: List<Locale> = when (language) {
            AppLanguage.URDU, AppLanguage.ARABIC -> listOf(
                Locale.forLanguageTag("ur-PK"),
                Locale("ur"),
                Locale.forLanguageTag("hi-IN"),
                Locale("hi")
            )
            AppLanguage.HINDI, AppLanguage.ENGLISH, AppLanguage.AUTO -> listOf(
                Locale.forLanguageTag("hi-IN"),
                Locale("hi")
            )
        }

        for (candidate in candidates) {
            val status = runCatching { engine.isLanguageAvailable(candidate) }
                .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (status >= TextToSpeech.LANG_AVAILABLE) {
                return candidate
            }
        }
        return Locale.forLanguageTag("hi-IN")
    }

    private fun selectBestSystemVoice(
        engine: TextToSpeech,
        option: AiVoiceOption,
        locale: Locale
    ): VoiceSelection {
        val allVoices = runCatching { engine.voices }.getOrNull().orEmpty().toList()
        if (allVoices.isEmpty()) return VoiceSelection(null, matchedGenderDistinctly = false)

        val descriptors = allVoices.map { voice ->
            VoiceDescriptor(
                name = voice.name,
                localeLanguage = voice.locale.language,
                localeCountry = voice.locale.country,
                quality = voice.quality,
                latency = voice.latency,
                isNetworkConnectionRequired = voice.isNetworkConnectionRequired,
                features = voice.features.orEmpty()
            )
        }

        val pinKey = option.id to locale.language.lowercase()
        val pinnedName = pinnedVoiceByProfile[pinKey]
        if (pinnedName != null) {
            val pinnedVoice = allVoices.firstOrNull {
                it.name == pinnedName && it.locale.language.equals(locale.language, ignoreCase = true)
            }
            if (pinnedVoice != null) {
                val matched = when (option.preferredGenderHint) {
                    VoiceGenderHint.MALE -> isLikelyMaleVoice(pinnedVoice.name, pinnedVoice.features.orEmpty())
                    VoiceGenderHint.FEMALE -> isLikelyFemaleVoice(pinnedVoice.name, pinnedVoice.features.orEmpty())
                    VoiceGenderHint.CHILD -> false
                    VoiceGenderHint.NEUTRAL -> true
                }
                return VoiceSelection(pinnedVoice, matchedGenderDistinctly = matched)
            }
        }

        val selectionResult = selectBestVoiceDescriptor(
            descriptors = descriptors,
            option = option,
            localeLanguage = locale.language,
            localeCountry = locale.country
        )
        val chosenVoice = selectionResult.selectedVoiceName?.let { chosenName ->
            allVoices.firstOrNull { it.name == chosenName }
        }
        if (chosenVoice != null) {
            pinnedVoiceByProfile[pinKey] = chosenVoice.name
        }
        return VoiceSelection(chosenVoice, matchedGenderDistinctly = selectionResult.matchedGenderDistinctly)
    }

    companion object {
        internal fun resolveTargetLocaleTag(language: AppLanguage): String {
            return when (language) {
                AppLanguage.URDU, AppLanguage.ARABIC -> "ur-PK"
                AppLanguage.HINDI, AppLanguage.ENGLISH, AppLanguage.AUTO -> "hi-IN"
            }
        }

        internal fun selectBestVoiceDescriptor(
            descriptors: List<VoiceDescriptor>,
            option: AiVoiceOption,
            localeLanguage: String,
            localeCountry: String = ""
        ): VoiceSelectionResult {
            val matchingLocale = descriptors.filter {
                it.localeLanguage.equals(localeLanguage, ignoreCase = true)
            }
            if (matchingLocale.isEmpty()) {
                return VoiceSelectionResult(selectedVoiceName = null, matchedGenderDistinctly = false)
            }

            val offlineMatchingLocale = matchingLocale.filter { !it.isNetworkConnectionRequired }
            val pool = if (offlineMatchingLocale.isNotEmpty()) offlineMatchingLocale else matchingLocale

            // Deterministic ordering prevents Android Set<Voice> hash randomness from flipping voices
            val deterministicPool = pool.sortedWith(
                compareByDescending<VoiceDescriptor> { it.quality }
                    .thenBy { it.latency }
                    .thenBy { it.name }
            )

            return when (option.preferredGenderHint) {
                VoiceGenderHint.MALE -> {
                    val maleVoice = deterministicPool.firstOrNull {
                        isLikelyMaleVoice(it.name, it.features)
                    }
                    if (maleVoice != null) {
                        VoiceSelectionResult(maleVoice.name, matchedGenderDistinctly = true)
                    } else {
                        val nonFemaleFallback = deterministicPool.firstOrNull {
                            !isLikelyFemaleVoice(it.name, it.features)
                        } ?: deterministicPool.lastOrNull()
                        VoiceSelectionResult(nonFemaleFallback?.name, matchedGenderDistinctly = false)
                    }
                }
                VoiceGenderHint.FEMALE -> {
                    val femaleVoice = deterministicPool.firstOrNull {
                        isLikelyFemaleVoice(it.name, it.features)
                    }
                    if (femaleVoice != null) {
                        VoiceSelectionResult(femaleVoice.name, matchedGenderDistinctly = true)
                    } else {
                        val nonMaleFallback = deterministicPool.firstOrNull {
                            !isLikelyMaleVoice(it.name, it.features)
                        } ?: deterministicPool.firstOrNull()
                        VoiceSelectionResult(nonMaleFallback?.name, matchedGenderDistinctly = false)
                    }
                }
                VoiceGenderHint.CHILD -> {
                    val brightBase = deterministicPool.firstOrNull {
                        isLikelyFemaleVoice(it.name, it.features)
                    } ?: deterministicPool.firstOrNull {
                        !isLikelyMaleVoice(it.name, it.features)
                    } ?: deterministicPool.firstOrNull()
                    VoiceSelectionResult(brightBase?.name, matchedGenderDistinctly = false)
                }
                VoiceGenderHint.NEUTRAL -> {
                    val countryPool = if (localeCountry.isNotBlank()) {
                        deterministicPool.filter {
                            it.localeCountry.equals(localeCountry, ignoreCase = true)
                        }.ifEmpty { deterministicPool }
                    } else {
                        deterministicPool
                    }
                    val chosen = countryPool.firstOrNull()
                    VoiceSelectionResult(chosen?.name, matchedGenderDistinctly = chosen != null)
                }
            }
        }

        internal fun isLikelyMaleVoice(rawName: String, features: Set<String> = emptySet()): Boolean {
            val n = rawName.lowercase()
            val featureText = features.joinToString(" ").lowercase()
            if (isExplicitFemaleToken(n, featureText)) return false
            return isExplicitMaleToken(n, featureText) || n.contains("male")
        }

        internal fun isLikelyFemaleVoice(rawName: String, features: Set<String> = emptySet()): Boolean {
            val n = rawName.lowercase()
            val featureText = features.joinToString(" ").lowercase()
            if (isExplicitMaleToken(n, featureText)) return false
            return isExplicitFemaleToken(n, featureText)
        }

        private fun isExplicitMaleToken(n: String, featureText: String): Boolean {
            if (featureText.contains("male") && !featureText.contains("female")) return true
            if (n.contains("female")) return false
            val maleTokens = listOf(
                "#male", "-male", "_male", "male_", "male-", "-m-", "_m_",
                // Google TTS Male voices (en-US, en-GB, en-AU, en-IN, hi-IN, ur-PK, ar-XA)
                "-iom-", "-iol-", "-tpd-", "-rjs-", "-dma-",
                "-hid-", "-hie-",
                "-enc-", "-end-", "-gbb-", "-gbd-", "-aub-", "-aud-", "-urd-", "-ard-",
                // Named Android / Samsung / OEM male voices
                "prabhat", "madhur", "rishi", "david", "mark", "george", "daniel"
            )
            return maleTokens.any { n.contains(it) }
        }

        private fun isExplicitFemaleToken(n: String, featureText: String): Boolean {
            if (featureText.contains("female")) return true
            val femaleTokens = listOf(
                "female", "#female", "-female", "_female", "female_", "female-", "-f-", "_f_",
                // Google TTS Female voices (en-US, en-GB, en-AU, en-IN, hi-IN, ur-PK, ar-XA)
                "-sfg-", "-iob-", "-iof-", "-iog-", "-tpf-", "-tpc-", "-slp-",
                "-hia-", "-hic-", "-cfn-",
                "-ena-", "-enb-", "-ene-", "-gba-", "-gbc-", "-aua-", "-auc-", "-ura-", "-ara-",
                // Named Android / Samsung / OEM female voices
                "swara", "heera", "kalpana", "lekha", "neerja", "samantha", "karen"
            )
            return femaleTokens.any { n.contains(it) }
        }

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
                if (buffer.isNotEmpty() && buffer.length + sentence.length > 420) {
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
