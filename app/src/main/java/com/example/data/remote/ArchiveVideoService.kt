package com.example.data.remote

import com.example.data.model.NocturneTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class ArchiveVideoClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    suspend fun fetchMusicVideos(query: String? = null, rows: Int = 14): List<NocturneTrack> =
        withContext(Dispatchers.IO) {
            val luceneQuery = if (query.isNullOrBlank()) {
                "mediatype:movies AND (subject:(\"music video\" OR \"live music\" OR \"concert\")) AND format:MP4"
            } else {
                val safe = query.trim().replace("\"", "")
                "mediatype:movies AND (title:(\"$safe\") OR subject:(\"$safe\")) AND (subject:(\"music\" OR \"concert\" OR \"music video\") OR title:(\"music\")) AND format:MP4"
            }

            val url = "https://archive.org/advancedsearch.php".toHttpUrl().newBuilder()
                .addQueryParameter("q", luceneQuery)
                .addQueryParameter("fl[]", "identifier")
                .addQueryParameter("fl[]", "title")
                .addQueryParameter("fl[]", "creator")
                .addQueryParameter("fl[]", "downloads")
                .addQueryParameter("sort[]", "downloads desc")
                .addQueryParameter("rows", rows.toString())
                .addQueryParameter("page", "1")
                .addQueryParameter("output", "json")
                .build()

            val searchBody = executeGet(url.toString()) ?: return@withContext emptyList()
            val root = JSONObject(searchBody)
            val docs = root.optJSONObject("response")?.optJSONArray("docs") ?: return@withContext emptyList()

            val candidates = mutableListOf<Triple<String, String, Long>>()
            for (i in 0 until docs.length()) {
                val doc = docs.optJSONObject(i) ?: continue
                val id = doc.optString("identifier").takeIf { it.isNotBlank() } ?: continue
                val title = extractFlexibleString(doc, "title") ?: continue
                val downloads = doc.optLong("downloads", 0L)
                candidates.add(Triple(id, title, downloads))
            }

            coroutineScope {
                candidates.take(12).map { (identifier, fallbackTitle, downloads) ->
                    async {
                        resolveVideoItem(identifier, fallbackTitle, downloads)
                    }
                }.awaitAll().filterNotNull()
            }
        }

    private fun resolveVideoItem(
        identifier: String,
        fallbackTitle: String,
        downloads: Long
    ): NocturneTrack? {
        val metadataUrl = "https://archive.org/metadata/$identifier"
        val body = executeGet(metadataUrl) ?: return null
        val json = JSONObject(body)
        val metadata = json.optJSONObject("metadata")
        val files = json.optJSONArray("files") ?: return null

        var bestMp4Name: String? = null
        var bestLengthSec = 0
        var bestScore = -1

        for (i in 0 until files.length()) {
            val fileObj = files.optJSONObject(i) ?: continue
            val name = fileObj.optString("name")
            if (!name.endsWith(".mp4", ignoreCase = true)) continue
            val sizeBytes = fileObj.optString("size").toLongOrNull() ?: 0L
            // Prefer reasonable streaming bitrate derivatives under 250 MB
            val format = fileObj.optString("format")
            val score = when {
                sizeBytes in 1_000_000L..120_000_000L && format.contains("h.264", true) -> 100
                sizeBytes in 1_000_000L..180_000_000L && format.contains("MPEG4", true) -> 90
                sizeBytes in 500_000L..250_000_000L -> 70
                else -> 30
            }
            if (score > bestScore) {
                bestScore = score
                bestMp4Name = name
                bestLengthSec = parseDurationSeconds(fileObj.optString("length"))
            }
        }

        val mp4File = bestMp4Name ?: return null
        val encodedFile = URLEncoder.encode(mp4File, "UTF-8").replace("+", "%20")
        val streamUrl = "https://archive.org/download/$identifier/$encodedFile"
        val title = metadata?.let { extractFlexibleString(it, "title") } ?: fallbackTitle
        val creator = metadata?.let { extractFlexibleString(it, "creator") } ?: "Archive Session"
        val license = metadata?.let { extractFlexibleString(it, "licenseurl") }
            ?.let { if (it.contains("creativecommons", true)) "Creative Commons Video" else "Public Domain Video" }
            ?: "Open Licensed Video"

        return NocturneTrack(
            id = "ia_$identifier",
            title = title,
            artist = creator,
            artistHandle = identifier,
            artworkUrl = "https://archive.org/services/img/$identifier",
            streamUrl = streamUrl,
            videoStreamUrl = streamUrl,
            durationSec = if (bestLengthSec > 0) bestLengthSec else 180,
            genre = "Music Video",
            mood = "Live & Visual",
            playCount = downloads,
            sourceLabel = "Archive CC Video",
            licenseInfo = license,
            isVideo = true
        )
    }

    private fun executeGet(url: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }

    private fun extractFlexibleString(obj: JSONObject, key: String): String? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val arr: JSONArray? = obj.optJSONArray(key)
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotEmpty()) return item
            }
            return null
        }
        return obj.optString(key).trim().takeIf { it.isNotEmpty() }
    }

    private fun parseDurationSeconds(raw: String): Int {
        if (raw.isBlank()) return 0
        raw.toDoubleOrNull()?.let { return it.toInt() }
        val parts = raw.split(":").mapNotNull { it.toDoubleOrNull()?.toInt() }
        return when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> 0
        }
    }
}
