package com.example.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val PHOTO_SEARCH_TAG = "RealPhotoSearch"
private const val USER_AGENT = "NeonChatAndroid/1.0 (https://github.com/ayazbugtiofficial3-alt/Chat-Neon-answers)"

/**
 * Retrieves authentic, high-resolution photographs over HTTPS using Wikipedia PageImages
 * and Wikimedia Commons when native raster AI models are quota/tier-limited, ensuring
 * landmark & real-world photo requests (e.g. "Dubai photo create") produce real, accurate photos.
 */
object RealPhotoSearchService {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private data class PhotoCandidate(
        val url: String,
        val title: String,
        val width: Int,
        val height: Int,
        val score: Int
    )

    private val blockedFileTokens = listOf(
        ".svg", ".pdf", ".tiff", ".tif", ".webm", ".ogv", ".gif",
        "flag_of", "flag of", "coat_of_arms", "coat of arms", "locator_map",
        "map_of", "diagram", "logo", "emblem", "icon", "seal_of",
        "population", "chart", "signature", "disambig"
    )

    fun buildFallbackSearchQueries(rawPrompt: String): List<String> {
        val clean = MultilingualVoiceIntentAnalyzer.extractCleanVisualSubject(rawPrompt)
        val queries = linkedSetOf<String>()
        if (clean.isNotBlank()) {
            val lower = clean.lowercase()
            when {
                lower.contains("dubai") -> {
                    queries.add("Burj Khalifa Dubai skyline")
                    queries.add("Dubai Marina cityscape")
                    queries.add("Downtown Dubai")
                }
                else -> {
                    queries.add(clean)
                    if (!lower.contains("photo") && !lower.contains("view")) {
                        queries.add("$clean landscape view")
                    }
                }
            }
            queries.add(clean)
        }
        val trimmedRaw = rawPrompt.trim()
        if (trimmedRaw.isNotBlank()) {
            queries.add(trimmedRaw)
        }
        return queries.toList()
    }

    suspend fun fetchBestRealPhoto(
        queries: List<String>,
        subjectHint: String = "",
        maxDimensionPx: Int = 1600
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        val cleanHintWords = subjectHint.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 }

        val candidates = mutableListOf<PhotoCandidate>()
        for (query in queries.distinct().take(4)) {
            val cleanQuery = query.trim()
            if (cleanQuery.isEmpty()) continue
            runCatching {
                candidates.addAll(searchWikipediaPageImages(cleanQuery, cleanHintWords))
            }.onFailure { if (it is CancellationException) throw it }

            if (candidates.any { it.score >= 120 && it.width >= 900 }) break

            runCatching {
                candidates.addAll(searchWikimediaCommonsImages(cleanQuery, cleanHintWords))
            }.onFailure { if (it is CancellationException) throw it }

            if (candidates.any { it.score >= 120 && it.width >= 900 }) break
        }

        val sorted = candidates
            .distinctBy { it.url }
            .sortedWith(compareByDescending<PhotoCandidate> { it.score }.thenByDescending { it.width })

        for (candidate in sorted.take(5)) {
            val bmp = downloadAndDecodeBitmap(candidate.url, maxDimensionPx)
            if (bmp != null) {
                return@withContext Result.success(bmp)
            }
        }

        Result.failure(IllegalStateException("No matching real photograph found for query."))
    }

    private fun searchWikipediaPageImages(query: String, hintWords: List<String>): List<PhotoCandidate> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://en.wikipedia.org/w/api.php?action=query&generator=search&gsrsearch=$encoded" +
            "&gsrlimit=6&prop=pageimages&piprop=thumbnail|original&pithumbsize=1280&format=json"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        val results = mutableListOf<PhotoCandidate>()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val raw = resp.body?.string().orEmpty()
            val pages = JSONObject(raw).optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
            val keys = pages.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val page = pages.optJSONObject(key) ?: continue
                val pageTitle = page.optString("title")
                val indexOrder = page.optInt("index", 10)
                val thumb = page.optJSONObject("thumbnail")
                val orig = page.optJSONObject("original")

                val imgObj = if (thumb != null && thumb.optInt("width", 0) >= 500) thumb else orig ?: thumb ?: continue
                val imgUrl = imgObj.optString("source")
                val w = imgObj.optInt("width", 0)
                val h = imgObj.optInt("height", 0)
                if (!isPhotographicCandidate(imgUrl, pageTitle, w, h)) continue

                var score = 110 - (indexOrder * 8)
                val titleLower = "$pageTitle $imgUrl".lowercase()
                hintWords.forEach { hw ->
                    if (titleLower.contains(hw)) score += 20
                }
                if (w >= 900) score += 15
                if (imgUrl.endsWith(".jpg", ignoreCase = true) || imgUrl.endsWith(".jpeg", ignoreCase = true)) {
                    score += 15
                }
                results.add(PhotoCandidate(imgUrl, pageTitle, w, h, score))
            }
        }
        return results
    }

    private fun searchWikimediaCommonsImages(query: String, hintWords: List<String>): List<PhotoCandidate> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6" +
            "&gsrsearch=$encoded&gsrlimit=10&prop=imageinfo&iiprop=url|mime|size&iiurlwidth=1280&format=json"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()

        val results = mutableListOf<PhotoCandidate>()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val raw = resp.body?.string().orEmpty()
            val pages = JSONObject(raw).optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
            val keys = pages.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val page = pages.optJSONObject(key) ?: continue
                val pageTitle = page.optString("title")
                val indexOrder = page.optInt("index", 10)
                val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                val mime = info.optString("mime").lowercase()
                if (mime != "image/jpeg" && mime != "image/png" && mime != "image/webp") continue

                val imgUrl = info.optString("thumburl").ifBlank { info.optString("url") }
                val w = info.optInt("thumbwidth", info.optInt("width", 0))
                val h = info.optInt("thumbheight", info.optInt("height", 0))
                if (!isPhotographicCandidate(imgUrl, pageTitle, w, h)) continue

                var score = 95 - (indexOrder * 6)
                val combined = "$pageTitle $imgUrl".lowercase()
                hintWords.forEach { hw ->
                    if (combined.contains(hw)) score += 18
                }
                if (mime == "image/jpeg") score += 20
                if (w >= 900) score += 15
                results.add(PhotoCandidate(imgUrl, pageTitle, w, h, score))
            }
        }
        return results
    }

    private fun isPhotographicCandidate(url: String, title: String, width: Int, height: Int): Boolean {
        if (url.isBlank() || !url.startsWith("https://")) return false
        if (width in 1..449 || height in 1..299) return false
        val lower = "$url $title".lowercase()
        if (blockedFileTokens.any { lower.contains(it) }) return false
        return true
    }

    private fun downloadAndDecodeBitmap(url: String, maxDim: Int): Bitmap? {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                if (bytes.isEmpty() || bytes.size > 14 * 1024 * 1024) return null

                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
                if (decoded.width <= maxDim && decoded.height <= maxDim) {
                    decoded
                } else {
                    val ratio = decoded.width.toFloat() / decoded.height.toFloat()
                    val targetW = if (ratio >= 1f) maxDim else (maxDim * ratio).toInt().coerceAtLeast(1)
                    val targetH = if (ratio >= 1f) (maxDim / ratio).toInt().coerceAtLeast(1) else maxDim
                    Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                        if (it !== decoded) decoded.recycle()
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(PHOTO_SEARCH_TAG, "Failed downloading photo candidate $url: ${e.message}")
            null
        }
    }

    /**
     * Fetches factual topic summary and article URL from Wikipedia over HTTPS without requiring API keys or App Check.
     * Returns Pair(extract, pageUrl) or null if not found.
     */
    suspend fun fetchWikipediaSummary(topic: String): Pair<String, String>? = withContext(Dispatchers.IO) {
        val cleanTopic = MultilingualVoiceIntentAnalyzer.extractCleanVisualSubject(topic).ifBlank { topic.trim() }
        if (cleanTopic.isBlank()) return@withContext null

        return@withContext try {
            val encoded = URLEncoder.encode(cleanTopic.replace(' ', '_'), "UTF-8")
            val url = "https://en.wikipedia.org/api/rest_v1/page/summary/$encoded"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                val extract = json.optString("extract").trim()
                val pageUrl = json.optJSONObject("content_urls")
                    ?.optJSONObject("desktop")
                    ?.optString("page")
                    .orEmpty()
                    .ifBlank { "https://en.wikipedia.org/wiki/$encoded" }

                if (extract.length >= 25) {
                    Pair(extract, pageUrl)
                } else null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(PHOTO_SEARCH_TAG, "Wikipedia summary fetch failed for $topic: ${e.message}")
            null
        }
    }
}
