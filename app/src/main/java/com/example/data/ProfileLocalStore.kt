package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.model.UserProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Durable, synchronous local profile persistence per account (or "guest").
 * Copies picked avatar images into app-private storage so URIs never expire
 * across restarts and UI updates immediately even before/without cloud upload.
 */
class ProfileLocalStore(private val context: Context) {

    private val prefs by lazy {
        context.getSharedPreferences("neon_chat_local_profiles", Context.MODE_PRIVATE)
    }

    private fun scopeId(userId: String?): String =
        userId?.trim()?.takeIf { it.isNotEmpty() } ?: "guest"

    fun loadProfile(userId: String?): UserProfile? {
        val scope = scopeId(userId)
        val name = prefs.getString("${scope}_display_name", null)?.takeIf { it.isNotBlank() }
        val photo = prefs.getString("${scope}_photo_url", null)?.takeIf { it.isNotBlank() }
        val email = prefs.getString("${scope}_email", null)?.takeIf { it.isNotBlank() }
        val updatedSec = prefs.getLong("${scope}_updated_sec", 0L)

        // Verify local file URIs still exist on disk
        val validPhoto = photo?.let { url ->
            if (url.startsWith("file://")) {
                val f = runCatching { File(Uri.parse(url).path.orEmpty()) }.getOrNull()
                if (f != null && f.exists() && f.length() > 0L) url else null
            } else {
                url
            }
        }

        if (name == null && validPhoto == null && email == null) return null
        return UserProfile(
            userId = scope,
            displayName = name,
            email = email,
            photoUrl = validPhoto,
            updatedAt = if (updatedSec > 0L) Timestamp(updatedSec, 0) else null
        )
    }

    fun hasPendingCloudSync(userId: String?): Boolean {
        val scope = scopeId(userId)
        return prefs.getBoolean("${scope}_pending_cloud_sync", false)
    }

    fun markCloudSynced(userId: String?) {
        val scope = scopeId(userId)
        prefs.edit().putBoolean("${scope}_pending_cloud_sync", false).commit()
    }

    fun getUpdatedAtMsSync(userId: String?): Long {
        val scope = scopeId(userId)
        return prefs.getLong("${scope}_updated_ms", 0L)
    }

    fun saveProfile(
        userId: String?,
        displayName: String?,
        photoUrl: String?,
        email: String?,
        markPendingCloudSync: Boolean = false
    ): UserProfile {
        val scope = scopeId(userId)
        val nowMs = System.currentTimeMillis()
        val nowSec = (nowMs / 1000L).coerceAtLeast(1L)
        prefs.edit().apply {
            if (!displayName.isNullOrBlank()) putString("${scope}_display_name", displayName.trim())
            if (!photoUrl.isNullOrBlank()) putString("${scope}_photo_url", photoUrl.trim())
            if (!email.isNullOrBlank()) putString("${scope}_email", email.trim())
            putLong("${scope}_updated_sec", nowSec)
            putLong("${scope}_updated_ms", nowMs)
            putBoolean("${scope}_pending_cloud_sync", markPendingCloudSync)
        }.commit()

        return UserProfile(
            userId = scope,
            displayName = displayName?.trim()?.takeIf { it.isNotBlank() },
            email = email?.trim()?.takeIf { it.isNotBlank() },
            photoUrl = photoUrl?.trim()?.takeIf { it.isNotBlank() },
            updatedAt = Timestamp(nowSec, 0)
        )
    }

    suspend fun savePickedAvatarLocally(userId: String?, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Unable to read selected image.")
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: throw IllegalStateException("Selected file is not a valid image.")

            val maxDim = 512
            val scale = minOf(
                maxDim.toFloat() / decoded.width.coerceAtLeast(1),
                maxDim.toFloat() / decoded.height.coerceAtLeast(1),
                1f
            )
            val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            } else {
                decoded
            }

            val scope = scopeId(userId)
            val avatarDir = File(context.filesDir, "avatars")
            if (!avatarDir.exists()) avatarDir.mkdirs()

            // Remove old cached local avatars for this user scope
            avatarDir.listFiles()?.forEach { oldFile ->
                if (oldFile.name.startsWith("avatar_${scope}_")) {
                    runCatching { oldFile.delete() }
                }
            }

            val outFile = File(avatarDir, "avatar_${scope}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()

            Uri.fromFile(outFile).toString()
        }
    }
}
