package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.config.CreatorIdentityConfig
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
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private const val TAG = "GeminiAiService"

private const val PRIMARY_TEXT_MODEL = "gemini-3.8-flash"
private const val FALLBACK_TEXT_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_IMAGE_MODEL = "gemini-nano-banana-2.1"
private const val FALLBACK_IMAGE_MODEL = "gemini-3.1-flash-lite-image"

class GeminiAiService(private val context: Context) {

    private fun buildTextModelsForVoice(
        voiceOption: AiVoiceOption,
        targetLanguage: AppLanguage = AppLanguage.AUTO
    ): List<Pair<String, GenerativeModel>> {
        val instruction = content {
            text(
                CreatorIdentityConfig.buildSystemInstructionBlock(
                    voiceStylePrompt = voiceOption.stylePrompt,
                    targetLanguageInstruction = targetLanguage.instructionName
                )
            )
        }
        val primary = Firebase.ai.generativeModel(
            modelName = PRIMARY_TEXT_MODEL,
            systemInstruction = instruction
        )
        val fallback = Firebase.ai.generativeModel(
            modelName = FALLBACK_TEXT_MODEL,
            systemInstruction = instruction
        )
        return listOf(
            PRIMARY_TEXT_MODEL to primary,
            FALLBACK_TEXT_MODEL to fallback
        )
    }

    /**
     * Classifies natural spoken commands (English, Hindi, Urdu, Arabic) using fast local rules
     * reinforced by Gemini semantic JSON classification to detect image generation requests
     * and translate non-English visual prompts into vivid English image prompts.
     */
    suspend fun analyzeVoiceIntent(
        text: String,
        selectedLanguage: AppLanguage = AppLanguage.AUTO
    ): VoiceIntentResult = withContext(Dispatchers.IO) {
        val fastResult = MultilingualVoiceIntentAnalyzer.analyzeFast(text, selectedLanguage)
        if (!MultilingualVoiceIntentAnalyzer.mightBeImplicitImageCommand(text) &&
            fastResult.intent != VoiceIntentType.IMAGE_GENERATION
        ) {
            return@withContext fastResult
        }

        try {
            val classifierConfig = generationConfig {
                responseMimeType = "application/json"
            }
            val classifierModels = listOf(
                PRIMARY_TEXT_MODEL to Firebase.ai.generativeModel(PRIMARY_TEXT_MODEL, generationConfig = classifierConfig),
                FALLBACK_TEXT_MODEL to Firebase.ai.generativeModel(FALLBACK_TEXT_MODEL, generationConfig = classifierConfig)
            )
            val prompt = """
                Classify the user's spoken/written request across English, Hindi, Urdu, or Arabic.
                Return ONLY valid JSON with keys:
                - "intent": one of "IMAGE_GENERATION", "GREETING", "QUESTION_OR_EDUCATION"
                - "language": one of "en", "hi", "ur", "ar"
                - "english_image_prompt": if intent is "IMAGE_GENERATION", a detailed visual English prompt for image generation; otherwise "".
                Rule: If the user asks to create/draw/generate/make/show a photo, picture, drawing, artwork, or visual scene (including Hindi तस्वीर/फोटो बनाओ, Urdu تصویر/فوٹو بناؤ, Arabic ارسم/اصنع/ولد صورة), choose "IMAGE_GENERATION". If they are asking an educational question *about* photography/images, choose "QUESTION_OR_EDUCATION".
                User message: "$text"
            """.trimIndent()

            val response = AiErrorHandler.executeWithRetryAndFallback(
                models = classifierModels,
                modelLabel = { it.first },
                config = AiErrorHandler.RetryConfig(maxAttemptsPerModel = 1)
            ) { (_, model) ->
                withTimeout(12_000L) { model.generateContent(prompt) }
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
                "IMAGE_GENERATION" -> VoiceIntentType.IMAGE_GENERATION
                "GREETING" -> VoiceIntentType.GREETING
                else -> if (fastResult.intent == VoiceIntentType.IMAGE_GENERATION) {
                    VoiceIntentType.IMAGE_GENERATION
                } else {
                    VoiceIntentType.QUESTION_OR_EDUCATION
                }
            }

            VoiceIntentResult(
                intent = resolvedIntent,
                detectedLanguage = if (selectedLanguage != AppLanguage.AUTO) selectedLanguage else resolvedLang,
                imagePrompt = if (resolvedIntent == VoiceIntentType.IMAGE_GENERATION) {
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

    // Image generating model (gemini-nano-banana-2.1)
    private val primaryImageGenModel: GenerativeModel by lazy {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
        }
        Firebase.ai.generativeModel(
            modelName = PRIMARY_IMAGE_MODEL,
            generationConfig = config
        )
    }

    // Supported fallback image model (gemini-3.1-flash-lite-image)
    private val fallbackImageGenModel: GenerativeModel by lazy {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
        }
        Firebase.ai.generativeModel(
            modelName = FALLBACK_IMAGE_MODEL,
            generationConfig = config
        )
    }

    private val imageGenModels: List<Pair<String, GenerativeModel>> by lazy {
        listOf(
            PRIMARY_IMAGE_MODEL to primaryImageGenModel,
            FALLBACK_IMAGE_MODEL to fallbackImageGenModel
        )
    }

    /**
     * Streams conversation response from Gemini with multi-turn history,
     * automatic exponential backoff retry, and fallback to another supported Gemini model.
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

        val retryConfig = AiErrorHandler.RetryConfig(
            maxAttemptsPerModel = 2,
            initialDelayMs = 1_200L,
            maxDelayMs = 6_000L
        )

        var lastError: Throwable? = null
        var succeeded = false

        modelLoop@ for ((modelIndex, modelPair) in textChatModels.withIndex()) {
            val (modelName, model) = modelPair
            for (attempt in 0 until retryConfig.maxAttemptsPerModel) {
                var emittedAnyChunk = false
                try {
                    withTimeout(60_000L) {
                        val chat = model.startChat(history = historyContents)
                        chat.sendMessageStream(currentInput).collect { chunk: GenerateContentResponse ->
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
                    succeeded = true
                    break@modelLoop
                } catch (e: TimeoutCancellationException) {
                    lastError = e
                    Log.w(TAG, "Stream timeout on $modelName (attempt ${attempt + 1})", e)
                    if (emittedAnyChunk) {
                        throw FriendlyAiException(AiErrorHandler.toUserFriendlyMessage(e), e)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    Log.w(TAG, "Stream error on $modelName (attempt ${attempt + 1}): ${e.message}", e)
                    if (emittedAnyChunk || !AiErrorHandler.isTransientOrHighDemand(e)) {
                        throw FriendlyAiException(AiErrorHandler.toUserFriendlyMessage(e), e)
                    }
                }

                // Backoff or fallback before next attempt
                val hasMoreAttemptsOnCurrent = attempt + 1 < retryConfig.maxAttemptsPerModel
                val hasFallbackModel = modelIndex + 1 < textChatModels.size
                if (hasMoreAttemptsOnCurrent) {
                    val delayMs = AiErrorHandler.computeBackoffDelayMs(attempt, retryConfig)
                    onStatusUpdate?.invoke("High demand — retrying automatically...")
                    kotlinx.coroutines.delay(delayMs)
                } else if (hasFallbackModel) {
                    onStatusUpdate?.invoke("Switching to backup Gemini model...")
                    kotlinx.coroutines.delay(400L)
                }
            }
        }

        if (!succeeded) {
            val finalError = lastError ?: IllegalStateException("Unable to generate response.")
            throw FriendlyAiException(AiErrorHandler.toUserFriendlyMessage(finalError), finalError)
        }
    }

    /**
     * Generates a realistic image using gemini-nano-banana-2.1 with retry and fallback support.
     */
    suspend fun generateImage(
        prompt: String,
        onStatusUpdate: ((String) -> Unit)? = null
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val bitmap = AiErrorHandler.executeWithRetryAndFallback(
                models = imageGenModels,
                modelLabel = { it.first },
                config = AiErrorHandler.RetryConfig(
                    maxAttemptsPerModel = 2,
                    initialDelayMs = 1_500L,
                    maxDelayMs = 6_000L
                ),
                onStatusUpdate = onStatusUpdate
            ) { (_, model) ->
                val response = withTimeout(60_000L) {
                    model.generateContent(prompt)
                }
                val imagePart = response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                imagePart?.image ?: throw IllegalStateException("No image was returned by the image model.")
            }
            Result.success(bitmap)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation error", e)
            Result.failure(FriendlyAiException(AiErrorHandler.toUserFriendlyMessage(e), e))
        }
    }

    /**
     * Edits or generates image-to-image using gemini-nano-banana-2.1 with retry and fallback support.
     */
    suspend fun editImage(
        inputBitmap: Bitmap,
        editInstruction: String,
        onStatusUpdate: ((String) -> Unit)? = null
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        try {
            val bitmap = AiErrorHandler.executeWithRetryAndFallback(
                models = imageGenModels,
                modelLabel = { it.first },
                config = AiErrorHandler.RetryConfig(
                    maxAttemptsPerModel = 2,
                    initialDelayMs = 1_500L,
                    maxDelayMs = 6_000L
                ),
                onStatusUpdate = onStatusUpdate
            ) { (_, model) ->
                val response = withTimeout(60_000L) {
                    model.generateContent(
                        content {
                            image(inputBitmap)
                            text(editInstruction)
                        }
                    )
                }
                val imagePart = response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()
                imagePart?.image ?: throw IllegalStateException("No edited image returned.")
            }
            Result.success(bitmap)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image edit failed", e)
            Result.failure(FriendlyAiException(AiErrorHandler.toUserFriendlyMessage(e), e))
        }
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
