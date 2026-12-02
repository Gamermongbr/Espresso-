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

class PipedStreamConnector(
    private val httpClient: OkHttpClient
) : StreamConnector {

    override val id: ConnectorPreference = ConnectorPreference.PIPED
    override val displayName: String = "Piped"

    @Volatile
    private var instances: List<String> = listOf(
        "https://pipedapi.kavin.rocks",
        "https://pipedapi-libre.kavin.rocks",
        "https://pipedapi.adminforge.de",
        "https://api.piped.private.coffee",
        "https://pipedapi.leptons.xyz",
        "https://api.piped.yt"
    )

    @Volatile
    private var hasRefreshed = false

    override suspend fun resolveAudio(
        title: String,
        artist: String,
        durationSec: Int,
        quality: AudioQualityPreference
    ): ResolvedStream? = withContext(Dispatchers.IO) {
        refreshInstancesIfNeeded()
        val query = "$title $artist".trim()
        for (base in instances.take(6)) {
            val videoId = searchBestVideoId(base, query, title, artist, durationSec, "music_songs")
                ?: searchBestVideoId(base, query, title, artist, durationSec, "videos")
                ?: continue
            val stream = fetchStreams(base, videoId, quality, needVideo = false)
            if (stream != null) return@withContext stream
        }
        null
    }

    override suspend fun resolveVideo(
        title: String,
        artist: String,
        durationSec: Int
    ): ResolvedStream? = withContext(Dispatchers.IO) {
        refreshInstancesIfNeeded()
        val query = "$title $artist official music video".trim()
        for (base in instances.take(6)) {
            val videoId = searchBestVideoId(base, query, title, artist, durationSec, "videos")
                ?: continue
            val stream = fetchStreams(base, videoId, AudioQualityPreference.HIGH, needVideo = true)
            if (stream != null) return@withContext stream
        }
        null
    }

    private fun refreshInstancesIfNeeded() {
        if (hasRefreshed) return
        hasRefreshed = true
        runCatching {
            val req = Request.Builder()
                .url("https://piped-instances.kavin.rocks/")
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return
                val body = resp.body?.string() ?: return
                val arr = JSONArray(body)
                val live = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val apiUrl = obj.optString("api_url").trimEnd('/')
                        val upToDate = obj.optBoolean("up_to_date", true)
                        if (apiUrl.startsWith("https://") && upToDate) {
                            add(apiUrl)
                        }
                    }
                }
                if (live.isNotEmpty()) {
                    instances = (live + instances).distinct()
                }
            }
        }
    }

    private fun searchBestVideoId(
        baseUrl: String,
        query: String,
        targetTitle: String,
        targetArtist: String,
        targetDurationSec: Int,
        filter: String
    ): String? {
        val url = "$baseUrl/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("filter", filter)
            .build()
            .toString()

        val body = executeGet(url) ?: return null
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val items = root.optJSONArray("items") ?: return null

        var bestId: String? = null
        var bestScore = 25

        for (i in 0 until minOf(items.length(), 10)) {
            val item = items.optJSONObject(i) ?: continue
            val rawUrl = item.optString("url")
            val vidId = rawUrl.substringAfter("v=", "").substringBefore("&").takeIf { it.isNotBlank() }
                ?: continue
            val candTitle = item.optString("title")
            val candArtist = item.optString("uploaderName")
            val candDur = item.optInt("duration", 0)

            val score = TrackMatcher.scoreCandidate(
                targetTitle = targetTitle,
                targetArtist = targetArtist,
                targetDurationSec = targetDurationSec,
                candTitle = candTitle,
                candArtist = candArtist,
                candDurationSec = candDur
            )
            if (score > bestScore) {
                bestScore = score
                bestId = vidId
            }
        }
        return bestId
    }

    private fun fetchStreams(
        baseUrl: String,
        videoId: String,
        quality: AudioQualityPreference,
        needVideo: Boolean
    ): ResolvedStream? {
        val body = executeGet("$baseUrl/streams/$videoId") ?: return null
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null

        val audioStreams = root.optJSONArray("audioStreams")
        val videoStreams = root.optJSONArray("videoStreams")

        var bestVideoUrl: String? = null
        if (videoStreams != null) {
            val muxedCandidates = buildList {
                for (i in 0 until videoStreams.length()) {
                    val obj = videoStreams.optJSONObject(i) ?: continue
                    val url = obj.optString("url")
                    val videoOnly = obj.optBoolean("videoOnly", true)
                    val mime = obj.optString("mimeType").lowercase()
                    val height = obj.optInt("height", 0)
                    if (!videoOnly && url.startsWith("http") && mime.contains("mp4")) {
                        add(height to url)
                    }
                }
            }.sortedByDescending { it.first }
            for ((_, candidate) in muxedCandidates) {
                val verified = StreamProber.verifyPlayableUrl(httpClient, candidate)
                if (verified != null) {
                    bestVideoUrl = verified
                    break
                }
            }
        }

        if (needVideo && bestVideoUrl != null) {
            return ResolvedStream(
                audioUrl = bestVideoUrl,
                videoUrl = bestVideoUrl,
                connectorName = displayName,
                qualityLabel = "HD Video",
                mimeType = "video/mp4",
                fileExtension = "mp4"
            )
        }

        if (audioStreams != null) {
            val audioCandidates = buildList {
                for (i in 0 until audioStreams.length()) {
                    val obj = audioStreams.optJSONObject(i) ?: continue
                    val url = obj.optString("url")
                    val mime = obj.optString("mimeType").lowercase()
                    val bitrate = obj.optInt("bitrate", 0)
                    if (url.startsWith("http")) {
                        val isM4a = mime.contains("mp4") || mime.contains("m4a")
                        add(Triple(isM4a, bitrate, Pair(url, mime)))
                    }
                }
            }.sortedWith(
                compareByDescending<Triple<Boolean, Int, Pair<String, String>>> { it.first }
                    .thenByDescending {
                        if (quality == AudioQualityPreference.BALANCED && it.second in 96_000..170_000) {
                            it.second + 1_000_000
                        } else {
                            it.second
                        }
                    }
            )

            for ((isM4a, bitrate, pair) in audioCandidates) {
                val verified = StreamProber.verifyPlayableUrl(httpClient, pair.first) ?: continue
                val kbps = (bitrate / 1000).coerceAtLeast(128)
                return ResolvedStream(
                    audioUrl = verified,
                    videoUrl = bestVideoUrl,
                    connectorName = displayName,
                    qualityLabel = if (isM4a) "${kbps}k M4A" else "${kbps}k Audio",
                    mimeType = if (isM4a) "audio/mp4" else pair.second,
                    fileExtension = if (isM4a) "m4a" else "webm"
                )
            }
        }

        if (bestVideoUrl != null) {
            return ResolvedStream(
                audioUrl = bestVideoUrl,
                videoUrl = bestVideoUrl,
                connectorName = displayName,
                qualityLabel = "MP4 Stream",
                mimeType = "video/mp4",
                fileExtension = "mp4"
            )
        }

        return null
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
