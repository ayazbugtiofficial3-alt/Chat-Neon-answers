package com.example.ai

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.example.BuildConfig
import com.example.model.GeneratedMusicTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val TAG = "MusicGenerationService"
private const val DEFAULT_HF_HOST = "huggingface.co"
private const val PLACEHOLDER_KEY = "MY_MUSIC_API_KEY"

class MusicNotConfiguredException(message: String) : Exception(message)

class MusicGenerationService(private val context: Context) {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    fun isConfigured(): Boolean {
        val url = BuildConfig.MUSIC_API_URL.trim()
        val key = BuildConfig.MUSIC_API_KEY.trim()
        if (url.isBlank() || !url.startsWith("https://")) return false
        val usesDefaultHf = url.contains(DEFAULT_HF_HOST, ignoreCase = true)
        return if (usesDefaultHf) {
            key.isNotBlank() && key != PLACEHOLDER_KEY
        } else {
            // Custom server-side endpoint holds credentials on the server
            true
        }
    }

    suspend fun generateMusic(
        prompt: String,
        onStatusUpdate: ((String) -> Unit)? = null
    ): Result<GeneratedMusicTrack> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(
                MusicNotConfiguredException(
                    "AI music generation requires configuring MUSIC_API_KEY (or a server-side MUSIC_API_URL) in the AI Studio Secrets panel."
                )
            )
        }

        val apiUrl = BuildConfig.MUSIC_API_URL.trim()
        val apiKey = BuildConfig.MUSIC_API_KEY.trim()
        val jsonPayload = JSONObject().put("inputs", prompt).toString()
        val mediaType = "application/json; charset=utf-8".toMediaType()

        var lastError: Throwable? = null
        val maxAttempts = 3

        for (attempt in 0 until maxAttempts) {
            try {
                onStatusUpdate?.invoke(
                    if (attempt == 0) "Composing original track..." else "Warming up music model (attempt ${attempt + 1})..."
                )

                val requestBuilder = Request.Builder()
                    .url(apiUrl)
                    .post(jsonPayload.toRequestBody(mediaType))
                    .header("Accept", "audio/*")

                if (apiKey.isNotBlank() && apiKey != PLACEHOLDER_KEY) {
                    requestBuilder.header("Authorization", "Bearer $apiKey")
                }

                client.newCall(requestBuilder.build()).execute().use { response ->
                    val contentType = response.header("Content-Type").orEmpty()
                    val bodyBytes = response.body?.bytes()

                    if (response.isSuccessful && bodyBytes != null && bodyBytes.isNotEmpty()) {
                        // Validate response isn't JSON error disguised with 200
                        if (contentType.contains("application/json", ignoreCase = true)) {
                            val errText = String(bodyBytes)
                            throw IllegalStateException("Music service returned an error: $errText")
                        }

                        val ext = when {
                            contentType.contains("mpeg", ignoreCase = true) || contentType.contains("mp3", ignoreCase = true) -> "mp3"
                            contentType.contains("flac", ignoreCase = true) -> "flac"
                            contentType.contains("ogg", ignoreCase = true) -> "ogg"
                            else -> "wav"
                        }
                        val mime = contentType.substringBefore(";").ifBlank { "audio/$ext" }

                        val musicDir = File(context.filesDir, "neon_chat_music")
                        if (!musicDir.exists()) musicDir.mkdirs()

                        val fileName = "neon_music_${UUID.randomUUID().toString().take(8)}.$ext"
                        val outFile = File(musicDir, fileName)
                        FileOutputStream(outFile).use { it.write(bodyBytes) }

                        return@withContext Result.success(
                            GeneratedMusicTrack(
                                fileUri = Uri.fromFile(outFile).toString(),
                                fileName = fileName,
                                mimeType = mime,
                                prompt = prompt
                            )
                        )
                    }

                    val errorBodyStr = bodyBytes?.let { String(it) }.orEmpty()
                    Log.w(TAG, "Music API HTTP ${response.code}: $errorBodyStr")

                    if (response.code == 401 || response.code == 403) {
                        return@withContext Result.failure(
                            MusicNotConfiguredException("Music API authentication failed (HTTP ${response.code}). Please verify MUSIC_API_KEY in AI Studio Secrets.")
                        )
                    }

                    if ((response.code == 503 || response.code == 429) && attempt + 1 < maxAttempts) {
                        val estimatedSec = runCatching {
                            JSONObject(errorBodyStr).optDouble("estimated_time", 4.0)
                        }.getOrDefault(4.0)
                        val waitMs = (estimatedSec.coerceIn(2.0, 12.0) * 1000).toLong()
                        onStatusUpdate?.invoke("Music engine busy — retrying shortly...")
                        delay(waitMs)
                        lastError = IllegalStateException("Music service temporarily busy (HTTP ${response.code}).")
                        continue
                    }

                    lastError = IllegalStateException("Music generation failed (HTTP ${response.code}).")
                    break
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Music generation request failed on attempt ${attempt + 1}", e)
                lastError = e
                if (attempt + 1 < maxAttempts) {
                    delay(1_500L * (attempt + 1))
                }
            }
        }

        val capturedError = lastError
        val friendly = when (capturedError) {
            is MusicNotConfiguredException -> capturedError.message ?: "AI music generation is not configured."
            else -> "Unable to generate music right now. Please check your connection or try again in a moment."
        }
        Result.failure(IllegalStateException(friendly, capturedError))
    }

    suspend fun saveMusicToMediaStore(fileUri: String, title: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val sourceFile = File(URI(fileUri))
            if (!sourceFile.exists()) return@withContext false

            val ext = sourceFile.extension.ifBlank { "wav" }
            val mime = when (ext.lowercase()) {
                "mp3" -> "audio/mpeg"
                "flac" -> "audio/flac"
                "ogg" -> "audio/ogg"
                else -> "audio/wav"
            }

            val cleanTitle = title.replace(Regex("[^a-zA-Z0-9_\\- ]"), "").take(32).trim().ifBlank { "NeonTrack" }
            val displayName = "${cleanTitle}_${System.currentTimeMillis()}.$ext"

            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Audio.Media.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/NeonChat")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
            }

            val uri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext false

            context.contentResolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                context.contentResolver.update(uri, values, null, null)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save music to MediaStore", e)
            false
        }
    }
}
