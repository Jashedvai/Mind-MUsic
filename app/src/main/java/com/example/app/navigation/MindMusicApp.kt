package com.example.app.navigation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.AppContainer
import com.example.R
import com.example.core.designsystem.LiquidGlassBottomNavigationBar
import com.example.core.designsystem.LiquidGlassNavTab
import com.example.core.designsystem.LiquidGlassNavigationRail
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.SleepTimerDialDialog
import com.example.core.designsystem.ThemeProvider
import com.example.domain.model.MusicTrack
import com.example.domain.model.NavigationPlacement
import com.example.domain.model.SourceType
import com.example.feature.common.AddToPlaylistDialog
import com.example.feature.common.PlaybackControlBar
import com.example.feature.discovery.DiscoveryViewModel
import com.example.feature.discovery.YouTubeDiscoveryScreen
import com.example.feature.equalizer.EqualizerScreen
import com.example.feature.home.HomeScreen
import com.example.feature.library.LibraryScreen
import com.example.feature.library.LibraryViewModel
import com.example.feature.player.NowPlayingQueueScreen
import com.example.feature.player.NowPlayingScreen
import com.example.feature.player.PlayerViewModel
import com.example.feature.player.SkeuoLyricsSheet
import com.example.feature.playlists.PlaylistsScreen
import com.example.feature.search.UnifiedSearchScreen
import com.example.feature.settings.CustomizationActions
import com.example.feature.settings.SettingsScreen
import com.example.feature.settings.ThreeDotCustomizationSheet
import com.example.feature.youtube.YouTubePlayerScreen
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object RouteHome
@Serializable data object RouteDiscover
@Serializable data object RouteLibrary
@Serializable data object RoutePlaylists
@Serializable data object RouteSettings
@Serializable data object RouteNowPlaying
@Serializable data object RouteQueue
@Serializable data object RouteEqualizer
@Serializable data object RouteUnifiedSearch
@Serializable data class RouteYouTubePlayer(val videoId: String)

@Composable
fun MindMusicApp(container: AppContainer) {
  val libraryViewModel: LibraryViewModel =
    viewModel(
      factory =
        LibraryViewModel.Factory(
          container.libraryRepository,
          container.preferencesRepository,
          container.playbackCoordinator,
        )
    )
  val discoveryViewModel: DiscoveryViewModel =
    viewModel(
      factory =
        DiscoveryViewModel.Factory(
          container.youTubeDiscoveryRepository,
          container.appleMusicProvider,
          container.preferencesRepository,
        )
    )
  val playerViewModel: PlayerViewModel =
    viewModel(
      factory =
        PlayerViewModel.Factory(
          container.playbackCoordinator,
          container.audioEffectsController,
          container.libraryRepository,
          container.preferencesRepository,
        )
    )

  val settings by libraryViewModel.settings.collectAsStateWithLifecycle()
  val previewSettings by playerViewModel.previewSettings.collectAsStateWithLifecycle()
  val activeSettings = previewSettings ?: settings
  val isPreviewActive = previewSettings != null

  val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()
  val discoveryState by discoveryViewModel.uiState.collectAsStateWithLifecycle()
  val playbackState by playerViewModel.playbackState.collectAsStateWithLifecycle()
  val eqState by playerViewModel.equalizerState.collectAsStateWithLifecycle()
  val connectedDevices by playerViewModel.connectedDevices.collectAsStateWithLifecycle()
  val favoriteIds by container.libraryRepository.favoriteIdsFlow.collectAsStateWithLifecycle(initialValue = emptySet())

  LaunchedEffect(activeSettings.backendBaseUrl) {
    container.updateBackendUrlCache(activeSettings.backendBaseUrl)
  }

  ThemeProvider(
    themeManager = container.themeManager,
    visualSettings = activeSettings,
  ) {
    val colors = LocalMindColors.current
    val systemDark = isSystemInDarkTheme()
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val onOneClickThemeToggle = {
      container.themeManager.toggleTheme(systemDark)
    }
    val onOpenEqualizerRoute = {
      navController.navigate(RouteEqualizer) {
        launchSingleTop = true
      }
    }

    var activeYouTubeTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var playlistPickerTrack by remember { mutableStateOf<MusicTrack?>(null) }
    var showThreeDotMenu by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
      container.playbackCoordinator.setYouTubeNavigationCallback { ytTrack ->
        activeYouTubeTrack = ytTrack
        navController.navigate(RouteYouTubePlayer(ytTrack.providerContentId)) {
          launchSingleTop = true
        }
      }
    }

    val audioPermission =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
      } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
      }

    val audioPermLauncher =
      rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        libraryViewModel.setAudioPermissionGranted(granted)
        if (!granted) {
          coroutineScope.launch {
            snackbarHostState.showSnackbar("Audio permission denied. You can still import folders via SAF.")
          }
        }
      }

    val notifPermLauncher =
      rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    LaunchedEffect(Unit) {
      val hasAudio =
        ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
      libraryViewModel.setAudioPermissionGranted(hasAudio)
      if (!hasAudio) {
        audioPermLauncher.launch(audioPermission)
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val hasNotif =
          ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasNotif) {
          notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
      }
    }

    val safFolderLauncher =
      rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
          runCatching {
            context.contentResolver.takePersistableUriPermission(
              uri,
              Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
          }
          libraryViewModel.importSafFolder(uri)
        }
      }

    val exportPlaylistsLauncher =
      rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
          coroutineScope.launch {
            runCatching {
              val json = libraryViewModel.buildExportJson()
              context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
              }
              snackbarHostState.showSnackbar("Playlists exported securely (metadata only)")
            }.onFailure { err ->
              snackbarHostState.showSnackbar("Export failed: ${err.localizedMessage}")
            }
          }
        }
      }

    val customizationActions =
      remember(activeSettings, settings, libraryState.tracks, playbackState.queue, playbackState.currentTrack) {
        CustomizationActions(
          onUpdateSettings = { transform ->
            playerViewModel.updatePreviewOrPersist(activeSettings) { current ->
              val updated = transform(current)
              if (updated.themeMode != current.themeMode && !isPreviewActive) {
                container.themeManager.setThemeMode(updated.themeMode)
              }
              updated
            }
          },
          onApplyVisualPreset = { preset -> playerViewModel.applyVisualPreset(activeSettings, preset) },
          onApplyTimeWarpPreset = { preset -> playerViewModel.applyTimeWarpPreset(activeSettings, preset) },
          onResetAppearance = { playerViewModel.resetAppearance(activeSettings) },
          onResetMasterGrid = { playerViewModel.resetMasterGrid(activeSettings) },
          onResetTimeWarp = { playerViewModel.resetTimeWarpFrames(activeSettings) },
          onRestoreAllDefaults = { playerViewModel.restoreAllDefaults() },
          onStartPreview = { playerViewModel.startPreview(settings) },
          onApplyPreview = { playerViewModel.applyPreview() },
          onDiscardPreview = { playerViewModel.discardPreview() },
          onPlaybackSpeedChange = playerViewModel::setPlaybackSpeed,
          onToggleShuffle = playerViewModel::toggleShuffle,
          onToggleAutoShuffle = { playerViewModel.toggleAutoShuffle(libraryState.tracks) },
          onCycleRepeat = playerViewModel::cycleRepeatMode,
          onToggleWaveformBar = playerViewModel::toggleWaveformBar,
          onOpenSleepTimer = {
            showThreeDotMenu = false
            showSleepTimerDialog = true
          },
          onOpenEqualizer = {
            showThreeDotMenu = false
            navController.navigate(RouteEqualizer)
          },
          onOpenQueue = {
            showThreeDotMenu = false
            navController.navigate(RouteQueue)
          },
          onSaveQueueAsPlaylist = { name ->
            libraryViewModel.saveQueueAsPlaylist(name, playbackState.queue)
            coroutineScope.launch { snackbarHostState.showSnackbar("Saved \"$name\" to Playlists") }
          },
          onClearQueue = playerViewModel::clearQueue,
          onOpenLyrics = {
            showThreeDotMenu = false
            showLyricsSheet = true
          },
          onToggleCurrentFavorite = { playbackState.currentTrack?.let(libraryViewModel::toggleFavorite) },
          onRefreshAudioDevices = playerViewModel::refreshAudioDevices,
          onScanLibrary = libraryViewModel::scanDeviceMusic,
          onPickSafFolder = { safFolderLauncher.launch(null) },
          onAddExcludedFolder = libraryViewModel::addExcludedFolder,
          onRemoveExcludedFolder = libraryViewModel::removeExcludedFolder,
          onClearSearchHistory = {
            libraryViewModel.clearSearchHistory()
            coroutineScope.launch { snackbarHostState.showSnackbar("Search history cleared") }
          },
          onClearPlaybackHistory = {
            libraryViewModel.clearPlaybackHistory()
            coroutineScope.launch { snackbarHostState.showSnackbar("Playback history cleared") }
          },
          onExportPlaylists = { exportPlaylistsLauncher.launch("mind_music_playlists.json") },
          onDismissMenu = { showThreeDotMenu = false },
        )
      }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination

    val homeLabel = stringResource(R.string.nav_home)
    val libraryLabel = stringResource(R.string.nav_library)
    val searchLabel = stringResource(R.string.nav_search)
    val playlistsLabel = stringResource(R.string.nav_playlists)

    val topTabs =
      remember(homeLabel, libraryLabel, searchLabel, playlistsLabel) {
        listOf(
          LiquidGlassNavTab("home", homeLabel, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
          LiquidGlassNavTab("library", libraryLabel, Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic, "nav_library"),
          LiquidGlassNavTab("search", searchLabel, Icons.Rounded.Search, Icons.Outlined.Search, "nav_search"),
          LiquidGlassNavTab("playlists", playlistsLabel, Icons.AutoMirrored.Rounded.PlaylistPlay, Icons.AutoMirrored.Rounded.PlaylistPlay, "nav_playlists"),
        )
      }

    val selectedTabId =
      when {
        currentDest?.hasRoute<RouteHome>() == true -> "home"
        currentDest?.hasRoute<RouteLibrary>() == true -> "library"
        currentDest?.hasRoute<RouteUnifiedSearch>() == true -> "search"
        currentDest?.hasRoute<RoutePlaylists>() == true -> "playlists"
        else -> null
      }

    val showChrome =
      currentDest?.hasRoute<RouteHome>() == true ||
        currentDest?.hasRoute<RouteDiscover>() == true ||
        currentDest?.hasRoute<RouteLibrary>() == true ||
        currentDest?.hasRoute<RouteUnifiedSearch>() == true ||
        currentDest?.hasRoute<RoutePlaylists>() == true ||
        currentDest?.hasRoute<RouteSettings>() == true

    fun navigateTopTab(route: Any) {
      navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
          saveState = true
        }
        launchSingleTop = true
        restoreState = true
      }
    }

    fun routeForTabId(tabId: String): Any =
      when (tabId) {
        "home" -> RouteHome
        "library" -> RouteLibrary
        "search" -> RouteUnifiedSearch
        "playlists" -> RoutePlaylists
        else -> RouteHome
      }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(colors.background)) {
      val useNavRail = maxWidth >= 720.dp

      Row(modifier = Modifier.fillMaxSize()) {
        if (showChrome && useNavRail) {
          LiquidGlassNavigationRail(
            tabs = topTabs,
            selectedTabId = selectedTabId,
            onSelectTab = { tab -> navigateTopTab(routeForTabId(tab.id)) },
          )
        }

        Scaffold(
          containerColor = colors.background,
          snackbarHost = { SnackbarHost(snackbarHostState) },
          contentWindowInsets = WindowInsets.statusBars,
          bottomBar = {
            if (showChrome) {
              Column(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .background(
                      brush =
                        Brush.verticalGradient(
                          colors =
                            listOf(
                              Color.Transparent,
                              colors.background.copy(alpha = 0.72f),
                              colors.background.copy(alpha = 0.95f),
                            ),
                        ),
                    ),
              ) {
                PlaybackControlBar(
                  playbackState = playbackState,
                  onOpenNowPlaying = { navController.navigate(RouteNowPlaying) },
                  onPrevious = { playerViewModel.previous() },
                  onTogglePlayPause = { playerViewModel.playOrResume(libraryState.tracks) },
                  onNext = { playerViewModel.next() },
                  onSeekTo = { playerViewModel.seekTo(it) },
                  hasPlayableLibrary = libraryState.tracks.isNotEmpty(),
                )
                if (!useNavRail) {
                  LiquidGlassBottomNavigationBar(
                    tabs = topTabs,
                    selectedTabId = selectedTabId,
                    onSelectTab = { tab -> navigateTopTab(routeForTabId(tab.id)) },
                    floatingDock = true,
                  )
                }
              }
            }
          },
          modifier = Modifier.weight(1f).fillMaxSize(),
        ) { innerPadding ->
          Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            NavHost(
              navController = navController,
              startDestination = RouteHome,
              modifier = Modifier.fillMaxSize(),
            ) {
              composable<RouteHome> {
                HomeScreen(
                  libraryState = libraryState,
                  discoveryState = discoveryState,
                  playbackState = playbackState,
                  onOpenUnifiedSearch = { navController.navigate(RouteUnifiedSearch) },
                  onOpenDiscover = { navigateTopTab(RouteDiscover) },
                  onOpenLibrary = { navigateTopTab(RouteLibrary) },
                  onOpenPlaylists = { navigateTopTab(RoutePlaylists) },
                  onOpenNowPlaying = {
                    val cur = playbackState.currentTrack
                    if (cur?.sourceType == SourceType.YOUTUBE_EMBEDDED) {
                      activeYouTubeTrack = cur
                      navController.navigate(RouteYouTubePlayer(cur.providerContentId))
                    } else {
                      navController.navigate(RouteNowPlaying)
                    }
                  },
                  onScanLocalLibrary = {
                    val hasPerm =
                      ContextCompat.checkSelfPermission(context, audioPermission) ==
                        PackageManager.PERMISSION_GRANTED
                    if (hasPerm) libraryViewModel.scanDeviceMusic()
                    else audioPermLauncher.launch(audioPermission)
                  },
                  onPickSafFolder = { safFolderLauncher.launch(null) },
                  onPlayTrack = { track, queue -> playerViewModel.playTrack(track, queue) },
                  onTogglePlayPause = { playerViewModel.togglePlayPause() },
                  onToggleFavorite = { libraryViewModel.toggleFavorite(it) },
                  onAddToPlaylist = { playlistPickerTrack = it },
                  onOpenEqualizer = onOpenEqualizerRoute,
                  isEqualizerEnabled = eqState.enabled,
                  onToggleTheme = onOneClickThemeToggle,
                  onOpenThreeDotMenu = { showThreeDotMenu = true },
                )
              }

              composable<RouteDiscover> {
                YouTubeDiscoveryScreen(
                  uiState = discoveryState,
                  searchHistory = libraryState.searchHistory,
                  favoriteIds = favoriteIds,
                  onQueryChange = discoveryViewModel::onQueryChange,
                  onSubmitSearch = discoveryViewModel::submitSearchNow,
                  onSelectSuggestion = discoveryViewModel::selectSuggestion,
                  onClearSearch = discoveryViewModel::clearSearch,
                  onSelectCategory = discoveryViewModel::selectCategory,
                  onLoadMore = discoveryViewModel::loadNextPage,
                  onRefreshSections = discoveryViewModel::refreshDiscoverySections,
                  onSelectTrack = { yt -> playerViewModel.playTrack(yt, discoveryState.results) },
                  onToggleFavorite = libraryViewModel::toggleFavorite,
                  onAddToPlaylist = { playlistPickerTrack = it },
                  onSearchLicensed = discoveryViewModel::searchLicensedCatalog,
                  onRefreshLicensed = discoveryViewModel::refreshLicensedStatus,
                  onOpenEqualizer = onOpenEqualizerRoute,
                  isEqualizerEnabled = eqState.enabled,
                  onToggleTheme = onOneClickThemeToggle,
                  onOpenThreeDotMenu = { showThreeDotMenu = true },
                )
              }

              composable<RouteLibrary> {
                LibraryScreen(
                  uiState = libraryState,
                  currentSortOrder = activeSettings.librarySortOrder,
                  currentTrackId = playbackState.currentTrack?.id,
                  onSearchQueryChange = libraryViewModel::updateLocalSearchQuery,
                  onRequestAudioPermission = { audioPermLauncher.launch(audioPermission) },
                  onScanDeviceMusic = { libraryViewModel.scanDeviceMusic() },
                  onPickSafFolder = { safFolderLauncher.launch(null) },
                  onSortOrderChange = { libraryViewModel.setSortOrder(it) },
                  onPlayTrack = { track, queue -> playerViewModel.playTrack(track, queue) },
                  onShufflePlayAll = { tracks ->
                    val shuffled = tracks.shuffled()
                    shuffled.firstOrNull()?.let { playerViewModel.playTrack(it, shuffled) }
                  },
                  onPlayNext = { playerViewModel.playNext(it) },
                  onAddToQueue = { playerViewModel.addToQueue(it) },
                  onToggleFavorite = { libraryViewModel.toggleFavorite(it) },
                  onAddToPlaylist = { playlistPickerTrack = it },
                  onUpdateTrackMetadata = libraryViewModel::updateTrackMetadata,
                  onTogglePinFavorite = libraryViewModel::togglePinFavorite,
                  onOpenEqualizer = onOpenEqualizerRoute,
                  isEqualizerEnabled = eqState.enabled,
                  onToggleTheme = onOneClickThemeToggle,
                  onOpenThreeDotMenu = { showThreeDotMenu = true },
                )
              }

              composable<RoutePlaylists> {
                PlaylistsScreen(
                  playlists = libraryState.playlists,
                  favorites = libraryState.favorites,
                  currentTrackId = playbackState.currentTrack?.id,
                  onCreatePlaylist = libraryViewModel::createPlaylist,
                  onRenamePlaylist = libraryViewModel::renamePlaylist,
                  onDeletePlaylist = libraryViewModel::deletePlaylist,
                  onRemoveTrackFromPlaylist = libraryViewModel::removeTrackFromPlaylist,
                  onReorderPlaylistTrack = libraryViewModel::movePlaylistTrack,
                  onPlayTrack = { track, queue -> playerViewModel.playTrack(track, queue) },
                  onShufflePlaylist = { list ->
                    val shuffled = list.shuffled()
                    shuffled.firstOrNull()?.let { playerViewModel.playTrack(it, shuffled) }
                  },
                  onToggleFavorite = libraryViewModel::toggleFavorite,
                  onOpenEqualizer = onOpenEqualizerRoute,
                  isEqualizerEnabled = eqState.enabled,
                  onToggleTheme = onOneClickThemeToggle,
                  onOpenThreeDotMenu = { showThreeDotMenu = true },
                )
              }

              composable<RouteSettings> {
                SettingsScreen(
                  settings = activeSettings,
                  connectedDevices = connectedDevices,
                  excludedFolders = libraryState.excludedFolders,
                  hasAudioPermission = libraryState.hasAudioPermission,
                  onThemeModeChange = container.themeManager::setThemeMode,
                  onAnimationIntensityChange = playerViewModel::setAnimationIntensity,
                  onVisualModeChange = playerViewModel::setPlayerVisualMode,
                  onVisualizerModeChange = playerViewModel::setVisualizerMode,
                  onArtworkStyleChange = playerViewModel::setArtworkStyle,
                  onResumePlaybackChange = {
                    coroutineScope.launch { container.preferencesRepository.setResumePlayback(it) }
                  },
                  onDefaultShuffleChange = {
                    coroutineScope.launch { container.preferencesRepository.setDefaultShuffle(it) }
                  },
                  onGaplessChange = {
                    coroutineScope.launch { container.preferencesRepository.setGaplessPlayback(it) }
                  },
                  onCrossfadeChange = {
                    coroutineScope.launch { container.preferencesRepository.setCrossfadeMs(it) }
                  },
                  onNormalizationChange = {
                    coroutineScope.launch { container.preferencesRepository.setVolumeNormalization(it) }
                  },
                  onYouTubeRegionChange = { region ->
                    coroutineScope.launch {
                      container.preferencesRepository.setYouTubeRegion(region)
                      discoveryViewModel.refreshDiscoverySections()
                    }
                  },
                  onPreferredLanguageChange = { lang ->
                    coroutineScope.launch { container.preferencesRepository.setPreferredLanguage(lang) }
                  },
                  onSaveSearchHistoryChange = {
                    coroutineScope.launch { container.preferencesRepository.setSaveSearchHistory(it) }
                  },
                  onAutoplayRelatedChange = {
                    coroutineScope.launch { container.preferencesRepository.setAutoplayYouTubeRelated(it) }
                  },
                  onBackendUrlChange = { url ->
                    coroutineScope.launch {
                      container.preferencesRepository.setBackendBaseUrl(url)
                      container.updateBackendUrlCache(url)
                      discoveryViewModel.refreshDiscoverySections()
                      discoveryViewModel.refreshLicensedStatus()
                      snackbarHostState.showSnackbar("Backend URL updated")
                    }
                  },
                  onScanLibrary = libraryViewModel::scanDeviceMusic,
                  onPickSafFolder = { safFolderLauncher.launch(null) },
                  onAddExcludedFolder = libraryViewModel::addExcludedFolder,
                  onRemoveExcludedFolder = libraryViewModel::removeExcludedFolder,
                  onOpenEqualizer = { navController.navigate(RouteEqualizer) },
                  onRefreshAudioDevices = playerViewModel::refreshAudioDevices,
                  onClearSearchHistory = {
                    libraryViewModel.clearSearchHistory()
                    coroutineScope.launch { snackbarHostState.showSnackbar("Search history cleared") }
                  },
                  onClearPlaybackHistory = {
                    libraryViewModel.clearPlaybackHistory()
                    coroutineScope.launch { snackbarHostState.showSnackbar("Playback history cleared") }
                  },
                  onExportPlaylists = { exportPlaylistsLauncher.launch("mind_music_playlists.json") },
                  onFadeTransitionsChange = playerViewModel::setFadeTransitionsEnabled,
                  onFadeDurationChange = playerViewModel::setFadeDurationMs,
                  playbackState = playbackState,
                  equalizerState = eqState,
                  isPreviewActive = isPreviewActive,
                  customizationActions = customizationActions,
                  onToggleTheme = onOneClickThemeToggle,
                  onOpenThreeDotMenu = { showThreeDotMenu = true },
                )
              }

              composable<RouteNowPlaying> {
                NowPlayingScreen(
                  playbackState = playbackState,
                  settings = activeSettings,
                  onBack = { navController.popBackStack() },
                  onOpenEqualizer = onOpenEqualizerRoute,
                  onToggleFavorite = libraryViewModel::toggleFavorite,
                  onVisualModeChange = playerViewModel::setPlayerVisualMode,
                  onVisualizerModeChange = playerViewModel::setVisualizerMode,
                  onTogglePlayPause = playerViewModel::togglePlayPause,
                  onPrevious = playerViewModel::previous,
                  onNext = playerViewModel::next,
                  onSeekTo = playerViewModel::seekTo,
                  onPlaybackSpeedChange = playerViewModel::setPlaybackSpeed,
                  onToggleShuffle = playerViewModel::toggleShuffle,
                  onCycleRepeat = playerViewModel::cycleRepeatMode,
                  onVolumeChange = playerViewModel::setVolumeFraction,
                  onSkipToQueueIndex = playerViewModel::skipToQueueIndex,
                  onRemoveFromQueue = playerViewModel::removeFromQueue,
                  onClearQueue = playerViewModel::clearQueue,
                  onStartSleepTimer = playerViewModel::startSleepTimer,
                  onStopAfterTrack = playerViewModel::setStopAfterCurrentTrack,
                  onCancelSleepTimer = playerViewModel::cancelSleepTimer,
                  onToggleAutoShuffle = { playerViewModel.toggleAutoShuffle(libraryState.tracks) },
                  onToggleWaveformBar = playerViewModel::toggleWaveformBar,
                  onSaveTrackLyrics = playerViewModel::saveTrackLyrics,
                  onOpenQueueScreen = { navController.navigate(RouteQueue) },
                  onOpenThreeDotMenu = { showThreeDotMenu = true },
                  onToggleTheme = onOneClickThemeToggle,
                  customizationActions = customizationActions,
                  equalizerState = eqState,
                  connectedDevices = connectedDevices,
                  excludedFolders = libraryState.excludedFolders,
                  hasAudioPermission = libraryState.hasAudioPermission,
                  isPreviewActive = isPreviewActive,
                )
              }

              composable<RouteQueue> {
                NowPlayingQueueScreen(
                  playbackState = playbackState,
                  onBack = { navController.popBackStack() },
                  onSkipToQueueIndex = playerViewModel::skipToQueueIndex,
                  onMoveQueueItem = playerViewModel::moveQueueItem,
                  onRemoveFromQueue = playerViewModel::removeFromQueue,
                  onClearQueue = playerViewModel::clearQueue,
                  onToggleAutoShuffle = { playerViewModel.toggleAutoShuffle(libraryState.tracks) },
                )
              }

              composable<RouteEqualizer> {
                EqualizerScreen(
                  state = eqState,
                  onBack = { navController.popBackStack() },
                  onToggleEnabled = playerViewModel::setEqualizerEnabled,
                  onBandLevelChange = playerViewModel::setBandLevel,
                  onBassChange = playerViewModel::setBassStrength,
                  onTrebleChange = playerViewModel::setTrebleMb,
                  onBalanceChange = playerViewModel::setBalance,
                  onApplyPreset = playerViewModel::applyPreset,
                  onSaveCustomPreset = playerViewModel::saveCustomPreset,
                  onDeleteCustomPreset = playerViewModel::deleteCustomPreset,
                  onReset = playerViewModel::resetEqualizer,
                )
              }

              composable<RouteUnifiedSearch> {
                UnifiedSearchScreen(
                  libraryState = libraryState,
                  discoveryState = discoveryState,
                  currentTrackId = playbackState.currentTrack?.id,
                  onBack = { navController.popBackStack() },
                  onYouTubeQueryChange = discoveryViewModel::onQueryChange,
                  onPlayTrack = { track, queue -> playerViewModel.playTrack(track, queue) },
                  onToggleFavorite = libraryViewModel::toggleFavorite,
                  onAddToPlaylist = { playlistPickerTrack = it },
                  onClearHistory = libraryViewModel::clearSearchHistory,
                  showBackButton = false,
                  onOpenEqualizer = onOpenEqualizerRoute,
                  isEqualizerEnabled = eqState.enabled,
                  onToggleTheme = onOneClickThemeToggle,
                  onOpenThreeDotMenu = { showThreeDotMenu = true },
                )
              }

              composable<RouteYouTubePlayer> {
                val track =
                  activeYouTubeTrack
                    ?: MusicTrack(
                      id = "youtube:invalid",
                      providerId = "youtube",
                      providerContentId = "",
                      title = "YouTube Track",
                      artist = "YouTube Discovery",
                      album = "",
                      artworkUri = null,
                      durationMs = 0L,
                      sourceType = SourceType.YOUTUBE_EMBEDDED,
                    )
                val related =
                  discoveryState.results.ifEmpty {
                    discoveryState.discoverySections.firstOrNull()?.items.orEmpty()
                  }
                YouTubePlayerScreen(
                  track = track,
                  relatedTracks = related,
                  isFavorite = favoriteIds.contains(track.id),
                  onBack = { navController.popBackStack() },
                  onToggleFavorite = { libraryViewModel.toggleFavorite(track) },
                  onAddToPlaylist = { playlistPickerTrack = track },
                  onSelectRelated = { nextTrack ->
                    activeYouTubeTrack = nextTrack
                    playerViewModel.playTrack(nextTrack, related)
                  },
                  onPauseLocalPlayback = container.playbackCoordinator::pauseIfPlaying,
                )
              }
            }
          }
        }
      }

      ThreeDotCustomizationSheet(
        visible = showThreeDotMenu,
        settings = activeSettings,
        playbackState = playbackState,
        equalizerState = eqState,
        connectedDevices = connectedDevices,
        excludedFolders = libraryState.excludedFolders,
        hasAudioPermission = libraryState.hasAudioPermission,
        isPreviewActive = isPreviewActive,
        actions = customizationActions,
        onDismiss = { showThreeDotMenu = false },
      )

      if (showSleepTimerDialog) {
        SleepTimerDialDialog(
          sleepTimerState = playbackState.sleepTimer,
          onStartSleepTimer = playerViewModel::startSleepTimer,
          onStopAfterTrack = playerViewModel::setStopAfterCurrentTrack,
          onCancelSleepTimer = playerViewModel::cancelSleepTimer,
          onDismiss = { showSleepTimerDialog = false },
        )
      }

      SkeuoLyricsSheet(
        visible = showLyricsSheet,
        track = playbackState.currentTrack,
        positionMs = playbackState.positionMs,
        onSeekTo = playerViewModel::seekTo,
        onSaveLyrics = playerViewModel::saveTrackLyrics,
        onDismiss = { showLyricsSheet = false },
      )

      playlistPickerTrack?.let { targetTrack ->
        AddToPlaylistDialog(
          track = targetTrack,
          playlists = libraryState.playlists,
          onSelectPlaylist = { playlistId ->
            libraryViewModel.addTrackToPlaylist(playlistId, targetTrack)
          },
          onCreateAndAdd = { newName ->
            coroutineScope.launch {
              val id = container.libraryRepository.createPlaylist(newName)
              libraryViewModel.addTrackToPlaylist(id, targetTrack)
            }
          },
          onDismiss = { playlistPickerTrack = null },
        )
      }
    }
  }
}
