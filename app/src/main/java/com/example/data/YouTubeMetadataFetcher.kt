package com.example.data

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val TAG = "YouTubeMetaFetcher"

object YouTubeMetadataFetcher {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val videoIdPatterns = listOf(
        Regex("(?:youtube\\.com/watch\\?.*v=|youtu\\.be/|youtube\\.com/embed/|youtube\\.com/live/|youtube\\.com/shorts/)([A-Za-z0-9_-]{11})")
    )

    fun extractVideoId(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        for (pattern in videoIdPatterns) {
            val match = pattern.find(trimmed)
            if (match != null) return match.groupValues[1]
        }
        return null
    }

    fun isValidYouTubeUrl(rawUrl: String): Boolean = extractVideoId(rawUrl) != null

    suspend fun fetchMetadata(rawUrl: String): Result<YouTubeMeta> = withContext(Dispatchers.IO) {
        val videoId = extractVideoId(rawUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("Please enter a valid YouTube video link."))

        val canonicalUrl = "https://www.youtube.com/watch?v=$videoId"
        val encodedUrl = URLEncoder.encode(canonicalUrl, "UTF-8")
        val oEmbedUrl = "https://www.youtube.com/oembed?url=$encodedUrl&format=json"

        try {
            val request = Request.Builder()
                .url(oEmbedUrl)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Could not load video details (HTTP ${response.code}).")
                    )
                }
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                val title = json.optString("title", "YouTube Lecture").trim()
                val author = json.optString("author_name", "").trim()
                val thumb = json.optString(
                    "thumbnail_url",
                    "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                ).trim()

                Result.success(
                    YouTubeMeta(
                        videoUrl = canonicalUrl,
                        videoId = videoId,
                        title = title,
                        channelName = author,
                        thumbnailUrl = thumb
                    )
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to fetch YouTube oEmbed metadata", e)
            Result.failure(e)
        }
    }
}
