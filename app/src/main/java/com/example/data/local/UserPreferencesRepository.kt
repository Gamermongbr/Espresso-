package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.data.model.AudioQualityPreference
import com.example.data.model.ChartRegion
import com.example.data.model.ConnectorPreference
import com.example.ui.theme.NocturneThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nocturneDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nocturne_preferences"
)

data class NocturneSettings(
    val themeMode: NocturneThemeMode = NocturneThemeMode.STUDIO_DARK,
    val backgroundPlayEnabled: Boolean = true,
    val playbackSpeed: Float = 1.0f,
    val highContrastWaveform: Boolean = true,
    val connectorPreference: ConnectorPreference = ConnectorPreference.AUTO,
    val audioQuality: AudioQualityPreference = AudioQualityPreference.HIGH,
    val chartRegion: ChartRegion = ChartRegion.US,
    val spotifyClientId: String = "",
    val spotifyAccessToken: String = "",
    val spotifyRefreshToken: String = "",
    val spotifyTokenExpiryMs: Long = 0L,
    val spotifyCodeVerifier: String = "",
    val spotifyUserName: String = "",
    val spotifyUserImage: String = ""
) {
    val isSpotifyConnected: Boolean
        get() = spotifyAccessToken.isNotBlank() || spotifyRefreshToken.isNotBlank()

    val effectiveSpotifyClientId: String
        get() = spotifyClientId.ifBlank {
            BuildConfig.SPOTIFY_CLIENT_ID.takeUnless { it == "YOUR_SPOTIFY_CLIENT_ID" }.orEmpty()
        }
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BACKGROUND_PLAY = booleanPreferencesKey("background_play_enabled")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val HIGH_CONTRAST_WAVE = booleanPreferencesKey("high_contrast_wave")
        val CONNECTOR_PREF = stringPreferencesKey("connector_preference")
        val AUDIO_QUALITY = stringPreferencesKey("audio_quality")
        val CHART_REGION = stringPreferencesKey("chart_region")
        val SPOTIFY_CLIENT_ID = stringPreferencesKey("spotify_client_id")
        val SPOTIFY_ACCESS_TOKEN = stringPreferencesKey("spotify_access_token")
        val SPOTIFY_REFRESH_TOKEN = stringPreferencesKey("spotify_refresh_token")
        val SPOTIFY_TOKEN_EXPIRY = longPreferencesKey("spotify_token_expiry")
        val SPOTIFY_CODE_VERIFIER = stringPreferencesKey("spotify_code_verifier")
        val SPOTIFY_USER_NAME = stringPreferencesKey("spotify_user_name")
        val SPOTIFY_USER_IMAGE = stringPreferencesKey("spotify_user_image")
    }

    val settingsFlow: Flow<NocturneSettings> = context.nocturneDataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: NocturneThemeMode.STUDIO_DARK.name
        val theme = runCatching { NocturneThemeMode.valueOf(themeStr) }
            .getOrDefault(NocturneThemeMode.STUDIO_DARK)

        val connectorStr = prefs[Keys.CONNECTOR_PREF] ?: ConnectorPreference.AUTO.name
        val connector = runCatching { ConnectorPreference.valueOf(connectorStr) }
            .getOrDefault(ConnectorPreference.AUTO)

        val qualityStr = prefs[Keys.AUDIO_QUALITY] ?: AudioQualityPreference.HIGH.name
        val quality = runCatching { AudioQualityPreference.valueOf(qualityStr) }
            .getOrDefault(AudioQualityPreference.HIGH)

        val regionStr = prefs[Keys.CHART_REGION] ?: ChartRegion.US.name
        val region = runCatching { ChartRegion.valueOf(regionStr) }
            .getOrDefault(ChartRegion.US)

        NocturneSettings(
            themeMode = theme,
            backgroundPlayEnabled = prefs[Keys.BACKGROUND_PLAY] ?: true,
            playbackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            highContrastWaveform = prefs[Keys.HIGH_CONTRAST_WAVE] ?: true,
            connectorPreference = connector,
            audioQuality = quality,
            chartRegion = region,
            spotifyClientId = prefs[Keys.SPOTIFY_CLIENT_ID].orEmpty(),
            spotifyAccessToken = prefs[Keys.SPOTIFY_ACCESS_TOKEN].orEmpty(),
            spotifyRefreshToken = prefs[Keys.SPOTIFY_REFRESH_TOKEN].orEmpty(),
            spotifyTokenExpiryMs = prefs[Keys.SPOTIFY_TOKEN_EXPIRY] ?: 0L,
            spotifyCodeVerifier = prefs[Keys.SPOTIFY_CODE_VERIFIER].orEmpty(),
            spotifyUserName = prefs[Keys.SPOTIFY_USER_NAME].orEmpty(),
            spotifyUserImage = prefs[Keys.SPOTIFY_USER_IMAGE].orEmpty()
        )
    }

    suspend fun setThemeMode(mode: NocturneThemeMode) {
        context.nocturneDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun toggleThemeMode(current: NocturneThemeMode) {
        val next = if (current == NocturneThemeMode.STUDIO_DARK) {
            NocturneThemeMode.OLED_BLACK
        } else {
            NocturneThemeMode.STUDIO_DARK
        }
        setThemeMode(next)
    }

    suspend fun setBackgroundPlayEnabled(enabled: Boolean) {
        context.nocturneDataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_PLAY] = enabled
        }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.nocturneDataStore.edit { prefs ->
            prefs[Keys.PLAYBACK_SPEED] = speed
        }
    }

    suspend fun setConnectorPreference(pref: ConnectorPreference) {
        context.nocturneDataStore.edit { prefs ->
            prefs[Keys.CONNECTOR_PREF] = pref.name
        }
    }

    suspend fun setAudioQuality(quality: AudioQualityPreference) {
        context.nocturneDataStore.edit { prefs ->
            prefs[Keys.AUDIO_QUALITY] = quality.name
        }
    }

    suspend fun setChartRegion(region: ChartRegion) {
        context.nocturneDataStore.edit { prefs ->
            prefs[Keys.CHART_REGION] = region.name
        }
    }

    suspend fun setSpotifyClientId(clientId: String) {
        context.nocturneDataStore.edit { prefs ->
            prefs[Keys.SPOTIFY_CLIENT_ID] = clientId.trim()
        }
    }

    suspend fun saveSpotifyPkceVerifier(clientId: String, verifier: String) {
        context.nocturneDataStore.edit { prefs ->
            prefs[Keys.SPOTIFY_CLIENT_ID] = clientId.trim()
            prefs[Keys.SPOTIFY_CODE_VERIFIER] = verifier
        }
    }

    suspend fun saveSpotifySession(
        accessToken: String,
        refreshToken: String,
        expiresAtMs: Long,
        userName: String? = null,
        userImage: String? = null
    ) {
        context.nocturneDataStore.edit { prefs ->
            prefs[Keys.SPOTIFY_ACCESS_TOKEN] = accessToken
            if (refreshToken.isNotBlank()) {
                prefs[Keys.SPOTIFY_REFRESH_TOKEN] = refreshToken
            }
            prefs[Keys.SPOTIFY_TOKEN_EXPIRY] = expiresAtMs
            prefs[Keys.SPOTIFY_CODE_VERIFIER] = ""
            if (userName != null) prefs[Keys.SPOTIFY_USER_NAME] = userName
            if (userImage != null) prefs[Keys.SPOTIFY_USER_IMAGE] = userImage
        }
    }

    suspend fun clearSpotifySession() {
        context.nocturneDataStore.edit { prefs ->
            prefs[Keys.SPOTIFY_ACCESS_TOKEN] = ""
            prefs[Keys.SPOTIFY_REFRESH_TOKEN] = ""
            prefs[Keys.SPOTIFY_TOKEN_EXPIRY] = 0L
            prefs[Keys.SPOTIFY_CODE_VERIFIER] = ""
            prefs[Keys.SPOTIFY_USER_NAME] = ""
            prefs[Keys.SPOTIFY_USER_IMAGE] = ""
        }
    }
}
