package com.example.data.connectors

import com.example.data.model.AudioQualityPreference
import com.example.data.model.ConnectorPreference
import com.example.data.model.NocturneTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.util.concurrent.atomic.AtomicBoolean

class NewPipeOkHttpDownloader(
    private val client: OkHttpClient
) : Downloader() {

    override fun execute(request: Request): Response {
        val reqHeaders = Headers.Builder().apply {
            request.headers().forEach { (key, values) ->
                values.forEach { value -> add(key, value) }
            }
            if (!request.headers().containsKey("User-Agent")) {
                add(
                    "User-Agent",
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
                )
            }
        }.build()

        val body = request.dataToSend()?.let { bytes ->
            bytes.toRequestBody(null)
        }

        val okReq = okhttp3.Request.Builder()
            .url(request.url())
            .headers(reqHeaders)
            .method(request.httpMethod(), body)
            .build()

        client.newCall(okReq).execute().use { resp ->
            val bodyString = resp.body?.string().orEmpty()
            return Response(
                resp.code,
                resp.message,
                resp.headers.toMultimap(),
                bodyString,
                resp.request.url.toString()
            )
        }
    }
}

object NewPipeBootstrap {
    private val initialized = AtomicBoolean(false)

    fun ensureInit(httpClient: OkHttpClient) {
        if (initialized.compareAndSet(false, true)) {
            runCatching {
                NewPipe.init(NewPipeOkHttpDownloader(httpClient))
            }.onFailure {
                initialized.set(false)
            }
        }
    }
}

class YouTubeNewPipeConnector(
    private val httpClient: OkHttpClient
) : StreamConnector {

    override val id: ConnectorPreference = ConnectorPreference.YOUTUBE
    override val displayName: String = "YouTube Engine"

    override suspend fun resolveAudio(
        title: String,
        artist: String,
        durationSec: Int,
        quality: AudioQualityPreference
    ): ResolvedStream? = withContext(Dispatchers.IO) {
        NewPipeBootstrap.ensureInit(httpClient)
        val query = "$title $artist".trim()
        val matchUrl = findBestYouTubeUrl(query, title, artist, durationSec, listOf("songs"))
            ?: findBestYouTubeUrl(query, title, artist, durationSec, listOf("videos"))
            ?: return@withContext null

        extractFromWatchUrl(matchUrl, quality, needVideo = false)
    }

    override suspend fun resolveVideo(
        title: String,
        artist: String,
        durationSec: Int
    ): ResolvedStream? = withContext(Dispatchers.IO) {
        NewPipeBootstrap.ensureInit(httpClient)
        val query = "$title $artist official music video".trim()
        val matchUrl = findBestYouTubeUrl(query, title, artist, durationSec, listOf("videos"))
            ?: return@withContext null
        extractFromWatchUrl(matchUrl, AudioQualityPreference.HIGH, needVideo = true)
    }

    suspend fun resolveWatchUrl(
        watchUrl: String,
        quality: AudioQualityPreference,
        needVideo: Boolean
    ): ResolvedStream? = withContext(Dispatchers.IO) {
        NewPipeBootstrap.ensureInit(httpClient)
        extractFromWatchUrl(watchUrl, quality, needVideo)
    }

    suspend fun searchMusicVideos(query: String, limit: Int = 14): List<NocturneTrack> =
        withContext(Dispatchers.IO) {
            NewPipeBootstrap.ensureInit(httpClient)
            val searchQuery = if (query.isBlank()) "official music video 2025" else "$query official music video"
            val handler = ServiceList.YouTube.searchQHFactory.fromQuery(searchQuery, listOf("videos"), "")
            val info = runCatching { SearchInfo.getInfo(ServiceList.YouTube, handler) }.getOrNull()
                ?: return@withContext emptyList()

            info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .filter { it.duration > 30L }
                .take(limit)
                .mapNotNull { item ->
                    val watchUrl = item.url ?: return@mapNotNull null
                    val vidId = watchUrl.substringAfter("v=", "").substringBefore("&")
                        .ifBlank { watchUrl.hashCode().toString() }
                    val cleanTitle = item.name?.trim().orEmpty()
                    val cleanArtist = item.uploaderName?.trim().orEmpty().ifBlank { "Artist" }
                    if (cleanTitle.isBlank()) return@mapNotNull null

                    val thumb = item.thumbnails.maxByOrNull { it.width }?.url
                    val trackId = "ytmv_$vidId"
                    val streamUri = NocturneStreamUri.build(
                        id = trackId,
                        title = cleanTitle,
                        artist = cleanArtist,
                        durationSec = item.duration.toInt(),
                        isVideo = true,
                        directFallbackUrl = watchUrl
                    )
                    NocturneTrack(
                        id = trackId,
                        title = cleanTitle,
                        artist = cleanArtist,
                        artworkUrl = thumb,
                        streamUrl = streamUri,
                        videoStreamUrl = streamUri,
                        durationSec = item.duration.toInt(),
                        genre = "Music Video",
                        playCount = item.viewCount.coerceAtLeast(0L),
                        sourceLabel = "YouTube Video",
                        isVideo = true
                    )
                }
        }

    suspend fun resolveSoundCloudAudio(
        title: String,
        artist: String,
        durationSec: Int
    ): ResolvedStream? = withContext(Dispatchers.IO) {
        NewPipeBootstrap.ensureInit(httpClient)
        val query = "$title $artist".trim()
        val handler = ServiceList.SoundCloud.searchQHFactory.fromQuery(query, listOf("tracks"), "")
        val info = runCatching { SearchInfo.getInfo(ServiceList.SoundCloud, handler) }.getOrNull()
            ?: return@withContext null

        var bestItem: StreamInfoItem? = null
        var bestScore = 28

        for (item in info.relatedItems.filterIsInstance<StreamInfoItem>().take(8)) {
            val score = TrackMatcher.scoreCandidate(
                targetTitle = title,
                targetArtist = artist,
                targetDurationSec = durationSec,
                candTitle = item.name.orEmpty(),
                candArtist = item.uploaderName.orEmpty(),
                candDurationSec = item.duration.toInt()
            )
            if (score > bestScore) {
                bestScore = score
                bestItem = item
            }
        }

        val chosen = bestItem?.url ?: return@withContext null
        val streamInfo = runCatching { StreamInfo.getInfo(ServiceList.SoundCloud, chosen) }.getOrNull()
            ?: return@withContext null

        val bestAudio = streamInfo.audioStreams
            .filter { it.isUrl && it.content.startsWith("http") }
            .sortedByDescending {
                val isMp3 = it.format == MediaFormat.MP3
                val isM4a = it.format == MediaFormat.M4A
                (if (isMp3) 2000 else if (isM4a) 1000 else 0) + it.averageBitrate
            }
            .firstOrNull() ?: return@withContext null

        val isMp3 = bestAudio.format == MediaFormat.MP3
        val kbps = bestAudio.averageBitrate.takeIf { it > 0 } ?: 128
        ResolvedStream(
            audioUrl = bestAudio.content,
            connectorName = "SoundCloud",
            qualityLabel = "${kbps}k ${bestAudio.format?.name ?: "Audio"}",
            mimeType = bestAudio.format?.mimeType ?: if (isMp3) "audio/mpeg" else "audio/mp4",
            fileExtension = if (isMp3) "mp3" else "m4a"
        )
    }

    suspend fun pingLatencyMs(): Long? = withContext(Dispatchers.IO) {
        NewPipeBootstrap.ensureInit(httpClient)
        val start = System.currentTimeMillis()
        val ok = runCatching {
            val handler = ServiceList.YouTube.searchQHFactory.fromQuery("lofi", listOf("songs"), "")
            val info = SearchInfo.getInfo(ServiceList.YouTube, handler)
            info.relatedItems.isNotEmpty()
        }.getOrDefault(false)
        if (ok) (System.currentTimeMillis() - start).coerceAtLeast(1L) else null
    }

    private fun findBestYouTubeUrl(
        query: String,
        targetTitle: String,
        targetArtist: String,
        targetDurationSec: Int,
        contentFilters: List<String>
    ): String? {
        val handler = runCatching {
            ServiceList.YouTube.searchQHFactory.fromQuery(query, contentFilters, "")
        }.getOrNull() ?: return null

        val searchInfo = runCatching {
            SearchInfo.getInfo(ServiceList.YouTube, handler)
        }.getOrNull() ?: return null

        var bestUrl: String? = null
        var bestScore = 24

        for (item in searchInfo.relatedItems.filterIsInstance<StreamInfoItem>().take(8)) {
            val url = item.url ?: continue
            val score = TrackMatcher.scoreCandidate(
                targetTitle = targetTitle,
                targetArtist = targetArtist,
                targetDurationSec = targetDurationSec,
                candTitle = item.name.orEmpty(),
                candArtist = item.uploaderName.orEmpty(),
                candDurationSec = item.duration.toInt()
            )
            if (score > bestScore) {
                bestScore = score
                bestUrl = url
            }
        }
        return bestUrl
    }

    private fun extractFromWatchUrl(
        watchUrl: String,
        quality: AudioQualityPreference,
        needVideo: Boolean
    ): ResolvedStream? {
        val streamInfo = runCatching {
            StreamInfo.getInfo(ServiceList.YouTube, watchUrl)
        }.getOrNull() ?: return null

        val bestMuxedVideo = streamInfo.videoStreams
            .filter { it.isUrl && it.content.startsWith("http") && !it.isVideoOnly }
            .sortedWith(
                compareByDescending<org.schabi.newpipe.extractor.stream.VideoStream> {
                    it.format == MediaFormat.MPEG_4
                }.thenByDescending { it.resolution?.removeSuffix("p")?.toIntOrNull() ?: 360 }
            )
            .firstOrNull()

        if (needVideo && bestMuxedVideo != null) {
            return ResolvedStream(
                audioUrl = bestMuxedVideo.content,
                videoUrl = bestMuxedVideo.content,
                connectorName = displayName,
                qualityLabel = bestMuxedVideo.resolution ?: "HD Video",
                mimeType = "video/mp4",
                fileExtension = "mp4"
            )
        }

        val audioCandidates = streamInfo.audioStreams
            .filter { it.isUrl && it.content.startsWith("http") }
            .sortedWith(
                compareByDescending<org.schabi.newpipe.extractor.stream.AudioStream> {
                    it.format == MediaFormat.M4A
                }.thenByDescending {
                    if (quality == AudioQualityPreference.BALANCED && it.averageBitrate in 96..170) {
                        it.averageBitrate + 10_000
                    } else {
                        it.averageBitrate
                    }
                }
            )

        val chosenAudio = audioCandidates.firstOrNull()
        if (chosenAudio != null) {
            val isM4a = chosenAudio.format == MediaFormat.M4A
            val kbps = chosenAudio.averageBitrate.coerceAtLeast(128)
            return ResolvedStream(
                audioUrl = chosenAudio.content,
                videoUrl = bestMuxedVideo?.content,
                connectorName = displayName,
                qualityLabel = if (isM4a) "${kbps}k M4A" else "${kbps}k Opus",
                mimeType = chosenAudio.format?.mimeType ?: if (isM4a) "audio/mp4" else "audio/webm",
                fileExtension = if (isM4a) "m4a" else "webm"
            )
        }

        if (bestMuxedVideo != null) {
            return ResolvedStream(
                audioUrl = bestMuxedVideo.content,
                videoUrl = bestMuxedVideo.content,
                connectorName = displayName,
                qualityLabel = "MP4 Stream",
                mimeType = "video/mp4",
                fileExtension = "mp4"
            )
        }
        return null
    }
}
