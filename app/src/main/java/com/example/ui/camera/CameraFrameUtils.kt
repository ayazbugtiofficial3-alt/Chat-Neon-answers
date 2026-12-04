package com.example.ui.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import androidx.camera.core.ImageProxy
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * Pure parsed output from Live Camera Vision Gemini response.
 */
data class LiveVisionParsedResult(
    val detectedLabel: String,
    val spokenText: String,
    val hasNewChange: Boolean
)

/**
 * Pure JVM-testable throttling, deduplication, and response parsing logic for
 * continuous real-time Live Camera Vision streaming.
 */
object LiveCameraThrottler {

    fun normalizeObjectLabel(label: String?): String {
        if (label.isNullOrBlank()) return ""
        return label.lowercase()
            .replace(Regex("[^a-z0-9\\u0900-\\u097F\\u0600-\\u06FF\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun shouldTriggerPassiveAnalysis(
        isActive: Boolean,
        isAnalyzing: Boolean,
        isSpeaking: Boolean,
        isUserAsking: Boolean,
        nowMs: Long,
        lastAnalysisMs: Long,
        minIntervalMs: Long = 1_200L
    ): Boolean {
        if (!isActive || isAnalyzing || isSpeaking || isUserAsking) return false
        return (nowMs - lastAnalysisMs) >= minIntervalMs
    }

    fun shouldSpeakPassiveResult(
        parsed: LiveVisionParsedResult,
        lastSpokenLabel: String?,
        lastSpokenText: String?,
        lastSpokenAtMs: Long,
        nowMs: Long,
        repeatCooldownMs: Long = 8_500L
    ): Boolean {
        val spoken = parsed.spokenText.trim()
        if (spoken.isBlank()) return false

        val normalizedNew = normalizeObjectLabel(parsed.detectedLabel)
        val normalizedOld = normalizeObjectLabel(lastSpokenLabel)

        if (normalizedOld.isBlank()) return true
        if (parsed.hasNewChange && normalizedNew.isNotBlank() && normalizedNew != normalizedOld) {
            return true
        }
        val cooldownElapsed = (nowMs - lastSpokenAtMs) >= repeatCooldownMs
        return cooldownElapsed && spoken != lastSpokenText?.trim()
    }

    fun parseLiveVisionResponse(
        rawText: String,
        previousLabel: String?
    ): LiveVisionParsedResult {
        val cleanedRaw = rawText
            .replace("**", "")
            .replace("__", "")
            .replace("`", "")
            .trim()

        if (cleanedRaw.isBlank()) {
            return LiveVisionParsedResult(
                detectedLabel = previousLabel?.takeIf { it.isNotBlank() } ?: "लाइव दृश्य",
                spokenText = "",
                hasNewChange = false
            )
        }

        val lines = cleanedRaw.lines().map { it.trim() }.filter { it.isNotBlank() }
        var extractedObject: String? = null
        val replyLines = mutableListOf<String>()

        for (line in lines) {
            when {
                line.startsWith("OBJECT:", ignoreCase = true) -> {
                    extractedObject = line.substringAfter(":").trim()
                }
                line.startsWith("REPLY:", ignoreCase = true) -> {
                    val after = line.substringAfter(":").trim()
                    if (after.isNotBlank()) replyLines.add(after)
                }
                else -> replyLines.add(line)
            }
        }

        val rawObj = extractedObject.orEmpty().trim()
        val unchangedToken = rawObj.equals("SAME", ignoreCase = true) ||
            rawObj.equals("UNCHANGED", ignoreCase = true) ||
            rawObj.equals("NONE", ignoreCase = true)

        val resolvedLabel = when {
            unchangedToken -> previousLabel?.takeIf { it.isNotBlank() } ?: "लाइव दृश्य"
            rawObj.isNotBlank() -> rawObj.take(48)
            !previousLabel.isNullOrBlank() -> previousLabel
            else -> {
                val firstSentence = cleanedRaw.split(Regex("[.!?।۔]")).firstOrNull().orEmpty().trim()
                firstSentence.split(" ").take(4).joinToString(" ").ifBlank { "लाइव दृश्य" }
            }
        }

        val spokenText = replyLines.joinToString(" ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { if (unchangedToken) "" else cleanedRaw }

        val prevNorm = normalizeObjectLabel(previousLabel)
        val newNorm = normalizeObjectLabel(resolvedLabel)
        val hasNewChange = !unchangedToken && (prevNorm.isBlank() || (newNorm.isNotBlank() && newNorm != prevNorm))

        return LiveVisionParsedResult(
            detectedLabel = resolvedLabel,
            spokenText = spokenText,
            hasNewChange = hasNewChange
        )
    }
}

/**
 * Safely converts a CameraX [ImageProxy] (YUV_420_888 or RGBA_8888) to an upright,
 * compact [Bitmap] without GPU/emulator stride corruption, always closing the ImageProxy.
 */
fun imageProxyToScaledBitmap(
    imageProxy: ImageProxy,
    maxDimensionPx: Int = 512
): Bitmap? {
    return try {
        val baseBitmap = if (imageProxy.format == ImageFormat.YUV_420_888 && imageProxy.planes.size >= 3) {
            yuv420ToBitmap(imageProxy)
        } else {
            imageProxy.toBitmap()
        } ?: return null

        val rotation = imageProxy.imageInfo.rotationDegrees
        val maxSide = max(baseBitmap.width, baseBitmap.height).coerceAtLeast(1)
        val scale = if (maxSide > maxDimensionPx) {
            maxDimensionPx.toFloat() / maxSide.toFloat()
        } else {
            1f
        }

        if (rotation == 0 && scale >= 0.99f) {
            return baseBitmap
        }

        val matrix = Matrix().apply {
            if (rotation != 0) {
                postRotate(rotation.toFloat())
            }
            if (scale < 0.99f) {
                postScale(scale, scale)
            }
        }
        val transformed = Bitmap.createBitmap(
            baseBitmap,
            0,
            0,
            baseBitmap.width,
            baseBitmap.height,
            matrix,
            true
        )
        if (transformed !== baseBitmap) {
            baseBitmap.recycle()
        }
        transformed
    } catch (_: Throwable) {
        null
    } finally {
        imageProxy.close()
    }
}

private fun yuv420ToBitmap(image: ImageProxy): Bitmap? {
    val width = image.width
    val height = image.height
    if (width <= 0 || height <= 0) return null

    val yPlane = image.planes[0]
    val uPlane = image.planes[1]
    val vPlane = image.planes[2]

    val yBuffer = yPlane.buffer.apply { rewind() }
    val uBuffer = uPlane.buffer.apply { rewind() }
    val vBuffer = vPlane.buffer.apply { rewind() }

    val yRowStride = yPlane.rowStride
    val yPixelStride = yPlane.pixelStride
    val uvRowStride = uPlane.rowStride
    val uvPixelStride = uPlane.pixelStride

    val nv21 = ByteArray(width * height * 3 / 2)

    // Copy Y plane respecting rowStride and pixelStride
    var pos = 0
    if (yPixelStride == 1 && yRowStride == width) {
        yBuffer.get(nv21, 0, width * height)
        pos = width * height
    } else {
        val rowBytes = ByteArray(yRowStride)
        for (row in 0 until height) {
            val bytesToRead = minOf(yRowStride, yBuffer.remaining())
            yBuffer.get(rowBytes, 0, bytesToRead)
            for (col in 0 until width) {
                nv21[pos++] = rowBytes[col * yPixelStride]
            }
        }
    }

    // Interleave V and U planes into NV21 (VU pairs) respecting strides
    val chromaHeight = height / 2
    val chromaWidth = width / 2
    val vRow = ByteArray(uvRowStride)
    val uRow = ByteArray(uvRowStride)
    for (row in 0 until chromaHeight) {
        val vRead = minOf(uvRowStride, vBuffer.remaining())
        val uRead = minOf(uvRowStride, uBuffer.remaining())
        if (vRead <= 0 || uRead <= 0) break
        vBuffer.get(vRow, 0, vRead)
        uBuffer.get(uRow, 0, uRead)
        for (col in 0 until chromaWidth) {
            val idx = col * uvPixelStride
            nv21[pos++] = if (idx < vRead) vRow[idx] else 0
            nv21[pos++] = if (idx < uRead) uRow[idx] else 0
        }
    }

    val yuvImage = YuvImage(nv21, ImageFormat.NV21, width, height, null)
    val out = ByteArrayOutputStream()
    yuvImage.compressToJpeg(Rect(0, 0, width, height), 80, out)
    val jpegBytes = out.toByteArray()
    return BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
}
