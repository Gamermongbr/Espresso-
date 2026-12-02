package com.example.data.connectors

import com.example.data.model.AudioQualityPreference
import com.example.data.model.ConnectorPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

class SaavnStreamConnector(
    private val httpClient: OkHttpClient
) : StreamConnector {

    override val id: ConnectorPreference = ConnectorPreference.SAAVN
    override val displayName: String = "Saavn 320k"

    private val mirrors = listOf(
        "https://saavn.sumit.co/api",
        "https://jiosaavn-api-privatecvc2.vercel.app/api",
        "https://saavn.dev/api"
    )

    override suspend fun resolveAudio(
        title: String,
        artist: String,
        durationSec: Int,
        quality: AudioQualityPreference
    ): ResolvedStream? = withContext(Dispatchers.IO) {
        val query = "$title $artist".trim()
        val preferredBitrate = when (quality) {
            AudioQualityPreference.BALANCED -> "160kbps"
            AudioQualityPreference.HIGH, AudioQualityPreference.LOSSLESS -> "320kbps"
        }

        for (base in mirrors) {
            val searchUrl = "$base/search/songs".toHttpUrl().newBuilder()
                .addQueryParameter("query", query)
                .addQueryParameter("limit", "8")
                .build()
                .toString()

            val body = executeGet(searchUrl) ?: continue
            val root = runCatching { JSONObject(body) }.getOrNull() ?: continue
            val results = root.optJSONObject("data")?.optJSONArray("results") ?: continue

            var bestSong: JSONObject? = null
            var bestScore = 35

            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val candTitle = item.optString("name").ifBlank { item.optString("title") }
                val candDur = item.optInt("duration", 0)
                val candArtist = extractArtists(item)
                val score = TrackMatcher.scoreCandidate(
                    targetTitle = title,
                    targetArtist = artist,
                    targetDurationSec = durationSec,
                    candTitle = candTitle,
                    candArtist = candArtist,
                    candDurationSec = candDur
                )
                if (score > bestScore) {
                    bestScore = score
                    bestSong = item
                }
            }

            val song = bestSong ?: continue
            val downloads = song.optJSONArray("downloadUrl") ?: continue
            val chosenUrl = pickDownloadUrl(downloads, preferredBitrate) ?: continue
            val verified = StreamProber.verifyPlayableUrl(httpClient, chosenUrl) ?: continue
            return@withContext ResolvedStream(
                audioUrl = verified,
                connectorName = displayName,
                qualityLabel = if (preferredBitrate == "160kbps") "160k AAC" else "320k AAC",
                mimeType = "audio/mp4",
                fileExtension = "m4a"
            )
        }
        null
    }

    private fun extractArtists(item: JSONObject): String {
        val artistsObj = item.optJSONObject("artists")
        val primaryArr: JSONArray? = artistsObj?.optJSONArray("primary")
        if (primaryArr != null && primaryArr.length() > 0) {
            val names = (0 until primaryArr.length()).mapNotNull { idx ->
                primaryArr.optJSONObject(idx)?.optString("name")?.takeIf { it.isNotBlank() }
            }
            if (names.isNotEmpty()) return names.joinToString(", ")
        }
        return item.optString("primaryArtists")
    }

    private fun pickDownloadUrl(downloads: JSONArray, preferredQuality: String): String? {
        val entries = buildList {
            for (i in 0 until downloads.length()) {
                val obj = downloads.optJSONObject(i) ?: continue
                val q = obj.optString("quality")
                val u = obj.optString("url").ifBlank { obj.optString("link") }
                if (u.startsWith("http")) add(q to u)
            }
        }
        if (entries.isEmpty()) return null
        return entries.firstOrNull { it.first.equals(preferredQuality, true) }?.second
            ?: entries.firstOrNull { it.first.contains("320") }?.second
            ?: entries.firstOrNull { it.first.contains("160") }?.second
            ?: entries.last().second
    }

    private fun executeGet(url: String): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "Nocturne/1.0")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }
}
