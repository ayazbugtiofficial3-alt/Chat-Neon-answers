package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class AppStorageBreakdown(
    val cacheBytes: Long = 0L,
    val mediaBytes: Long = 0L,
    val settingsAndDataBytes: Long = 0L
) {
    val totalBytes: Long
        get() = cacheBytes + mediaBytes + settingsAndDataBytes

    fun formattedTotal(): String = formatBytes(totalBytes)
    fun formattedCache(): String = formatBytes(cacheBytes)
    fun formattedMedia(): String = formatBytes(mediaBytes)
    fun formattedSettingsAndData(): String = formatBytes(settingsAndDataBytes)

    companion object {
        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 KB"
            val kb = bytes / 1024.0
            if (kb < 1024.0) {
                return String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
            }
            val mb = kb / 1024.0
            if (mb < 1024.0) {
                return String.format(Locale.US, "%.2f MB", mb)
            }
            val gb = mb / 1024.0
            return String.format(Locale.US, "%.2f GB", gb)
        }
    }
}

object AppStorageHelper {

    suspend fun inspectStorage(context: Context): AppStorageBreakdown = withContext(Dispatchers.IO) {
        val cacheBytes = directorySize(context.cacheDir) + directorySize(context.codeCacheDir)
        val imagesDir = File(context.filesDir, "neon_chat_images")
        val mediaDir = File(context.filesDir, "neon_chat_media")
        val musicDir = File(context.filesDir, "neon_chat_music")
        val mediaBytes = directorySize(imagesDir) + directorySize(mediaDir) + directorySize(musicDir)

        val dataStoreDir = File(context.filesDir, "datastore")
        val sharedPrefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
        val avatarsDir = File(context.filesDir, "avatars")
        val settingsAndDataBytes = directorySize(dataStoreDir) +
            directorySize(sharedPrefsDir) +
            directorySize(avatarsDir)

        AppStorageBreakdown(
            cacheBytes = cacheBytes,
            mediaBytes = mediaBytes,
            settingsAndDataBytes = settingsAndDataBytes
        )
    }

    suspend fun clearCache(context: Context): Long = withContext(Dispatchers.IO) {
        val before = directorySize(context.cacheDir) + directorySize(context.codeCacheDir)
        deleteChildren(context.cacheDir)
        deleteChildren(context.codeCacheDir)
        val after = directorySize(context.cacheDir) + directorySize(context.codeCacheDir)
        (before - after).coerceAtLeast(0L)
    }

    /**
     * Clears temporary caches and locally cached AI generated images/media/music
     * while preserving saved user profile, Gmail login, language, voice, and theme settings.
     */
    suspend fun clearMediaAndCacheStorage(context: Context): Long = withContext(Dispatchers.IO) {
        val before = inspectStorage(context)
        deleteChildren(context.cacheDir)
        deleteChildren(context.codeCacheDir)
        deleteChildren(File(context.filesDir, "neon_chat_images"))
        deleteChildren(File(context.filesDir, "neon_chat_media"))
        deleteChildren(File(context.filesDir, "neon_chat_music"))
        val after = inspectStorage(context)
        (before.totalBytes - after.totalBytes).coerceAtLeast(0L)
    }

    private fun directorySize(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) return file.length()
        val children = file.listFiles() ?: return 0L
        var total = 0L
        for (child in children) {
            total += if (child.isDirectory) directorySize(child) else child.length()
        }
        return total
    }

    private fun deleteChildren(dir: File?) {
        if (dir == null || !dir.exists() || !dir.isDirectory) return
        val children = dir.listFiles() ?: return
        for (child in children) {
            runCatching { child.deleteRecursively() }
        }
    }
}
