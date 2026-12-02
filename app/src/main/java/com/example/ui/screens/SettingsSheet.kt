package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.connectors.ConnectorHealth
import com.example.data.local.NocturneSettings
import com.example.data.model.AudioQualityPreference
import com.example.data.model.ChartRegion
import com.example.data.model.ConnectorPreference
import com.example.ui.components.NocturneIcons
import com.example.ui.theme.LocalNocturneColors
import com.example.ui.theme.NocturneThemeMode
import com.example.ui.theme.g2Squircle

@Composable
fun EspressoDrawerContent(
    themeMode: NocturneThemeMode,
    onNavigateRoute: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onRefreshCatalog: () -> Unit,
    onSelectTheme: (NocturneThemeMode) -> Unit
) {
    val colors = LocalNocturneColors.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (colors.isOled) Color.Black else colors.navBarBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Brand Identity
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_espresso_launcher_1796223693524),
                contentDescription = "Espresso",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(g2Squircle(14.dp))
                    .border(0.7.dp, Color.White.copy(alpha = 0.14f), g2Squircle(14.dp))
            )
            Column {
                Text(
                    text = "Espresso",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = "Hi-Res Stream & 320k MP3",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        HorizontalDivider(
            color = colors.hairlineBorder.copy(alpha = 0.5f),
            modifier = Modifier.padding(vertical = 6.dp)
        )

        DrawerNavRow(
            icon = NocturneIcons.Settings,
            label = "Settings & Connectors",
            subtitle = "Stream engines, audio quality, region",
            highlight = true,
            onClick = onOpenSettings,
            testTag = "drawer_settings_item"
        )
        DrawerNavRow(
            icon = NocturneIcons.Discover,
            label = "Discover",
            subtitle = "Featured mix & live charts",
            onClick = { onNavigateRoute("discover") }
        )
        DrawerNavRow(
            icon = NocturneIcons.Spotify,
            label = "Spotify Bridge",
            subtitle = "Account overview & playlist links",
            onClick = { onNavigateRoute("spotify") }
        )
        DrawerNavRow(
            icon = NocturneIcons.Videos,
            label = "Music Videos",
            subtitle = "Search performances & live sets",
            onClick = { onNavigateRoute("videos") }
        )
        DrawerNavRow(
            icon = NocturneIcons.Library,
            label = "Library",
            subtitle = "Saved MP3s in Music/Espresso",
            onClick = { onNavigateRoute("library") }
        )
        DrawerNavRow(
            icon = Icons.Rounded.Refresh,
            label = "Refresh Catalog",
            subtitle = "Pull latest mixes & rotate tracks",
            onClick = onRefreshCatalog
        )

        Spacer(modifier = Modifier.weight(1f))

        // Quick Dark vs Pitch Black selector at bottom of drawer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(g2Squircle(16.dp))
                .background(colors.cardSurface)
                .border(0.7.dp, colors.hairlineBorder, g2Squircle(16.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                NocturneThemeMode.STUDIO_DARK to "Dark",
                NocturneThemeMode.OLED_BLACK to "Pitch Black"
            ).forEach { (mode, label) ->
                val selected = themeMode == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(g2Squircle(12.dp))
                        .background(if (selected) Color.White else Color.Transparent)
                        .clickable { onSelectTheme(mode) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) Color.Black else colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerNavRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    subtitle: String,
    highlight: Boolean = false,
    onClick: () -> Unit,
    testTag: String? = null
) {
    val colors = LocalNocturneColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(g2Squircle(16.dp))
            .background(if (highlight) Color.White.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(onClick = onClick)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlight) Color.White else colors.textSecondary,
            modifier = Modifier.size(21.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsOverlayScreen(
    settings: NocturneSettings,
    connectorHealth: List<ConnectorHealth>,
    isTestingConnectors: Boolean,
    onClose: () -> Unit,
    onSelectTheme: (NocturneThemeMode) -> Unit,
    onToggleBackgroundPlay: (Boolean) -> Unit,
    onSelectConnector: (ConnectorPreference) -> Unit,
    onTestConnectors: () -> Unit,
    onSelectQuality: (AudioQualityPreference) -> Unit,
    onSelectRegion: (ChartRegion) -> Unit
) {
    val colors = LocalNocturneColors.current
    BackHandler { onClose() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("settings_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Stream Connectors Card (moved cleanly from Library -> Settings)
            item(key = "settings_connectors") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(g2Squircle(22.dp))
                        .background(colors.cardSurface)
                        .border(0.8.dp, colors.hairlineBorder, g2Squircle(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(g2Squircle(12.dp))
                                    .background(Color.White.copy(alpha = 0.1f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = NocturneIcons.Connectors,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Stream Connectors",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = settings.connectorPreference.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary,
                                    maxLines = 2
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.elevatedSurface)
                                .border(0.7.dp, colors.hairlineBorder, CircleShape)
                                .clickable(enabled = !isTestingConnectors, onClick = onTestConnectors)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("test_connectors_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (isTestingConnectors) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    color = colors.emerald,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Ping connectors",
                                    tint = colors.emerald,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                text = if (isTestingConnectors) "Testing" else "Ping",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textPrimary
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ConnectorPreference.entries.forEach { pref ->
                            val selected = settings.connectorPreference == pref
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) Color.White else colors.elevatedSurface)
                                    .clickable { onSelectConnector(pref) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                    .testTag("connector_chip_${pref.name}")
                            ) {
                                Text(
                                    text = pref.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) Color.Black else colors.textSecondary
                                )
                            }
                        }
                    }

                    if (connectorHealth.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            connectorHealth.forEach { node ->
                                val isSelected = settings.connectorPreference == node.preference
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(g2Squircle(14.dp))
                                        .background(
                                            if (isSelected) Color.White.copy(alpha = 0.1f)
                                            else colors.elevatedSurface.copy(alpha = 0.7f)
                                        )
                                        .border(
                                            width = if (isSelected) 1.dp else 0.5.dp,
                                            color = if (isSelected) Color.White.copy(alpha = 0.65f) else colors.hairlineBorder,
                                            shape = g2Squircle(14.dp)
                                        )
                                        .clickable { onSelectConnector(node.preference) }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (node.isHealthy) colors.emerald else colors.rose)
                                        )
                                        Text(
                                            text = node.name,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.textPrimary
                                        )
                                    }
                                    Text(
                                        text = "${node.statusText} • ${node.qualityBadge}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (node.isHealthy) colors.emerald else colors.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Playback & MP3 Quality + Chart Region
            item(key = "settings_audio_region") {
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
                        text = "Audio & MP3 Download Quality",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AudioQualityPreference.entries.forEach { quality ->
                            val selected = settings.audioQuality == quality
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (selected) Color.White else colors.elevatedSurface)
                                    .clickable { onSelectQuality(quality) }
                                    .padding(vertical = 9.dp, horizontal = 4.dp)
                                    .testTag("quality_chip_${quality.name}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = quality.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) Color.Black else colors.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Text(
                        text = "Chart Region",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ChartRegion.entries.forEach { region ->
                            val selected = settings.chartRegion == region
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (selected) Color.White else colors.elevatedSurface)
                                    .clickable { onSelectRegion(region) }
                                    .padding(vertical = 9.dp)
                                    .testTag("region_chip_${region.code}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = region.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) Color.Black else colors.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Background Playback Toggle
            item(key = "settings_bg_play") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(g2Squircle(22.dp))
                        .background(colors.cardSurface)
                        .border(0.8.dp, colors.hairlineBorder, g2Squircle(22.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(g2Squircle(14.dp))
                            .background(colors.emerald.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = NocturneIcons.Headphones,
                            contentDescription = null,
                            tint = colors.emerald,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Background Playback",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Continue audio with screen off or in other apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = settings.backgroundPlayEnabled,
                        onCheckedChange = onToggleBackgroundPlay,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = colors.emerald,
                            uncheckedTrackColor = colors.elevatedSurface
                        ),
                        modifier = Modifier.testTag("background_play_switch")
                    )
                }
            }

            // Appearance (Dark vs Pitch Black)
            item(key = "settings_appearance") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(g2Squircle(22.dp))
                        .background(colors.cardSurface)
                        .border(0.8.dp, colors.hairlineBorder, g2Squircle(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    listOf(
                        NocturneThemeMode.STUDIO_DARK to ("Dark" to "Slate depth & soft contrast"),
                        NocturneThemeMode.OLED_BLACK to ("Pitch Black" to "True #000000 OLED pixels off")
                    ).forEach { (mode, copy) ->
                        val selected = settings.themeMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(g2Squircle(14.dp))
                                .background(if (selected) Color.White.copy(alpha = 0.1f) else colors.elevatedSurface)
                                .clickable { onSelectTheme(mode) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = copy.first,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = copy.second,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}
