package com.example

import android.content.Context
import com.example.core.database.MindMusicDatabase
import com.example.core.designsystem.ThemeManager
import com.example.core.network.NetworkModule
import com.example.core.preferences.UserPreferencesRepository
import com.example.core.preferences.mindDataStore
import com.example.data.local.MediaStoreScanner
import com.example.data.repository.LibraryRepository
import com.example.data.repository.YouTubeDiscoveryRepository
import com.example.domain.model.EqualizerPreset
import com.example.playback.BeatHapticEngine
import com.example.playback.HiFiAudioFocusManager
import com.example.playback.PlaybackCoordinator
import com.example.playback.effects.AudioEffectsController
import com.example.playback.effects.FiveBandEqualizerAudioProcessor
import com.example.providers.licensed.AppleMusicProvider
import com.example.providers.local.LocalMusicProvider
import com.example.providers.youtube.YouTubeMusicProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class AppContainer(context: Context) {
  private val appContext = context.applicationContext
  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  val database: MindMusicDatabase by lazy { MindMusicDatabase.build(appContext) }
  val preferencesRepository: UserPreferencesRepository by lazy {
    UserPreferencesRepository(appContext.mindDataStore)
  }
  val themeManager: ThemeManager by lazy {
    ThemeManager(
      preferencesRepository = preferencesRepository,
      scope = appScope,
    )
  }
  val mediaStoreScanner: MediaStoreScanner by lazy { MediaStoreScanner(appContext) }

  val libraryRepository: LibraryRepository by lazy {
    LibraryRepository(
      trackDao = database.trackDao(),
      playlistDao = database.playlistDao(),
      favoriteDao = database.favoriteDao(),
      searchHistoryDao = database.searchHistoryDao(),
      playbackHistoryDao = database.playbackHistoryDao(),
      equalizerPresetDao = database.equalizerPresetDao(),
      excludedFolderDao = database.excludedFolderDao(),
      artistDao = database.artistDao(),
      albumDao = database.albumDao(),
      songDao = database.songDao(),
      mediaStoreScanner = mediaStoreScanner,
    )
  }

  val equalizerAudioProcessor: FiveBandEqualizerAudioProcessor by lazy {
    FiveBandEqualizerAudioProcessor()
  }

  val audioEffectsController: AudioEffectsController by lazy {
    AudioEffectsController(equalizerAudioProcessor)
  }

  val hiFiAudioFocusManager: HiFiAudioFocusManager by lazy {
    HiFiAudioFocusManager(
      context = appContext,
      scope = appScope,
    )
  }

  val beatHapticEngine: BeatHapticEngine by lazy {
    BeatHapticEngine(appContext)
  }

  val playbackCoordinator: PlaybackCoordinator by lazy {
    PlaybackCoordinator(
      context = appContext,
      libraryRepository = libraryRepository,
      preferencesRepository = preferencesRepository,
      audioEffectsController = audioEffectsController,
      mediaStoreScanner = mediaStoreScanner,
      audioFocusManager = hiFiAudioFocusManager,
      beatHapticEngine = beatHapticEngine,
    )
  }

  private val apiService by lazy { NetworkModule.createYouTubeApiService() }

  @Volatile
  private var cachedBackendUrl: String = ""

  fun updateBackendUrlCache(url: String) {
    cachedBackendUrl = url
  }

  val localMusicProvider: LocalMusicProvider by lazy {
    LocalMusicProvider(database.trackDao(), mediaStoreScanner)
  }

  val youTubeMusicProvider: YouTubeMusicProvider by lazy {
    YouTubeMusicProvider(
      apiService = apiService,
      isNetworkAvailable = { NetworkModule.isNetworkAvailable(appContext) },
      backendUrlProvider = { cachedBackendUrl },
    )
  }

  val youTubeDiscoveryRepository: YouTubeDiscoveryRepository by lazy {
    YouTubeDiscoveryRepository(
      youTubeProvider = youTubeMusicProvider,
      libraryRepository = libraryRepository,
    )
  }

  val appleMusicProvider: AppleMusicProvider by lazy {
    AppleMusicProvider(
      apiService = apiService,
      isNetworkAvailable = { NetworkModule.isNetworkAvailable(appContext) },
      backendUrlProvider = { cachedBackendUrl },
    )
  }

  val isNetworkAvailable: () -> Boolean = { NetworkModule.isNetworkAvailable(appContext) }

  fun preloadBackendUrl() {
    runCatching {
      cachedBackendUrl = runBlocking { preferencesRepository.settingsFlow.first().backendBaseUrl }
    }
    appScope.launch {
      runCatching {
        val savedEq = preferencesRepository.equalizerPrefsFlow.first()
        audioEffectsController.setEnabled(savedEq.enabled)
        audioEffectsController.applyPreset(
          EqualizerPreset(
            name = savedEq.presetName,
            bandLevelsMb = savedEq.bandLevelsMb,
            bassBoostStrength = savedEq.bassStrength,
            trebleBoostMb = savedEq.trebleMb,
            balance = savedEq.balance,
          )
        )
      }
    }
  }
}
