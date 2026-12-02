package com.example.data.connectors

import android.content.Context
import android.net.Uri
import com.example.data.local.NocturneDatabase
import com.example.data.model.AudioQualityPreference
import com.example.data.model.ConnectorPreference
import com.example.data.model.NocturneTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class StreamConnectorOrchestrator private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val dao = NocturneDatabase.getInstance(appContext).nocturneDao()
    private val prefetchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val sharedPool = ConnectionPool(12, 5, TimeUnit.MINUTES)

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(sharedPool)
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    val fastProbeClient: OkHttpClient = httpClient.newBuilder()
        .connectTimeout(3500, TimeUnit.MILLISECONDS)
        .readTimeout(4500, TimeUnit.MILLISECONDS)
        .callTimeout(5500, TimeUnit.MILLISECONDS)
        .build()

    val streamHttpClient: OkHttpClient = httpClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    val jioSaavnDirect = JioSaavnDirectConnector(fastProbeClient)
    val youTubeNewPipe = YouTubeNewPipeConnector(fastProbeClient)
    private val monochrome = MonochromeHifiConnector(fastProbeClient)
    private val saavnMirror = SaavnStreamConnector(fastProbeClient)
    private val piped = PipedStreamConnector(fastProbeClient)

    private data class CachedResolution(
        val stream: ResolvedStream,
        val expiresAtMs: Long
    )

    private val resolvedCache = ConcurrentHashMap<String, CachedResolution>()
    private val failedDirectIds = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    var connectorPreference: ConnectorPreference = ConnectorPreference.AUTO

    @Volatile
    var audioQuality: AudioQualityPreference = AudioQualityPreference.HIGH

    fun invalidateTrack(trackId: String) {
        resolvedCache.remove("${trackId}_audio")
        resolvedCache.remove("${trackId}_video")
        failedDirectIds.add(trackId)
    }

    fun clearAllStreamCaches() {
        resolvedCache.clear()
    }

    fun prefetchNextInQueue(queue: List<NocturneTrack>, currentIndex: Int) {
        val nextTrack = queue.getOrNull(currentIndex + 1) ?: return
        if (nextTrack.streamUrl.startsWith("content://") || nextTrack.streamUrl.startsWith("file://")) return
        prefetchScope.launch {
            runCatching {
                resolveTrackStream(nextTrack, forceVideo = nextTrack.isVideo)
            }
        }
    }

    suspend fun resolveForPlayback(uri: Uri): String? = withContext(Dispatchers.IO) {
        val payload = NocturneStreamUri.parse(uri) ?: return@withContext uri.toString()

        // 1. Always prefer local offline downloaded MP3/MP4 if present on disk
        val downloaded = dao.getDownloadedById(payload.id)
        if (downloaded != null) {
            if (downloaded.localFilePath.startsWith("content://")) {
                return@withContext downloaded.localFilePath
            } else if (File(downloaded.localFilePath).exists()) {
                return@withContext Uri.fromFile(File(downloaded.localFilePath)).toString()
            }
        }

        val resolved = resolveTrackStream(
            trackId = payload.id,
            title = payload.title,
            artist = payload.artist,
            durationSec = payload.durationSec,
            isVideo = payload.isVideo,
            directFallbackUrl = payload.directFallbackUrl,
            ytUrl = payload.ytUrl
        )
        if (resolved == null) return@withContext null
        if (payload.isVideo) resolved.videoUrl ?: resolved.audioUrl else resolved.audioUrl
    }

    suspend fun resolveTrackStream(
        track: NocturneTrack,
        forceVideo: Boolean = track.isVideo
    ): ResolvedStream? {
        val payload = runCatching { NocturneStreamUri.parse(Uri.parse(track.streamUrl)) }.getOrNull()
        val directFallback = payload?.directFallbackUrl
            ?: track.streamUrl.takeIf { it.startsWith("http") }
        return resolveTrackStream(
            trackId = track.id,
            title = track.title,
            artist = track.artist,
            durationSec = track.durationSec,
            isVideo = forceVideo,
            directFallbackUrl = directFallback,
            ytUrl = payload?.ytUrl
        )
    }

    suspend fun resolveTrackStream(
        trackId: String,
        title: String,
        artist: String,
        durationSec: Int,
        isVideo: Boolean,
        directFallbackUrl: String? = null,
        ytUrl: String? = null
    ): ResolvedStream? = withContext(Dispatchers.IO) {
        val cacheKey = "${trackId}_${if (isVideo) "video" else "audio"}"
        val cached = resolvedCache[cacheKey]
        if (cached != null && System.currentTimeMillis() < cached.expiresAtMs) {
            return@withContext cached.stream
        }

        // Fast-path for YouTube direct watch URLs (Videos & YT links)
        if (!ytUrl.isNullOrBlank()) {
            val ytRes = withTimeoutOrNull(7_000L) {
                youTubeNewPipe.resolveWatchUrl(ytUrl, audioQuality, needVideo = isVideo)
            }
            if (ytRes != null) {
                resolvedCache[cacheKey] = CachedResolution(ytRes, System.currentTimeMillis() + CACHE_TTL_MS)
                return@withContext ytRes
            }
        }

        if (isVideo) {
            val ytVideo = withTimeoutOrNull(7_000L) {
                youTubeNewPipe.resolveVideo(title, artist, durationSec)
            }
            if (ytVideo != null) {
                resolvedCache[cacheKey] = CachedResolution(ytVideo, System.currentTimeMillis() + CACHE_TTL_MS)
                return@withContext ytVideo
            }
            val pipedVideo = withTimeoutOrNull(5_000L) {
                piped.resolveVideo(title, artist, durationSec)
            }
            if (pipedVideo != null) {
                resolvedCache[cacheKey] = CachedResolution(pipedVideo, System.currentTimeMillis() + CACHE_TTL_MS)
                return@withContext pipedVideo
            }
            if (!directFallbackUrl.isNullOrBlank() && !directFallbackUrl.contains("youtube.com")) {
                val res = ResolvedStream(
                    audioUrl = directFallbackUrl,
                    videoUrl = directFallbackUrl,
                    connectorName = "Direct Video",
                    qualityLabel = "MP4",
                    mimeType = "video/mp4",
                    fileExtension = "mp4"
                )
                resolvedCache[cacheKey] = CachedResolution(res, System.currentTimeMillis() + CACHE_TTL_MS)
                return@withContext res
            }
            return@withContext null
        }

        // BlackHole fast-path: pre-decrypted JioSaavn 320k CDN URL starts playback in < 5ms
        if (!directFallbackUrl.isNullOrBlank() &&
            !failedDirectIds.contains(trackId) &&
            connectorPreference == ConnectorPreference.AUTO
        ) {
            val adjustedUrl = if (audioQuality == AudioQualityPreference.BALANCED) {
                directFallbackUrl.replace("_320.mp4", "_160.mp4")
            } else {
                directFallbackUrl
            }
            val fastDirect = ResolvedStream(
                audioUrl = adjustedUrl,
                connectorName = "JioSaavn 320k",
                qualityLabel = if (adjustedUrl.contains("_320")) "320k AAC" else "160k AAC",
                mimeType = "audio/mp4",
                fileExtension = "m4a"
            )
            resolvedCache[cacheKey] = CachedResolution(fastDirect, System.currentTimeMillis() + CACHE_TTL_MS)
            return@withContext fastDirect
        }

        // If user explicitly picked a specific connector, run it first before falling back
        if (connectorPreference != ConnectorPreference.AUTO) {
            val preferredResult = when (connectorPreference) {
                ConnectorPreference.SAAVN -> withTimeoutOrNull(6_000L) {
                    jioSaavnDirect.resolveAudio(title, artist, durationSec, audioQuality)
                }
                ConnectorPreference.YOUTUBE -> withTimeoutOrNull(7_000L) {
                    youTubeNewPipe.resolveAudio(title, artist, durationSec, audioQuality)
                }
                ConnectorPreference.MONOCHROME -> withTimeoutOrNull(6_500L) {
                    monochrome.resolveAudio(title, artist, durationSec, audioQuality)
                }
                ConnectorPreference.PIPED -> withTimeoutOrNull(7_000L) {
                    youTubeNewPipe.resolveSoundCloudAudio(title, artist, durationSec)
                        ?: piped.resolveAudio(title, artist, durationSec, audioQuality)
                }
                ConnectorPreference.AUTO -> null
            }
            if (preferredResult != null) {
                resolvedCache[cacheKey] = CachedResolution(preferredResult, System.currentTimeMillis() + CACHE_TTL_MS)
                return@withContext preferredResult
            }
        }

        // Parallel race wave 1: JioSaavn Direct + YouTube NewPipe + Monochrome Hi-Fi
        val tier1Winner = raceConnectorsParallel(
            timeoutMs = 7_500L,
            tasks = listOf(
                { jioSaavnDirect.resolveAudio(title, artist, durationSec, audioQuality) },
                { youTubeNewPipe.resolveAudio(title, artist, durationSec, audioQuality) },
                { monochrome.resolveAudio(title, artist, durationSec, audioQuality) }
            )
        )
        if (tier1Winner != null) {
            resolvedCache[cacheKey] = CachedResolution(tier1Winner, System.currentTimeMillis() + CACHE_TTL_MS)
            return@withContext tier1Winner
        }

        // Parallel race wave 2: SoundCloud NewPipe + Saavn Mirrors + Piped
        val tier2Winner = raceConnectorsParallel(
            timeoutMs = 6_500L,
            tasks = listOf(
                { youTubeNewPipe.resolveSoundCloudAudio(title, artist, durationSec) },
                { saavnMirror.resolveAudio(title, artist, durationSec, audioQuality) },
                { piped.resolveAudio(title, artist, durationSec, audioQuality) }
            )
        )
        if (tier2Winner != null) {
            resolvedCache[cacheKey] = CachedResolution(tier2Winner, System.currentTimeMillis() + CACHE_TTL_MS)
            return@withContext tier2Winner
        }

        if (!directFallbackUrl.isNullOrBlank()) {
            val res = ResolvedStream(
                audioUrl = directFallbackUrl,
                connectorName = "Direct",
                qualityLabel = "Audio",
                mimeType = "audio/mp4",
                fileExtension = "m4a"
            )
            resolvedCache[cacheKey] = CachedResolution(res, System.currentTimeMillis() + CACHE_TTL_MS)
            return@withContext res
        }
        null
    }

    suspend fun probeConnectorsHealth(): List<ConnectorHealth> = withContext(Dispatchers.IO) {
        coroutineScope {
            val saavnJob = async {
                val ms = withTimeoutOrNull(4_500L) { jioSaavnDirect.pingLatencyMs() }
                ConnectorHealth(
                    preference = ConnectorPreference.SAAVN,
                    name = "JioSaavn Direct",
                    isHealthy = ms != null,
                    latencyMs = ms ?: 0L,
                    statusText = if (ms != null) "Online • ${ms}ms" else "Unreachable",
                    qualityBadge = "320k AAC"
                )
            }
            val ytJob = async {
                val ms = withTimeoutOrNull(5_500L) { youTubeNewPipe.pingLatencyMs() }
                ConnectorHealth(
                    preference = ConnectorPreference.YOUTUBE,
                    name = "YouTube On-Device",
                    isHealthy = ms != null,
                    latencyMs = ms ?: 0L,
                    statusText = if (ms != null) "Online • ${ms}ms" else "Blocked",
                    qualityBadge = "M4A / Opus"
                )
            }
            val monoJob = async {
                val start = System.currentTimeMillis()
                val res = withTimeoutOrNull(4_500L) {
                    monochrome.resolveAudio("Blinding Lights", "The Weeknd", 200, AudioQualityPreference.HIGH)
                }
                val ms = if (res != null) (System.currentTimeMillis() - start).coerceAtLeast(1L) else null
                ConnectorHealth(
                    preference = ConnectorPreference.MONOCHROME,
                    name = "Monochrome Hi-Fi",
                    isHealthy = ms != null,
                    latencyMs = ms ?: 0L,
                    statusText = if (ms != null) "Online • ${ms}ms" else "Unavailable",
                    qualityBadge = "FLAC / 320k"
                )
            }
            val scJob = async {
                val start = System.currentTimeMillis()
                val res = withTimeoutOrNull(5_000L) {
                    youTubeNewPipe.resolveSoundCloudAudio("Blinding Lights", "The Weeknd", 200)
                }
                val ms = if (res != null) (System.currentTimeMillis() - start).coerceAtLeast(1L) else null
                ConnectorHealth(
                    preference = ConnectorPreference.PIPED,
                    name = "SoundCloud / Piped",
                    isHealthy = ms != null,
                    latencyMs = ms ?: 0L,
                    statusText = if (ms != null) "Online • ${ms}ms" else "Unavailable",
                    qualityBadge = "MP3 / M4A"
                )
            }

            listOf(saavnJob.await(), ytJob.await(), monoJob.await(), scJob.await())
        }
    }

    private suspend fun raceConnectorsParallel(
        timeoutMs: Long,
        tasks: List<suspend () -> ResolvedStream?>
    ): ResolvedStream? = withTimeoutOrNull(timeoutMs) {
        coroutineScope {
            val channel = Channel<ResolvedStream?>(tasks.size)
            val jobs = tasks.map { block ->
                launch {
                    val result = runCatching { block() }.getOrNull()
                    channel.trySend(result)
                }
            }

            var remaining = tasks.size
            var winner: ResolvedStream? = null
            while (remaining > 0) {
                val candidate = channel.receive()
                remaining--
                if (candidate != null) {
                    winner = candidate
                    break
                }
            }
            jobs.forEach { it.cancel() }
            channel.close()
            winner
        }
    }

    companion object {
        private const val CACHE_TTL_MS = 12 * 60 * 1000L

        @Volatile
        private var INSTANCE: StreamConnectorOrchestrator? = null

        fun getInstance(context: Context): StreamConnectorOrchestrator {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: StreamConnectorOrchestrator(context).also { INSTANCE = it }
            }
        }
    }
}
