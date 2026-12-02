package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import com.example.config.CreatorIdentityConfig
import com.example.data.ApiKeyPreferencesStore
import com.example.model.AiVoiceOption
import com.example.model.AttachmentType
import com.example.model.ChatMessage
import com.example.model.PendingAttachment
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val TAG = "GeminiAiService"

private const val PRIMARY_TEXT_MODEL = "gemini-3.8-flash"
private const val FALLBACK_TEXT_MODEL = "gemini-3.5-flash-lite"
private const val PRO_TEXT_MODEL = "gemini-4-argon"

private const val PRIMARY_IMAGE_MODEL = "gemini-nano-banana-2.1"
private const val FALLBACK_IMAGE_MODEL = "gemini-3.1-flash-lite-image"
private const val PRO_IMAGE_MODEL = "gemini-3-pro-image"

private val REST_TEXT_MODELS = listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.0-flash")
private val REST_IMAGE_MODELS = listOf(
    "gemini-2.5-flash-image",
    "gemini-2.0-flash-preview-image-generation",
    "gemini-2.0-flash-exp-image-generation",
    "gemini-2.5-flash-image-preview"
)
private const val REST_IMAGEN_MODEL = "imagen-3.0-generate-002"

data class NamedGenerativeModel(
    val modelId: String,
    val displayName: String,
    val model: GenerativeModel
)

data class GeneratedImageResult(
    val bitmap: Bitmap,
    val fallbackNotice: String? = null
)

data class VideoStoryboardResult(
    val storyboardText: String,
    val keyframeBitmap: Bitmap? = null,
    val keyframeErrorNote: String? = null
)

class GeminiAiService(
    private val context: Context,
    private val apiKeyStore: ApiKeyPreferencesStore = ApiKeyPreferencesStore(context)
) {

    private val restClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(65, TimeUnit.SECONDS)
            .writeTimeout(35, TimeUnit.SECONDS)
            .build()
    }

    fun hasSavedGeminiApiKey(): Boolean = apiKeyStore.loadSync().hasValidGeminiKey

    private fun buildTextModelsForVoice(
        voiceOption: AiVoiceOption,
        targetLanguage: AppLanguage = AppLanguage.AUTO
    ): List<NamedGenerativeModel> {
        val instruction = content {
            text(
                CreatorIdentityConfig.buildSystemInstructionBlock(
                    voiceStylePrompt = voiceOption.stylePrompt,
                    targetLanguageInstruction = targetLanguage.instructionName
                )
            )
        }
        return listOf(
            NamedGenerativeModel(
                modelId = PRIMARY_TEXT_MODEL,
                displayName = "Gemini 3.8 Flash",
                model = Firebase.ai.generativeModel(
                    modelName = PRIMARY_TEXT_MODEL,
                    systemInstruction = instruction
                )
            ),
            NamedGenerativeModel(
                modelId = FALLBACK_TEXT_MODEL,
                displayName = "Gemini 3.5 Flash-Lite",
                model = Firebase.ai.generativeModel(
                    modelName = FALLBACK_TEXT_MODEL,
                    systemInstruction = instruction
                )
            ),
            NamedGenerativeModel(
                modelId = PRO_TEXT_MODEL,
                displayName = "Gemini 4 Argon",
                model = Firebase.ai.generativeModel(
                    modelName = PRO_TEXT_MODEL,
                    systemInstruction = instruction
                )
            )
        )
    }

    /**
     * Classifies natural spoken commands (English, Hindi, Urdu, Arabic) using fast local rules
     * reinforced by Gemini semantic JSON classification to detect image/video creation requests
     * and translate non-English visual prompts into vivid English prompts.
     */
    suspend fun analyzeVoiceIntent(
        text: String,
        selectedLanguage: AppLanguage = AppLanguage.AUTO
    ): VoiceIntentResult = withContext(Dispatchers.IO) {
        val fastResult = MultilingualVoiceIntentAnalyzer.analyzeFast(text, selectedLanguage)
        if (!MultilingualVoiceIntentAnalyzer.mightBeImplicitImageCommand(text) &&
            fastResult.intent != VoiceIntentType.IMAGE_GENERATION &&
            fastResult.intent != VoiceIntentType.VIDEO_GENERATION
        ) {
            return@withContext fastResult
        }

        try {
            val classifierConfig = generationConfig {
                responseMimeType = "application/json"
            }
            val classifierModels = listOf(
                NamedGenerativeModel(
                    modelId = PRIMARY_TEXT_MODEL,
                    displayName = "Gemini 3.8 Flash",
                    model = Firebase.ai.generativeModel(PRIMARY_TEXT_MODEL, generationConfig = classifierConfig)
                ),
                NamedGenerativeModel(
                    modelId = FALLBACK_TEXT_MODEL,
                    displayName = "Gemini 3.5 Flash-Lite",
                    model = Firebase.ai.generativeModel(FALLBACK_TEXT_MODEL, generationConfig = classifierConfig)
                )
            )
            val prompt = """
                Classify the user's spoken/written request across English, Hindi, Urdu, or Arabic.
                Return ONLY valid JSON with keys:
                - "intent": one of "IMAGE_GENERATION", "VIDEO_GENERATION", "GREETING", "QUESTION_OR_EDUCATION"
                - "language": one of "en", "hi", "ur", "ar"
                - "english_image_prompt": if intent is "IMAGE_GENERATION" or "VIDEO_GENERATION", a detailed visual English prompt; otherwise "".
                Rule:
                - If asking to create/generate/make a video, clip, animation, or reel -> "VIDEO_GENERATION".
                - If asking to create/draw/generate/make/show a photo, picture, drawing, artwork, or visual scene -> "IMAGE_GENERATION".
                - If asking an educational question *about* photography/video/images -> "QUESTION_OR_EDUCATION".
                User message: "$text"
            """.trimIndent()

            val response = AiErrorHandler.executeWithRetryAndFallback(
                models = classifierModels,
                modelLabel = { it.displayName },
                config = AiErrorHandler.RetryConfig(
                    maxAttemptsPerModel = 1,
                    operationLabel = "intent check"
                )
            ) { named ->
                withTimeout(12_000L) { named.model.generateContent(prompt) }
            }

            val rawJson = response.text.orEmpty().trim()
            val obj = JSONObject(rawJson)
            val intentStr = obj.optString("intent", "")
            val langStr = obj.optString("language", "")
            val engPrompt = obj.optString("english_image_prompt", "").trim()

            val resolvedLang = when (langStr.lowercase()) {
                "hi" -> AppLanguage.HINDI
                "ur" -> AppLanguage.URDU
                "ar" -> AppLanguage.ARABIC
                "en" -> AppLanguage.ENGLISH
                else -> fastResult.detectedLanguage
            }

            val resolvedIntent = when (intentStr.uppercase()) {
                "VIDEO_GENERATION" -> VoiceIntentType.VIDEO_GENERATION
                "IMAGE_GENERATION" -> VoiceIntentType.IMAGE_GENERATION
                "GREETING" -> VoiceIntentType.GREETING
                else -> if (fastResult.intent == VoiceIntentType.IMAGE_GENERATION ||
                    fastResult.intent == VoiceIntentType.VIDEO_GENERATION
                ) {
                    fastResult.intent
                } else {
                    VoiceIntentType.QUESTION_OR_EDUCATION
                }
            }

            VoiceIntentResult(
                intent = resolvedIntent,
                detectedLanguage = if (selectedLanguage != AppLanguage.AUTO) selectedLanguage else resolvedLang,
                imagePrompt = if (resolvedIntent == VoiceIntentType.IMAGE_GENERATION ||
                    resolvedIntent == VoiceIntentType.VIDEO_GENERATION
                ) {
                    engPrompt.ifBlank { text }
                } else {
                    ""
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Semantic intent fallback to deterministic analyzer: ${e.message}")
            fastResult
        }
    }

    // Primary image model (gemini-nano-banana-2.1)
    private val primaryImageGenModel: GenerativeModel by lazy {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
        }
        Firebase.ai.generativeModel(
            modelName = PRIMARY_IMAGE_MODEL,
            generationConfig = config
        )
    }

    // Fast lite fallback image model (gemini-3.1-flash-lite-image)
    private val fallbackLiteImageGenModel: GenerativeModel by lazy {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
        }
        Firebase.ai.generativeModel(
            modelName = FALLBACK_IMAGE_MODEL,
            generationConfig = config
        )
    }

    // Pro quality fallback image model (gemini-3-pro-image)
    private val fallbackProImageGenModel: GenerativeModel by lazy {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
        }
        Firebase.ai.generativeModel(
            modelName = PRO_IMAGE_MODEL,
            generationConfig = config
        )
    }

    // Mixed-modality fallback on Nano Banana 2.1 when IMAGE-only modality omits candidates
    private val mixedModalityImageModel: GenerativeModel by lazy {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE, ResponseModality.TEXT)
        }
        Firebase.ai.generativeModel(
            modelName = PRIMARY_IMAGE_MODEL,
            generationConfig = config
        )
    }

    private val imageGenModels: List<NamedGenerativeModel> by lazy {
        listOf(
            NamedGenerativeModel(PRIMARY_IMAGE_MODEL, "Nano Banana 2.1", primaryImageGenModel),
            NamedGenerativeModel(FALLBACK_IMAGE_MODEL, "Nano Banana 2 Lite", fallbackLiteImageGenModel),
            NamedGenerativeModel(PRO_IMAGE_MODEL, "Nano Banana Pro", fallbackProImageGenModel),
            NamedGenerativeModel(PRIMARY_IMAGE_MODEL, "Nano Banana 2.1 Studio", mixedModalityImageModel)
        )
    }

    /**
     * Streams conversation response (including photo, video, and audio understanding) from Gemini
     * with multi-turn history, exponential backoff retry, and 3-model fallback.
     */
    fun streamChatResponse(
        prompt: String,
        history: List<ChatMessage>,
        attachmentBitmap: Bitmap?,
        enableSearchGrounding: Boolean,
        voiceOption: AiVoiceOption = AiVoiceOption.DEFAULT_VOICE,
        targetLanguage: AppLanguage = AppLanguage.AUTO,
        inlineMediaBytes: ByteArray? = null,
        inlineMediaMimeType: String? = null,
        onStatusUpdate: ((String) -> Unit)? = null
    ): Flow<String> = flow {
        val resolvedLang = MultilingualVoiceIntentAnalyzer.detectLanguage(prompt, targetLanguage)
        val textChatModels = buildTextModelsForVoice(voiceOption, resolvedLang)
        val historyContents = mutableListOf<Content>()

        // Take last 10 messages for context window
        val recentHistory = history.takeLast(10)
        for (msg in recentHistory) {
            val role = if (msg.sender == ChatMessage.SENDER_USER) "user" else "model"
            if (msg.text.isNotBlank()) {
                historyContents.add(content(role) { text(msg.text) })
            }
        }

        val augmentedPrompt = if (enableSearchGrounding) {
            "$prompt\n\n[Instruction: If this query references recent events, facts, or real-time topics, provide up-to-date information and cite key web sources or references where possible.]"
        } else {
            prompt
        }

        val currentInput = content("user") {
            if (attachmentBitmap != null) {
                image(attachmentBitmap)
            }
            if (inlineMediaBytes != null && !inlineMediaMimeType.isNullOrBlank()) {
                inlineData(inlineMediaBytes, inlineMediaMimeType)
            }
            text(augmentedPrompt)
        }

        val isVideoUpload = inlineMediaMimeType?.startsWith("video/", ignoreCase = true) == true
        val isAudioUpload = inlineMediaMimeType?.startsWith("audio/", ignoreCase = true) == true
        val taskLabel = when {
            isVideoUpload -> "video analysis"
            isAudioUpload -> "audio analysis"
            attachmentBitmap != null -> "photo analysis"
            else -> "response"
        }

        val retryConfig = AiErrorHandler.RetryConfig(
            maxAttemptsPerModel = 3,
            initialDelayMs = 1_200L,
            maxDelayMs = 7_500L,
            operationLabel = taskLabel
        )

        var lastError: Throwable? = null
        var succeeded = false

        val savedKeyFirst = apiKeyStore.loadSync().geminiApiKey
        if (ApiKeyPreferencesStore.isLikelyValidGeminiKey(savedKeyFirst)) {
            onStatusUpdate?.invoke("Using your saved Gemini API key for $taskLabel...")
            val restResult = generateTextViaSavedKey(
                apiKey = savedKeyFirst,
                systemInstructionText = CreatorIdentityConfig.buildSystemInstructionBlock(
                    voiceStylePrompt = voiceOption.stylePrompt,
                    targetLanguageInstruction = resolvedLang.instructionName
                ),
                prompt = augmentedPrompt,
                history = recentHistory,
                attachmentBitmap = attachmentBitmap,
                inlineMediaBytes = inlineMediaBytes,
                inlineMediaMimeType = inlineMediaMimeType
            )
            val restText = restResult.getOrNull()
            if (!restText.isNullOrBlank()) {
                onStatusUpdate?.invoke("")
                emit(restText)
                return@flow
            }
            val restErr = restResult.exceptionOrNull()
            if (restErr is FriendlyAiException) {
                throw restErr
            }
            lastError = restErr
        }

        try {
            modelLoop@ for ((modelIndex, namedModel) in textChatModels.withIndex()) {
                for (attempt in 0 until retryConfig.maxAttemptsPerModel) {
                    var emittedAnyChunk = false
                    try {
                        if (attempt == 0) {
                            val verb = when {
                                isVideoUpload -> "Analyzing video"
                                isAudioUpload -> "Analyzing audio"
                                attachmentBitmap != null -> "Analyzing image"
                                else -> if (modelIndex == 0) "Thinking" else "Continuing"
                            }
                            onStatusUpdate?.invoke("$verb with ${namedModel.displayName}...")
                        }

                        withTimeout(60_000L) {
                            val useHistory = !(inlineMediaBytes != null && modelIndex > 0)
                            val streamFlow = if (useHistory && historyContents.isNotEmpty()) {
                                namedModel.model.startChat(history = historyContents).sendMessageStream(currentInput)
                            } else {
                                namedModel.model.generateContentStream(currentInput)
                            }
                            streamFlow.collect { chunk: GenerateContentResponse ->
                                val text = chunk.text
                                if (!text.isNullOrEmpty()) {
                                    if (!emittedAnyChunk) {
                                        emittedAnyChunk = true
                                        onStatusUpdate?.invoke("")
                                    }
                                    emit(text)
                                }
                            }
                        }

                        if (emittedAnyChunk) {
                            succeeded = true
                            break@modelLoop
                        } else {
                            throw EmptyAiResultException("Model ${namedModel.displayName} returned an empty response.")
                        }
                    } catch (e: TimeoutCancellationException) {
                        lastError = e
                        Log.w(TAG, "Stream timeout on ${namedModel.modelId} (attempt ${attempt + 1})", e)
                        if (emittedAnyChunk) {
                            throw FriendlyAiException(AiErrorHandler.toUserFriendlyMessage(e), e)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastError = e
                        Log.w(TAG, "Stream error on ${namedModel.modelId} (attempt ${attempt + 1}): ${e.message}", e)
                        if (emittedAnyChunk) {
                            throw FriendlyAiException(AiErrorHandler.toUserFriendlyMessage(e), e)
                        }
                        if (!AiErrorHandler.isTransientOrHighDemand(e)) {
                            break@modelLoop
                        }
                    }

                    val canRetrySame = AiErrorHandler.shouldRetrySameModel(lastError!!)
                    val canFallback = AiErrorHandler.shouldTryFallbackModel(lastError!!)
                    val hasMoreAttemptsOnCurrent = canRetrySame && (attempt + 1 < retryConfig.maxAttemptsPerModel)
                    val hasFallbackModel = canFallback && (modelIndex + 1 < textChatModels.size)

                    if (hasMoreAttemptsOnCurrent) {
                        val delayMs = AiErrorHandler.computeBackoffDelayMs(attempt, retryConfig)
                        val delaySec = ((delayMs + 500L) / 1000L).coerceAtLeast(1L)
                        onStatusUpdate?.invoke(
                            "${namedModel.displayName} busy — retrying $taskLabel automatically in ${delaySec}s (${attempt + 2}/${retryConfig.maxAttemptsPerModel})..."
                        )
                        delay(delayMs)
                    } else if (hasFallbackModel) {
                        val nextDisplay = textChatModels[modelIndex + 1].displayName
                        onStatusUpdate?.invoke(
                            "Switching to backup model $nextDisplay for $taskLabel..."
                        )
                        delay(500L)
                        break
                    } else {
                        break
                    }
                }
            }
        } catch (e: FriendlyAiException) {
            throw e
        }

        if (!succeeded) {
            val finalError = lastError ?: IllegalStateException("Unable to generate $taskLabel.")
            if (finalError is FriendlyAiException) throw finalError
            throw FriendlyAiException(
                AiErrorHandler.toUserFriendlyMessage(finalError, hasSavedGeminiKey = hasSavedGeminiApiKey()),
                finalError
            )
        }
    }

    /**
     * Generates an image using native Gemini image models first, and automatically falls back
     * across backup models and a non-Blaze standard Gemini visual concept path if media models
     * require a Firebase Blaze billing plan on the connected project.
     */
    suspend fun generateImage(
        prompt: String,
        onStatusUpdate: ((String) -> Unit)? = null,
        targetWidth: Int = 1024,
        targetHeight: Int = 1024
    ): Result<GeneratedImageResult> = withContext(Dispatchers.IO) {
        val savedKey = apiKeyStore.loadSync().geminiApiKey
        val hasSavedKey = ApiKeyPreferencesStore.isLikelyValidGeminiKey(savedKey)
        var savedKeyFailure: Throwable? = null

        if (hasSavedKey) {
            onStatusUpdate?.invoke("Generating image using your added Gemini API key...")
            val restResult = generateImageViaSavedKey(
                apiKey = savedKey,
                prompt = prompt,
                inputBitmap = null,
                onStatusUpdate = onStatusUpdate
            )
            if (restResult.isSuccess) {
                return@withContext Result.success(
                    GeneratedImageResult(bitmap = restResult.getOrThrow(), fallbackNotice = null)
                )
            }
            val restErr = restResult.exceptionOrNull()!!
            if (restErr is FriendlyAiException) {
                return@withContext Result.failure(restErr)
            }
            savedKeyFailure = restErr
        }

        val firebaseFailure: Throwable? = try {
            val bitmap = AiErrorHandler.executeWithRetryAndFallback(
                models = imageGenModels,
                modelLabel = { it.displayName },
                config = AiErrorHandler.RetryConfig(
                    maxAttemptsPerModel = 2,
                    initialDelayMs = 1_200L,
                    maxDelayMs = 6_000L,
                    operationLabel = "image"
                ),
                onStatusUpdate = onStatusUpdate
            ) { named ->
                val response = withTimeout(55_000L) {
                    named.model.generateContent(prompt)
                }
                extractBitmapOrThrow(response, named.displayName)
            }
            return@withContext Result.success(GeneratedImageResult(bitmap = bitmap, fallbackNotice = null))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Firebase image generation failed: ${e.message}", e)
            e
        }

        val combinedError = firebaseFailure ?: savedKeyFailure ?: IllegalStateException("Image generation failed.")
        val safetyBlocked = (combinedError as? EmptyAiResultException)?.isSafetyBlocked == true
        if (hasSavedKey && !safetyBlocked &&
            (AiErrorHandler.isBillingOrQuotaRestricted(combinedError) ||
                savedKeyFailure?.let { AiErrorHandler.isBillingOrQuotaRestricted(it) } == true)
        ) {
            onStatusUpdate?.invoke("Media model needs Blaze billing — using standard Gemini fallback...")
            val conceptResult = generateConceptArtworkViaSavedKey(
                apiKey = savedKey,
                prompt = prompt,
                width = targetWidth,
                height = targetHeight,
                inputBitmap = null
            )
            if (conceptResult.isSuccess) {
                val billingMentioned = AiErrorHandler.isBillingOrBlazeError(combinedError) ||
                    (savedKeyFailure?.let { AiErrorHandler.isBillingOrBlazeError(it) } == true)
                val notice = if (billingMentioned) {
                    "Native photorealistic image models require an active Firebase Blaze billing plan on the connected project, so Neon Chat generated this visual preview using your added Gemini API key on an available non-Blaze model."
                } else {
                    "Native image rendering models were unavailable on this tier, so Neon Chat generated this visual preview using your added Gemini API key on an available standard model."
                }
                return@withContext Result.success(
                    GeneratedImageResult(
                        bitmap = conceptResult.getOrThrow(),
                        fallbackNotice = notice
                    )
                )
            }
        }

        val err = savedKeyFailure ?: combinedError
        Result.failure(
            if (err is FriendlyAiException) err
            else FriendlyAiException(AiErrorHandler.toUserFriendlyMessage(err, hasSavedGeminiKey = hasSavedKey), err)
        )
    }

    /**
     * Edits or transforms an existing image using Gemini models with retry and fallback,
     * including non-Blaze standard Gemini visual concept fallback when billing-restricted.
     */
    suspend fun editImage(
        inputBitmap: Bitmap,
        editInstruction: String,
        onStatusUpdate: ((String) -> Unit)? = null,
        targetWidth: Int = 1024,
        targetHeight: Int = 1024
    ): Result<GeneratedImageResult> = withContext(Dispatchers.IO) {
        val savedKey = apiKeyStore.loadSync().geminiApiKey
        val hasSavedKey = ApiKeyPreferencesStore.isLikelyValidGeminiKey(savedKey)
        var savedKeyFailure: Throwable? = null

        if (hasSavedKey) {
            onStatusUpdate?.invoke("Editing image using your added Gemini API key...")
            val restResult = generateImageViaSavedKey(
                apiKey = savedKey,
                prompt = editInstruction,
                inputBitmap = inputBitmap,
                onStatusUpdate = onStatusUpdate
            )
            if (restResult.isSuccess) {
                return@withContext Result.success(
                    GeneratedImageResult(bitmap = restResult.getOrThrow(), fallbackNotice = null)
                )
            }
            val restErr = restResult.exceptionOrNull()!!
            if (restErr is FriendlyAiException) {
                return@withContext Result.failure(restErr)
            }
            savedKeyFailure = restErr
        }

        val firebaseFailure: Throwable? = try {
            val bitmap = AiErrorHandler.executeWithRetryAndFallback(
                models = imageGenModels,
                modelLabel = { it.displayName },
                config = AiErrorHandler.RetryConfig(
                    maxAttemptsPerModel = 2,
                    initialDelayMs = 1_200L,
                    maxDelayMs = 6_000L,
                    operationLabel = "edited image"
                ),
                onStatusUpdate = onStatusUpdate
            ) { named ->
                val response = withTimeout(55_000L) {
                    named.model.generateContent(
                        content {
                            image(inputBitmap)
                            text(editInstruction)
                        }
                    )
                }
                extractBitmapOrThrow(response, named.displayName)
            }
            return@withContext Result.success(GeneratedImageResult(bitmap = bitmap, fallbackNotice = null))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Firebase image edit failed: ${e.message}", e)
            e
        }

        val combinedError = firebaseFailure ?: savedKeyFailure ?: IllegalStateException("Image edit failed.")
        val safetyBlocked = (combinedError as? EmptyAiResultException)?.isSafetyBlocked == true
        if (hasSavedKey && !safetyBlocked &&
            (AiErrorHandler.isBillingOrQuotaRestricted(combinedError) ||
                savedKeyFailure?.let { AiErrorHandler.isBillingOrQuotaRestricted(it) } == true)
        ) {
            onStatusUpdate?.invoke("Media model needs Blaze billing — using standard Gemini fallback...")
            val conceptResult = generateConceptArtworkViaSavedKey(
                apiKey = savedKey,
                prompt = editInstruction,
                width = targetWidth,
                height = targetHeight,
                inputBitmap = inputBitmap
            )
            if (conceptResult.isSuccess) {
                return@withContext Result.success(
                    GeneratedImageResult(
                        bitmap = conceptResult.getOrThrow(),
                        fallbackNotice = "Native photorealistic image editing requires an active Firebase Blaze billing plan on the connected project, so Neon Chat generated this visual preview using your added Gemini API key on an available non-Blaze model."
                    )
                )
            }
        }

        val err = savedKeyFailure ?: combinedError
        Result.failure(
            if (err is FriendlyAiException) err
            else FriendlyAiException(AiErrorHandler.toUserFriendlyMessage(err, hasSavedGeminiKey = hasSavedKey), err)
        )
    }

    /**
     * Handles explicit text-to-video creation requests cleanly using Gemini models:
     * generates a detailed shot-by-shot video storyboard + visual keyframe preview image
     * with automatic retry and fallback (including non-Blaze models via added Gemini API key).
     */
    suspend fun generateVideoStoryboardPlan(
        prompt: String,
        targetLanguage: AppLanguage = AppLanguage.AUTO,
        voiceOption: AiVoiceOption = AiVoiceOption.DEFAULT_VOICE,
        attachmentBitmap: Bitmap? = null,
        onStatusUpdate: ((String) -> Unit)? = null
    ): Result<VideoStoryboardResult> = withContext(Dispatchers.IO) {
        val savedKey = apiKeyStore.loadSync().geminiApiKey
        val hasSavedKey = ApiKeyPreferencesStore.isLikelyValidGeminiKey(savedKey)
        try {
            val resolvedLang = MultilingualVoiceIntentAnalyzer.detectLanguage(prompt, targetLanguage)
            val textModels = buildTextModelsForVoice(voiceOption, resolvedLang)
            val storyboardPrompt = """
                The user requested to create a video for: "$prompt"
                Respond clearly in ${resolvedLang.instructionName}.
                Begin with one helpful line noting that direct MP4 video rendering is not supported natively in mobile AI Logic yet, so you have created a complete scene-by-scene AI Video Production Storyboard (shots, camera motion, lighting, duration, audio/narration cues) plus a cinematic opening keyframe preview below.
                Format clearly with numbered Scenes (0s-3s, 3s-6s, 6s-10s, etc.).
            """.trimIndent()

            val requestContent = content("user") {
                if (attachmentBitmap != null) {
                    image(attachmentBitmap)
                }
                text(storyboardPrompt)
            }

            var storyboardText: String? = null
            var storyboardError: Throwable? = null
            if (hasSavedKey) {
                onStatusUpdate?.invoke("Creating video storyboard with your added Gemini API key...")
                val restStoryboard = generateTextViaSavedKey(
                    apiKey = savedKey,
                    systemInstructionText = CreatorIdentityConfig.buildSystemInstructionBlock(
                        voiceStylePrompt = voiceOption.stylePrompt,
                        targetLanguageInstruction = resolvedLang.instructionName
                    ),
                    prompt = storyboardPrompt,
                    history = emptyList(),
                    attachmentBitmap = attachmentBitmap,
                    inlineMediaBytes = null,
                    inlineMediaMimeType = null
                )
                restStoryboard.onSuccess { storyboardText = it }
                    .onFailure { err ->
                        if (err is FriendlyAiException) throw err
                        storyboardError = err
                    }
            }

            if (storyboardText == null) {
                try {
                    val response = AiErrorHandler.executeWithRetryAndFallback(
                        models = textModels,
                        modelLabel = { it.displayName },
                        config = AiErrorHandler.RetryConfig(
                            maxAttemptsPerModel = 2,
                            initialDelayMs = 1_200L,
                            maxDelayMs = 6_000L,
                            operationLabel = "video storyboard"
                        ),
                        onStatusUpdate = onStatusUpdate
                    ) { named ->
                        withTimeout(55_000L) {
                            named.model.generateContent(requestContent)
                        }
                    }
                    storyboardText = response.text?.trim()?.takeIf { it.isNotBlank() }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (storyboardError == null) storyboardError = e
                }
            }

            val resolvedStoryboard = storyboardText
                ?: throw (storyboardError ?: IllegalStateException("Unable to generate video storyboard."))

            onStatusUpdate?.invoke("Rendering opening video keyframe preview...")
            val visualPrompt = "Cinematic widescreen still keyframe from a movie scene: $prompt"
            val keyframeResult = if (attachmentBitmap != null) {
                editImage(
                    inputBitmap = attachmentBitmap,
                    editInstruction = visualPrompt,
                    onStatusUpdate = onStatusUpdate,
                    targetWidth = 1280,
                    targetHeight = 720
                )
            } else {
                generateImage(
                    prompt = visualPrompt,
                    onStatusUpdate = onStatusUpdate,
                    targetWidth = 1280,
                    targetHeight = 720
                )
            }

            val generatedImage = keyframeResult.getOrNull()
            val note = generatedImage?.fallbackNotice ?: keyframeResult.exceptionOrNull()?.let {
                AiErrorHandler.toUserFriendlyMessage(it, hasSavedGeminiKey = hasSavedKey)
            }

            Result.success(
                VideoStoryboardResult(
                    storyboardText = resolvedStoryboard,
                    keyframeBitmap = generatedImage?.bitmap,
                    keyframeErrorNote = note
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Video storyboard generation failed", e)
            Result.failure(
                if (e is FriendlyAiException) e
                else FriendlyAiException(AiErrorHandler.toUserFriendlyMessage(e, hasSavedGeminiKey = hasSavedKey), e)
            )
        }
    }

    private suspend fun generateConceptArtworkViaSavedKey(
        apiKey: String,
        prompt: String,
        width: Int,
        height: Int,
        inputBitmap: Bitmap?
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        val aspectHint = if (width > height) "widescreen 16:9" else "square 1:1"
        val designPrompt = VectorSceneRenderer.buildSceneDesignPrompt(prompt, aspectHint)
        val restText = generateTextViaSavedKey(
            apiKey = apiKey,
            systemInstructionText = "You are a precise JSON vector scene generator. Return ONLY raw JSON matching the schema.",
            prompt = designPrompt,
            history = emptyList(),
            attachmentBitmap = inputBitmap,
            inlineMediaBytes = null,
            inlineMediaMimeType = null
        )
        restText.map { json ->
            VectorSceneRenderer.renderFromGeminiJson(
                rawJson = json,
                prompt = prompt,
                width = width,
                height = height
            )
        }
    }

    private suspend fun generateTextViaSavedKey(
        apiKey: String,
        systemInstructionText: String,
        prompt: String,
        history: List<ChatMessage>,
        attachmentBitmap: Bitmap?,
        inlineMediaBytes: ByteArray?,
        inlineMediaMimeType: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        val jsonMediaType = "application/json; charset=utf-8".toMediaType()

        for (modelId in REST_TEXT_MODELS) {
            try {
                val contentsArray = JSONArray()
                for (msg in history.takeLast(8)) {
                    if (msg.text.isBlank()) continue
                    val role = if (msg.sender == ChatMessage.SENDER_USER) "user" else "model"
                    contentsArray.put(
                        JSONObject().apply {
                            put("role", role)
                            put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
                        }
                    )
                }

                val currentParts = JSONArray()
                if (attachmentBitmap != null) {
                    val b64 = bitmapToBase64Jpeg(attachmentBitmap)
                    currentParts.put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject().put("mime_type", "image/jpeg").put("data", b64)
                        )
                    )
                }
                if (inlineMediaBytes != null && !inlineMediaMimeType.isNullOrBlank()) {
                    val b64Media = Base64.encodeToString(inlineMediaBytes, Base64.NO_WRAP)
                    currentParts.put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject().put("mime_type", inlineMediaMimeType).put("data", b64Media)
                        )
                    )
                }
                currentParts.put(JSONObject().put("text", prompt))
                contentsArray.put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", currentParts)
                    }
                )

                val bodyJson = JSONObject().apply {
                    if (systemInstructionText.isNotBlank()) {
                        put(
                            "system_instruction",
                            JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstructionText)))
                        )
                    }
                    put("contents", contentsArray)
                }

                val request = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent")
                    .header("x-goog-api-key", apiKey)
                    .post(bodyJson.toString().toRequestBody(jsonMediaType))
                    .build()

                restClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val apiMessage = parseRestErrorMessage(raw, response.code)
                        if (isKeyRejectionError(response.code, apiMessage)) {
                            return@withContext Result.failure(
                                FriendlyAiException(
                                    "Your saved Gemini API key was rejected ($apiMessage). Please verify it in Settings -> Chat Settings -> API Keys."
                                )
                            )
                        }
                        lastError = IllegalStateException("Gemini REST ($modelId) HTTP ${response.code}: $apiMessage")
                        continue
                    }

                    val root = JSONObject(raw)
                    val candidates = root.optJSONArray("candidates")
                    val parts = candidates?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                    val sb = StringBuilder()
                    if (parts != null) {
                        for (i in 0 until parts.length()) {
                            val text = parts.optJSONObject(i)?.optString("text").orEmpty()
                            if (text.isNotEmpty()) sb.append(text)
                        }
                    }
                    val finalText = sb.toString().trim()
                    if (finalText.isNotEmpty()) {
                        return@withContext Result.success(finalText)
                    }
                    lastError = EmptyAiResultException("Model $modelId returned an empty response.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "REST text model $modelId failed: ${e.message}", e)
                lastError = e
            }
        }
        Result.failure(lastError ?: IllegalStateException("Gemini REST request failed."))
    }

    private suspend fun generateImageViaSavedKey(
        apiKey: String,
        prompt: String,
        inputBitmap: Bitmap?,
        onStatusUpdate: ((String) -> Unit)?
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        val jsonMediaType = "application/json; charset=utf-8".toMediaType()

        for ((index, modelId) in REST_IMAGE_MODELS.withIndex()) {
            try {
                if (index > 0) {
                    onStatusUpdate?.invoke("Trying backup image model ($modelId)...")
                }
                val parts = JSONArray()
                if (inputBitmap != null) {
                    parts.put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject()
                                .put("mime_type", "image/jpeg")
                                .put("data", bitmapToBase64Jpeg(inputBitmap))
                        )
                    )
                }
                parts.put(JSONObject().put("text", prompt))

                val bodyJson = JSONObject().apply {
                    put(
                        "contents",
                        JSONArray().put(
                            JSONObject()
                                .put("role", "user")
                                .put("parts", parts)
                        )
                    )
                    put(
                        "generationConfig",
                        JSONObject().put("responseModalities", JSONArray().put("IMAGE").put("TEXT"))
                    )
                }

                val request = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent")
                    .header("x-goog-api-key", apiKey)
                    .post(bodyJson.toString().toRequestBody(jsonMediaType))
                    .build()

                restClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val apiMessage = parseRestErrorMessage(raw, response.code)
                        if (isKeyRejectionError(response.code, apiMessage)) {
                            return@withContext Result.failure(
                                FriendlyAiException(
                                    "Your saved Gemini API key was rejected ($apiMessage). Please verify it in Settings -> Chat Settings -> API Keys."
                                )
                            )
                        }
                        lastError = IllegalStateException("Image REST ($modelId) HTTP ${response.code}: $apiMessage")
                        continue
                    }

                    val decoded = decodeImageFromGeminiRestJson(raw)
                    if (decoded != null) {
                        return@withContext Result.success(decoded)
                    }
                    lastError = EmptyAiResultException("Model $modelId did not return an image.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "REST image model $modelId failed: ${e.message}", e)
                lastError = e
            }
        }

        // Fallback to Imagen 3 predict endpoint for pure text-to-image
        if (inputBitmap == null) {
            try {
                onStatusUpdate?.invoke("Trying Imagen 3 with your saved API key...")
                val imagenBody = JSONObject()
                    .put("instances", JSONArray().put(JSONObject().put("prompt", prompt)))
                    .put("parameters", JSONObject().put("sampleCount", 1))
                val request = Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models/$REST_IMAGEN_MODEL:predict")
                    .header("x-goog-api-key", apiKey)
                    .post(imagenBody.toString().toRequestBody(jsonMediaType))
                    .build()
                restClient.newCall(request).execute().use { response ->
                    val raw = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val b64 = JSONObject(raw)
                            .optJSONArray("predictions")
                            ?.optJSONObject(0)
                            ?.optString("bytesBase64Encoded")
                            .orEmpty()
                        if (b64.isNotBlank()) {
                            val bytes = Base64.decode(b64, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { bmp ->
                                return@withContext Result.success(bmp)
                            }
                        }
                    } else {
                        val apiMessage = parseRestErrorMessage(raw, response.code)
                        if (isKeyRejectionError(response.code, apiMessage)) {
                            return@withContext Result.failure(
                                FriendlyAiException(
                                    "Your saved Gemini API key was rejected ($apiMessage). Please verify it in Settings -> Chat Settings -> API Keys."
                                )
                            )
                        }
                        lastError = IllegalStateException("Imagen REST HTTP ${response.code}: $apiMessage")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Imagen 3 REST fallback failed: ${e.message}", e)
                lastError = e
            }
        }

        Result.failure(lastError ?: IllegalStateException("Image generation failed with saved API key."))
    }

    private fun decodeImageFromGeminiRestJson(rawJson: String): Bitmap? {
        val parts = JSONObject(rawJson)
            .optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?: return null

        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val inlineObj = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data")
            val b64 = inlineObj?.optString("data").orEmpty()
            if (b64.isNotBlank()) {
                val bytes = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull() ?: continue
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { return it }
            }
        }
        return null
    }

    private fun bitmapToBase64Jpeg(bitmap: Bitmap): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun parseRestErrorMessage(rawBody: String, statusCode: Int): String {
        return runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message")
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "HTTP $statusCode"
    }

    private fun isKeyRejectionError(statusCode: Int, message: String): Boolean {
        val lower = message.lowercase()
        return statusCode == 401 ||
            lower.contains("api key not valid") ||
            lower.contains("api_key_invalid") ||
            lower.contains("invalid api key")
    }

    private fun extractBitmapOrThrow(response: GenerateContentResponse, modelDisplayName: String): Bitmap {
        val candidate = response.candidates.firstOrNull()
        val parts = candidate?.content?.parts.orEmpty()
        val imagePart = parts.filterIsInstance<ImagePart>().firstOrNull()
        if (imagePart != null) {
            return imagePart.image
        }

        val finishReasonName = candidate?.finishReason?.toString()?.uppercase().orEmpty()
        val safetyBlocked = finishReasonName.contains("SAFETY") ||
            finishReasonName.contains("PROHIBITED") ||
            finishReasonName.contains("BLOCKLIST") ||
            finishReasonName.contains("RECITATION") ||
            finishReasonName.contains("SPII")

        val textExplanation = parts.filterIsInstance<TextPart>()
            .joinToString("\n") { it.text }
            .trim()
            .takeIf { it.isNotBlank() }

        throw EmptyAiResultException(
            message = textExplanation
                ?: "No image was returned by $modelDisplayName (finish reason: ${finishReasonName.ifBlank { "UNKNOWN" }}).",
            modelExplanation = textExplanation,
            isSafetyBlocked = safetyBlocked
        )
    }

    /**
     * Saves a bitmap to local app storage for persistent chat display and returns the file URI string.
     */
    suspend fun saveImageLocally(bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val imagesDir = File(context.filesDir, "neon_chat_images")
        if (!imagesDir.exists()) {
            imagesDir.mkdirs()
        }
        val file = File(imagesDir, "img_${UUID.randomUUID()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        Uri.fromFile(file).toString()
    }

    /**
     * Copies an uploaded image Uri to local app storage and scales if necessary to keep under 20MB.
     */
    suspend fun processUploadedImage(uri: Uri): Pair<Bitmap, String> = withContext(Dispatchers.IO) {
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Cannot open image input stream")

        val rawBitmap = BitmapFactory.decodeStream(inputStream)
            ?: throw IllegalArgumentException("Unable to decode image file")

        // Max dimension 2048 to stay under 20MB payload limit
        val maxDim = 2048
        val scaledBitmap = if (rawBitmap.width > maxDim || rawBitmap.height > maxDim) {
            val ratio = rawBitmap.width.toFloat() / rawBitmap.height.toFloat()
            val newWidth = if (ratio > 1) maxDim else (maxDim * ratio).toInt()
            val newHeight = if (ratio > 1) (maxDim / ratio).toInt() else maxDim
            Bitmap.createScaledBitmap(rawBitmap, newWidth, newHeight, true)
        } else {
            rawBitmap
        }

        val localUri = saveImageLocally(scaledBitmap)
        Pair(scaledBitmap, localUri)
    }

    /**
     * Validates and prepares uploaded Video or Audio file under 18MB for multimodal Gemini input.
     */
    suspend fun processUploadedMedia(uri: Uri, type: AttachmentType): PendingAttachment = withContext(Dispatchers.IO) {
        if (type == AttachmentType.IMAGE) {
            val (bitmap, localUri) = processUploadedImage(uri)
            return@withContext PendingAttachment(
                uri = Uri.parse(localUri),
                type = AttachmentType.IMAGE,
                bitmap = bitmap,
                mimeType = context.contentResolver.getType(uri) ?: "image/jpeg",
                fileName = resolveDisplayName(uri) ?: "photo_${System.currentTimeMillis()}.jpg",
                sizeBytes = bitmap.byteCount.toLong()
            )
        }

        val maxBytes = 18 * 1024 * 1024 // 18MB inline limit
        val mimeType = context.contentResolver.getType(uri)
            ?: if (type == AttachmentType.VIDEO) "video/mp4" else "audio/mpeg"
        val fileName = resolveDisplayName(uri)
            ?: if (type == AttachmentType.VIDEO) "video_${System.currentTimeMillis()}.mp4" else "audio_${System.currentTimeMillis()}.mp3"

        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Unable to read selected file.")

        val bytes = inputStream.use { it.readBytes() }
        if (bytes.isEmpty()) {
            throw IllegalArgumentException("Selected file is empty.")
        }
        if (bytes.size > maxBytes) {
            throw IllegalArgumentException("Please select a file smaller than 18 MB.")
        }

        val mediaDir = File(context.filesDir, "neon_chat_media")
        if (!mediaDir.exists()) mediaDir.mkdirs()
        val ext = fileName.substringAfterLast('.', if (type == AttachmentType.VIDEO) "mp4" else "mp3")
        val outFile = File(mediaDir, "media_${UUID.randomUUID()}.$ext")
        FileOutputStream(outFile).use { it.write(bytes) }

        PendingAttachment(
            uri = Uri.fromFile(outFile),
            type = type,
            mediaBytes = bytes,
            mimeType = mimeType,
            fileName = fileName,
            sizeBytes = bytes.size.toLong()
        )
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        }.getOrNull()
    }
}
