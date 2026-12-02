package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.NocturneTrack
import com.example.ui.SearchUiState
import com.example.ui.components.NocturneIcons
import com.example.ui.components.TrackRowItem
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.LocalNocturneColors
import com.example.ui.theme.g2Squircle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    state: SearchUiState,
    currentTrackId: String?,
    isPlaying: Boolean,
    downloadedIds: Set<String>,
    downloadStates: Map<String, com.example.data.model.DownloadProgress>,
    bottomPadding: Dp,
    onQueryChanged: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onPlayTrack: (NocturneTrack, List<NocturneTrack>) -> Unit,
    onPlayNext: (NocturneTrack) -> Unit,
    onAddToQueue: (NocturneTrack) -> Unit,
    onDownloadTrack: (NocturneTrack) -> Unit,
    onDeleteDownload: (String) -> Unit
) {
    val colors = LocalNocturneColors.current
    val keyboard = LocalSoftwareKeyboardController.current

    val quickQueries = listOf(
        "The Weeknd",
        "Daft Punk",
        "Kendrick Lamar",
        "Taylor Swift",
        "Lo-Fi Chill",
        "Billie Eilish",
        "Coldplay",
        "Jazz"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .testTag("search_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Search Anywhere",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
            Text(
                text = "Tracks, artists, live sessions & videos",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_input"),
                placeholder = {
                    Text(
                        text = "Search artists, tracks, genres, concerts...",
                        color = colors.textMuted
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = Color.White
                    )
                },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(
                            onClick = { onQueryChanged("") },
                            modifier = Modifier.testTag("search_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = colors.textSecondary
                            )
                        }
                    }
                },
                singleLine = true,
                shape = g2Squircle(18.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboard?.hide()
                        onSubmitSearch(state.query)
                    }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.cardSurface,
                    unfocusedContainerColor = colors.cardSurface,
                    focusedBorderColor = Color.White.copy(alpha = 0.72f),
                    unfocusedBorderColor = colors.hairlineBorder,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                    cursorColor = Color.White
                )
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 4.dp,
                bottom = bottomPadding + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.query.isBlank()) {
                item(key = "quick_moods") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Explore Soundscapes",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            quickQueries.forEach { tag ->
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.cardSurface)
                                        .border(0.8.dp, colors.hairlineBorder, CircleShape)
                                        .clickable {
                                            keyboard?.hide()
                                            onSubmitSearch(tag)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 9.dp)
                                        .testTag("search_tag_$tag")
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (state.isSearching) {
                item(key = "searching") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }
            } else if (state.hasSearched && state.audioResults.isEmpty() && state.videoResults.isEmpty()) {
                item(key = "no_results") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = state.errorMessage ?: "No matching tracks or videos found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            } else {
                if (state.audioResults.isNotEmpty()) {
                    item(key = "audio_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Icon(
                                imageVector = NocturneIcons.GraphicEq,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Audio (${state.audioResults.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                        }
                    }

                    itemsIndexed(
                        items = state.audioResults,
                        key = { _, item -> "audio_${item.id}" }
                    ) { _, track ->
                        TrackRowItem(
                            track = track,
                            isCurrentTrack = track.id == currentTrackId,
                            isPlaying = isPlaying && track.id == currentTrackId,
                            onClick = { onPlayTrack(track, state.audioResults) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            isDownloaded = downloadedIds.contains(track.id),
                            downloadProgress = downloadStates[track.id],
                            onDownload = { onDownloadTrack(track) },
                            onDeleteDownload = { onDeleteDownload(track.id) }
                        )
                    }
                }

                if (state.videoResults.isNotEmpty()) {
                    item(key = "video_header") {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = NocturneIcons.Videos,
                                contentDescription = null,
                                tint = colors.cyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Videos & Live (${state.videoResults.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                        }
                    }

                    itemsIndexed(
                        items = state.videoResults,
                        key = { _, item -> "video_${item.id}" }
                    ) { _, video ->
                        TrackRowItem(
                            track = video,
                            isCurrentTrack = video.id == currentTrackId,
                            isPlaying = isPlaying && video.id == currentTrackId,
                            onClick = { onPlayTrack(video, state.videoResults) },
                            onPlayNext = { onPlayNext(video) },
                            onAddToQueue = { onAddToQueue(video) },
                            isDownloaded = downloadedIds.contains(video.id),
                            downloadProgress = downloadStates[video.id],
                            onDownload = { onDownloadTrack(video) },
                            onDeleteDownload = { onDeleteDownload(video.id) }
                        )
                    }
                }
            }
        }
    }
}
