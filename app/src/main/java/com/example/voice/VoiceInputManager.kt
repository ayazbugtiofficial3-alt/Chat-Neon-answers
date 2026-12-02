package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.ai.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "VoiceInputManager"

sealed interface VoiceCaptureState {
    data object Idle : VoiceCaptureState
    data class Listening(
        val language: AppLanguage,
        val partialText: String = "",
        val rmsLevel: Float = 0f
    ) : VoiceCaptureState

    data class Error(
        val message: String,
        val language: AppLanguage
    ) : VoiceCaptureState
}

/**
 * Manages real-time device microphone speech recognition using Android's SpeechRecognizer.
 * Strictly active ONLY while the user holds/triggers a recording session; immediately stops
 * and destroys the recognizer upon completion, stop, cancel, or teardown (no background listening).
 */
class VoiceInputManager(context: Context) {

    private val appContext = context.applicationContext
    private var speechRecognizer: SpeechRecognizer? = null

    private val _captureState = MutableStateFlow<VoiceCaptureState>(VoiceCaptureState.Idle)
    val captureState: StateFlow<VoiceCaptureState> = _captureState.asStateFlow()

    private var currentLanguage: AppLanguage = AppLanguage.AUTO
    private var onRecognizedTextCallback: ((String, Boolean) -> Unit)? = null

    fun isSpeechRecognitionAvailable(): Boolean {
        return runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)
    }

    fun startListening(
        language: AppLanguage,
        onTextUpdate: (text: String, isFinal: Boolean) -> Unit
    ) {
        stopAndReleaseInternal()
        currentLanguage = language
        onRecognizedTextCallback = onTextUpdate

        if (!isSpeechRecognitionAvailable()) {
            _captureState.value = VoiceCaptureState.Error(
                message = "On-device speech recognizer unavailable. Try the system voice prompt or check Google Speech services.",
                language = language
            )
            return
        }

        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _captureState.value = VoiceCaptureState.Listening(
                        language = currentLanguage,
                        partialText = "",
                        rmsLevel = 0.1f
                    )
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val current = _captureState.value
                    if (current is VoiceCaptureState.Listening) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                        _captureState.value = current.copy(rmsLevel = normalized)
                    }
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    // Wait for final results, then release automatically
                }

                override fun onError(error: Int) {
                    val friendly = mapSpeechError(error)
                    Log.w(TAG, "SpeechRecognizer error=$error ($friendly)")
                    stopAndReleaseInternal()
                    _captureState.value = VoiceCaptureState.Error(
                        message = friendly,
                        language = currentLanguage
                    )
                }

                override fun onResults(results: Bundle?) {
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()

                    if (spoken.isNotEmpty()) {
                        onRecognizedTextCallback?.invoke(spoken, true)
                        stopAndReleaseInternal()
                        _captureState.value = VoiceCaptureState.Idle
                    } else {
                        stopAndReleaseInternal()
                        _captureState.value = VoiceCaptureState.Error(
                            message = "Didn't catch that. Tap Retry and speak clearly.",
                            language = currentLanguage
                        )
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()

                    if (partial.isNotEmpty()) {
                        val current = _captureState.value
                        if (current is VoiceCaptureState.Listening) {
                            _captureState.value = current.copy(partialText = partial)
                        }
                        onRecognizedTextCallback?.invoke(partial, false)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                val bcp47 = language.bcp47Tag
                if (!bcp47.isNullOrBlank()) {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, bcp47)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, bcp47)
                }
            }

            _captureState.value = VoiceCaptureState.Listening(
                language = language,
                partialText = "",
                rmsLevel = 0.1f
            )
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            stopAndReleaseInternal()
            _captureState.value = VoiceCaptureState.Error(
                message = "Unable to start microphone voice input: ${e.localizedMessage ?: "error"}",
                language = language
            )
        }
    }

    /**
     * Stops active microphone capture cleanly while allowing the final buffer or partial text to remain editable.
     */
    fun stopListening() {
        val current = _captureState.value
        if (current is VoiceCaptureState.Listening && current.partialText.isNotBlank()) {
            onRecognizedTextCallback?.invoke(current.partialText, true)
        }
        runCatching { speechRecognizer?.stopListening() }
        stopAndReleaseInternal()
        _captureState.value = VoiceCaptureState.Idle
    }

    /**
     * Cancels active microphone capture and immediately releases hardware resources.
     */
    fun cancel() {
        runCatching { speechRecognizer?.cancel() }
        stopAndReleaseInternal()
        _captureState.value = VoiceCaptureState.Idle
    }

    fun clearError() {
        if (_captureState.value is VoiceCaptureState.Error) {
            _captureState.value = VoiceCaptureState.Idle
        }
    }

    private fun stopAndReleaseInternal() {
        val rec = speechRecognizer
        speechRecognizer = null
        if (rec != null) {
            runCatching { rec.cancel() }
            runCatching { rec.destroy() }
        }
        onRecognizedTextCallback = null
    }

    fun shutdown() {
        cancel()
    }

    private fun mapSpeechError(error: Int): String {
        return when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error. Please check mic access and retry."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required to listen."
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network connection needed for speech recognition."
            SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Tap Retry and speak clearly."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No voice detected. Tap Retry when ready to speak."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Please try again."
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Selected speech language isn't downloaded yet; try Auto or English."
            else -> "Could not recognize voice input. Please try again."
        }
    }
}
