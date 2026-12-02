package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.model.DownloadProgress
import com.example.data.model.NocturneTrack
import com.example.data.model.RepeatModeState
import com.example.data.model.SleepTimerOption
import com.example.playback.PlaybackPosition
import com.example.playback.PlaybackUiState
import com.example.ui.theme.LocalNocturneColors
import com.example.ui.theme.NocturneTimeTextStyle
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.sin

private enum class StageMode {
    ARTWORK,
    VISUAL_OR_VIDEO
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingSheet(
    playbackState: PlaybackUiState,
    positionFlow: StateFlow<PlaybackPosition>,
    playerFlow: StateFlow<Player?>,
    backgroundPlayEnabled: Boolean,
    isDownloaded: Boolean,
    downloadProgress: DownloadProgress?,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    onToggleBackgroundPlay: (Boolean) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectSleepTimer: (SleepTimerOption) -> Unit,
    onDownloadTrack: (NocturneTrack) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onRetryPlayback: () -> Unit,
    onOpenVideosTab: () -> Unit
) {
    val track = playbackState.currentTrack ?: return
    val colors = LocalNocturneColors.current
    val player by playerFlow.collectAsState()

    var stageMode by remember(track.id) {
        mutableStateOf(if (track.isVideo) StageMode.VISUAL_OR_VIDEO else StageMode.ARTWORK)
    }
    var isVideoFullscreen by remember { mutableStateOf(false) }
    var useZoomCrop by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    BackHandler {
        when {
            isVideoFullscreen -> isVideoFullscreen = false
            showQueueSheet -> showQueueSheet = false
            showSleepTimerSheet -> showSleepTimerSheet = false
            else -> onCollapse()
        }
    }

    if (isVideoFullscreen && track.isVideo) {
        FullscreenVideoOverlay(
            track = track,
            player = player,
            playbackState = playbackState,
            positionFlow = positionFlow,
            useZoomCrop = useZoomCrop,
            onToggleZoom = { useZoomCrop = !useZoomCrop },
            onTogglePlayPause = onTogglePlayPause,
            onSeekTo = onSeekTo,
            onSeekBy = onSeekBy,
            onExitFullscreen = { isVideoFullscreen = false }
        )
        return
    }

    val backgroundBrush = if (colors.isOled) {
        Brush.verticalGradient(listOf(Color.Black, Color.Black))
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.07f),
                colors.canvas.copy(alpha = 0.96f),
                colors.canvas
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .background(backgroundBrush)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("now_playing_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Drag Handle & Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragOffsetY > 120f) onCollapse()
                                dragOffsetY = 0f
                            },
                            onDragCancel = { dragOffsetY = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                if (dragAmount > 0f) dragOffsetY += dragAmount
                            }
                        )
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(colors.hairlineBorder)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onCollapse,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_collapse_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.cd_collapse),
                            tint = colors.textPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    // Audio / Video Stage Switcher Pill
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.cardSurface)
                            .border(0.8.dp, colors.hairlineBorder, CircleShape)
                            .padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StagePillButton(
                            label = if (track.isVideo) "Cover" else "Song",
                            icon = NocturneIcons.MusicNote,
                            selected = stageMode == StageMode.ARTWORK,
                            onClick = { stageMode = StageMode.ARTWORK }
                        )
                        StagePillButton(
                            label = if (track.isVideo) "Video" else "Visual",
                            icon = if (track.isVideo) NocturneIcons.Videos else NocturneIcons.GraphicEq,
                            selected = stageMode == StageMode.VISUAL_OR_VIDEO,
                            onClick = { stageMode = StageMode.VISUAL_OR_VIDEO }
                        )
                    }

                    IconButton(
                        onClick = { showQueueSheet = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_queue_button")
                    ) {
                        Icon(
                            imageVector = NocturneIcons.Queue,
                            contentDescription = stringResource(R.string.cd_queue),
                            tint = colors.textPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Main Stage (Album Art, Live Visualizer, or Real Media3 Video Player)
            val artScale by animateFloatAsState(
                targetValue = if (playbackState.isPlaying) 1f else 0.94f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 320f),
                label = "artworkScale"
            )

            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val stageSize = (maxWidth).coerceAtMost(360.dp)
                when {
                    stageMode == StageMode.VISUAL_OR_VIDEO && track.isVideo -> {
                        VideoStageCard(
                            player = player,
                            isPlaying = playbackState.isPlaying,
                            useZoomCrop = useZoomCrop,
                            onToggleZoom = { useZoomCrop = !useZoomCrop },
                            onTogglePlayPause = onTogglePlayPause,
                            onSeekBy = onSeekBy,
                            onEnterFullscreen = { isVideoFullscreen = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 10f)
                        )
                    }

                    stageMode == StageMode.VISUAL_OR_VIDEO && !track.isVideo -> {
                        AmbientVisualizerStage(
                            track = track,
                            isPlaying = playbackState.isPlaying,
                            onBrowseVideos = {
                                onCollapse()
                                onOpenVideosTab()
                            },
                            modifier = Modifier.size(stageSize)
                        )
                    }

                    else -> {
                        val stageShape = com.example.ui.theme.g2Squircle(28.dp)
                        Box(
                            modifier = Modifier
                                .size(stageSize)
                                .scale(artScale)
                                .clip(stageShape)
                                .border(
                                    width = 0.8.dp,
                                    color = Color.White.copy(alpha = if (colors.isOled) 0.14f else 0.16f),
                                    shape = stageShape
                                )
                        ) {
                            NocturneArtwork(
                                artworkUrl = track.artworkUrl,
                                contentDescription = track.title,
                                modifier = Modifier.fillMaxSize(),
                                cornerRadius = 28.dp
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Clean Editorial Genre Eyebrow + Title + Artist + Download Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (track.album.isNotBlank()) {
                            "${track.genre.uppercase()} • ${track.album}"
                        } else {
                            track.genre.uppercase()
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!track.streamUrl.startsWith("content://")) {
                    Spacer(modifier = Modifier.width(12.dp))
                    val isDownloading = downloadProgress is DownloadProgress.Downloading
                    val savedOffline = isDownloaded ||
                        !track.localFilePath.isNullOrBlank() ||
                        downloadProgress is DownloadProgress.Completed
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (savedOffline) colors.emerald.copy(alpha = 0.14f)
                                else colors.cardSurface.copy(alpha = 0.7f)
                            )
                            .clickable(enabled = !isDownloading) {
                                if (savedOffline) {
                                    onDeleteDownload(track.id)
                                } else {
                                    onDownloadTrack(track)
                                }
                            }
                            .testTag("player_download_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isDownloading) {
                            val pct = (downloadProgress as DownloadProgress.Downloading).percent
                            CircularProgressIndicator(
                                progress = { (pct / 100f).coerceIn(0.05f, 1f) },
                                modifier = Modifier.size(22.dp),
                                color = colors.emerald,
                                strokeWidth = 2.2.dp
                            )
                        } else {
                            Icon(
                                imageVector = if (savedOffline) NocturneIcons.DownloadDone else NocturneIcons.Download,
                                contentDescription = if (savedOffline) "Saved offline" else "Download offline",
                                tint = if (savedOffline) colors.emerald else colors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            playbackState.playbackError?.let { errorMsg ->
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.rose.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.rose,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.rose.copy(alpha = 0.22f))
                            .clickable(onClick = onRetryPlayback)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                            .testTag("player_retry_button")
                    ) {
                        Text(
                            text = "Retry",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.rose
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Round-Thumb Precision Seekbar
            NowPlayingSeekbarSection(
                positionFlow = positionFlow,
                onSeekTo = onSeekTo
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Primary Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_shuffle_button")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = NocturneIcons.Shuffle,
                            contentDescription = stringResource(R.string.cd_shuffle),
                            tint = if (playbackState.shuffleEnabled) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        if (playbackState.shuffleEnabled) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("player_prev_button")
                ) {
                    Icon(
                        imageVector = NocturneIcons.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_previous),
                        tint = colors.textPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }

                // Hero Play / Pause Circle (Luxury White Disc + Crisp Dark Icon)
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .padding(5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("player_play_pause_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (playbackState.isBuffering) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(30.dp),
                                color = Color.Black,
                                strokeWidth = 3.dp
                            )
                        } else {
                            Icon(
                                imageVector = if (playbackState.isPlaying) NocturneIcons.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(
                                    if (playbackState.isPlaying) R.string.cd_pause else R.string.cd_play
                                ),
                                tint = Color.Black,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("player_next_button")
                ) {
                    Icon(
                        imageVector = NocturneIcons.SkipNext,
                        contentDescription = stringResource(R.string.cd_next),
                        tint = colors.textPrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }

                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_repeat_button")
                ) {
                    val repeatActive = playbackState.repeatMode != RepeatModeState.OFF
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (playbackState.repeatMode == RepeatModeState.ONE) {
                                NocturneIcons.RepeatOne
                            } else {
                                NocturneIcons.Repeat
                            },
                            contentDescription = stringResource(R.string.cd_repeat),
                            tint = if (repeatActive) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        if (repeatActive) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Sleek Minimalist Utility Row: Continuous Audio, Speed, Timer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UtilityActionChip(
                    icon = NocturneIcons.Headphones,
                    label = if (backgroundPlayEnabled) "Continuous" else "In-App",
                    active = backgroundPlayEnabled,
                    activeColor = colors.emerald,
                    onClick = { onToggleBackgroundPlay(!backgroundPlayEnabled) },
                    modifier = Modifier.weight(1f)
                )

                val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
                val formattedSpeed = if (playbackState.playbackSpeed % 1f == 0f) {
                    "${playbackState.playbackSpeed.toInt()}.0×"
                } else {
                    "${playbackState.playbackSpeed}×"
                }
                UtilityActionChip(
                    icon = NocturneIcons.Speed,
                    label = formattedSpeed,
                    active = playbackState.playbackSpeed != 1.0f,
                    activeColor = colors.accent,
                    onClick = {
                        val idx = speeds.indexOfFirst { abs(it - playbackState.playbackSpeed) < 0.05f }
                        val next = speeds[(idx + 1) % speeds.size]
                        onSelectSpeed(next)
                    },
                    modifier = Modifier.weight(0.75f)
                )

                val timerLabel = if (playbackState.sleepTimerRemainingSec > 0) {
                    formatTimeMs(playbackState.sleepTimerRemainingSec * 1000L)
                } else {
                    "Timer"
                }
                UtilityActionChip(
                    icon = NocturneIcons.Timer,
                    label = timerLabel,
                    active = playbackState.sleepTimerRemainingSec > 0,
                    activeColor = colors.cyan,
                    onClick = { showSleepTimerSheet = true },
                    modifier = Modifier.weight(0.85f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.elevatedSurface,
            contentWindowInsets = { WindowInsets(0) }
        ) {
            QueueBottomSheetContent(
                queue = playbackState.queue,
                currentIndex = playbackState.currentIndex,
                isPlaying = playbackState.isPlaying,
                onSelectIndex = { idx ->
                    onSelectQueueIndex(idx)
                },
                onRemoveIndex = onRemoveFromQueue,
                onClose = { showQueueSheet = false }
            )
        }
    }

    if (showSleepTimerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSleepTimerSheet = false },
            containerColor = colors.elevatedSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Sleep Timer",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = "Automatically pause background playback after a set duration.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                SleepTimerOption.entries.forEach { option ->
                    val selected = playbackState.sleepTimerOption == option
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) colors.accentSoft else colors.cardSurface)
                            .border(
                                0.8.dp,
                                if (selected) colors.accent else colors.hairlineBorder,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                onSelectSleepTimer(option)
                                showSleepTimerSheet = false
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) colors.accent else colors.textPrimary
                        )
                        if (selected && playbackState.sleepTimerRemainingSec > 0) {
                            Text(
                                text = formatTimeMs(playbackState.sleepTimerRemainingSec * 1000L),
                                style = NocturneTimeTextStyle,
                                color = colors.cyan
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun NowPlayingSeekbarSection(
    positionFlow: StateFlow<PlaybackPosition>,
    onSeekTo: (Long) -> Unit
) {
    val pos by positionFlow.collectAsState()
    RoundPrecisionSeekbar(
        positionMs = pos.positionMs,
        bufferedMs = pos.bufferedMs,
        durationMs = pos.durationMs,
        onSeekTo = onSeekTo
    )
}

@Composable
private fun StagePillButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalNocturneColors.current
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) Color.White else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color.Black else colors.textSecondary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color.Black else colors.textSecondary
        )
    }
}

@Composable
private fun UtilityActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNocturneColors.current
    Row(
        modifier = modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(
                if (active) activeColor.copy(alpha = 0.13f) else colors.cardSurface.copy(alpha = 0.65f)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) activeColor else colors.textSecondary,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) activeColor else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoStageCard(
    player: Player?,
    isPlaying: Boolean,
    useZoomCrop: Boolean,
    onToggleZoom: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onEnterFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNocturneColors.current
    var showHud by remember { mutableStateOf(true) }

    LaunchedEffect(showHud, isPlaying) {
        if (showHud && isPlaying) {
            kotlinx.coroutines.delay(3200L)
            showHud = false
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color.Black)
            .border(0.8.dp, colors.hairlineBorder, RoundedCornerShape(22.dp))
            .clickable { showHud = !showHud }
            .testTag("video_player_stage")
    ) {
        if (player != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    }
                },
                update = { view ->
                    view.player = player
                    view.resizeMode = if (useZoomCrop) {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                },
                onRelease = { view ->
                    view.player = null
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.align(Alignment.TopEnd),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onToggleZoom,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            imageVector = NocturneIcons.AspectRatio,
                            contentDescription = "Toggle aspect ratio",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onEnterFullscreen,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            imageVector = NocturneIcons.Fullscreen,
                            contentDescription = "Fullscreen video",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onSeekBy(-10_000L) },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            imageVector = NocturneIcons.Replay10,
                            contentDescription = "Rewind 10 seconds",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(colors.accent.copy(alpha = 0.9f))
                    ) {
                        Icon(
                            imageVector = if (isPlaying) NocturneIcons.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or pause video",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    IconButton(
                        onClick = { onSeekBy(10_000L) },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            imageVector = NocturneIcons.Forward10,
                            contentDescription = "Forward 10 seconds",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun FullscreenVideoOverlay(
    track: NocturneTrack,
    player: Player?,
    playbackState: PlaybackUiState,
    positionFlow: StateFlow<PlaybackPosition>,
    useZoomCrop: Boolean,
    onToggleZoom: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onExitFullscreen: () -> Unit
) {
    val colors = LocalNocturneColors.current
    var showControls by remember { mutableStateOf(true) }

    LaunchedEffect(showControls, playbackState.isPlaying) {
        if (showControls && playbackState.isPlaying) {
            kotlinx.coroutines.delay(3500L)
            showControls = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable { showControls = !showControls }
            .testTag("fullscreen_video_overlay")
    ) {
        if (player != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    }
                },
                update = { view ->
                    view.player = player
                    view.resizeMode = if (useZoomCrop) {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                },
                onRelease = { view -> view.player = null },
                modifier = Modifier.fillMaxSize()
            )
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.85f)
                            )
                        )
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.75f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = onToggleZoom) {
                            Icon(
                                imageVector = NocturneIcons.AspectRatio,
                                contentDescription = "Toggle aspect ratio",
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = onExitFullscreen) {
                            Icon(
                                imageVector = NocturneIcons.FullscreenExit,
                                contentDescription = "Exit fullscreen",
                                tint = Color.White
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { onSeekBy(-10_000L) },
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            imageVector = NocturneIcons.Replay10,
                            contentDescription = "Rewind 10 seconds",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(colors.accent)
                    ) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) NocturneIcons.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or pause",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    IconButton(
                        onClick = { onSeekBy(10_000L) },
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            imageVector = NocturneIcons.Forward10,
                            contentDescription = "Forward 10 seconds",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                ) {
                    NowPlayingSeekbarSection(
                        positionFlow = positionFlow,
                        onSeekTo = onSeekTo
                    )
                }
            }
        }
    }
}

@Composable
private fun AmbientVisualizerStage(
    track: NocturneTrack,
    isPlaying: Boolean,
    onBrowseVideos: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalNocturneColors.current
    val transition = rememberInfiniteTransition(label = "ambientViz")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vizPhase"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(26.dp))
            .background(Color.Black)
            .border(0.8.dp, colors.hairlineBorder, RoundedCornerShape(26.dp))
    ) {
        NocturneArtwork(
            artworkUrl = track.artworkUrl,
            contentDescription = track.title,
            modifier = Modifier.fillMaxSize(),
            cornerRadius = 26.dp
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.45f),
                            Color.Black.copy(alpha = 0.82f)
                        )
                    )
                )
        )

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
        ) {
            val barCount = 28
            val step = size.width / barCount
            val barWidth = step * 0.55f
            for (i in 0 until barCount) {
                val wave = if (isPlaying) {
                    val v1 = sin(phase + i * 0.42f)
                    val v2 = sin(phase * 1.7f - i * 0.25f)
                    0.22f + 0.72f * ((v1 + v2 + 2f) / 4f)
                } else {
                    0.18f + 0.12f * ((sin(i * 0.6f) + 1f) / 2f)
                }
                val barH = size.height * wave
                val x = i * step + (step - barWidth) / 2f
                val y = (size.height - barH) / 2f
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(colors.cyan, colors.accent)),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(14.dp)
                .clip(CircleShape)
                .clickable(onClick = onBrowseVideos),
            color = colors.elevatedSurface.copy(alpha = 0.9f),
            shape = CircleShape
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = NocturneIcons.Videos,
                    contentDescription = null,
                    tint = colors.cyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Watch Music Videos",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textPrimary
                )
            }
        }
    }
}

@Composable
private fun QueueBottomSheetContent(
    queue: List<NocturneTrack>,
    currentIndex: Int,
    isPlaying: Boolean,
    onSelectIndex: (Int) -> Unit,
    onRemoveIndex: (Int) -> Unit,
    onClose: () -> Unit
) {
    val colors = LocalNocturneColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Up Next Queue",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = "${queue.size} tracks in active session",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close queue",
                    tint = colors.textSecondary
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(
                items = queue,
                key = { idx, item -> "${idx}_${item.id}" }
            ) { index, item ->
                val isCurrent = index == currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isCurrent) colors.accentSoft else colors.cardSurface)
                        .border(
                            0.7.dp,
                            if (isCurrent) colors.accent.copy(alpha = 0.5f) else colors.hairlineBorder,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onSelectIndex(index) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NocturneArtwork(
                        artworkUrl = item.artworkUrl,
                        contentDescription = item.title,
                        modifier = Modifier.size(44.dp),
                        cornerRadius = 10.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isCurrent) colors.accent else colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isCurrent) {
                        MiniEqualizerBars(isPlaying = isPlaying)
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        IconButton(onClick = { onRemoveIndex(index) }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove from queue",
                                tint = colors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
