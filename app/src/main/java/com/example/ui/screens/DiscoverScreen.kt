package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.NocturnePlaylist
import com.example.data.model.NocturneTrack
import com.example.ui.DiscoverUiState
import com.example.ui.components.NocturneArtwork
import com.example.ui.components.NocturneIcons
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.LocalNocturneColors
import com.example.ui.theme.NocturneThemeMode
import com.example.ui.theme.g2Squircle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    state: DiscoverUiState,
    genres: List<String>,
    currentTrackId: String?,
    isPlaying: Boolean,
    themeMode: NocturneThemeMode,
    downloadedIds: Set<String>,
    downloadStates: Map<String, com.example.data.model.DownloadProgress>,
    bottomPadding: Dp,
    onOpenDrawer: () -> Unit,
    onSelectTheme: (NocturneThemeMode) -> Unit,
    onSelectGenre: (String) -> Unit,
    onRefreshCatalog: (Boolean) -> Unit,
    onPlayTrack: (NocturneTrack, List<NocturneTrack>) -> Unit,
    onPlayNext: (NocturneTrack) -> Unit,
    onAddToQueue: (NocturneTrack) -> Unit,
    onDownloadTrack: (NocturneTrack) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onOpenPlaylist: (NocturnePlaylist) -> Unit,
    onClosePlaylist: () -> Unit
) {
    val colors = LocalNocturneColors.current
    var showThemeMenu by remember { mutableStateOf(false) }

    PullToRefreshBox(
        isRefreshing = state.isLoading && state.trendingTracks.isNotEmpty(),
        onRefresh = { onRefreshCatalog(true) },
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .testTag("discover_screen")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = 10.dp,
                bottom = bottomPadding + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Bar: 3-line drawer trigger (left), Centered Espresso Icon + Name (center), Circular Theme Menu (right)
            item(key = "header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 2.dp)
                ) {
                    // Top-Left 3-line slide drawer icon
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.cardSurface)
                            .border(0.7.dp, colors.hairlineBorder, CircleShape)
                            .clickable(onClick = onOpenDrawer)
                            .testTag("open_drawer_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = NocturneIcons.MenuLines,
                            contentDescription = "Open menu & settings",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Perfectly Centered Espresso Emblem + App Name
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_espresso_launcher_1796223693524),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(g2Squircle(10.dp))
                                .border(0.6.dp, Color.White.copy(alpha = 0.16f), g2Squircle(10.dp))
                        )
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = colors.textPrimary
                        )
                    }

                    // Top-Right Straight Circular Icon Button -> Theme Menu (Dark / Pitch Black)
                    Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.cardSurface)
                                .border(0.7.dp, colors.hairlineBorder, CircleShape)
                                .clickable { showThemeMenu = true }
                                .testTag("quick_theme_toggle"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (themeMode == NocturneThemeMode.OLED_BLACK) {
                                    NocturneIcons.OledContrast
                                } else {
                                    NocturneIcons.DarkMode
                                },
                                contentDescription = stringResource(R.string.cd_theme_toggle),
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = showThemeMenu,
                            onDismissRequest = { showThemeMenu = false },
                            containerColor = colors.elevatedSurface
                        ) {
                            DropdownMenuItem(
                                text = { Text("Dark", color = colors.textPrimary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = NocturneIcons.DarkMode,
                                        contentDescription = null,
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = {
                                    if (themeMode == NocturneThemeMode.STUDIO_DARK) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    showThemeMenu = false
                                    onSelectTheme(NocturneThemeMode.STUDIO_DARK)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Pitch Black", color = colors.textPrimary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = NocturneIcons.OledContrast,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = {
                                    if (themeMode == NocturneThemeMode.OLED_BLACK) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                },
                                onClick = {
                                    showThemeMenu = false
                                    onSelectTheme(NocturneThemeMode.OLED_BLACK)
                                }
                            )
                        }
                    }
                }
            }

            // Hero Featured "Espresso" Showcase Banner with G2 Squircle Curve
            item(key = "hero_banner") {
                val heroShape = g2Squircle(26.dp)
                val featuredTrack = state.trendingTracks.firstOrNull {
                    it.title.equals("Espresso", ignoreCase = true)
                } ?: state.trendingTracks.firstOrNull()

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .height(172.dp)
                        .clip(heroShape)
                        .border(0.7.dp, Color.White.copy(alpha = 0.12f), heroShape)
                        .clickable(enabled = featuredTrack != null) {
                            featuredTrack?.let { onPlayTrack(it, state.trendingTracks) }
                        }
                        .testTag("hero_play_banner")
                ) {
                    if (featuredTrack?.artworkUrl != null) {
                        NocturneArtwork(
                            artworkUrl = featuredTrack.artworkUrl,
                            contentDescription = "Espresso",
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 26.dp
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_studio_1796215776932),
                            contentDescription = "Espresso mix",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.88f),
                                        Color.Black.copy(alpha = 0.45f),
                                        Color.Black.copy(alpha = 0.12f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "NOW FEATURED",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Espresso",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = featuredTrack?.artist ?: "Global Mix",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play Espresso",
                                    tint = Color.Black,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Genre Filter Chips (crisp white active state, zero violet clutter)
            item(key = "genres") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(genres, key = { it }) { genre ->
                        val selected = state.selectedGenre == genre
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) Color.White else colors.cardSurface)
                                .border(
                                    0.8.dp,
                                    if (selected) Color.White else colors.hairlineBorder,
                                    CircleShape
                                )
                                .clickable { onSelectGenre(genre) }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("genre_chip_$genre")
                        ) {
                            Text(
                                text = genre,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) Color.Black else colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Curated Trending Albums / Playlists Carousel with G2 Squircle Cards
            if (state.playlists.isNotEmpty()) {
                item(key = "playlists_header") {
                    Text(
                        text = "Top Albums",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                }
                item(key = "playlists_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.playlists, key = { it.id }) { playlist ->
                            val cardShape = g2Squircle(20.dp)
                            Column(
                                modifier = Modifier
                                    .width(148.dp)
                                    .clip(cardShape)
                                    .background(colors.cardSurface)
                                    .border(0.6.dp, colors.hairlineBorder.copy(alpha = 0.7f), cardShape)
                                    .clickable { onOpenPlaylist(playlist) }
                                    .padding(10.dp)
                                    .testTag("playlist_card_${playlist.id}")
                            ) {
                                NocturneArtwork(
                                    artworkUrl = playlist.artworkUrl,
                                    contentDescription = playlist.name,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(128.dp),
                                    cornerRadius = 14.dp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = playlist.creator,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Top Charts Section Title + Refresh & Shuffle Rotation Trigger
            item(key = "tracks_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (state.selectedGenre == "All") {
                            "Top Charts"
                        } else {
                            "${state.selectedGenre} Charts"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    IconButton(
                        onClick = { onRefreshCatalog(true) },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.cardSurface)
                            .testTag("refresh_charts_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh charts",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            when {
                state.isLoading && state.trendingTracks.isEmpty() -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Color.White)
                        }
                    }
                }

                state.errorMessage != null && state.trendingTracks.isEmpty() -> {
                    item(key = "error") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp)
                                .clip(g2Squircle(22.dp))
                                .background(colors.cardSurface)
                                .border(0.8.dp, colors.hairlineBorder, g2Squircle(22.dp))
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Catalog Unavailable",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            Button(
                                onClick = { onRefreshCatalog(true) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color.White)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry", color = Color.Black)
                            }
                        }
                    }
                }

                else -> {
                    itemsIndexed(
                        items = state.trendingTracks,
                        key = { _, item -> item.id }
                    ) { _, track ->
                        TrackRowItem(
                            track = track,
                            isCurrentTrack = track.id == currentTrackId,
                            isPlaying = isPlaying && track.id == currentTrackId,
                            onClick = { onPlayTrack(track, state.trendingTracks) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            isDownloaded = downloadedIds.contains(track.id),
                            downloadProgress = downloadStates[track.id],
                            onDownload = { onDownloadTrack(track) },
                            onDeleteDownload = { onDeleteDownload(track.id) },
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }
        }
    }

    // Playlist Tracks Modal Sheet
    val selectedPlaylist = state.selectedPlaylist
    if (selectedPlaylist != null) {
        ModalBottomSheet(
            onDismissRequest = onClosePlaylist,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.elevatedSurface,
            contentWindowInsets = { WindowInsets(0) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    NocturneArtwork(
                        artworkUrl = selectedPlaylist.artworkUrl,
                        contentDescription = selectedPlaylist.name,
                        modifier = Modifier.size(64.dp),
                        cornerRadius = 16.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedPlaylist.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "By ${selectedPlaylist.creator}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (state.isLoadingPlaylistTracks) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color.White)
                    }
                } else if (state.selectedPlaylistTracks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No playable tracks found in this collection.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp),
                        contentPadding = PaddingValues(bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(
                            items = state.selectedPlaylistTracks,
                            key = { _, item -> item.id }
                        ) { _, track ->
                            TrackRowItem(
                                track = track,
                                isCurrentTrack = track.id == currentTrackId,
                                isPlaying = isPlaying && track.id == currentTrackId,
                                onClick = {
                                    onPlayTrack(track, state.selectedPlaylistTracks)
                                    onClosePlaylist()
                                },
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
        }
    }
}
