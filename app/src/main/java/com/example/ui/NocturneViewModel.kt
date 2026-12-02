package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.example.data.connectors.ConnectorHealth
import com.example.data.connectors.SpotifyConnector
import com.example.data.connectors.SpotifyLinkParser
import com.example.data.connectors.SpotifyPkceHelper
import com.example.data.connectors.SpotifyProfile
import com.example.data.connectors.StreamConnectorOrchestrator
import com.example.data.local.NocturneDatabase
import com.example.data.local.NocturneSettings
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.AudioQualityPreference
import com.example.data.model.ChartRegion
import com.example.data.model.ConnectorPreference
import com.example.data.model.DownloadProgress
import com.example.data.model.NocturnePlaylist
import com.example.data.model.NocturneTrack
import com.example.data.model.SleepTimerOption
import com.example.data.repository.MusicCatalogRepository
import com.example.data.repository.OfflineDownloadManager
import com.example.playback.PlaybackControllerManager
import com.example.playback.PlaybackPosition
import com.example.playback.PlaybackUiState
import com.example.ui.theme.NocturneThemeMode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DiscoverUiState(
    val selectedGenre: String = "All",
    val trendingTracks: List<NocturneTrack> = emptyList(),
    val playlists: List<NocturnePlaylist> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val selectedPlaylist: NocturnePlaylist? = null,
    val selectedPlaylistTracks: List<NocturneTrack> = emptyList(),
    val isLoadingPlaylistTracks: Boolean = false
)

data class SearchUiState(
    val query: String = "",
    val audioResults: List<NocturneTrack> = emptyList(),
    val videoResults: List<NocturneTrack> = emptyList(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val errorMessage: String? = null
)

data class VideosUiState(
    val query: String = "",
    val videos: List<NocturneTrack> = emptyList(),
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

data class SpotifyUiState(
    val profile: SpotifyProfile? = null,
    val topTracks: List<NocturneTrack> = emptyList(),
    val likedTracks: List<NocturneTrack> = emptyList(),
    val recentlyPlayed: List<NocturneTrack> = emptyList(),
    val playlists: List<NocturnePlaylist> = emptyList(),
    val isLoadingOverview: Boolean = false,
    val linkInput: String = "",
    val importedPlaylist: NocturnePlaylist? = null,
    val importedTracks: List<NocturneTrack> = emptyList(),
    val isImportingLink: Boolean = false,
    val errorMessage: String? = null,
    val showAuthSetupSheet: Boolean = false,
    val activeOverviewSection: Int = 0
)

class NocturneViewModel(application: Application) : AndroidViewModel(application) {

    private val database = NocturneDatabase.getInstance(application)
    private val dao = database.nocturneDao()
    private val preferencesRepo = UserPreferencesRepository(application)
    private val orchestrator = StreamConnectorOrchestrator.getInstance(application)
    private val catalogRepo = MusicCatalogRepository(application, dao, orchestrator)
    private val downloadManager = OfflineDownloadManager(application, dao, orchestrator)
    private val spotifyConnector = SpotifyConnector(orchestrator.httpClient)

    val playbackManager = PlaybackControllerManager(
        context = application,
        onTrackStarted = { track ->
            viewModelScope.launch {
                catalogRepo.recordTrackPlayed(track)
            }
        }
    )

    val settings: StateFlow<NocturneSettings> = preferencesRepo.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = NocturneSettings()
        )

    val recentTracks: StateFlow<List<NocturneTrack>> = catalogRepo.recentTracksFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val downloadedTracks: StateFlow<List<NocturneTrack>> = downloadManager.downloadedTracksFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val downloadedIds: StateFlow<Set<String>> = downloadedTracks
        .map { list -> list.map { it.id }.toSet() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptySet()
        )

    val downloadStates: StateFlow<Map<String, DownloadProgress>> = downloadManager.downloadStates

    val playbackState: StateFlow<PlaybackUiState> = playbackManager.playbackState
    val positionState: StateFlow<PlaybackPosition> = playbackManager.positionState
    val playerFlow: StateFlow<Player?> = playbackManager.playerFlow

    private val _discoverState = MutableStateFlow(DiscoverUiState())
    val discoverState: StateFlow<DiscoverUiState> = _discoverState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _videosState = MutableStateFlow(VideosUiState())
    val videosState: StateFlow<VideosUiState> = _videosState.asStateFlow()

    private val _spotifyState = MutableStateFlow(SpotifyUiState())
    val spotifyState: StateFlow<SpotifyUiState> = _spotifyState.asStateFlow()

    private val _connectorHealth = MutableStateFlow<List<ConnectorHealth>>(emptyList())
    val connectorHealth: StateFlow<List<ConnectorHealth>> = _connectorHealth.asStateFlow()

    private val _isTestingConnectors = MutableStateFlow(false)
    val isTestingConnectors: StateFlow<Boolean> = _isTestingConnectors.asStateFlow()

    private val _localTracks = MutableStateFlow<List<NocturneTrack>>(emptyList())
    val localTracks: StateFlow<List<NocturneTrack>> = _localTracks.asStateFlow()

    private val _isPlayerExpanded = MutableStateFlow(false)
    val isPlayerExpanded: StateFlow<Boolean> = _isPlayerExpanded.asStateFlow()

    private var searchJob: Job? = null
    private var videoSearchJob: Job? = null

    val genres: List<String> = listOf(
        "All",
        "Pop",
        "Hip-Hop/Rap",
        "Electronic",
        "R&B/Soul",
        "Rock",
        "Alternative",
        "Lo-Fi",
        "Jazz"
    )

    init {
        playbackManager.connect()
        observeSettingsSync()
        loadInitialCatalog()
        refreshConnectorHealth()
    }

    private fun observeSettingsSync() {
        viewModelScope.launch {
            settings.collect { current ->
                orchestrator.connectorPreference = current.connectorPreference
                orchestrator.audioQuality = current.audioQuality
            }
        }
        viewModelScope.launch {
            settings.map { it.chartRegion }
                .distinctUntilChanged()
                .collect { region ->
                    refreshDiscover(_discoverState.value.selectedGenre, region.code, forceReloadCollections = true)
                }
        }
        viewModelScope.launch {
            settings.map { it.isSpotifyConnected }
                .distinctUntilChanged()
                .collect { connected ->
                    if (connected) {
                        refreshSpotifyOverview()
                    }
                }
        }
    }

    private fun isHolidayTrack(title: String): Boolean {
        val lower = title.lowercase()
        return lower.contains("christmas") ||
            lower.contains("xmas") ||
            lower.contains("jingle bell") ||
            lower.contains("santa") ||
            lower.contains("snowman")
    }

    private fun loadInitialCatalog() {
        viewModelScope.launch {
            val region = settings.value.chartRegion.code
            val cached = catalogRepo.getCachedTracks("charts_${region}_All")
                .filterNot { isHolidayTrack(it.title) }
            if (cached.isNotEmpty()) {
                _discoverState.update { it.copy(trendingTracks = cached, isLoading = false) }
            }
            refreshDiscover("All", region)
        }
        viewModelScope.launch {
            val region = settings.value.chartRegion.code
            val cachedVideos = catalogRepo.getCachedTracks("videos_featured_$region")
            if (cachedVideos.isNotEmpty()) {
                _videosState.update { it.copy(videos = cachedVideos, isLoading = false) }
            }
            refreshVideos()
        }
    }

    fun refreshConnectorHealth() {
        if (_isTestingConnectors.value) return
        viewModelScope.launch {
            _isTestingConnectors.value = true
            runCatching { orchestrator.probeConnectorsHealth() }
                .onSuccess { list -> _connectorHealth.value = list }
            _isTestingConnectors.value = false
        }
    }

    fun selectGenre(genre: String) {
        if (_discoverState.value.selectedGenre == genre && _discoverState.value.trendingTracks.isNotEmpty()) {
            return
        }
        _discoverState.update { it.copy(selectedGenre = genre, trendingTracks = emptyList(), isLoading = true) }
        refreshDiscover(genre)
    }

    fun refreshDiscover(
        genre: String = _discoverState.value.selectedGenre,
        regionCode: String = settings.value.chartRegion.code,
        forceReloadCollections: Boolean = false,
        rotateOrder: Boolean = false
    ) {
        viewModelScope.launch {
            _discoverState.update {
                it.copy(
                    isLoading = it.trendingTracks.isEmpty() || rotateOrder,
                    errorMessage = null
                )
            }
            val tracksResult = catalogRepo.fetchTrendingTracks(region = regionCode, genre = genre)
            val playlistsResult = if (_discoverState.value.playlists.isEmpty() || forceReloadCollections || rotateOrder) {
                catalogRepo.fetchTrendingPlaylists(region = regionCode)
            } else {
                Result.success(_discoverState.value.playlists)
            }

            tracksResult.fold(
                onSuccess = { fetchedTracks ->
                    val cleanedTracks = fetchedTracks.filterNot { isHolidayTrack(it.title) }
                    val finalTracks = if (rotateOrder && cleanedTracks.size > 1) {
                        cleanedTracks.shuffled()
                    } else {
                        cleanedTracks
                    }
                    val fetchedPlaylists = playlistsResult.getOrDefault(_discoverState.value.playlists)
                    val finalPlaylists = if (rotateOrder && fetchedPlaylists.size > 1) {
                        fetchedPlaylists.shuffled()
                    } else {
                        fetchedPlaylists
                    }
                    _discoverState.update {
                        it.copy(
                            trendingTracks = finalTracks,
                            playlists = finalPlaylists,
                            isLoading = false,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { error ->
                    _discoverState.update {
                        it.copy(
                            isLoading = false,
                            playlists = playlistsResult.getOrDefault(it.playlists),
                            errorMessage = error.message ?: "Could not load catalog. Check connection."
                        )
                    }
                }
            )
        }
    }

    fun openPlaylist(playlist: NocturnePlaylist) {
        _discoverState.update {
            it.copy(
                selectedPlaylist = playlist,
                selectedPlaylistTracks = emptyList(),
                isLoadingPlaylistTracks = true
            )
        }
        viewModelScope.launch {
            catalogRepo.fetchPlaylistTracks(playlist.id).fold(
                onSuccess = { tracks ->
                    _discoverState.update {
                        it.copy(selectedPlaylistTracks = tracks, isLoadingPlaylistTracks = false)
                    }
                },
                onFailure = {
                    _discoverState.update { it.copy(isLoadingPlaylistTracks = false) }
                }
            )
        }
    }

    fun closePlaylist() {
        _discoverState.update {
            it.copy(selectedPlaylist = null, selectedPlaylistTracks = emptyList(), isLoadingPlaylistTracks = false)
        }
    }

    fun onVideoQueryChanged(query: String) {
        _videosState.update { it.copy(query = query) }
        videoSearchJob?.cancel()
        if (query.isBlank()) {
            refreshVideos()
            return
        }
        videoSearchJob = viewModelScope.launch {
            delay(360L)
            executeVideoSearch(query)
        }
    }

    fun submitVideoSearch(query: String = _videosState.value.query) {
        videoSearchJob?.cancel()
        val cleaned = query.trim()
        _videosState.update { it.copy(query = cleaned) }
        if (cleaned.isBlank()) {
            refreshVideos()
            return
        }
        videoSearchJob = viewModelScope.launch {
            executeVideoSearch(cleaned)
        }
    }

    private suspend fun executeVideoSearch(query: String) {
        _videosState.update { it.copy(isLoading = true, errorMessage = null) }
        catalogRepo.fetchMusicVideos(
            query = query,
            region = settings.value.chartRegion.code
        ).fold(
            onSuccess = { videos ->
                _videosState.update {
                    it.copy(videos = videos, isLoading = false, errorMessage = null)
                }
            },
            onFailure = { err ->
                _videosState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = err.message ?: "Unable to find music videos."
                    )
                }
            }
        )
    }

    fun refreshVideos() {
        viewModelScope.launch {
            val activeQuery = _videosState.value.query.trim().takeIf { it.isNotBlank() }
            _videosState.update {
                it.copy(isLoading = it.videos.isEmpty(), errorMessage = null)
            }
            catalogRepo.fetchMusicVideos(
                query = activeQuery,
                region = settings.value.chartRegion.code
            ).fold(
                onSuccess = { videos ->
                    _videosState.update {
                        it.copy(videos = videos, isLoading = false, errorMessage = null)
                    }
                },
                onFailure = { err ->
                    _videosState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Unable to load music videos."
                        )
                    }
                }
            )
        }
    }

    // --- Spotify Account & Playlist Bridge ---

    fun onSpotifyLinkChanged(input: String) {
        _spotifyState.update { it.copy(linkInput = input, errorMessage = null) }
    }

    fun selectSpotifyOverviewSection(sectionIndex: Int) {
        _spotifyState.update { it.copy(activeOverviewSection = sectionIndex) }
    }

    fun openSpotifyAuthSetup() {
        _spotifyState.update { it.copy(showAuthSetupSheet = true, errorMessage = null) }
    }

    fun dismissSpotifyAuthSetup() {
        _spotifyState.update { it.copy(showAuthSetupSheet = false) }
    }

    suspend fun prepareSpotifyOAuthUrl(clientId: String): String? {
        val cleaned = clientId.trim()
        if (cleaned.length < 16) {
            _spotifyState.update { it.copy(errorMessage = "Enter a valid Spotify Developer Client ID.") }
            return null
        }
        val verifier = SpotifyPkceHelper.generateVerifier()
        val challenge = SpotifyPkceHelper.generateCodeChallenge(verifier)
        preferencesRepo.saveSpotifyPkceVerifier(cleaned, verifier)
        _spotifyState.update { it.copy(showAuthSetupSheet = false, errorMessage = null) }
        return SpotifyPkceHelper.buildAuthorizeUrl(cleaned, challenge)
    }

    fun handleSpotifyRedirectUri(uri: Uri) {
        if (uri.scheme != "nocturne" || uri.host != "spotify-callback") return
        val authError = uri.getQueryParameter("error")
        if (!authError.isNullOrBlank()) {
            _spotifyState.update { it.copy(errorMessage = "Spotify sign-in cancelled ($authError).") }
            return
        }
        val code = uri.getQueryParameter("code") ?: return

        viewModelScope.launch {
            _spotifyState.update { it.copy(isLoadingOverview = true, errorMessage = null) }
            val currentPrefs = preferencesRepo.settingsFlow.first()
            val clientId = currentPrefs.effectiveSpotifyClientId
            val verifier = currentPrefs.spotifyCodeVerifier
            if (clientId.isBlank() || verifier.isBlank()) {
                _spotifyState.update {
                    it.copy(
                        isLoadingOverview = false,
                        errorMessage = "Missing PKCE verifier or Client ID. Start sign-in from Spotify tab."
                    )
                }
                return@launch
            }

            spotifyConnector.exchangeCode(clientId, code, verifier).fold(
                onSuccess = { token ->
                    val profile = spotifyConnector.fetchUserProfile(token.accessToken)
                    preferencesRepo.saveSpotifySession(
                        accessToken = token.accessToken,
                        refreshToken = token.refreshToken,
                        expiresAtMs = token.expiresAtMs,
                        userName = profile?.displayName,
                        userImage = profile?.imageUrl
                    )
                    refreshSpotifyOverview()
                },
                onFailure = { err ->
                    _spotifyState.update {
                        it.copy(
                            isLoadingOverview = false,
                            errorMessage = err.message ?: "Spotify token exchange failed."
                        )
                    }
                }
            )
        }
    }

    private suspend fun ensureFreshSpotifyToken(): String? {
        val current = preferencesRepo.settingsFlow.first()
        if (current.spotifyAccessToken.isBlank() && current.spotifyRefreshToken.isBlank()) return null
        if (current.spotifyAccessToken.isNotBlank() &&
            System.currentTimeMillis() < current.spotifyTokenExpiryMs - 30_000L
        ) {
            return current.spotifyAccessToken
        }
        val refresh = current.spotifyRefreshToken
        val clientId = current.effectiveSpotifyClientId
        if (refresh.isBlank() || clientId.isBlank()) {
            return current.spotifyAccessToken.takeIf { it.isNotBlank() }
        }
        val refreshed = spotifyConnector.refreshToken(clientId, refresh).getOrNull() ?: return null
        preferencesRepo.saveSpotifySession(
            accessToken = refreshed.accessToken,
            refreshToken = refreshed.refreshToken,
            expiresAtMs = refreshed.expiresAtMs
        )
        return refreshed.accessToken
    }

    fun refreshSpotifyOverview() {
        viewModelScope.launch {
            _spotifyState.update { it.copy(isLoadingOverview = true, errorMessage = null) }
            val token = ensureFreshSpotifyToken()
            if (token.isNullOrBlank()) {
                _spotifyState.update { it.copy(isLoadingOverview = false) }
                return@launch
            }
            val overview = spotifyConnector.fetchAccountOverview(token)
            _spotifyState.update {
                it.copy(
                    profile = overview.profile,
                    topTracks = overview.topTracks,
                    likedTracks = overview.likedTracks,
                    recentlyPlayed = overview.recentlyPlayed,
                    playlists = overview.playlists,
                    isLoadingOverview = false,
                    errorMessage = null
                )
            }
        }
    }

    fun disconnectSpotify() {
        viewModelScope.launch {
            preferencesRepo.clearSpotifySession()
            _spotifyState.update {
                it.copy(
                    profile = null,
                    topTracks = emptyList(),
                    likedTracks = emptyList(),
                    recentlyPlayed = emptyList(),
                    playlists = emptyList(),
                    isLoadingOverview = false,
                    errorMessage = null
                )
            }
        }
    }

    fun importSpotifyLink(rawUrl: String = _spotifyState.value.linkInput) {
        val cleaned = rawUrl.trim()
        if (cleaned.isBlank()) return
        viewModelScope.launch {
            _spotifyState.update {
                it.copy(
                    linkInput = cleaned,
                    isImportingLink = true,
                    errorMessage = null
                )
            }
            val publicResult = spotifyConnector.fetchPublicCollection(cleaned)
            publicResult.fold(
                onSuccess = { collection ->
                    _spotifyState.update {
                        it.copy(
                            importedPlaylist = collection.playlist,
                            importedTracks = collection.tracks,
                            isImportingLink = false,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    // Fallback to authenticated Web API if user signed in and pasted a private playlist
                    val entity = SpotifyLinkParser.extractEntity(cleaned)
                    val token = if (entity != null && (entity.first == "playlist" || entity.first == "album")) {
                        ensureFreshSpotifyToken()
                    } else null
                    val authTracks = if (token != null && entity != null) {
                        spotifyConnector.fetchAuthenticatedCollectionTracks(
                            accessToken = token,
                            playlistOrAlbumId = "spotify_${entity.first}_${entity.second}"
                        )
                    } else emptyList()

                    if (authTracks.isNotEmpty() && entity != null) {
                        _spotifyState.update {
                            it.copy(
                                importedPlaylist = NocturnePlaylist(
                                    id = "spotify_${entity.first}_${entity.second}",
                                    name = "Spotify ${entity.first.replaceFirstChar { c -> c.uppercase() }}",
                                    creator = settings.value.spotifyUserName.ifBlank { "Spotify" },
                                    artworkUrl = authTracks.firstOrNull()?.artworkUrl,
                                    trackCount = authTracks.size
                                ),
                                importedTracks = authTracks,
                                isImportingLink = false,
                                errorMessage = null
                            )
                        }
                    } else {
                        _spotifyState.update {
                            it.copy(
                                isImportingLink = false,
                                errorMessage = err.message ?: "Could not load Spotify playlist."
                            )
                        }
                    }
                }
            )
        }
    }

    fun openSpotifyPlaylist(playlist: NocturnePlaylist) {
        _spotifyState.update {
            it.copy(
                importedPlaylist = playlist,
                importedTracks = emptyList(),
                isImportingLink = true,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            val token = ensureFreshSpotifyToken()
            val tracks = if (!token.isNullOrBlank()) {
                spotifyConnector.fetchAuthenticatedCollectionTracks(token, playlist.id)
            } else {
                emptyList()
            }
            val finalTracks = tracks.ifEmpty {
                val rawId = playlist.id.removePrefix("spotify_playlist_")
                spotifyConnector.fetchPublicCollection("https://open.spotify.com/playlist/$rawId")
                    .getOrNull()?.tracks.orEmpty()
            }
            _spotifyState.update {
                it.copy(
                    importedTracks = finalTracks,
                    isImportingLink = false,
                    errorMessage = if (finalTracks.isEmpty()) "No playable tracks returned for this playlist." else null
                )
            }
        }
    }

    fun closeSpotifyPlaylistSheet() {
        _spotifyState.update {
            it.copy(importedPlaylist = null, importedTracks = emptyList(), isImportingLink = false)
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchState.update { it.copy(query = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _searchState.update {
                it.copy(
                    audioResults = emptyList(),
                    videoResults = emptyList(),
                    isSearching = false,
                    hasSearched = false,
                    errorMessage = null
                )
            }
            return
        }
        searchJob = viewModelScope.launch {
            delay(380L)
            executeSearch(query)
        }
    }

    fun submitSearchNow(query: String = _searchState.value.query) {
        searchJob?.cancel()
        if (query.isBlank()) return
        _searchState.update { it.copy(query = query) }
        searchJob = viewModelScope.launch {
            executeSearch(query)
        }
    }

    private suspend fun executeSearch(query: String) {
        val region = settings.value.chartRegion.code
        _searchState.update { it.copy(isSearching = true, errorMessage = null) }
        val audioResult = catalogRepo.searchAudioTracks(query, region)
        val videoResult = catalogRepo.fetchMusicVideos(query, region)
        _searchState.update {
            it.copy(
                audioResults = audioResult.getOrDefault(emptyList()),
                videoResults = videoResult.getOrDefault(emptyList()),
                isSearching = false,
                hasSearched = true,
                errorMessage = if (audioResult.isFailure && videoResult.isFailure) {
                    "Search unavailable right now. Please retry."
                } else null
            )
        }
    }

    fun downloadTrack(track: NocturneTrack) {
        downloadManager.startDownload(track)
    }

    fun deleteDownload(trackId: String) {
        downloadManager.deleteDownload(trackId)
    }

    fun importLocalMedia(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val resolved = catalogRepo.resolveLocalMediaUris(uris)
            if (resolved.isNotEmpty()) {
                _localTracks.update { existing ->
                    (resolved + existing).distinctBy { it.id }
                }
                playTrack(resolved.first(), resolved, expandPlayer = true)
            }
        }
    }

    fun playTrack(track: NocturneTrack, queue: List<NocturneTrack>, expandPlayer: Boolean = false) {
        playbackManager.playTrack(track, queue)
        if (expandPlayer || track.isVideo) {
            _isPlayerExpanded.value = true
        }
    }

    fun retryCurrentTrack() {
        playbackManager.retryCurrentTrack()
    }

    fun expandPlayer() {
        if (playbackState.value.currentTrack != null) {
            _isPlayerExpanded.value = true
        }
    }

    fun collapsePlayer() {
        _isPlayerExpanded.value = false
    }

    fun toggleThemeMode() {
        viewModelScope.launch {
            preferencesRepo.toggleThemeMode(settings.value.themeMode)
        }
    }

    fun setThemeMode(mode: NocturneThemeMode) {
        viewModelScope.launch {
            preferencesRepo.setThemeMode(mode)
        }
    }

    fun setBackgroundPlayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepo.setBackgroundPlayEnabled(enabled)
        }
    }

    fun setConnectorPreference(pref: ConnectorPreference) {
        orchestrator.connectorPreference = pref
        orchestrator.clearAllStreamCaches()
        viewModelScope.launch {
            preferencesRepo.setConnectorPreference(pref)
        }
        val activeTrack = playbackState.value.currentTrack
        if (activeTrack != null && playbackState.value.playbackError != null) {
            retryCurrentTrack()
        }
    }

    fun setAudioQuality(quality: AudioQualityPreference) {
        orchestrator.audioQuality = quality
        orchestrator.clearAllStreamCaches()
        viewModelScope.launch {
            preferencesRepo.setAudioQuality(quality)
        }
    }

    fun setChartRegion(region: ChartRegion) {
        viewModelScope.launch {
            preferencesRepo.setChartRegion(region)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        playbackManager.setPlaybackSpeed(speed)
        viewModelScope.launch {
            preferencesRepo.setPlaybackSpeed(speed)
        }
    }

    fun setSleepTimer(option: SleepTimerOption) {
        playbackManager.setSleepTimer(option)
    }

    fun clearHistory() {
        viewModelScope.launch {
            catalogRepo.clearListeningHistory()
        }
    }

    fun handleAppStopped() {
        if (!settings.value.backgroundPlayEnabled) {
            playbackManager.pauseIfPlaying()
        }
    }

    override fun onCleared() {
        playbackManager.disconnect()
        super.onCleared()
    }
}
