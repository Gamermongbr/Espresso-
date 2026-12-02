package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.connectors.StreamConnectorOrchestrator
import com.example.data.connectors.StreamProber
import com.example.data.local.DownloadedTrackEntity
import com.example.data.local.NocturneDao
import com.example.data.model.AudioQualityPreference
import com.example.data.model.DownloadProgress
import com.example.data.model.NocturneTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class OfflineDownloadManager(
    private val context: Context,
    private val dao: NocturneDao,
    private val orchestrator: StreamConnectorOrchestrator
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _downloadStates = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    val downloadStates: StateFlow<Map<String, DownloadProgress>> = _downloadStates.asStateFlow()

    val downloadedTracksFlow: Flow<List<NocturneTrack>> =
        dao.observeDownloadedTracks().map { list ->
            list.filter { entityExists(it.localFilePath) }.map { it.toDomain() }
        }

    fun startDownload(track: NocturneTrack) {
        val current = _downloadStates.value[track.id]
        if (current is DownloadProgress.Downloading) return

        scope.launch {
            val existing = dao.getDownloadedById(track.id)
            if (existing != null && entityExists(existing.localFilePath)) {
                _downloadStates.update {
                    it + (track.id to DownloadProgress.Completed(existing.localFilePath, existing.fileSizeBytes))
                }
                return@launch
            }

            _downloadStates.update {
                it + (track.id to DownloadProgress.Downloading(2, "Connecting"))
            }

            val resolved = orchestrator.resolveTrackStream(track, forceVideo = track.isVideo)
            if (resolved == null) {
                _downloadStates.update {
                    it + (track.id to DownloadProgress.Failed("Stream unavailable"))
                }
                return@launch
            }

            val downloadUrl = if (track.isVideo) (resolved.videoUrl ?: resolved.audioUrl) else resolved.audioUrl
            val cleanBaseName = buildSafeDisplayName(track.artist, track.title)
            val ext = resolved.fileExtension.ifBlank { if (track.isVideo) "mp4" else "m4a" }

            val rawTempFile = File(context.cacheDir, "dl_raw_${track.id.hashCode()}.$ext")
            val mp3TempFile = File(context.cacheDir, "dl_mp3_${track.id.hashCode()}.mp3")

            val result = runCatching {
                // Phase 1: Download high-bitrate stream into temp file (0% -> 55%)
                val req = Request.Builder()
                    .url(downloadUrl)
                    .header("User-Agent", StreamProber.MOBILE_UA)
                    .build()

                orchestrator.streamHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body ?: error("Empty response")
                    val totalBytes = body.contentLength()
                    val buffer = ByteArray(32 * 1024)
                    var bytesReadTotal = 0L
                    var lastReportedPct = 2

                    body.byteStream().use { input ->
                        FileOutputStream(rawTempFile).use { output ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                bytesReadTotal += read
                                if (totalBytes > 0L) {
                                    val maxPhase1 = if (track.isVideo || ext.equals("mp3", true)) 95 else 55
                                    val pct = ((bytesReadTotal * maxPhase1) / totalBytes).toInt()
                                        .coerceIn(3, maxPhase1)
                                    if (pct != lastReportedPct) {
                                        lastReportedPct = pct
                                        _downloadStates.update {
                                            it + (track.id to DownloadProgress.Downloading(pct, "Downloading"))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Phase 2: Encode genuine MP3 (320 kbps or 192 kbps) with ID3v2.3 tags if audio is non-MP3
                val targetBitrate = if (orchestrator.audioQuality == AudioQualityPreference.BALANCED) 192 else 320
                val readyMediaFile: File
                val finalMime: String
                val finalFileName: String
                val qualityBadge: String

                if (track.isVideo) {
                    readyMediaFile = rawTempFile
                    finalMime = "video/mp4"
                    finalFileName = "$cleanBaseName.mp4"
                    qualityBadge = "MP4 Video"
                } else if (ext.equals("mp3", ignoreCase = true)) {
                    readyMediaFile = rawTempFile
                    finalMime = "audio/mpeg"
                    finalFileName = "$cleanBaseName.mp3"
                    qualityBadge = "MP3 Audio"
                } else {
                    _downloadStates.update {
                        it + (track.id to DownloadProgress.Downloading(56, "Encoding ${targetBitrate}k MP3"))
                    }
                    Mp3Transcoder.transcodeToMp3(
                        inputFile = rawTempFile,
                        outputMp3File = mp3TempFile,
                        bitrateKbps = targetBitrate,
                        title = track.title,
                        artist = track.artist,
                        album = track.album,
                        onProgress = { encodePct ->
                            val overall = 56 + ((encodePct * 40) / 100)
                            _downloadStates.update {
                                it + (track.id to DownloadProgress.Downloading(
                                    overall.coerceIn(56, 96),
                                    "Encoding ${targetBitrate}k MP3"
                                ))
                            }
                        }
                    )
                    readyMediaFile = mp3TempFile
                    finalMime = "audio/mpeg"
                    finalFileName = "$cleanBaseName.mp3"
                    qualityBadge = "${targetBitrate}k MP3"
                }

                // Phase 3: Save directly to public local storage (Music/Espresso/*.mp3 or Movies/Espresso/*.mp4)
                _downloadStates.update {
                    it + (track.id to DownloadProgress.Downloading(98, "Saving to Music/Espresso"))
                }
                val savedLocation = saveToPublicStorage(
                    sourceFile = readyMediaFile,
                    displayName = finalFileName,
                    mimeType = finalMime,
                    track = track
                )
                val finalSize = readyMediaFile.length()

                val folderLabel = if (track.isVideo) "Movies/Espresso" else "Music/Espresso"
                dao.upsertDownloadedTrack(
                    DownloadedTrackEntity(
                        id = track.id,
                        title = track.title,
                        artist = track.artist,
                        album = track.album,
                        artworkUrl = track.artworkUrl,
                        localFilePath = savedLocation,
                        mimeType = finalMime,
                        durationSec = track.durationSec,
                        genre = track.genre,
                        sourceLabel = "$qualityBadge • $folderLabel",
                        fileSizeBytes = finalSize,
                        isVideo = track.isVideo,
                        downloadedAtMs = System.currentTimeMillis()
                    )
                )

                _downloadStates.update {
                    it + (track.id to DownloadProgress.Completed(savedLocation, finalSize))
                }
            }

            runCatching { rawTempFile.delete() }
            runCatching { mp3TempFile.delete() }

            if (result.isFailure) {
                _downloadStates.update {
                    it + (track.id to DownloadProgress.Failed(
                        result.exceptionOrNull()?.message ?: "Download failed"
                    ))
                }
            }
        }
    }

    fun deleteDownload(trackId: String) {
        scope.launch {
            val existing = dao.getDownloadedById(trackId)
            if (existing != null) {
                val path = existing.localFilePath
                if (path.startsWith("content://")) {
                    runCatching { context.contentResolver.delete(Uri.parse(path), null, null) }
                } else {
                    runCatching { File(path).delete() }
                }
                dao.deleteDownloadedById(trackId)
            }
            _downloadStates.update { it - trackId }
        }
    }

    private fun saveToPublicStorage(
        sourceFile: File,
        displayName: String,
        mimeType: String,
        track: NocturneTrack
    ): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val collection = if (track.isVideo) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val relPath = if (track.isVideo) {
                "${Environment.DIRECTORY_MOVIES}/Espresso"
            } else {
                "${Environment.DIRECTORY_MUSIC}/Espresso"
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                put(MediaStore.MediaColumns.TITLE, track.title)
                if (!track.isVideo) {
                    put(MediaStore.Audio.Media.ARTIST, track.artist)
                    if (track.album.isNotBlank()) {
                        put(MediaStore.Audio.Media.ALBUM, track.album)
                    }
                    if (track.durationSec > 0) {
                        put(MediaStore.Audio.Media.DURATION, track.durationSec * 1000L)
                    }
                    put(MediaStore.Audio.Media.IS_MUSIC, 1)
                }
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val itemUri = resolver.insert(collection, values)
                ?: error("Unable to create file in $relPath")

            try {
                resolver.openOutputStream(itemUri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out, bufferSize = 32 * 1024)
                    }
                } ?: error("Failed writing to $itemUri")

                val publishValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(itemUri, publishValues, null, null)
                return itemUri.toString()
            } catch (t: Throwable) {
                runCatching { resolver.delete(itemUri, null, null) }
                throw t
            }
        } else {
            @Suppress("DEPRECATION")
            val publicBase = Environment.getExternalStoragePublicDirectory(
                if (track.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_MUSIC
            )
            val espressoDir = File(publicBase, "Espresso")
            val targetDir = if (espressoDir.exists() || espressoDir.mkdirs()) {
                espressoDir
            } else {
                File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir, "Espresso")
                    .apply { mkdirs() }
            }
            val destFile = File(targetDir, displayName)
            FileInputStream(sourceFile).use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                }
            }
            MediaScannerConnection.scanFile(
                context,
                arrayOf(destFile.absolutePath),
                arrayOf(mimeType),
                null
            )
            return destFile.absolutePath
        }
    }

    private fun entityExists(path: String): Boolean {
        if (path.isBlank()) return false
        if (path.startsWith("content://")) {
            return runCatching {
                context.contentResolver.query(
                    Uri.parse(path),
                    arrayOf(MediaStore.MediaColumns._ID),
                    null,
                    null,
                    null
                )?.use { cursor -> cursor.count > 0 } ?: false
            }.getOrDefault(false)
        }
        return File(path).exists()
    }

    private fun buildSafeDisplayName(artist: String, title: String): String {
        val raw = "${artist.trim()} - ${title.trim()}"
        return raw
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(64)
            .ifBlank { "Nocturne_Track" }
    }
}
