package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.NocturneTrack
import com.example.playback.PlaybackPosition
import com.example.playback.PlaybackUiState
import com.example.ui.theme.LocalNocturneColors
import com.example.ui.theme.NocturneTimeTextStyle
import com.example.ui.theme.g2Squircle
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.sin

@Composable
fun NocturneArtwork(
    artworkUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp
) {
    val colors = LocalNocturneColors.current
    val shape = g2Squircle(cornerRadius)

    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.elevatedSurface)
    ) {
        if (artworkUrl.isNullOrBlank()) {
            Image(
                painter = painterResource(id = R.drawable.img_artwork_fallback_1796215777440),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(artworkUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    Image(
                        painter = painterResource(id = R.drawable.img_artwork_fallback_1796215777440),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                },
                error = {
                    Image(
                        painter = painterResource(id = R.drawable.img_artwork_fallback_1796215777440),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            )
        }
    }
}

@Composable
fun MiniEqualizerBars(
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalNocturneColors.current
    val transition = rememberInfiniteTransition(label = "eq")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eqPhase"
    )

    Canvas(modifier = modifier.size(width = 18.dp, height = 16.dp)) {
        val barWidth = size.width / 5f
        val gap = barWidth * 0.65f
        val heights = if (isPlaying) {
            listOf(
                0.35f + 0.55f * ((sin(phase) + 1f) / 2f),
                0.45f + 0.55f * ((sin(phase + 2.1f) + 1f) / 2f),
                0.30f + 0.65f * ((sin(phase + 4.2f) + 1f) / 2f)
            )
        } else {
            listOf(0.35f, 0.55f, 0.4f)
        }
        heights.forEachIndexed { i, frac ->
            val h = size.height * frac
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = colors.emerald,
                topLeft = Offset(x, size.height - h),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun TrackRowItem(
    track: NocturneTrack,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    modifier: Modifier = Modifier,
    indexLabel: Int? = null,
    isDownloaded: Boolean = false,
    downloadProgress: com.example.data.model.DownloadProgress? = null,
    onDownload: (() -> Unit)? = null,
    onDeleteDownload: (() -> Unit)? = null
) {
    val colors = LocalNocturneColors.current
    var showMenu by remember { mutableStateOf(false) }

    val rowShape = g2Squircle(16.dp)
    val rowBg = if (isCurrentTrack) Color.White.copy(alpha = 0.08f) else Color.Transparent
    val isDownloading = downloadProgress is com.example.data.model.DownloadProgress.Downloading
    val savedOffline = isDownloaded ||
        !track.localFilePath.isNullOrBlank() ||
        downloadProgress is com.example.data.model.DownloadProgress.Completed

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(rowBg)
            .then(
                if (isCurrentTrack) {
                    Modifier.border(0.8.dp, Color.White.copy(alpha = 0.28f), rowShape)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag("track_row_${track.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(54.dp)) {
            NocturneArtwork(
                artworkUrl = track.artworkUrl,
                contentDescription = track.title,
                modifier = Modifier
                    .fillMaxSize()
                    .border(0.6.dp, Color.White.copy(alpha = 0.08f), g2Squircle(14.dp)),
                cornerRadius = 14.dp
            )
            if (isCurrentTrack) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(g2Squircle(14.dp))
                        .background(Color.Black.copy(alpha = 0.54f)),
                    contentAlignment = Alignment.Center
                ) {
                    MiniEqualizerBars(isPlaying = isPlaying)
                }
            } else if (track.isVideo) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .background(colors.canvas.copy(alpha = 0.85f), g2Squircle(6.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = NocturneIcons.VideosFilled,
                        contentDescription = null,
                        tint = colors.cyan,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (isCurrentTrack) Color.White else colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (savedOffline) {
                    Icon(
                        imageVector = NocturneIcons.DownloadDone,
                        contentDescription = "Saved offline",
                        tint = colors.emerald,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (track.durationSec > 0) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                    Text(
                        text = formatTimeMs(track.durationSec * 1000L),
                        style = NocturneTimeTextStyle,
                        color = colors.textMuted
                    )
                }
            }
        }

        if (isDownloading) {
            val pct = (downloadProgress as com.example.data.model.DownloadProgress.Downloading).percent
            Box(
                modifier = Modifier.size(36.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    progress = { (pct / 100f).coerceIn(0.05f, 1f) },
                    modifier = Modifier.size(20.dp),
                    color = colors.emerald,
                    strokeWidth = 2.dp
                )
            }
        } else if (onDownload != null && !savedOffline && !track.streamUrl.startsWith("content://")) {
            IconButton(
                onClick = onDownload,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("track_download_${track.id}")
            ) {
                Icon(
                    imageVector = NocturneIcons.Download,
                    contentDescription = "Download MP3",
                    tint = colors.textSecondary.copy(alpha = 0.8f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Box {
            IconButton(
                onClick = { showMenu = true },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("track_menu_${track.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Track options",
                    tint = colors.textMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                containerColor = colors.elevatedSurface
            ) {
                DropdownMenuItem(
                    text = { Text("Play Now", color = colors.textPrimary) },
                    onClick = {
                        showMenu = false
                        onClick()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Play Next", color = colors.textPrimary) },
                    onClick = {
                        showMenu = false
                        onPlayNext()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Add to Queue", color = colors.textPrimary) },
                    onClick = {
                        showMenu = false
                        onAddToQueue()
                    }
                )
                if (savedOffline && onDeleteDownload != null) {
                    DropdownMenuItem(
                        text = { Text("Remove Download", color = colors.rose) },
                        onClick = {
                            showMenu = false
                            onDeleteDownload()
                        }
                    )
                } else if (onDownload != null && !savedOffline && !track.streamUrl.startsWith("content://")) {
                    DropdownMenuItem(
                        text = { Text("Download MP3", color = colors.emerald) },
                        onClick = {
                            showMenu = false
                            onDownload()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun MiniPlayerBar(
    playbackState: PlaybackUiState,
    positionFlow: StateFlow<PlaybackPosition>,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = playbackState.currentTrack ?: return
    val colors = LocalNocturneColors.current
    val barShape = g2Squircle(20.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(barShape)
            .border(0.7.dp, colors.hairlineBorder.copy(alpha = 0.7f), barShape)
            .clickable(onClick = onExpand)
            .testTag("mini_player_bar"),
        color = colors.miniPlayerBg,
        tonalElevation = if (colors.isOled) 0.dp else 6.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            MiniProgressLine(positionFlow = positionFlow)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NocturneArtwork(
                    artworkUrl = track.artworkUrl,
                    contentDescription = track.title,
                    modifier = Modifier.size(44.dp),
                    cornerRadius = 11.dp
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (playbackState.isPlaying) {
                            MiniEqualizerBars(isPlaying = true)
                        }
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("mini_player_play_pause"),
                    contentAlignment = Alignment.Center
                ) {
                    if (playbackState.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(19.dp),
                            color = Color.Black,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (playbackState.isPlaying) NocturneIcons.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(
                                if (playbackState.isPlaying) R.string.cd_pause else R.string.cd_play
                            ),
                            tint = Color.Black,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mini_player_next")
                ) {
                    Icon(
                        imageVector = NocturneIcons.SkipNext,
                        contentDescription = stringResource(R.string.cd_next),
                        tint = colors.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniProgressLine(positionFlow: StateFlow<PlaybackPosition>) {
    val position by positionFlow.collectAsState()
    val colors = LocalNocturneColors.current
    val frac = if (position.durationMs > 0L) {
        (position.positionMs.toFloat() / position.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(2.5.dp)
    ) {
        drawRect(color = colors.seekTrackInactive)
        if (frac > 0f) {
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.72f), Color.White)),
                size = Size(size.width * frac, size.height)
            )
        }
    }
}
