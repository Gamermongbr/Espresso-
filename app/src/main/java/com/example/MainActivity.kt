package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.NocturneViewModel
import com.example.ui.components.CompactNavTab
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.NocturneIcons
import com.example.ui.components.NowPlayingSheet
import com.example.ui.components.SlimBottomNavBar
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.EspressoDrawerContent
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsOverlayScreen
import com.example.ui.screens.SpotifyScreen
import com.example.ui.screens.VideosScreen
import com.example.ui.theme.LocalNocturneColors
import com.example.ui.theme.NocturneTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

object NocturneRoutes {
    const val ROUTE_DISCOVER = "discover"
    const val ROUTE_SPOTIFY = "spotify"
    const val ROUTE_SEARCH = "search"
    const val ROUTE_VIDEOS = "videos"
    const val ROUTE_LIBRARY = "library"
}

class MainActivity : ComponentActivity() {
    private val incomingOAuthUriFlow = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            NocturneApp(
                incomingOAuthUriFlow = incomingOAuthUriFlow,
                onConsumeOAuthUri = { incomingOAuthUriFlow.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "nocturne" && data.host == "spotify-callback") {
            incomingOAuthUriFlow.value = data
        }
    }
}

@Composable
fun NocturneApp(
    incomingOAuthUriFlow: StateFlow<Uri?> = MutableStateFlow(null),
    onConsumeOAuthUri: () -> Unit = {},
    viewModel: NocturneViewModel = viewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val discoverState by viewModel.discoverState.collectAsStateWithLifecycle()
    val spotifyState by viewModel.spotifyState.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val videosState by viewModel.videosState.collectAsStateWithLifecycle()
    val connectorHealth by viewModel.connectorHealth.collectAsStateWithLifecycle()
    val isTestingConnectors by viewModel.isTestingConnectors.collectAsStateWithLifecycle()
    val recentTracks by viewModel.recentTracks.collectAsStateWithLifecycle()
    val downloadedTracks by viewModel.downloadedTracks.collectAsStateWithLifecycle()
    val downloadedIds by viewModel.downloadedIds.collectAsStateWithLifecycle()
    val downloadStates by viewModel.downloadStates.collectAsStateWithLifecycle()
    val localTracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val isPlayerExpanded by viewModel.isPlayerExpanded.collectAsStateWithLifecycle()
    val pendingOAuthUri by incomingOAuthUriFlow.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var showSettingsOverlay by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { }
    )

    val localMediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                viewModel.importLocalMedia(uris)
            }
        }
    )

    LaunchedEffect(playbackState.currentTrack?.id) {
        if (playbackState.currentTrack != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val player by viewModel.playerFlow.collectAsStateWithLifecycle()
    LaunchedEffect(player, settings.playbackSpeed) {
        if (player != null) {
            viewModel.playbackManager.setPlaybackSpeed(settings.playbackSpeed)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.handleAppStopped()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    NocturneTheme(themeMode = settings.themeMode) {
        val colors = LocalNocturneColors.current
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination

        val discoverLabel = stringResource(R.string.nav_discover)
        val spotifyLabel = stringResource(R.string.nav_spotify)
        val searchLabel = stringResource(R.string.nav_search)
        val videosLabel = stringResource(R.string.nav_videos)
        val libraryLabel = stringResource(R.string.nav_library)

        val tabs = remember(discoverLabel, spotifyLabel, searchLabel, videosLabel, libraryLabel) {
            listOf(
                CompactNavTab(
                    route = NocturneRoutes.ROUTE_DISCOVER,
                    label = discoverLabel,
                    icon = NocturneIcons.Discover,
                    activeIcon = NocturneIcons.DiscoverFilled,
                    testTag = "nav_discover"
                ),
                CompactNavTab(
                    route = NocturneRoutes.ROUTE_SPOTIFY,
                    label = spotifyLabel,
                    icon = NocturneIcons.Spotify,
                    activeIcon = NocturneIcons.SpotifyFilled,
                    testTag = "nav_spotify"
                ),
                CompactNavTab(
                    route = NocturneRoutes.ROUTE_SEARCH,
                    label = searchLabel,
                    icon = NocturneIcons.Search,
                    activeIcon = NocturneIcons.SearchFilled,
                    testTag = "nav_search"
                ),
                CompactNavTab(
                    route = NocturneRoutes.ROUTE_VIDEOS,
                    label = videosLabel,
                    icon = NocturneIcons.Videos,
                    activeIcon = NocturneIcons.VideosFilled,
                    testTag = "nav_videos"
                ),
                CompactNavTab(
                    route = NocturneRoutes.ROUTE_LIBRARY,
                    label = libraryLabel,
                    icon = NocturneIcons.Library,
                    activeIcon = NocturneIcons.LibraryFilled,
                    testTag = "nav_library"
                )
            )
        }

        val selectedRoute = tabs.firstOrNull { tab ->
            currentDestination?.hierarchy?.any { it.route == tab.route } == true
        }?.route ?: NocturneRoutes.ROUTE_DISCOVER

        val navigateToTab: (String) -> Unit = { route ->
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        LaunchedEffect(pendingOAuthUri) {
            val uri = pendingOAuthUri ?: return@LaunchedEffect
            viewModel.handleSpotifyRedirectUri(uri)
            onConsumeOAuthUri()
            navigateToTab(NocturneRoutes.ROUTE_SPOTIFY)
        }

        val showQueuedMessage: (String) -> Unit = { msg ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(msg)
            }
        }

        val triggerDownloadWithFeedback: (com.example.data.model.NocturneTrack) -> Unit = { track ->
            viewModel.downloadTrack(track)
            val msg = if (track.isVideo) {
                "Saving video to Movies/Espresso: \"${track.title}\""
            } else {
                "Saving MP3 to Music/Espresso: \"${track.title}\""
            }
            showQueuedMessage(msg)
        }

        BackHandler(enabled = drawerState.isOpen) {
            scope.launch { drawerState.close() }
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = !isPlayerExpanded && !showSettingsOverlay,
            drawerContent = {
                ModalDrawerSheet(
                    drawerContainerColor = if (colors.isOled) Color.Black else colors.navBarBg,
                    modifier = Modifier.width(300.dp)
                ) {
                    EspressoDrawerContent(
                        themeMode = settings.themeMode,
                        onNavigateRoute = { route ->
                            scope.launch { drawerState.close() }
                            navigateToTab(route)
                        },
                        onOpenSettings = {
                            scope.launch { drawerState.close() }
                            showSettingsOverlay = true
                        },
                        onRefreshCatalog = {
                            scope.launch { drawerState.close() }
                            viewModel.refreshDiscover(rotateOrder = true)
                            navigateToTab(NocturneRoutes.ROUTE_DISCOVER)
                            showQueuedMessage("Refreshing charts & mix rotation...")
                        },
                        onSelectTheme = viewModel::setThemeMode
                    )
                }
            }
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.canvas)
            ) {
                val useRail = maxWidth >= 640.dp
                val hasMiniPlayer = playbackState.currentTrack != null
                val miniPlayerSpace = if (hasMiniPlayer) 78.dp else 0.dp
                val overlayBottomPadding = if (!useRail) {
                    if (hasMiniPlayer) 144.dp else 72.dp
                } else {
                    miniPlayerSpace
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = colors.canvas,
                    contentWindowInsets = WindowInsets(0)
                ) { _ ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                    ) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = colors.navBarBg,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .border(0.6.dp, colors.hairlineBorder)
                            ) {
                                Spacer(modifier = Modifier.weight(0.2f))
                                tabs.forEach { tab ->
                                    val selected = selectedRoute == tab.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateToTab(tab.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.activeIcon else tab.icon,
                                                contentDescription = tab.label,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = Color.White,
                                            selectedTextColor = Color.White,
                                            indicatorColor = Color.White.copy(alpha = 0.16f),
                                            unselectedIconColor = colors.textMuted,
                                            unselectedTextColor = colors.textMuted
                                        ),
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = NocturneRoutes.ROUTE_DISCOVER,
                                enterTransition = { EnterTransition.None },
                                exitTransition = { ExitTransition.None },
                                popEnterTransition = { EnterTransition.None },
                                popExitTransition = { ExitTransition.None },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 760.dp)
                            ) {
                                composable(NocturneRoutes.ROUTE_DISCOVER) {
                                    DiscoverScreen(
                                        state = discoverState,
                                        genres = viewModel.genres,
                                        currentTrackId = playbackState.currentTrack?.id,
                                        isPlaying = playbackState.isPlaying,
                                        themeMode = settings.themeMode,
                                        downloadedIds = downloadedIds,
                                        downloadStates = downloadStates,
                                        bottomPadding = overlayBottomPadding,
                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                        onSelectTheme = viewModel::setThemeMode,
                                        onSelectGenre = viewModel::selectGenre,
                                        onRefreshCatalog = { rotate ->
                                            viewModel.refreshDiscover(rotateOrder = rotate)
                                        },
                                        onPlayTrack = { track, queue ->
                                            viewModel.playTrack(track, queue)
                                        },
                                        onPlayNext = { track ->
                                            viewModel.playbackManager.addToQueueNext(track)
                                            showQueuedMessage("Playing \"${track.title}\" next")
                                        },
                                        onAddToQueue = { track ->
                                            viewModel.playbackManager.addToQueueEnd(track)
                                            showQueuedMessage("Added \"${track.title}\" to queue")
                                        },
                                        onDownloadTrack = triggerDownloadWithFeedback,
                                        onDeleteDownload = viewModel::deleteDownload,
                                        onOpenPlaylist = viewModel::openPlaylist,
                                        onClosePlaylist = viewModel::closePlaylist
                                    )
                                }

                                composable(NocturneRoutes.ROUTE_SPOTIFY) {
                                    SpotifyScreen(
                                        state = spotifyState,
                                        settings = settings,
                                        currentTrackId = playbackState.currentTrack?.id,
                                        isPlaying = playbackState.isPlaying,
                                        downloadedIds = downloadedIds,
                                        downloadStates = downloadStates,
                                        bottomPadding = overlayBottomPadding,
                                        onLinkInputChanged = viewModel::onSpotifyLinkChanged,
                                        onImportLink = viewModel::importSpotifyLink,
                                        onSelectOverviewTab = viewModel::selectSpotifyOverviewSection,
                                        onOpenAuthSetup = viewModel::openSpotifyAuthSetup,
                                        onDismissAuthSetup = viewModel::dismissSpotifyAuthSetup,
                                        onBeginSpotifyOAuth = { clientId ->
                                            scope.launch {
                                                val authUrl = viewModel.prepareSpotifyOAuthUrl(clientId)
                                                if (authUrl != null) {
                                                    runCatching {
                                                        context.startActivity(
                                                            Intent(Intent.ACTION_VIEW, Uri.parse(authUrl))
                                                        )
                                                    }.onFailure {
                                                        showQueuedMessage("No browser found to open Spotify sign-in")
                                                    }
                                                }
                                            }
                                        },
                                        onRefreshAccount = viewModel::refreshSpotifyOverview,
                                        onDisconnectAccount = {
                                            viewModel.disconnectSpotify()
                                            showQueuedMessage("Spotify account signed out")
                                        },
                                        onOpenPlaylist = viewModel::openSpotifyPlaylist,
                                        onClosePlaylistSheet = viewModel::closeSpotifyPlaylistSheet,
                                        onPlayTrack = { track, queue ->
                                            viewModel.playTrack(track, queue)
                                        },
                                        onPlayNext = { track ->
                                            viewModel.playbackManager.addToQueueNext(track)
                                            showQueuedMessage("Playing \"${track.title}\" next")
                                        },
                                        onAddToQueue = { track ->
                                            viewModel.playbackManager.addToQueueEnd(track)
                                            showQueuedMessage("Added \"${track.title}\" to queue")
                                        },
                                        onDownloadTrack = triggerDownloadWithFeedback,
                                        onDeleteDownload = viewModel::deleteDownload,
                                        onShowMessage = showQueuedMessage
                                    )
                                }

                                composable(NocturneRoutes.ROUTE_SEARCH) {
                                    SearchScreen(
                                        state = searchState,
                                        currentTrackId = playbackState.currentTrack?.id,
                                        isPlaying = playbackState.isPlaying,
                                        downloadedIds = downloadedIds,
                                        downloadStates = downloadStates,
                                        bottomPadding = overlayBottomPadding,
                                        onQueryChanged = viewModel::onSearchQueryChanged,
                                        onSubmitSearch = viewModel::submitSearchNow,
                                        onPlayTrack = { track, queue ->
                                            viewModel.playTrack(track, queue)
                                        },
                                        onPlayNext = { track ->
                                            viewModel.playbackManager.addToQueueNext(track)
                                            showQueuedMessage("Playing \"${track.title}\" next")
                                        },
                                        onAddToQueue = { track ->
                                            viewModel.playbackManager.addToQueueEnd(track)
                                            showQueuedMessage("Added \"${track.title}\" to queue")
                                        },
                                        onDownloadTrack = triggerDownloadWithFeedback,
                                        onDeleteDownload = viewModel::deleteDownload
                                    )
                                }

                                composable(NocturneRoutes.ROUTE_VIDEOS) {
                                    VideosScreen(
                                        state = videosState,
                                        currentTrackId = playbackState.currentTrack?.id,
                                        bottomPadding = overlayBottomPadding,
                                        onQueryChanged = viewModel::onVideoQueryChanged,
                                        onSubmitSearch = viewModel::submitVideoSearch,
                                        onRetry = { viewModel.submitVideoSearch(videosState.query) },
                                        onPlayVideo = { video, list ->
                                            viewModel.playTrack(video, list, expandPlayer = true)
                                        }
                                    )
                                }

                                composable(NocturneRoutes.ROUTE_LIBRARY) {
                                    LibraryScreen(
                                        downloadedTracks = downloadedTracks,
                                        downloadedIds = downloadedIds,
                                        downloadStates = downloadStates,
                                        recentTracks = recentTracks,
                                        localTracks = localTracks,
                                        currentTrackId = playbackState.currentTrack?.id,
                                        isPlaying = playbackState.isPlaying,
                                        bottomPadding = overlayBottomPadding,
                                        onOpenDrawer = { scope.launch { drawerState.open() } },
                                        onOpenSettings = { showSettingsOverlay = true },
                                        onPickLocalMedia = {
                                            localMediaPicker.launch(arrayOf("audio/*", "video/*"))
                                        },
                                        onPlayTrack = { track, list ->
                                            viewModel.playTrack(track, list)
                                        },
                                        onPlayNext = { track ->
                                            viewModel.playbackManager.addToQueueNext(track)
                                            showQueuedMessage("Playing \"${track.title}\" next")
                                        },
                                        onAddToQueue = { track ->
                                            viewModel.playbackManager.addToQueueEnd(track)
                                            showQueuedMessage("Added \"${track.title}\" to queue")
                                        },
                                        onDownloadTrack = triggerDownloadWithFeedback,
                                        onDeleteDownload = viewModel::deleteDownload,
                                        onClearHistory = viewModel::clearHistory
                                    )
                                }
                            }

                            if (!useRail) {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                ) {
                                    if (hasMiniPlayer) {
                                        MiniPlayerBar(
                                            playbackState = playbackState,
                                            positionFlow = viewModel.positionState,
                                            onExpand = { viewModel.expandPlayer() },
                                            onTogglePlayPause = { viewModel.playbackManager.togglePlayPause() },
                                            onSkipNext = { viewModel.playbackManager.skipNext() }
                                        )
                                    }
                                    SlimBottomNavBar(
                                        tabs = tabs,
                                        selectedRoute = selectedRoute,
                                        onSelectTab = navigateToTab
                                    )
                                }
                            } else if (hasMiniPlayer) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .widthIn(max = 560.dp)
                                        .navigationBarsPadding()
                                        .padding(bottom = 12.dp)
                                ) {
                                    MiniPlayerBar(
                                        playbackState = playbackState,
                                        positionFlow = viewModel.positionState,
                                        onExpand = { viewModel.expandPlayer() },
                                        onTogglePlayPause = { viewModel.playbackManager.togglePlayPause() },
                                        onSkipNext = { viewModel.playbackManager.skipNext() }
                                    )
                                }
                            }

                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(bottom = overlayBottomPadding + 8.dp)
                            )
                        }
                    }
                }

                // Dedicated Settings & Stream Connectors Screen
                AnimatedVisibility(
                    visible = showSettingsOverlay,
                    enter = slideInHorizontally(
                        initialOffsetX = { it },
                        animationSpec = spring(dampingRatio = 0.9f, stiffness = 500f)
                    ),
                    exit = slideOutHorizontally(
                        targetOffsetX = { it },
                        animationSpec = spring(dampingRatio = 0.92f, stiffness = 540f)
                    )
                ) {
                    SettingsOverlayScreen(
                        settings = settings,
                        connectorHealth = connectorHealth,
                        isTestingConnectors = isTestingConnectors,
                        onClose = { showSettingsOverlay = false },
                        onSelectTheme = viewModel::setThemeMode,
                        onToggleBackgroundPlay = viewModel::setBackgroundPlayEnabled,
                        onSelectConnector = { pref ->
                            viewModel.setConnectorPreference(pref)
                            showQueuedMessage("Stream connector: ${pref.label}")
                        },
                        onTestConnectors = viewModel::refreshConnectorHealth,
                        onSelectQuality = { quality ->
                            viewModel.setAudioQuality(quality)
                            showQueuedMessage("Audio quality: ${quality.label}")
                        },
                        onSelectRegion = viewModel::setChartRegion
                    )
                }

                // Expanded Now Playing Stage
                AnimatedVisibility(
                    visible = isPlayerExpanded && playbackState.currentTrack != null,
                    enter = slideInVertically(
                        initialOffsetY = { it },
                        animationSpec = spring(dampingRatio = 0.88f, stiffness = 480f)
                    ),
                    exit = slideOutVertically(
                        targetOffsetY = { it },
                        animationSpec = spring(dampingRatio = 0.92f, stiffness = 520f)
                    )
                ) {
                    val activeTrack = playbackState.currentTrack
                    NowPlayingSheet(
                        playbackState = playbackState,
                        positionFlow = viewModel.positionState,
                        playerFlow = viewModel.playerFlow,
                        backgroundPlayEnabled = settings.backgroundPlayEnabled,
                        isDownloaded = activeTrack != null && downloadedIds.contains(activeTrack.id),
                        downloadProgress = activeTrack?.let { downloadStates[it.id] },
                        onCollapse = viewModel::collapsePlayer,
                        onTogglePlayPause = { viewModel.playbackManager.togglePlayPause() },
                        onSeekTo = { viewModel.playbackManager.seekTo(it) },
                        onSeekBy = { viewModel.playbackManager.seekBy(it) },
                        onSkipNext = { viewModel.playbackManager.skipNext() },
                        onSkipPrevious = { viewModel.playbackManager.skipPrevious() },
                        onToggleShuffle = { viewModel.playbackManager.toggleShuffle() },
                        onCycleRepeat = { viewModel.playbackManager.cycleRepeatMode() },
                        onSelectQueueIndex = { viewModel.playbackManager.playQueueIndex(it) },
                        onRemoveFromQueue = { viewModel.playbackManager.removeFromQueue(it) },
                        onToggleBackgroundPlay = viewModel::setBackgroundPlayEnabled,
                        onSelectSpeed = viewModel::setPlaybackSpeed,
                        onSelectSleepTimer = viewModel::setSleepTimer,
                        onDownloadTrack = triggerDownloadWithFeedback,
                        onDeleteDownload = viewModel::deleteDownload,
                        onRetryPlayback = viewModel::retryCurrentTrack,
                        onOpenVideosTab = { navigateToTab(NocturneRoutes.ROUTE_VIDEOS) }
                    )
                }
            }
        }
    }
}
