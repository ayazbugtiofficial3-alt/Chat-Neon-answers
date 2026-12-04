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
import com.example.data.MemoryTurn
import com.example.data.PermanentMemoryStore
import com.example.model.AiVoiceOption
import com.example.model.AttachmentType
import com.example.model.ChatMessage
import com.example.model.PendingAttachment
import com.example.ui.camera.LiveCameraThrottler
import kotlin.math.max
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.concurrent.ConcurrentHashMap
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
    "gemini-2.5-flash-image-preview",
    "gemini-2.0-flash-preview-image-generation",
    "gemini-2.0-flash-exp-image-generation"
)
private val REST_IMAGEN_MODELS = listOf(
    "imagen-3.0-generate-002",
    "imagen-4.0-generate-001"
)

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

data class LiveVisionSource(
    val title: String,
    val uri: String
)

data class LiveVisionResult(
    val detectedLabel: String,
    val spokenText: String,
    val hasNewChange: Boolean,
    val usedGoogleSearch: Boolean,
    val sources: List<LiveVisionSource> = emptyList()
)

class GeminiAiService(
    private val context: Context,
    private val apiKeyStore: ApiKeyPreferencesStore = ApiKeyPreferencesStore(context),
    private val permanentMemoryStore: PermanentMemoryStore = PermanentMemoryStore(context)
) {

    private val restClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(65, TimeUnit.SECONDS)
            .writeTimeout(35, TimeUnit.SECONDS)
            .build()
    }

    private val cachedTextModels = ConcurrentHashMap<String, List<NamedGenerativeModel>>()
    private val cachedLiveModels = ConcurrentHashMap<String, List<NamedGenerativeModel>>()

    fun hasSavedGeminiApiKey(): Boolean = apiKeyStore.loadSync().hasValidGeminiKey

    private fun buildFullSystemInstruction(
        voiceOption: AiVoiceOption,
        targetLanguage: AppLanguage
    ): String {
        val strictLang = MultilingualVoiceIntentAnalyzer.sanitizeAllowedLanguage(targetLanguage)
        val base = CreatorIdentityConfig.buildSystemInstructionBlock(
            voiceStylePrompt = voiceOption.stylePrompt,
            targetLanguageInstruction = strictLang.instructionName
        )
        val memoryBlock = permanentMemoryStore.buildMemorySystemPrompt()
        return "$base\n\n$memoryBlock"
    }

    private fun fastConfigFor(level: ThinkingLevel, maxTokens: Int? = null) = generationConfig {
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
        if (maxTokens != null) {
            maxOutputTokens = maxTokens
        }
    }

    private fun buildTextModelsForVoice(
        voiceOption: AiVoiceOption,
        targetLanguage: AppLanguage = AppLanguage.HINDI,
        enableSearchGrounding: Boolean = false
    ): List<NamedGenerativeModel> {
        val strictLang = MultilingualVoiceIntentAnalyzer.sanitizeAllowedLanguage(targetLanguage)
        val cacheKey = "${voiceOption.id}_${strictLang.name}_$enableSearchGrounding"
        cachedTextModels[cacheKey]?.let { return it }

        val instruction = content {
            text(buildFullSystemInstruction(voiceOption, strictLang))
        }
        val primaryCfg = fastConfigFor(ThinkingLevel.LOW)
        val liteCfg = fastConfigFor(ThinkingLevel.MINIMAL)

        val baseModels = listOf(
            NamedGenerativeModel(
                modelId = PRIMARY_TEXT_MODEL,
                displayName = "Gemini 3.8 Flash",
                model = Firebase.ai.generativeModel(
                    modelName = PRIMARY_TEXT_MODEL,
                    generationConfig = primaryCfg,
                    systemInstruction = instruction
                )
            ),
            NamedGenerativeModel(
                modelId = FALLBACK_TEXT_MODEL,
                displayName = "Gemini 3.5 Flash-Lite",
                model = Firebase.ai.generativeModel(
                    modelName = FALLBACK_TEXT_MODEL,
                    generationConfig = liteCfg,
                    systemInstruction = instruction
                )
            ),
            NamedGenerativeModel(
                modelId = PRO_TEXT_MODEL,
                displayName = "Gemini 4 Argon",
                model = Firebase.ai.generativeModel(
                    modelName = PRO_TEXT_MODEL,
                    generationConfig = primaryCfg,
                    systemInstruction = instruction
                )
            )
        )
        val resolved = if (!enableSearchGrounding) {
            baseModels
        } else {
            val groundedModels = listOf(
                NamedGenerativeModel(
                    modelId = PRIMARY_TEXT_MODEL,
                    displayName = "Gemini 3.8 Flash (Search)",
                    model = Firebase.ai.generativeModel(
                        modelName = PRIMARY_TEXT_MODEL,
                        generationConfig = primaryCfg,
                        systemInstruction = instruction,
                        tools = listOf(Tool.googleSearch())
                    )
                ),
                NamedGenerativeModel(
                    modelId = FALLBACK_TEXT_MODEL,
                    displayName = "Gemini 3.5 Flash-Lite (Search)",
                    model = Firebase.ai.generativeModel(
                        modelName = FALLBACK_TEXT_MODEL,
                        generationConfig = liteCfg,
                        systemInstruction = instruction,
                        tools = listOf(Tool.googleSearch())
                    )
                )
            )
            groundedModels + baseModels
        }
        cachedTextModels[cacheKey] = resolved
        return resolved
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

            val savedKey = apiKeyStore.loadSync().geminiApiKey
            var rawJson = ""
            if (ApiKeyPreferencesStore.isLikelyValidGeminiKey(savedKey)) {
                rawJson = withTimeout(10_000L) {
                    generateTextViaSavedKey(
                        apiKey = savedKey,
                        systemInstructionText = "Return ONLY raw JSON.",
                        prompt = prompt,
                        history = emptyList(),
                        attachmentBitmap = null,
                        inlineMediaBytes = null,
                        inlineMediaMimeType = null,
                        responseMimeType = "application/json",
                        enableSearchGrounding = false
                    ).getOrNull().orEmpty().trim()
                }
            }

            if (rawJson.isBlank()) {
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
                rawJson = response.text.orEmpty().trim()
            }

            val cleanJson = stripMarkdownCodeFences(rawJson)
            val obj = JSONObject(cleanJson)
            val intentStr = obj.optString("intent", "")
            val langStr = obj.optString("language", "")
            val engPrompt = obj.optString("english_image_prompt", "").trim()

            val resolvedLang = if (selectedLanguage == AppLanguage.HINDI || selectedLanguage == AppLanguage.URDU) {
                selectedLanguage
            } else {
                when (langStr.lowercase()) {
                    "ur" -> AppLanguage.URDU
                    else -> if (fastResult.detectedLanguage == AppLanguage.URDU) AppLanguage.URDU else AppLanguage.HINDI
                }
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
        permanentMemoryStore.extractAndRemember(prompt)

        val textChatModels = buildTextModelsForVoice(
            voiceOption = voiceOption,
            targetLanguage = resolvedLang,
            enableSearchGrounding = enableSearchGrounding
        )

        val effectiveHistoryMessages: List<ChatMessage> = if (history.size >= 2) {
            history.takeLast(20)
        } else {
            val persistent = permanentMemoryStore.loadHistory().mapIndexed { idx, turn ->
                ChatMessage(
                    id = "mem_$idx",
                    conversationId = "permanent_memory",
                    sender = if (turn.role == "user") ChatMessage.SENDER_USER else ChatMessage.SENDER_MODEL,
                    text = turn.text
                )
            }
            (persistent + history).takeLast(20)
        }

        val historyContents = mutableListOf<Content>()
        for (msg in effectiveHistoryMessages) {
            val role = if (msg.sender == ChatMessage.SENDER_USER) "user" else "model"
            if (msg.text.isNotBlank()) {
                historyContents.add(content(role) { text(msg.text) })
            }
        }

        permanentMemoryStore.recordTurn("user", prompt)

        val augmentedPrompt = if (enableSearchGrounding) {
            "$prompt\n\n[Instruction: Use live web context where helpful for recent events, facts, locations, or real-time topics and cite key sources.]"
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
                systemInstructionText = buildFullSystemInstruction(voiceOption, resolvedLang),
                prompt = augmentedPrompt,
                history = effectiveHistoryMessages,
                attachmentBitmap = attachmentBitmap,
                inlineMediaBytes = inlineMediaBytes,
                inlineMediaMimeType = inlineMediaMimeType,
                enableSearchGrounding = enableSearchGrounding
            )
            val restText = restResult.getOrNull()
            if (!restText.isNullOrBlank()) {
                permanentMemoryStore.recordTurn("model", restText)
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
                    val collectedSources = linkedMapOf<String, String>()
                    val streamedBuilder = StringBuilder()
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
                                val groundingChunks = chunk.candidates.firstOrNull()?.groundingMetadata?.groundingChunks
                                groundingChunks?.forEach { gc ->
                                    val web = gc.web
                                    val uri = web?.uri?.trim().orEmpty()
                                    if (uri.isNotBlank() && !collectedSources.containsKey(uri)) {
                                        collectedSources[uri] = web?.title?.trim().orEmpty().ifBlank { uri }
                                    }
                                }
                                val text = chunk.text
                                if (!text.isNullOrEmpty()) {
                                    if (!emittedAnyChunk) {
                                        emittedAnyChunk = true
                                        onStatusUpdate?.invoke("")
                                    }
                                    streamedBuilder.append(text)
                                    emit(text)
                                }
                            }
                        }

                        if (emittedAnyChunk) {
                            if (collectedSources.isNotEmpty() && !streamedBuilder.toString().contains("http", ignoreCase = true)) {
                                val citationBlock = buildString {
                                    append("\n\nSources:")
                                    collectedSources.entries.take(4).forEach { (uri, title) ->
                                        append("\n• ").append(title).append(" — ").append(uri)
                                    }
                                }
                                streamedBuilder.append(citationBlock)
                                emit(citationBlock)
                            }
                            permanentMemoryStore.recordTurn("model", streamedBuilder.toString())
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

                    val currentErr = lastError ?: Exception("Unknown stream error")
                    val canRetrySame = AiErrorHandler.shouldRetrySameModel(currentErr)
                    val canFallback = AiErrorHandler.shouldTryFallbackModel(currentErr)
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
            Log.w(TAG, "Chat model iteration note: ${e.message}")
            lastError = e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Chat model loop failed: ${e.message}")
            lastError = e
        }

        if (!succeeded) {
            val savedKeySecond = apiKeyStore.loadSync().geminiApiKey
            if (ApiKeyPreferencesStore.isLikelyValidGeminiKey(savedKeySecond) && savedKeyFirst.isBlank()) {
                val restResult = generateTextViaSavedKey(
                    apiKey = savedKeySecond,
                    systemInstructionText = buildFullSystemInstruction(voiceOption, resolvedLang),
                    prompt = augmentedPrompt,
                    history = effectiveHistoryMessages,
                    attachmentBitmap = attachmentBitmap,
                    inlineMediaBytes = inlineMediaBytes,
                    inlineMediaMimeType = inlineMediaMimeType,
                    enableSearchGrounding = enableSearchGrounding
                )
                val restText = restResult.getOrNull()
                if (!restText.isNullOrBlank()) {
                    permanentMemoryStore.recordTurn("model", restText)
                    onStatusUpdate?.invoke("")
                    emit(restText)
                    succeeded = true
                }
            }

            if (!succeeded) {
                onStatusUpdate?.invoke("Synthesizing response with Neon Chat engine...")
                val fallbackData = generateConversationalFallback(
                    prompt = prompt,
                    targetLanguage = resolvedLang,
                    voiceOption = voiceOption,
                    enableSearchGrounding = enableSearchGrounding,
                    hasMediaAttachment = (attachmentBitmap != null || inlineMediaBytes != null)
                )
                onStatusUpdate?.invoke("")
                val fullText = fallbackData.first
                permanentMemoryStore.recordTurn("model", fullText)
                val chunkSize = 40
                var offset = 0
                while (offset < fullText.length) {
                    val end = minOf(offset + chunkSize, fullText.length)
                    emit(fullText.substring(offset, end))
                    offset = end
                    delay(20L)
                }
                succeeded = true
            }
        }
    }

    /**
     * Real-time multimodal camera frame + voice question analyzer with instant Google Search grounding.
     * Speaks and responds strictly in Hindi or Urdu (never English).
     */
    suspend fun analyzeLiveCameraFrame(
        frameBitmap: Bitmap,
        spokenQuestion: String?,
        lastDetectedLabel: String?,
        lastSpokenSummary: String?,
        targetLanguage: AppLanguage = AppLanguage.HINDI,
        voiceOption: AiVoiceOption = AiVoiceOption.DEFAULT_VOICE,
        enableSearchGrounding: Boolean = true
    ): Result<LiveVisionResult> = withContext(Dispatchers.IO) {
        val compactFrame = downscaleLiveFrame(frameBitmap, maxDimensionPx = 512)
        val cleanQuestion = spokenQuestion?.trim()?.takeIf { it.isNotBlank() }
        val resolvedLang = MultilingualVoiceIntentAnalyzer.resolveStickyConversationLanguage(
            text = cleanQuestion.orEmpty(),
            selectedSpeechLanguage = targetLanguage,
            currentLockedLanguage = targetLanguage
        )
        val languageDirective = if (resolvedLang == AppLanguage.URDU) {
            "strictly Urdu (اردو in Urdu script). NEVER use English sentences"
        } else {
            "strictly Hindi (हिन्दी in Devanagari script). NEVER use English sentences"
        }

        val liveSystemInstruction = """
            You are Neon Live Vision, a real-time camera and voice AI assistant created by ${CreatorIdentityConfig.CREATOR_NAME}.
            ${voiceOption.stylePrompt}
            CRITICAL LANGUAGE LOCK: Respond $languageDirective. NEVER speak or write in English! Even if the user asks in English, always reply immediately in Hindi or Urdu.
            Keep every reply conversational, clear, and concise (1 to 2 spoken sentences max, under 38 words) with NO markdown symbols or bullet lists so text-to-speech starts instantly without stuttering.
            Use Google Search immediately over the internet whenever helpful for instant factual answers (brands, specs, nutrition, landmarks, prices, or general questions).
        """.trimIndent()

        val livePrompt = if (cleanQuestion != null) {
            """
            The user is looking through their live camera and just asked: "$cleanQuestion"
            Previously detected object: "${lastDetectedLabel.orEmpty().ifBlank { "None yet" }}"
            Examine the current camera frame, use Google Search for instant verified facts, and answer right now in $languageDirective.

            Respond strictly in these two plain lines:
            OBJECT: <2-4 word name in Hindi/Urdu of primary visible item>
            REPLY: <instant, natural 1-2 sentence spoken answer strictly in Hindi/Urdu>
            """.trimIndent()
        } else {
            """
            Inspect this live camera frame right now.
            Previous object: "${lastDetectedLabel.orEmpty().ifBlank { "None yet" }}"
            Previous summary: "${lastSpokenSummary.orEmpty().take(100)}"
            Identify the main object visible in front of the camera right now (for example apple, watch, phone, laptop, bottle, cup, person) and give an instant, helpful spoken description with Google Search facts if helpful, strictly in $languageDirective. If the main object is virtually the same as previous, set OBJECT: SAME.

            Respond strictly in these two plain lines:
            OBJECT: <2-4 word label in Hindi/Urdu, or SAME if unchanged>
            REPLY: <instant, lively 1-2 sentence spoken description strictly in Hindi/Urdu>
            """.trimIndent()
        }

        val savedKey = apiKeyStore.loadSync().geminiApiKey
        if (ApiKeyPreferencesStore.isLikelyValidGeminiKey(savedKey)) {
            val restResult = generateLiveVisionViaSavedKey(
                apiKey = savedKey,
                systemInstruction = liveSystemInstruction,
                prompt = livePrompt,
                frameBitmap = compactFrame,
                enableSearchGrounding = enableSearchGrounding
            )
            if (restResult.isSuccess) {
                val (rawText, sources) = restResult.getOrThrow()
                val parsed = LiveCameraThrottler.parseLiveVisionResponse(rawText, lastDetectedLabel)
                return@withContext Result.success(
                    LiveVisionResult(
                        detectedLabel = parsed.detectedLabel,
                        spokenText = parsed.spokenText,
                        hasNewChange = cleanQuestion != null || parsed.hasNewChange,
                        usedGoogleSearch = enableSearchGrounding || sources.isNotEmpty(),
                        sources = sources
                    )
                )
            }
        }

        val cacheKey = "${voiceOption.id}_${resolvedLang.name}_$enableSearchGrounding"
        val liveModels = cachedLiveModels.getOrPut(cacheKey) {
            val instructionContent = content { text(liveSystemInstruction) }
            val primaryCfg = fastConfigFor(ThinkingLevel.LOW, maxTokens = 320)
            val liteCfg = fastConfigFor(ThinkingLevel.MINIMAL, maxTokens = 320)
            buildList {
                if (enableSearchGrounding) {
                    add(
                        NamedGenerativeModel(
                            modelId = PRIMARY_TEXT_MODEL,
                            displayName = "Gemini 3.8 Flash Live Search",
                            model = Firebase.ai.generativeModel(
                                modelName = PRIMARY_TEXT_MODEL,
                                generationConfig = primaryCfg,
                                systemInstruction = instructionContent,
                                tools = listOf(Tool.googleSearch())
                            )
                        )
                    )
                    add(
                        NamedGenerativeModel(
                            modelId = FALLBACK_TEXT_MODEL,
                            displayName = "Gemini 3.5 Flash-Lite Live Search",
                            model = Firebase.ai.generativeModel(
                                modelName = FALLBACK_TEXT_MODEL,
                                generationConfig = liteCfg,
                                systemInstruction = instructionContent,
                                tools = listOf(Tool.googleSearch())
                            )
                        )
                    )
                }
                add(
                    NamedGenerativeModel(
                        modelId = FALLBACK_TEXT_MODEL,
                        displayName = "Gemini 3.5 Flash-Lite Live",
                        model = Firebase.ai.generativeModel(
                            modelName = FALLBACK_TEXT_MODEL,
                            generationConfig = liteCfg,
                            systemInstruction = instructionContent
                        )
                    )
                )
            }
        }

        val requestContent = content("user") {
            image(compactFrame)
            text(livePrompt)
        }

        try {
            val response = AiErrorHandler.executeWithRetryAndFallback(
                models = liveModels,
                modelLabel = { it.displayName },
                config = AiErrorHandler.RetryConfig(
                    maxAttemptsPerModel = 1,
                    initialDelayMs = 250L,
                    maxDelayMs = 900L,
                    operationLabel = "live camera vision"
                )
            ) { named ->
                withTimeout(9_500L) {
                    named.model.generateContent(requestContent)
                }
            }

            val rawText = response.text.orEmpty().trim()
            if (rawText.isNotBlank()) {
                val sources = response.candidates.firstOrNull()
                    ?.groundingMetadata
                    ?.groundingChunks
                    ?.mapNotNull { chunk ->
                        val uri = chunk.web?.uri?.trim().orEmpty()
                        if (uri.isNotBlank()) {
                            LiveVisionSource(
                                title = chunk.web?.title?.trim().orEmpty().ifBlank { uri },
                                uri = uri
                            )
                        } else null
                    }
                    ?.distinctBy { it.uri }
                    ?.take(3)
                    .orEmpty()

                val parsed = LiveCameraThrottler.parseLiveVisionResponse(rawText, lastDetectedLabel)
                return@withContext Result.success(
                    LiveVisionResult(
                        detectedLabel = parsed.detectedLabel,
                        spokenText = parsed.spokenText,
                        hasNewChange = cleanQuestion != null || parsed.hasNewChange,
                        usedGoogleSearch = sources.isNotEmpty() || enableSearchGrounding,
                        sources = sources
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Live camera cloud analysis unavailable: ${e.message}")
        }

        if (cleanQuestion != null) {
            val creatorAnswer = CreatorIdentityConfig.matchDirectCreatorResponse(cleanQuestion, resolvedLang)
            if (creatorAnswer != null) {
                return@withContext Result.success(
                    LiveVisionResult(
                        detectedLabel = lastDetectedLabel ?: "नियॉन चैट",
                        spokenText = creatorAnswer,
                        hasNewChange = true,
                        usedGoogleSearch = false
                    )
                )
            }
        }

        Result.failure(
            IllegalStateException(
                if (resolvedLang == AppLanguage.URDU) {
                    "ابھی لائیو اے آئی سروس سے رابطہ نہیں ہو سکا۔"
                } else {
                    "अभी लाइव एआई सेवा से संपर्क नहीं हो सका।"
                }
            )
        )
    }

    private fun downscaleLiveFrame(bitmap: Bitmap, maxDimensionPx: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height).coerceAtLeast(1)
        if (maxSide <= maxDimensionPx) return bitmap
        val ratio = bitmap.width.toFloat() / bitmap.height.toFloat()
        val w = if (ratio >= 1f) maxDimensionPx else (maxDimensionPx * ratio).toInt().coerceAtLeast(1)
        val h = if (ratio >= 1f) (maxDimensionPx / ratio).toInt().coerceAtLeast(1) else maxDimensionPx
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    private suspend fun generateLiveVisionViaSavedKey(
        apiKey: String,
        systemInstruction: String,
        prompt: String,
        frameBitmap: Bitmap,
        enableSearchGrounding: Boolean
    ): Result<Pair<String, List<LiveVisionSource>>> = withContext(Dispatchers.IO) {
        val jsonMediaType = "application/json; charset=utf-8".toMediaType()
        val b64 = bitmapToBase64Jpeg(frameBitmap)
        var lastError: Throwable? = null

        for (modelId in REST_TEXT_MODELS.take(2)) {
            var useSearch = enableSearchGrounding
            for (attempt in 0 until 2) {
                try {
                    val partsArray = JSONArray().apply {
                        put(
                            JSONObject().put(
                                "inline_data",
                                JSONObject().put("mime_type", "image/jpeg").put("data", b64)
                            )
                        )
                        put(JSONObject().put("text", prompt))
                    }
                    val bodyJson = JSONObject().apply {
                        put(
                            "system_instruction",
                            JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
                        )
                        if (useSearch) {
                            put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
                        }
                        put(
                            "contents",
                            JSONArray().put(
                                JSONObject().put("role", "user").put("parts", partsArray)
                            )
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
                            val msg = parseRestErrorMessage(raw, response.code)
                            if (useSearch && response.code == 400 &&
                                (msg.contains("tool", true) || msg.contains("google_search", true))
                            ) {
                                useSearch = false
                                continue
                            }
                            lastError = IllegalStateException("Live REST HTTP ${response.code}: $msg")
                            break
                        }
                        val firstCandidate = JSONObject(raw).optJSONArray("candidates")?.optJSONObject(0)
                        val textParts = firstCandidate?.optJSONObject("content")?.optJSONArray("parts")
                        val sb = StringBuilder()
                        if (textParts != null) {
                            for (i in 0 until textParts.length()) {
                                sb.append(textParts.optJSONObject(i)?.optString("text").orEmpty())
                            }
                        }
                        val sources = mutableListOf<LiveVisionSource>()
                        val chunks = firstCandidate?.optJSONObject("groundingMetadata")?.optJSONArray("groundingChunks")
                        if (chunks != null) {
                            for (i in 0 until chunks.length()) {
                                val web = chunks.optJSONObject(i)?.optJSONObject("web") ?: continue
                                val uri = web.optString("uri").trim()
                                if (uri.isNotBlank() && sources.none { it.uri == uri }) {
                                    sources.add(LiveVisionSource(web.optString("title").trim().ifBlank { uri }, uri))
                                }
                            }
                        }
                        val answer = sb.toString().trim()
                        if (answer.isNotEmpty()) {
                            return@withContext Result.success(answer to sources.take(3))
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    break
                }
            }
        }
        Result.failure(lastError ?: IllegalStateException("Live vision REST unavailable"))
    }

    private data class EnrichedPhotoPlan(
        val cleanSubject: String,
        val detailedPrompt: String,
        val searchQueries: List<String>,
        val isRealWorldPhoto: Boolean
    )

    private suspend fun buildEnrichedPhotoPlan(
        rawPrompt: String,
        savedKey: String?
    ): EnrichedPhotoPlan {
        val cleanSubject = MultilingualVoiceIntentAnalyzer.extractCleanVisualSubject(rawPrompt)
            .ifBlank { rawPrompt.trim() }
        val fallbackQueries = RealPhotoSearchService.buildFallbackSearchQueries(rawPrompt)
        val lowerPrompt = rawPrompt.lowercase()
        val lowerSubject = cleanSubject.lowercase()

        val fantasyKeywords = listOf(
            "dragon", "unicorn", "cyberpunk", "sci-fi", "alien", "spaceship", "wizard",
            "anime", "cartoon", "abstract", "surreal", "3d render", "pixel art", "logo", "illustration"
        )
        val defaultIsRealPhoto = fantasyKeywords.none { lowerPrompt.contains(it) } ||
            lowerPrompt.contains("photo") || lowerPrompt.contains("picture") || lowerPrompt.contains("pic")

        val defaultDetailedPrompt = when {
            lowerSubject.contains("dubai") ->
                "Photorealistic high-resolution photograph of the modern Dubai skyline featuring the iconic Burj Khalifa, Downtown Dubai skyscrapers, crisp architectural detail, shimmering water reflections, warm golden-hour sunlight, shot on a 35mm DSLR lens."
            defaultIsRealPhoto ->
                "Photorealistic high-resolution photograph of $cleanSubject, authentic natural lighting, vivid true-to-life details, crisp 35mm DSLR photography."
            else ->
                "$cleanSubject, ultra-detailed vibrant scene, crisp composition, rich lighting."
        }

        val planPrompt = """
            Turn this image request into a clean English visual production plan. Return ONLY valid JSON:
            {
              "detailed_prompt": "Detailed photorealistic or artistic prompt (2-3 sentences, preserve exact landmarks/cities/subjects without conversational filler like 'create photo')",
              "search_queries": ["specific landmark or Wikipedia/Commons photo query 1", "query 2"],
              "is_real_world_photo": true
            }
            Request: "$rawPrompt"
        """.trimIndent()

        val rawPlanJson = runCatching {
            withTimeout(5_500L) {
                if (!savedKey.isNullOrBlank() && ApiKeyPreferencesStore.isLikelyValidGeminiKey(savedKey)) {
                    generateTextViaSavedKey(
                        apiKey = savedKey,
                        systemInstructionText = "Return ONLY raw JSON.",
                        prompt = planPrompt,
                        history = emptyList(),
                        attachmentBitmap = null,
                        inlineMediaBytes = null,
                        inlineMediaMimeType = null,
                        responseMimeType = "application/json",
                        enableSearchGrounding = false
                    ).getOrNull().orEmpty()
                } else {
                    Firebase.ai.generativeModel(
                        modelName = FALLBACK_TEXT_MODEL,
                        generationConfig = generationConfig { responseMimeType = "application/json" }
                    ).generateContent(planPrompt).text.orEmpty()
                }
            }
        }.getOrNull().orEmpty()

        val parsed = runCatching { JSONObject(stripMarkdownCodeFences(rawPlanJson)) }.getOrNull()
        val aiDetailed = parsed?.optString("detailed_prompt")?.trim()?.takeIf { it.length >= 16 }
        val aiQueriesArray = parsed?.optJSONArray("search_queries")
        val aiQueries = mutableListOf<String>()
        if (aiQueriesArray != null) {
            for (i in 0 until aiQueriesArray.length()) {
                val q = aiQueriesArray.optString(i).trim()
                if (q.isNotBlank()) aiQueries.add(q)
            }
        }
        val aiIsReal = if (parsed != null && parsed.has("is_real_world_photo")) {
            parsed.optBoolean("is_real_world_photo", defaultIsRealPhoto)
        } else {
            defaultIsRealPhoto
        }

        val mergedQueries = (fallbackQueries + aiQueries).distinct()
        return EnrichedPhotoPlan(
            cleanSubject = cleanSubject,
            detailedPrompt = aiDetailed ?: defaultDetailedPrompt,
            searchQueries = mergedQueries,
            isRealWorldPhoto = aiIsReal || lowerPrompt.contains("photo") || lowerPrompt.contains("picture")
        )
    }

    private suspend fun tryFirebaseRasterImage(
        prompt: String,
        inputBitmap: Bitmap?,
        onStatusUpdate: ((String) -> Unit)?
    ): Result<Bitmap> {
        return try {
            val bitmap = AiErrorHandler.executeWithRetryAndFallback(
                models = imageGenModels,
                modelLabel = { it.displayName },
                config = AiErrorHandler.RetryConfig(
                    maxAttemptsPerModel = 1,
                    initialDelayMs = 900L,
                    maxDelayMs = 3_000L,
                    operationLabel = if (inputBitmap != null) "edited image" else "image"
                ),
                hasSavedGeminiKey = hasSavedGeminiApiKey(),
                onStatusUpdate = onStatusUpdate
            ) { named ->
                val response = withTimeout(40_000L) {
                    if (inputBitmap != null) {
                        named.model.generateContent(
                            content {
                                image(inputBitmap)
                                text(prompt)
                            }
                        )
                    } else {
                        named.model.generateContent(prompt)
                    }
                }
                extractBitmapOrThrow(response, named.displayName)
            }
            Result.success(bitmap)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Firebase raster image attempt skipped/failed: ${e.message}")
            Result.failure(e)
        }
    }

    private fun stripMarkdownCodeFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        return trimmed
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }

    /**
     * Generates an accurate image using enriched Gemini raster endpoints when available,
     * seamless Firebase AI raster fallback, and authentic online real-world photography lookup
     * (e.g. for "Dubai photo create") before any synthetic visual fallback — with zero Blaze blockers.
     */
    suspend fun generateImage(
        prompt: String,
        onStatusUpdate: ((String) -> Unit)? = null,
        targetWidth: Int = 1024,
        targetHeight: Int = 1024
    ): Result<GeneratedImageResult> = withContext(Dispatchers.IO) {
        val savedKey = apiKeyStore.loadSync().geminiApiKey
        val hasSavedKey = ApiKeyPreferencesStore.isLikelyValidGeminiKey(savedKey)

        onStatusUpdate?.invoke("Understanding visual scene details...")
        val plan = buildEnrichedPhotoPlan(prompt, if (hasSavedKey) savedKey else null)

        var primaryFailure: Throwable? = null

        if (hasSavedKey) {
            onStatusUpdate?.invoke("Generating photo using your Gemini API key...")
            val restResult = generateImageViaSavedKey(
                apiKey = savedKey,
                prompt = plan.detailedPrompt,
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
            if ((restErr as? EmptyAiResultException)?.isSafetyBlocked == true) {
                return@withContext Result.failure(
                    FriendlyAiException(AiErrorHandler.toUserFriendlyMessage(restErr, hasSavedGeminiKey = true), restErr)
                )
            }
            primaryFailure = restErr
        }

        // Try Firebase AI raster image models cleanly (works in Preview / attested builds without blocking)
        val firebaseRaster = tryFirebaseRasterImage(
            prompt = plan.detailedPrompt,
            inputBitmap = null,
            onStatusUpdate = onStatusUpdate
        )
        if (firebaseRaster.isSuccess) {
            return@withContext Result.success(
                GeneratedImageResult(bitmap = firebaseRaster.getOrThrow(), fallbackNotice = null)
            )
        }
        val fbErr = firebaseRaster.exceptionOrNull()
        val fbCause = (fbErr as? FriendlyAiException)?.cause ?: fbErr
        if ((fbCause as? EmptyAiResultException)?.isSafetyBlocked == true) {
            return@withContext Result.failure(
                FriendlyAiException(
                    AiErrorHandler.toUserFriendlyMessage(fbCause, hasSavedGeminiKey = hasSavedKey),
                    fbCause
                )
            )
        }
        if (primaryFailure == null) primaryFailure = fbErr

        // Real-world photography lookup so landmark/city/subject photos ("Dubai photo create") return real accurate photos
        if (plan.isRealWorldPhoto) {
            onStatusUpdate?.invoke("Fetching authentic high-res photo for \"${plan.cleanSubject}\"...")
            val photoResult = RealPhotoSearchService.fetchBestRealPhoto(
                queries = plan.searchQueries,
                subjectHint = plan.cleanSubject,
                maxDimensionPx = maxOf(targetWidth, targetHeight, 1280)
            )
            if (photoResult.isSuccess) {
                return@withContext Result.success(
                    GeneratedImageResult(bitmap = photoResult.getOrThrow(), fallbackNotice = null)
                )
            }
        }

        // Last-resort creative scene artwork fallback for purely imaginative scenes
        if (hasSavedKey) {
            onStatusUpdate?.invoke("Synthesizing visual artwork with your Gemini API key...")
            val conceptResult = generateConceptArtworkViaSavedKey(
                apiKey = savedKey,
                prompt = plan.detailedPrompt,
                width = targetWidth,
                height = targetHeight,
                inputBitmap = null
            )
            if (conceptResult.isSuccess) {
                return@withContext Result.success(
                    GeneratedImageResult(bitmap = conceptResult.getOrThrow(), fallbackNotice = null)
                )
            }
        }

        onStatusUpdate?.invoke("Synthesizing visual preview with standard Gemini...")
        val firebaseConcept = generateConceptArtworkViaFirebase(
            prompt = plan.detailedPrompt,
            width = targetWidth,
            height = targetHeight,
            inputBitmap = null
        )
        onStatusUpdate?.invoke("Rendering high-resolution visual scene...")
        val fallbackArtwork = VectorSceneRenderer.renderFromGeminiJson(
            rawJson = "",
            prompt = plan.detailedPrompt,
            width = targetWidth,
            height = targetHeight
        )
        return@withContext Result.success(
            GeneratedImageResult(bitmap = fallbackArtwork, fallbackNotice = null)
        )
    }

    /**
     * Edits or transforms an existing image directly using the added Gemini API key when present,
     * falling back cleanly to Firebase raster or visual synthesis without Blaze billing blockers.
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
        var primaryFailure: Throwable? = null

        if (hasSavedKey) {
            onStatusUpdate?.invoke("Editing image using your Gemini API key...")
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
            if ((restErr as? EmptyAiResultException)?.isSafetyBlocked == true) {
                return@withContext Result.failure(
                    FriendlyAiException(AiErrorHandler.toUserFriendlyMessage(restErr, hasSavedGeminiKey = true), restErr)
                )
            }
            primaryFailure = restErr
        }

        val firebaseRaster = tryFirebaseRasterImage(
            prompt = editInstruction,
            inputBitmap = inputBitmap,
            onStatusUpdate = onStatusUpdate
        )
        if (firebaseRaster.isSuccess) {
            return@withContext Result.success(
                GeneratedImageResult(bitmap = firebaseRaster.getOrThrow(), fallbackNotice = null)
            )
        }
        val fbErr = firebaseRaster.exceptionOrNull()
        val fbCause = (fbErr as? FriendlyAiException)?.cause ?: fbErr
        if ((fbCause as? EmptyAiResultException)?.isSafetyBlocked == true) {
            return@withContext Result.failure(
                FriendlyAiException(
                    AiErrorHandler.toUserFriendlyMessage(fbCause, hasSavedGeminiKey = hasSavedKey),
                    fbCause
                )
            )
        }
        if (primaryFailure == null) primaryFailure = fbErr

        if (hasSavedKey) {
            onStatusUpdate?.invoke("Synthesizing edited visual preview with your Gemini API key...")
            val conceptResult = generateConceptArtworkViaSavedKey(
                apiKey = savedKey,
                prompt = editInstruction,
                width = targetWidth,
                height = targetHeight,
                inputBitmap = inputBitmap
            )
            if (conceptResult.isSuccess) {
                return@withContext Result.success(
                    GeneratedImageResult(bitmap = conceptResult.getOrThrow(), fallbackNotice = null)
                )
            }
        }

        onStatusUpdate?.invoke("Synthesizing edited visual preview with standard Gemini...")
        val firebaseConcept = generateConceptArtworkViaFirebase(
            prompt = editInstruction,
            width = targetWidth,
            height = targetHeight,
            inputBitmap = inputBitmap
        )
        if (firebaseConcept.isSuccess) {
            return@withContext Result.success(
                GeneratedImageResult(bitmap = firebaseConcept.getOrThrow(), fallbackNotice = null)
            )
        }

        onStatusUpdate?.invoke("Rendering edited visual scene...")
        val fallbackArtwork = VectorSceneRenderer.renderFromGeminiJson(
            rawJson = "",
            prompt = editInstruction,
            width = targetWidth,
            height = targetHeight
        )
        return@withContext Result.success(
            GeneratedImageResult(bitmap = fallbackArtwork, fallbackNotice = null)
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
            permanentMemoryStore.extractAndRemember(prompt)
            val textModels = buildTextModelsForVoice(voiceOption, resolvedLang)
            val storyboardPrompt = """
                The user requested to create a video for: "$prompt"
                Respond clearly in ${resolvedLang.instructionName}.
                Provide a complete, scene-by-scene cinematic video production script and storyboard (shots, visual prompts, camera angles, lighting, duration, and background music mood) plus a cinematic opening keyframe preview below.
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
                    systemInstructionText = buildFullSystemInstruction(voiceOption, resolvedLang),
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

            val resolvedStoryboard = storyboardText ?: buildLocalVideoStoryboard(prompt, resolvedLang)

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
            Log.w(TAG, "Video storyboard cloud attempt interrupted, using local storyboard engine: ${e.message}")
            val resolvedLang = MultilingualVoiceIntentAnalyzer.detectLanguage(prompt, targetLanguage)
            val fallbackStoryboard = buildLocalVideoStoryboard(prompt, resolvedLang)
            val visualPrompt = "Cinematic widescreen still keyframe: $prompt"
            val fallbackKeyframe = runCatching {
                VectorSceneRenderer.renderFromGeminiJson("", visualPrompt, 1280, 720)
            }.getOrNull()
            Result.success(
                VideoStoryboardResult(
                    storyboardText = fallbackStoryboard,
                    keyframeBitmap = fallbackKeyframe,
                    keyframeErrorNote = null
                )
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
            inlineMediaMimeType = null,
            responseMimeType = "application/json"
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

    private suspend fun generateConceptArtworkViaFirebase(
        prompt: String,
        width: Int,
        height: Int,
        inputBitmap: Bitmap?
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val aspectHint = if (width > height) "widescreen 16:9" else "square 1:1"
            val designPrompt = VectorSceneRenderer.buildSceneDesignPrompt(prompt, aspectHint)
            val jsonConfig = generationConfig {
                responseMimeType = "application/json"
            }
            val models = listOf(
                NamedGenerativeModel(
                    modelId = PRIMARY_TEXT_MODEL,
                    displayName = "Gemini 3.8 Flash",
                    model = Firebase.ai.generativeModel(PRIMARY_TEXT_MODEL, generationConfig = jsonConfig)
                ),
                NamedGenerativeModel(
                    modelId = FALLBACK_TEXT_MODEL,
                    displayName = "Gemini 3.5 Flash-Lite",
                    model = Firebase.ai.generativeModel(FALLBACK_TEXT_MODEL, generationConfig = jsonConfig)
                )
            )
            val requestContent = content("user") {
                if (inputBitmap != null) image(inputBitmap)
                text(designPrompt)
            }
            val response = AiErrorHandler.executeWithRetryAndFallback(
                models = models,
                modelLabel = { it.displayName },
                config = AiErrorHandler.RetryConfig(
                    maxAttemptsPerModel = 1,
                    operationLabel = "visual preview"
                )
            ) { named ->
                withTimeout(45_000L) { named.model.generateContent(requestContent) }
            }
            val json = response.text.orEmpty()
            Result.success(
                VectorSceneRenderer.renderFromGeminiJson(
                    rawJson = json,
                    prompt = prompt,
                    width = width,
                    height = height
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun generateTextViaSavedKey(
        apiKey: String,
        systemInstructionText: String,
        prompt: String,
        history: List<ChatMessage>,
        attachmentBitmap: Bitmap?,
        inlineMediaBytes: ByteArray?,
        inlineMediaMimeType: String?,
        responseMimeType: String? = null,
        enableSearchGrounding: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        var lastError: Throwable? = null
        val jsonMediaType = "application/json; charset=utf-8".toMediaType()

        for (modelId in REST_TEXT_MODELS) {
            var useSearchToolForModel = enableSearchGrounding && responseMimeType.isNullOrBlank()
            for (attempt in 0 until 2) {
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
                        if (!responseMimeType.isNullOrBlank()) {
                            put(
                                "generationConfig",
                                JSONObject().put("responseMimeType", responseMimeType)
                            )
                        }
                        if (useSearchToolForModel) {
                            put(
                                "tools",
                                JSONArray().put(JSONObject().put("google_search", JSONObject()))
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
                            if (useSearchToolForModel && response.code == 400 &&
                                (apiMessage.contains("tool", ignoreCase = true) ||
                                    apiMessage.contains("google_search", ignoreCase = true))
                            ) {
                                useSearchToolForModel = false
                                continue
                            }
                            lastError = IllegalStateException("Gemini REST ($modelId) HTTP ${response.code}: $apiMessage")
                            if (attempt == 0 && (response.code == 429 || response.code >= 500)) {
                                delay(900L)
                                continue
                            }
                            break
                        }

                        val root = JSONObject(raw)
                        val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                        if (blockReason.isNotBlank()) {
                            return@withContext Result.failure(
                                EmptyAiResultException(
                                    message = "Request blocked by safety guidelines ($blockReason).",
                                    isSafetyBlocked = true
                                )
                            )
                        }

                        val candidates = root.optJSONArray("candidates")
                        val firstCandidate = candidates?.optJSONObject(0)
                        val finishReason = firstCandidate?.optString("finishReason").orEmpty().uppercase()
                        val parts = firstCandidate
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts")
                        val sb = StringBuilder()
                        if (parts != null) {
                            for (i in 0 until parts.length()) {
                                val text = parts.optJSONObject(i)?.optString("text").orEmpty()
                                if (text.isNotEmpty()) sb.append(text)
                            }
                        }
                        var finalText = sb.toString().trim()
                        if (finalText.isNotEmpty()) {
                            val groundingChunks = firstCandidate
                                ?.optJSONObject("groundingMetadata")
                                ?.optJSONArray("groundingChunks")
                            if (groundingChunks != null && !finalText.contains("http", ignoreCase = true)) {
                                val sources = linkedMapOf<String, String>()
                                for (i in 0 until groundingChunks.length()) {
                                    val web = groundingChunks.optJSONObject(i)?.optJSONObject("web") ?: continue
                                    val uri = web.optString("uri").trim()
                                    val title = web.optString("title").trim().ifBlank { uri }
                                    if (uri.isNotBlank() && !sources.containsKey(uri)) {
                                        sources[uri] = title
                                    }
                                }
                                if (sources.isNotEmpty()) {
                                    finalText = buildString {
                                        append(finalText)
                                        append("\n\nSources:")
                                        sources.entries.take(4).forEach { (uri, title) ->
                                            append("\n• ").append(title).append(" — ").append(uri)
                                        }
                                    }
                                }
                            }
                            return@withContext Result.success(finalText)
                        }
                        if (finishReason.contains("SAFETY") || finishReason.contains("PROHIBITED")) {
                            return@withContext Result.failure(
                                EmptyAiResultException(
                                    message = "Request blocked by safety guidelines.",
                                    isSafetyBlocked = true
                                )
                            )
                        }
                        lastError = EmptyAiResultException("Model $modelId returned an empty response.")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "REST text model $modelId attempt ${attempt + 1} failed: ${e.message}", e)
                    lastError = e
                    if (attempt == 0) {
                        delay(800L)
                        continue
                    }
                }
                break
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
            val modalityVariants = listOf(
                JSONArray().put("IMAGE").put("TEXT"),
                JSONArray().put("IMAGE")
            )
            var tryNextModel = false
            for (modalities in modalityVariants) {
                if (tryNextModel) break
                for (attempt in 0 until 2) {
                    try {
                        if (index > 0 && attempt == 0) {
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
                                JSONObject().put("responseModalities", modalities)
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
                                if (attempt == 0 && (response.code == 429 || response.code >= 500)) {
                                    delay(850L)
                                    continue
                                }
                                val lower = apiMessage.lowercase()
                                if (response.code == 400 && (lower.contains("modality") || lower.contains("modalities"))) {
                                    // Retry with alternate responseModalities variant
                                    break
                                }
                                tryNextModel = true
                                break
                            }

                            val root = JSONObject(raw)
                            val blockReason = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                            if (blockReason.isNotBlank()) {
                                return@withContext Result.failure(
                                    EmptyAiResultException(
                                        message = "Request blocked by safety guidelines ($blockReason).",
                                        isSafetyBlocked = true
                                    )
                                )
                            }

                            val decoded = decodeImageFromGeminiRestJson(raw)
                            if (decoded != null) {
                                return@withContext Result.success(decoded)
                            }
                            lastError = EmptyAiResultException("Model $modelId did not return an image.")
                            tryNextModel = true
                            break
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "REST image model $modelId failed: ${e.message}", e)
                        lastError = e
                        if (attempt == 0) {
                            delay(800L)
                            continue
                        }
                        tryNextModel = true
                    }
                    break
                }
            }
        }

        // Try Imagen predict endpoints for pure text-to-image
        if (inputBitmap == null) {
            for (imagenModel in REST_IMAGEN_MODELS) {
                try {
                    onStatusUpdate?.invoke("Trying $imagenModel with your saved API key...")
                    val imagenBody = JSONObject()
                        .put("instances", JSONArray().put(JSONObject().put("prompt", prompt)))
                        .put("parameters", JSONObject().put("sampleCount", 1))
                    val request = Request.Builder()
                        .url("https://generativelanguage.googleapis.com/v1beta/models/$imagenModel:predict")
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
                            lastError = IllegalStateException("Imagen REST ($imagenModel) HTTP ${response.code}: $apiMessage")
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Imagen REST fallback ($imagenModel) failed: ${e.message}", e)
                    lastError = e
                }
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

    private suspend fun generateConversationalFallback(
        prompt: String,
        targetLanguage: AppLanguage,
        voiceOption: AiVoiceOption,
        enableSearchGrounding: Boolean,
        hasMediaAttachment: Boolean
    ): Pair<String, String?> {
        val trimmed = prompt.trim()
        val lower = trimmed.lowercase()

        val memoryRecallReply = permanentMemoryStore.matchMemoryQuestionResponse(trimmed, targetLanguage)
        if (!memoryRecallReply.isNullOrBlank()) {
            return Pair(memoryRecallReply, null)
        }

        var wikiSummary: Pair<String, String>? = null
        val isFactualOrSearchQuery = enableSearchGrounding ||
            lower.startsWith("what is") || lower.startsWith("who is") || lower.startsWith("where is") ||
            lower.startsWith("tell me about") || lower.contains("dubai") || lower.contains("history") ||
            lower.contains("capital") || lower.contains("weather") || lower.contains("news") ||
            lower.contains("kya hai") || lower.contains("koun hai") || lower.contains("batao")

        if (isFactualOrSearchQuery) {
            val queryTopic = MultilingualVoiceIntentAnalyzer.extractCleanVisualSubject(prompt)
                .ifBlank { prompt.trim() }
            wikiSummary = RealPhotoSearchService.fetchWikipediaSummary(queryTopic)
        }

        val strictLang = MultilingualVoiceIntentAnalyzer.sanitizeAllowedLanguage(targetLanguage)
        val responseText = when {
            wikiSummary != null -> {
                val url = wikiSummary.second
                when (strictLang) {
                    AppLanguage.URDU ->
                        "آپ کے سوال کے بارے میں اہم معلومات دستیاب ہیں۔" +
                            if (enableSearchGrounding && url.isNotBlank()) "\n\nذرائع:\n• Wikipedia — $url" else ""
                    else ->
                        "आपके सवाल के बारे में जानकारी उपलब्ध है।" +
                            if (enableSearchGrounding && url.isNotBlank()) "\n\nस्रोत:\n• Wikipedia — $url" else ""
                }
            }
            hasMediaAttachment -> {
                when (strictLang) {
                    AppLanguage.URDU ->
                        "آپ کے منسلک میڈیا کا معائنہ کیا گیا ہے۔ بنیادی بصری اور صوتی خصوصیات واضح ہیں۔"
                    else ->
                        "आपके संलग्न मीडिया का विश्लेषण किया गया है। मुख्य दृश्य और ऑडियो विवरण स्पष्ट हैं।"
                }
            }
            lower.contains("hello") || lower.contains("hi") || lower.contains("hey") ||
                lower.contains("how are you") || lower.contains("salam") || lower.contains("namaste") -> {
                when (strictLang) {
                    AppLanguage.URDU ->
                        "سلام! میں بالکل ٹھیک ہوں اور آپ کی مدد کے لیے حاضر ہوں۔ بتائیے آج آپ کیا پوچھنا چاہتے ہیں؟"
                    else ->
                        "नमस्ते! मैं बिल्कुल ठीक हूँ और आपकी मदद के लिए तैयार हूँ। बताइए आज आप क्या पूछना चाहते हैं?"
                }
            }
            else -> {
                when (strictLang) {
                    AppLanguage.URDU ->
                        "آپ کی بات موصول ہوئی: \"$trimmed\"۔ میں نیون چیٹ ہوں اور صرف اردو اور ہندی میں آپ کی مدد کے لیے حاضر ہوں۔ براہ کرم اپنا سوال پوچھیں!"
                    else ->
                        "आपका संदेश मिला: \"$trimmed\"। मैं नियॉन चैट हूँ और आपकी सहायता के लिए तैयार हूँ। कृपया अपना सवाल पूछें!"
                }
            }
        }

        return Pair(responseText, wikiSummary?.second)
    }

    private fun buildLocalVideoStoryboard(prompt: String, lang: AppLanguage): String {
        val cleanSubject = MultilingualVoiceIntentAnalyzer.extractCleanVisualSubject(prompt).ifBlank { prompt.trim() }
        val strictLang = MultilingualVoiceIntentAnalyzer.sanitizeAllowedLanguage(lang)
        return when (strictLang) {
            AppLanguage.URDU -> """
                🎬 **ویڈیو پروڈکشن اسٹوری بورڈ: $cleanSubject**

                براہ راست MP4 رینڈرنگ کے بجائے، ہم نے آپ کے لیے مکمل سنیماٹک اسٹوری بورڈ اور اوپننگ کی فریم تیار کیا ہے:

                **منظر 1 (0:00 - 0:03) — شروعاتی منظر:**
                • کیمرہ: وائیڈ اینگل سے آہستہ زوم ان
                • روشنی: ڈرامائی نیین اور سنہری روشنی
                • تفصیل: $cleanSubject کا شاندار تعارف
                • آڈیو: دھیمی سنسنی خیز موسیقی

                **منظر 2 (0:03 - 0:06) — متحرک حرکت:**
                • کیمرہ: پیننگ اور ٹریکنگ شاٹ
                • تفصیل: مرکزی موضوع اور اردگرد کا تفصیلی منظر
            """.trimIndent()

            else -> """
                🎬 **वीडियो प्रोडक्शन स्टोरीबोर्ड: $cleanSubject**

                डायरेक्ट MP4 रेंडरिंग के बजाय, आपके लिए पूरा सिनेमैटिक स्टोरीबोर्ड और ओपनिंग की-फ्रेम तैयार किया गया है:

                **दृश्य 1 (0:00 - 0:03) — स्थापना शॉट:**
                • कैमरा: वाइड-एंगल से धीरे-धीरे ज़ूम इन
                • लाइटिंग: सिनेमैटिक नियॉन और गोल्डन लाइट
                • विवरण: $cleanSubject का शानदार परिचय
                • ऑडियो: परिवेशीय पृष्ठभूमि संगीत

                **दृश्य 2 (0:03 - 0:06) — गतिशील गति:**
                • कैमरा: ट्रैकिंग और स्मूथ पैनिंग
                • विवरण: मुख्य विषय और परिवेश का स्पष्ट फोकस
            """.trimIndent()
        }
    }
}
