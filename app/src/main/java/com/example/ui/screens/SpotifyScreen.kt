package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.connectors.SpotifyPkceHelper
import com.example.data.local.NocturneSettings
import com.example.data.model.DownloadProgress
import com.example.data.model.NocturnePlaylist
import com.example.data.model.NocturneTrack
import com.example.ui.SpotifyUiState
import com.example.ui.components.NocturneArtwork
import com.example.ui.components.NocturneIcons
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.LocalNocturneColors
import com.example.ui.theme.g2Squircle

private data class SpotifyPreset(
    val title: String,
    val subtitle: String,
    val url: String
)

private val curatedSpotifyPresets = listOf(
    SpotifyPreset(
        title = "Today's Top Hits",
        subtitle = "Global Chart Mix",
        url = "https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M"
    ),
    SpotifyPreset(
        title = "Hot Hits India",
        subtitle = "Hindi & Desi Pop",
        url = "https://open.spotify.com/playlist/37i9dQZF1DX0XUfTFmNBRM"
    ),
    SpotifyPreset(
        title = "RapCaviar",
        subtitle = "Hip-Hop Heavyweights",
        url = "https://open.spotify.com/playlist/37i9dQZF1DX0XUsuxWHRQd"
    ),
    SpotifyPreset(
        title = "Chill Hits",
        subtitle = "Late Night Vibes",
        url = "https://open.spotify.com/playlist/37i9dQZF1DX4WYpdgoIcn6"
    ),
    SpotifyPreset(
        title = "mint",
        subtitle = "Electronic & Dance",
        url = "https://open.spotify.com/playlist/37i9dQZF1DX4dyzvuaRJ0n"
    )
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SpotifyScreen(
    state: SpotifyUiState,
    settings: NocturneSettings,
    currentTrackId: String?,
    isPlaying: Boolean,
    downloadedIds: Set<String>,
    downloadStates: Map<String, DownloadProgress>,
    bottomPadding: Dp,
    onLinkInputChanged: (String) -> Unit,
    onImportLink: (String) -> Unit,
    onSelectOverviewTab: (Int) -> Unit,
    onOpenAuthSetup: () -> Unit,
    onDismissAuthSetup: () -> Unit,
    onBeginSpotifyOAuth: (String) -> Unit,
    onRefreshAccount: () -> Unit,
    onDisconnectAccount: () -> Unit,
    onOpenPlaylist: (NocturnePlaylist) -> Unit,
    onClosePlaylistSheet: () -> Unit,
    onPlayTrack: (NocturneTrack, List<NocturneTrack>) -> Unit,
    onPlayNext: (NocturneTrack) -> Unit,
    onAddToQueue: (NocturneTrack) -> Unit,
    onDownloadTrack: (NocturneTrack) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val colors = LocalNocturneColors.current
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .testTag("spotify_screen"),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 12.dp,
            bottom = bottomPadding + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "spotify_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = NocturneIcons.Spotify,
                            contentDescription = null,
                            tint = colors.emerald,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = "Spotify Bridge",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary
                        )
                    }
                    Text(
                        text = "Account playlists & link resolver via YouTube / 320k",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }

                if (settings.isSpotifyConnected) {
                    IconButton(onClick = onRefreshAccount) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Spotify overview",
                            tint = colors.emerald
                        )
                    }
                }
            }
        }

        // Spotify Account Connection / Overview Hero Card
        item(key = "spotify_account_card") {
            if (!settings.isSpotifyConnected) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(g2Squircle(24.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colors.emerald.copy(alpha = 0.16f),
                                    colors.cardSurface
                                )
                            )
                        )
                        .border(0.8.dp, colors.emerald.copy(alpha = 0.35f), g2Squircle(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(colors.emerald.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = NocturneIcons.Spotify,
                                contentDescription = null,
                                tint = colors.emerald,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Connect Spotify Account",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Sync personal playlists, Liked Songs & Top Tracks with OAuth PKCE.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenAuthSetup,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("spotify_connect_button")
                        ) {
                            Text(
                                text = "Connect Spotify",
                                color = Color.Black,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else {
                val userName = state.profile?.displayName
                    ?: settings.spotifyUserName.ifBlank { "Connected Listener" }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(g2Squircle(22.dp))
                        .background(colors.cardSurface)
                        .border(0.8.dp, colors.emerald.copy(alpha = 0.4f), g2Squircle(22.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NocturneArtwork(
                        artworkUrl = state.profile?.imageUrl ?: settings.spotifyUserImage.takeIf { it.isNotBlank() },
                        contentDescription = userName,
                        modifier = Modifier.size(48.dp),
                        cornerRadius = 24.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userName,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${state.playlists.size} playlists • ${state.likedTracks.size} liked synced",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.emerald
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.elevatedSurface)
                            .clickable(onClick = onDisconnectAccount)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("spotify_disconnect_button")
                    ) {
                        Text(
                            text = "Sign Out",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        // Spotify Link Connector (Works anytime without login too)
        item(key = "spotify_link_connector") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(g2Squircle(22.dp))
                    .background(colors.cardSurface)
                    .border(0.8.dp, colors.hairlineBorder, g2Squircle(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Playlist & Album Connector",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = "Paste any Spotify playlist, album, or track link to play via YouTube & 320k engines.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.linkInput,
                        onValueChange = onLinkInputChanged,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("spotify_link_input"),
                        placeholder = {
                            Text(
                                text = "https://open.spotify.com/playlist/...",
                                color = colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        shape = g2Squircle(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                keyboard?.hide()
                                onImportLink(state.linkInput)
                            }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.elevatedSurface,
                            unfocusedContainerColor = colors.elevatedSurface,
                            focusedBorderColor = colors.emerald,
                            unfocusedBorderColor = colors.hairlineBorder,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            cursorColor = colors.emerald
                        )
                    )

                    Button(
                        onClick = {
                            keyboard?.hide()
                            onImportLink(state.linkInput)
                        },
                        enabled = !state.isImportingLink && state.linkInput.isNotBlank(),
                        shape = g2Squircle(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("spotify_import_button")
                    ) {
                        if (state.isImportingLink) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.Black,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("Load", color = Color.Black, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    curatedSpotifyPresets.forEach { preset ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.elevatedSurface)
                                .clickable { onImportLink(preset.url) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = preset.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }
        }

        if (state.errorMessage != null) {
            item(key = "spotify_error") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(g2Squircle(16.dp))
                        .background(colors.rose.copy(alpha = 0.14f))
                        .padding(14.dp)
                ) {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.rose
                    )
                }
            }
        }

        // Connected Account Overview Tabs (Playlists / Top Tracks / Liked / Recent)
        if (settings.isSpotifyConnected) {
            item(key = "spotify_overview_tabs") {
                val sections = listOf("Playlists", "Top Tracks", "Liked", "Recent")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    sections.forEachIndexed { idx, label ->
                        val selected = state.activeOverviewSection == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (selected) colors.emerald else colors.cardSurface)
                                .border(
                                    0.7.dp,
                                    if (selected) colors.emerald else colors.hairlineBorder,
                                    CircleShape
                                )
                                .clickable { onSelectOverviewTab(idx) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) Color.Black else colors.textSecondary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (state.isLoadingOverview) {
                item(key = "spotify_overview_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colors.emerald)
                    }
                }
            } else {
                when (state.activeOverviewSection) {
                    0 -> {
                        if (state.playlists.isEmpty()) {
                            item(key = "sp_pl_empty") {
                                EmptySpotifyCard("No Spotify playlists returned yet. Tap refresh to sync.")
                            }
                        } else {
                            item(key = "sp_pl_row") {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(state.playlists, key = { it.id }) { pl ->
                                        Column(
                                            modifier = Modifier
                                                .width(152.dp)
                                                .clip(g2Squircle(20.dp))
                                                .background(colors.cardSurface)
                                                .border(0.7.dp, colors.hairlineBorder, g2Squircle(20.dp))
                                                .clickable { onOpenPlaylist(pl) }
                                                .padding(10.dp)
                                        ) {
                                            NocturneArtwork(
                                                artworkUrl = pl.artworkUrl,
                                                contentDescription = pl.name,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(132.dp),
                                                cornerRadius = 14.dp
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = pl.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${pl.trackCount} tracks",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.textSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        val tracks = when (state.activeOverviewSection) {
                            1 -> state.topTracks
                            2 -> state.likedTracks
                            else -> state.recentlyPlayed
                        }
                        if (tracks.isEmpty()) {
                            item(key = "sp_tracks_empty") {
                                EmptySpotifyCard("No tracks in this Spotify section yet.")
                            }
                        } else {
                            itemsIndexed(
                                items = tracks,
                                key = { _, item -> "sp_ov_${item.id}" }
                            ) { _, track ->
                                TrackRowItem(
                                    track = track,
                                    isCurrentTrack = track.id == currentTrackId,
                                    isPlaying = isPlaying && track.id == currentTrackId,
                                    onClick = { onPlayTrack(track, tracks) },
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

    // Imported or Opened Spotify Playlist Sheet
    val activePlaylist = state.importedPlaylist
    if (activePlaylist != null) {
        ModalBottomSheet(
            onDismissRequest = onClosePlaylistSheet,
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
                        artworkUrl = activePlaylist.artworkUrl,
                        contentDescription = activePlaylist.name,
                        modifier = Modifier.size(64.dp),
                        cornerRadius = 14.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = activePlaylist.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${activePlaylist.creator} • ${state.importedTracks.size} tracks",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.emerald
                        )
                    }
                    if (state.importedTracks.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(colors.emerald)
                                .clickable {
                                    onPlayTrack(state.importedTracks.first(), state.importedTracks)
                                    onClosePlaylistSheet()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play all Spotify playlist tracks",
                                tint = Color.Black,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (state.isImportingLink) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = colors.emerald)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(400.dp),
                        contentPadding = PaddingValues(bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = state.importedTracks,
                            key = { _, item -> "sp_sheet_${item.id}" }
                        ) { _, track ->
                            TrackRowItem(
                                track = track,
                                isCurrentTrack = track.id == currentTrackId,
                                isPlaying = isPlaying && track.id == currentTrackId,
                                onClick = {
                                    onPlayTrack(track, state.importedTracks)
                                    onClosePlaylistSheet()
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

    // OAuth 2.0 PKCE Setup & Client ID Sheet
    if (state.showAuthSetupSheet) {
        var clientIdText by remember(settings.effectiveSpotifyClientId) {
            mutableStateOf(settings.effectiveSpotifyClientId)
        }
        ModalBottomSheet(
            onDismissRequest = onDismissAuthSetup,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.elevatedSurface,
            contentWindowInsets = { WindowInsets(0) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Spotify Account Sign-In (PKCE)",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = "Enter your Spotify Developer App Client ID and add this Redirect URI in your Spotify Dashboard:",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(g2Squircle(14.dp))
                        .background(colors.cardSurface)
                        .border(0.7.dp, colors.hairlineBorder, g2Squircle(14.dp))
                        .clickable {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Spotify Redirect URI", SpotifyPkceHelper.REDIRECT_URI))
                            onShowMessage("Copied redirect URI")
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = SpotifyPkceHelper.REDIRECT_URI,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.emerald
                    )
                    Text(
                        text = "Copy",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }

                OutlinedTextField(
                    value = clientIdText,
                    onValueChange = { clientIdText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Spotify Client ID", color = colors.textSecondary) },
                    placeholder = { Text("32-character Client ID", color = colors.textMuted) },
                    singleLine = true,
                    shape = g2Squircle(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.cardSurface,
                        unfocusedContainerColor = colors.cardSurface,
                        focusedBorderColor = colors.emerald,
                        unfocusedBorderColor = colors.hairlineBorder,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        cursorColor = colors.emerald
                    )
                )

                Button(
                    onClick = { onBeginSpotifyOAuth(clientIdText.trim()) },
                    enabled = clientIdText.trim().length >= 16,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.emerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "Continue with Spotify",
                        color = Color.Black,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun EmptySpotifyCard(message: String) {
    val colors = LocalNocturneColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(g2Squircle(20.dp))
            .background(colors.cardSurface)
            .border(0.7.dp, colors.hairlineBorder, g2Squircle(20.dp))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
    }
}
