package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.DownloadProgress
import com.example.data.model.NocturneTrack
import com.example.ui.components.NocturneIcons
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.LocalNocturneColors
import com.example.ui.theme.g2Squircle

@Composable
fun LibraryScreen(
    downloadedTracks: List<NocturneTrack>,
    downloadedIds: Set<String>,
    downloadStates: Map<String, DownloadProgress>,
    recentTracks: List<NocturneTrack>,
    localTracks: List<NocturneTrack>,
    currentTrackId: String?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickLocalMedia: () -> Unit,
    onPlayTrack: (NocturneTrack, List<NocturneTrack>) -> Unit,
    onPlayNext: (NocturneTrack) -> Unit,
    onAddToQueue: (NocturneTrack) -> Unit,
    onDownloadTrack: (NocturneTrack) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    val colors = LocalNocturneColors.current
    val activeDownloads = downloadStates.entries.filter { it.value is DownloadProgress.Downloading }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .testTag("library_screen"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 10.dp,
            bottom = bottomPadding + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "library_title") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.cardSurface)
                            .border(0.7.dp, colors.hairlineBorder, CircleShape)
                            .clickable(onClick = onOpenDrawer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = NocturneIcons.MenuLines,
                            contentDescription = "Open menu",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Library",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Saved MP3s, local audio & history",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.cardSurface)
                        .border(0.7.dp, colors.hairlineBorder, CircleShape)
                        .clickable(onClick = onOpenSettings)
                        .testTag("library_settings_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = NocturneIcons.Settings,
                        contentDescription = "Settings",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        // Offline Public MP3 Downloads Section
        item(key = "downloads_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = NocturneIcons.DownloadDone,
                        contentDescription = null,
                        tint = colors.emerald,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "Saved MP3s (${downloadedTracks.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                }
                Text(
                    text = "Music/Espresso",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.emerald
                )
            }
        }

        if (activeDownloads.isNotEmpty()) {
            itemsIndexed(
                items = activeDownloads,
                key = { _, entry -> "active_dl_${entry.key}" }
            ) { _, entry ->
                val prog = entry.value as DownloadProgress.Downloading
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(g2Squircle(16.dp))
                        .background(colors.cardSurface)
                        .border(0.7.dp, colors.emerald.copy(alpha = 0.35f), g2Squircle(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = prog.stage,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.emerald
                        )
                        Text(
                            text = "${prog.percent}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textPrimary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (prog.percent / 100f).coerceIn(0.05f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape),
                        color = colors.emerald,
                        trackColor = colors.elevatedSurface
                    )
                }
            }
        }

        if (downloadedTracks.isEmpty() && activeDownloads.isEmpty()) {
            item(key = "downloads_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(g2Squircle(18.dp))
                        .background(colors.cardSurface)
                        .border(0.7.dp, colors.hairlineBorder, g2Squircle(18.dp))
                        .padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Downloaded songs are converted to 320 kbps MP3 and saved directly in Music/Espresso on your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        } else if (downloadedTracks.isNotEmpty()) {
            itemsIndexed(
                items = downloadedTracks,
                key = { _, item -> "dl_${item.id}" }
            ) { _, track ->
                TrackRowItem(
                    track = track,
                    isCurrentTrack = track.id == currentTrackId,
                    isPlaying = isPlaying && track.id == currentTrackId,
                    onClick = { onPlayTrack(track, downloadedTracks) },
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) },
                    isDownloaded = true,
                    downloadProgress = downloadStates[track.id],
                    onDownload = null,
                    onDeleteDownload = { onDeleteDownload(track.id) }
                )
            }
        }

        // Open Local Device Audio / Video Picker (Zero-permission SAF)
        item(key = "local_picker_card") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(g2Squircle(20.dp))
                    .background(colors.cardSurface)
                    .border(0.8.dp, colors.hairlineBorder, g2Squircle(20.dp))
                    .clickable(onClick = onPickLocalMedia)
                    .padding(16.dp)
                    .testTag("import_local_media_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(g2Squircle(14.dp))
                        .background(Color.White.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = NocturneIcons.Folder,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Local Audio & Video",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Open MP3, FLAC, WAV, or MP4 files from device",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                Icon(
                    imageVector = NocturneIcons.ChevronRight,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (localTracks.isNotEmpty()) {
            item(key = "local_tracks_header") {
                Text(
                    text = "Device Media (${localTracks.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
            itemsIndexed(
                items = localTracks,
                key = { _, item -> "local_${item.id}" }
            ) { _, track ->
                TrackRowItem(
                    track = track,
                    isCurrentTrack = track.id == currentTrackId,
                    isPlaying = isPlaying && track.id == currentTrackId,
                    onClick = { onPlayTrack(track, localTracks) },
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) }
                )
            }
        }

        // Recently Played History
        item(key = "history_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = NocturneIcons.History,
                        contentDescription = null,
                        tint = colors.textPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "Recently Played",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                }
                if (recentTracks.isNotEmpty()) {
                    IconButton(
                        onClick = onClearHistory,
                        modifier = Modifier.testTag("clear_history_button")
                    ) {
                        Icon(
                            imageVector = NocturneIcons.Trash,
                            contentDescription = "Clear listening history",
                            tint = colors.textSecondary
                        )
                    }
                }
            }
        }

        if (recentTracks.isEmpty()) {
            item(key = "history_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(g2Squircle(18.dp))
                        .background(colors.cardSurface)
                        .border(0.7.dp, colors.hairlineBorder, g2Squircle(18.dp))
                        .padding(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tracks and videos you play appear here for instant replay.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        } else {
            itemsIndexed(
                items = recentTracks,
                key = { _, item -> "recent_${item.id}" }
            ) { _, track ->
                TrackRowItem(
                    track = track,
                    isCurrentTrack = track.id == currentTrackId,
                    isPlaying = isPlaying && track.id == currentTrackId,
                    onClick = { onPlayTrack(track, recentTracks) },
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) },
                    isDownloaded = downloadedIds.contains(track.id),
                    downloadProgress = downloadStates[track.id],
                    onDownload = { onDownloadTrack(track) },
                    onDeleteDownload = { onDeleteDownload(track.id) }
                )
            }
        }
    }
}
