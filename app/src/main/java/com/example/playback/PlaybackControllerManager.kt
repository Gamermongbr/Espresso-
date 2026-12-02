package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.connectors.StreamConnectorOrchestrator
import com.example.data.model.NocturneTrack
import com.example.data.model.RepeatModeState
import com.example.data.model.SleepTimerOption
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val currentTrack: NocturneTrack? = null,
    val queue: List<NocturneTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepTimerRemainingSec: Int = 0,
    val playbackError: String? = null
)

data class PlaybackPosition(
    val positionMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val durationMs: Long = 0L
)

class PlaybackControllerManager(
    private val context: Context,
    private val onTrackStarted: (NocturneTrack) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val orchestrator = StreamConnectorOrchestrator.getInstance(context)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private val _playerFlow = MutableStateFlow<Player?>(null)
    val playerFlow: StateFlow<Player?> = _playerFlow.asStateFlow()

    private val _playbackState = MutableStateFlow(PlaybackUiState())
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

    private val _positionState = MutableStateFlow(PlaybackPosition())
    val positionState: StateFlow<PlaybackPosition> = _positionState.asStateFlow()

    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private val trackLookup = mutableMapOf<String, NocturneTrack>()
    private var lastAutoRetriedTrackId: String? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                lastAutoRetriedTrackId = null
            }
            _playbackState.update { it.copy(isPlaying = isPlaying) }
            syncPositionNow()
            if (isPlaying) startPositionTicker() else stopPositionTicker()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _playbackState.update {
                it.copy(
                    isBuffering = buffering,
                    playbackError = if (playbackState == Player.STATE_READY) null else it.playbackError
                )
            }
            syncPositionNow()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            lastAutoRetriedTrackId = null
            syncQueueAndCurrentFromController()
            syncPositionNow()
            val state = _playbackState.value
            orchestrator.prefetchNextInQueue(state.queue, state.currentIndex)
            mediaItem?.mediaId?.let { id ->
                trackLookup[id]?.let { onTrackStarted(it) }
            }
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            syncQueueAndCurrentFromController()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _playbackState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            val mapped = when (repeatMode) {
                Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                else -> RepeatModeState.OFF
            }
            _playbackState.update { it.copy(repeatMode = mapped) }
        }

        override fun onPlayerError(error: PlaybackException) {
            val current = _playbackState.value.currentTrack
            val mc = controller
            if (current != null && mc != null && lastAutoRetriedTrackId != current.id) {
                lastAutoRetriedTrackId = current.id
                orchestrator.invalidateTrack(current.id)
                _playbackState.update { it.copy(isBuffering = true, playbackError = null) }
                mc.prepare()
                mc.play()
                return
            }

            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    playbackError = "Stream unreachable right now. Tap Retry or Next."
                )
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(
            context,
            ComponentName(context, NocturnePlaybackService::class.java)
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val mc = future.get()
                    controller = mc
                    _playerFlow.value = mc
                    mc.addListener(playerListener)
                    syncQueueAndCurrentFromController()
                    syncPositionNow()
                    if (mc.isPlaying) startPositionTicker()
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun disconnect() {
        stopPositionTicker()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
        _playerFlow.value = null
    }

    fun playTrack(track: NocturneTrack, queue: List<NocturneTrack>) {
        lastAutoRetriedTrackId = null
        val effectiveQueue = if (queue.any { it.id == track.id }) queue else listOf(track) + queue
        effectiveQueue.forEach { trackLookup[it.id] = it }
        val startIndex = effectiveQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)

        val mc = controller
        if (mc == null) {
            connect()
            scope.launch {
                delay(250)
                controller?.let { ready ->
                    applyQueueAndPlay(ready, effectiveQueue, startIndex)
                }
            }
            return
        }
        applyQueueAndPlay(mc, effectiveQueue, startIndex)
    }

    fun retryCurrentTrack() {
        val current = _playbackState.value.currentTrack ?: return
        val mc = controller ?: return
        lastAutoRetriedTrackId = null
        orchestrator.invalidateTrack(current.id)
        _playbackState.update { it.copy(playbackError = null, isBuffering = true) }
        mc.prepare()
        mc.play()
    }

    private fun applyQueueAndPlay(mc: MediaController, queue: List<NocturneTrack>, startIndex: Int) {
        _playbackState.update { it.copy(playbackError = null, isBuffering = true) }
        val items = queue.map { it.toMediaItem() }
        mc.setMediaItems(items, startIndex, 0L)
        mc.prepare()
        mc.play()
        syncQueueAndCurrentFromController()
        orchestrator.prefetchNextInQueue(queue, startIndex)
        queue.getOrNull(startIndex)?.let(onTrackStarted)
    }

    fun playQueueIndex(index: Int) {
        val mc = controller ?: return
        if (index in 0 until mc.mediaItemCount) {
            lastAutoRetriedTrackId = null
            _playbackState.update { it.copy(playbackError = null) }
            mc.seekToDefaultPosition(index)
            mc.play()
        }
    }

    fun addToQueueNext(track: NocturneTrack) {
        trackLookup[track.id] = track
        val mc = controller ?: return
        val insertIndex = (mc.currentMediaItemIndex + 1).coerceAtMost(mc.mediaItemCount)
        mc.addMediaItem(insertIndex, track.toMediaItem())
        syncQueueAndCurrentFromController()
    }

    fun addToQueueEnd(track: NocturneTrack) {
        trackLookup[track.id] = track
        val mc = controller ?: return
        mc.addMediaItem(track.toMediaItem())
        syncQueueAndCurrentFromController()
    }

    fun removeFromQueue(index: Int) {
        val mc = controller ?: return
        if (index in 0 until mc.mediaItemCount && index != mc.currentMediaItemIndex) {
            mc.removeMediaItem(index)
            syncQueueAndCurrentFromController()
        }
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        _playbackState.update { it.copy(playbackError = null) }
        if (mc.isPlaying) {
            mc.pause()
        } else {
            if (mc.playbackState == Player.STATE_IDLE && mc.mediaItemCount > 0) {
                mc.prepare()
            }
            mc.play()
        }
    }

    fun pauseIfPlaying() {
        val mc = controller ?: return
        if (mc.isPlaying) mc.pause()
    }

    fun seekTo(positionMs: Long) {
        val mc = controller ?: return
        val clamped = positionMs.coerceIn(0L, mc.duration.takeIf { it > 0L } ?: Long.MAX_VALUE)
        mc.seekTo(clamped)
        _positionState.update { it.copy(positionMs = clamped) }
    }

    fun seekBy(deltaMs: Long) {
        val mc = controller ?: return
        seekTo(mc.currentPosition + deltaMs)
    }

    fun skipNext() {
        val mc = controller ?: return
        lastAutoRetriedTrackId = null
        _playbackState.update { it.copy(playbackError = null) }
        if (mc.hasNextMediaItem()) {
            mc.seekToNextMediaItem()
            mc.play()
        }
    }

    fun skipPrevious() {
        val mc = controller ?: return
        lastAutoRetriedTrackId = null
        _playbackState.update { it.copy(playbackError = null) }
        if (mc.currentPosition > 3_500L || !mc.hasPreviousMediaItem()) {
            mc.seekTo(0L)
        } else {
            mc.seekToPreviousMediaItem()
            mc.play()
        }
    }

    fun toggleShuffle() {
        val mc = controller ?: return
        mc.shuffleModeEnabled = !mc.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val mc = controller ?: return
        mc.repeatMode = when (mc.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val mc = controller ?: return
        mc.setPlaybackSpeed(speed)
        _playbackState.update { it.copy(playbackSpeed = speed) }
    }

    fun setSleepTimer(option: SleepTimerOption) {
        sleepTimerJob?.cancel()
        val minutes = option.minutes
        if (minutes == null) {
            _playbackState.update {
                it.copy(sleepTimerOption = SleepTimerOption.OFF, sleepTimerRemainingSec = 0)
            }
            return
        }
        val totalSec = minutes * 60
        _playbackState.update {
            it.copy(sleepTimerOption = option, sleepTimerRemainingSec = totalSec)
        }
        sleepTimerJob = scope.launch {
            var remaining = totalSec
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining--
                _playbackState.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            if (isActive && remaining == 0) {
                controller?.pause()
                _playbackState.update {
                    it.copy(sleepTimerOption = SleepTimerOption.OFF, sleepTimerRemainingSec = 0)
                }
            }
        }
    }

    fun clearError() {
        _playbackState.update { it.copy(playbackError = null) }
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch {
            while (isActive) {
                syncPositionNow()
                delay(250L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun syncPositionNow() {
        val mc = controller ?: return
        val fallbackDurationMs = (_playbackState.value.currentTrack?.durationSec ?: 0) * 1000L
        val duration = mc.duration.takeIf { it > 0L } ?: fallbackDurationMs
        _positionState.value = PlaybackPosition(
            positionMs = mc.currentPosition.coerceAtLeast(0L),
            bufferedMs = mc.bufferedPosition.coerceAtLeast(0L),
            durationMs = duration.coerceAtLeast(0L)
        )
    }

    private fun syncQueueAndCurrentFromController() {
        val mc = controller ?: return
        val queue = (0 until mc.mediaItemCount).mapNotNull { idx ->
            val item = mc.getMediaItemAt(idx)
            trackLookup[item.mediaId] ?: item.toTrackFallback()
        }
        val currentIdx = mc.currentMediaItemIndex
        val currentTrack = queue.getOrNull(currentIdx)
        val mappedRepeat = when (mc.repeatMode) {
            Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
            Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
            else -> RepeatModeState.OFF
        }
        _playbackState.update {
            it.copy(
                currentTrack = currentTrack,
                queue = queue,
                currentIndex = currentIdx,
                isPlaying = mc.isPlaying,
                isBuffering = mc.playbackState == Player.STATE_BUFFERING,
                shuffleEnabled = mc.shuffleModeEnabled,
                repeatMode = mappedRepeat
            )
        }
    }

    private fun NocturneTrack.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putString(EXTRA_GENRE, genre)
            putString(EXTRA_SOURCE, sourceLabel)
            putString(EXTRA_ALBUM, album)
            putBoolean(EXTRA_IS_VIDEO, isVideo)
            putInt(EXTRA_DURATION_SEC, durationSec)
            putString(EXTRA_VIDEO_URL, videoStreamUrl)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album.ifBlank { sourceLabel })
            .setArtworkUri(artworkUrl?.let(Uri::parse))
            .setExtras(extras)
            .build()

        val playableUrl = if (!localFilePath.isNullOrBlank()) {
            if (localFilePath.startsWith("content://") || localFilePath.startsWith("file://")) {
                localFilePath
            } else {
                "file://$localFilePath"
            }
        } else if (isVideo && !videoStreamUrl.isNullOrBlank()) {
            videoStreamUrl
        } else {
            streamUrl
        }
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(playableUrl)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun MediaItem.toTrackFallback(): NocturneTrack {
        val meta = mediaMetadata
        val extras = meta.extras
        val uriStr = localConfiguration?.uri?.toString().orEmpty()
        return NocturneTrack(
            id = mediaId,
            title = meta.title?.toString() ?: "Unknown Track",
            artist = meta.artist?.toString() ?: "Artist",
            album = extras?.getString(EXTRA_ALBUM).orEmpty(),
            artworkUrl = meta.artworkUri?.toString(),
            streamUrl = uriStr,
            videoStreamUrl = extras?.getString(EXTRA_VIDEO_URL),
            durationSec = extras?.getInt(EXTRA_DURATION_SEC, 0) ?: 0,
            genre = extras?.getString(EXTRA_GENRE) ?: "Music",
            sourceLabel = extras?.getString(EXTRA_SOURCE) ?: "Nocturne",
            isVideo = extras?.getBoolean(EXTRA_IS_VIDEO, false) ?: false
        )
    }

    companion object {
        private const val EXTRA_GENRE = "nocturne_genre"
        private const val EXTRA_SOURCE = "nocturne_source"
        private const val EXTRA_ALBUM = "nocturne_album"
        private const val EXTRA_IS_VIDEO = "nocturne_is_video"
        private const val EXTRA_DURATION_SEC = "nocturne_duration_sec"
        private const val EXTRA_VIDEO_URL = "nocturne_video_url"
    }
}
