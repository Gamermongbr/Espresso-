package com.example.data.connectors

import android.util.Base64
import com.example.data.model.AudioQualityPreference
import com.example.data.model.ConnectorPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

class MonochromeHifiConnector(
    private val httpClient: OkHttpClient
) : StreamConnector {

    override val id: ConnectorPreference = ConnectorPreference.MONOCHROME
    override val displayName: String = "Monochrome Hi-Fi"

    @Volatile
    private var dynamicNodes: List<String> = listOf(
        "https://api.monochrome.tf",
        "https://frankfurt-1.monochrome.tf",
        "https://singapore-1.monochrome.tf",
        "https://ohio-1.monochrome.tf",
        "https://wolf.qqdl.site",
        "https://maus.qqdl.site",
        "https://vogel.qqdl.site",
        "https://katze.qqdl.site",
        "https://hund.qqdl.site",
        "https://tidal.kinoplus.online"
    )

    @Volatile
    private var hasRefreshedNodes = false

    override suspend fun resolveAudio(
        title: String,
        artist: String,
        durationSec: Int,
        quality: AudioQualityPreference
    ): ResolvedStream? = withContext(Dispatchers.IO) {
        refreshInstancesIfNeeded()
        val query = "$title $artist".trim()
        val requestedQuality = when (quality) {
            AudioQualityPreference.LOSSLESS -> "LOSSLESS"
            AudioQualityPreference.HIGH -> "HIGH"
            AudioQualityPreference.BALANCED -> "LOW"
        }

        for (base in dynamicNodes.take(6)) {
            val matchedTrackId = searchBestTrackId(base, query, title, artist, durationSec) ?: continue
            val resolved = fetchStreamForTrackId(base, matchedTrackId, requestedQuality)
                ?: if (requestedQuality == "LOSSLESS") fetchStreamForTrackId(base, matchedTrackId, "HIGH") else null
            if (resolved != null) return@withContext resolved
        }
        null
    }

    private fun refreshInstancesIfNeeded() {
        if (hasRefreshedNodes) return
        hasRefreshedNodes = true
        runCatching {
            val req = Request.Builder()
                .url("https://raw.githubusercontent.com/monochrome-music/monochrome/main/INSTANCES.md")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return
                val body = resp.body?.string() ?: return
                val discovered = Regex("https://[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}")
                    .findAll(body)
                    .map { it.value.trimEnd('/') }
                    .filter { url ->
                        !url.contains("github", true) &&
                            !url.contains("discord", true) &&
                            (url.contains("monochrome", true) ||
                                url.contains("qqdl", true) ||
                                url.contains("hifi", true) ||
                                url.contains("kinoplus", true) ||
                                url.contains("api.", true))
                    }
                    .distinct()
                    .toList()
                if (discovered.isNotEmpty()) {
                    dynamicNodes = (discovered + dynamicNodes).distinct()
                }
            }
        }
    }

    private fun searchBestTrackId(
        baseUrl: String,
        query: String,
        targetTitle: String,
        targetArtist: String,
        targetDurationSec: Int
    ): String? {
        val searchUrl = "$baseUrl/search/".toHttpUrl().newBuilder()
            .addQueryParameter("s", query)
            .build()
            .toString()

        val body = executeGet(searchUrl) ?: return null
        val root = JSONObject(body)
        val dataObj = root.optJSONObject("data")
        val items = dataObj?.optJSONArray("items")
            ?: root.optJSONArray("items")
            ?: return null

        var bestId: String? = null
        var bestScore = 30

        for (i in 0 until minOf(items.length(), 10)) {
            val item = items.optJSONObject(i) ?: continue
            val itemId = item.optString("id").takeIf { it.isNotBlank() } ?: continue
            val itemTitle = item.optString("title")
            val itemDur = item.optInt("duration", 0)
            val itemArtist = extractArtistName(item)

            val score = TrackMatcher.scoreCandidate(
                targetTitle = targetTitle,
                targetArtist = targetArtist,
                targetDurationSec = targetDurationSec,
                candTitle = itemTitle,
                candArtist = itemArtist,
                candDurationSec = itemDur
            )
            if (score > bestScore) {
                bestScore = score
                bestId = itemId
            }
        }
        return bestId
    }

    private fun fetchStreamForTrackId(
        baseUrl: String,
        trackId: String,
        qualityParam: String
    ): ResolvedStream? {
        val trackUrl = "$baseUrl/track/".toHttpUrl().newBuilder()
            .addQueryParameter("id", trackId)
            .addQueryParameter("quality", qualityParam)
            .build()
            .toString()

        val body = executeGet(trackUrl) ?: return null
        val root = JSONObject(body)
        val data = root.optJSONObject("data") ?: root

        var streamUrl: String? = data.optString("OriginalTrackUrl").takeIf { it.startsWith("http") }
        var mimeType = "audio/mp4"
        var ext = "m4a"

        if (streamUrl == null) {
            val manifestB64 = data.optString("manifest")
            if (manifestB64.isNotBlank()) {
                val decoded = runCatching {
                    String(Base64.decode(manifestB64, Base64.DEFAULT), Charsets.UTF_8)
                }.getOrNull()
                if (!decoded.isNullOrBlank() && decoded.trimStart().startsWith("{")) {
                    val manifestJson = JSONObject(decoded)
                    mimeType = manifestJson.optString("mimeType").ifBlank { "audio/mp4" }
                    if (mimeType.contains("flac", true)) ext = "flac"
                    val urls = manifestJson.optJSONArray("urls")
                    if (urls != null && urls.length() > 0) {
                        streamUrl = urls.optString(0).takeIf { it.startsWith("http") }
                    }
                }
            }
        }

        val candidate = streamUrl ?: return null
        val verified = StreamProber.verifyPlayableUrl(httpClient, candidate) ?: return null
        val label = if (ext == "flac") "FLAC Hi-Fi" else "320k AAC"
        return ResolvedStream(
            audioUrl = verified,
            connectorName = displayName,
            qualityLabel = label,
            mimeType = mimeType,
            fileExtension = ext
        )
    }

    private fun extractArtistName(item: JSONObject): String {
        val single = item.optJSONObject("artist")?.optString("name").orEmpty()
        if (single.isNotBlank()) return single
        val arr: JSONArray? = item.optJSONArray("artists")
        if (arr != null && arr.length() > 0) {
            val names = (0 until arr.length()).mapNotNull { idx ->
                arr.optJSONObject(idx)?.optString("name")?.takeIf { it.isNotBlank() }
            }
            if (names.isNotEmpty()) return names.joinToString(", ")
        }
        return ""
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
