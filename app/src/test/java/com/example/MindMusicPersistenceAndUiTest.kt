package com.example

import android.content.Context
import android.media.AudioManager
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import com.example.core.database.Album
import com.example.core.database.Artist
import com.example.core.database.MindMusicDatabase
import com.example.core.database.Song
import com.example.core.database.TrackEntity
import com.example.core.designsystem.ChassisStyle
import com.example.core.designsystem.LiquidGlassBottomNavigationBar
import com.example.core.designsystem.LiquidGlassNavTab
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.LocalThemeManager
import com.example.core.designsystem.MindMusicTheme
import com.example.core.designsystem.ObsidianPalette
import com.example.core.designsystem.PorcelainPalette
import com.example.core.designsystem.RotaryVolumeKnob
import com.example.core.designsystem.SkeuoChipButton
import com.example.core.designsystem.SkeuoPanel
import com.example.core.designsystem.ThemeManager
import com.example.core.designsystem.ThemeProvider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import com.example.core.preferences.UserPreferencesRepository
import com.example.domain.model.AlbumGroup
import com.example.domain.model.AppSettings
import com.example.domain.model.ArtistGroup
import com.example.domain.model.AudioFocusStatus
import com.example.domain.model.LibrarySortOrder
import com.example.domain.model.MusicTrack
import com.example.domain.model.PlaybackState
import com.example.domain.model.PlayerVisualMode
import com.example.domain.model.SourceType
import com.example.domain.model.ThemeMode
import com.example.domain.model.VisualizerMode
import com.example.feature.common.PlaybackControlBar
import com.example.feature.home.HomeScreen
import com.example.feature.library.LibraryScreen
import com.example.feature.library.LibraryUiState
import com.example.feature.discovery.DiscoveryUiState
import com.example.feature.player.NowPlayingScreen
import com.example.feature.settings.SettingsScreen
import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.core.database.TrackPlayStats
import com.example.data.local.LibrarySyncScheduler
import com.example.domain.model.TimeWarpPreset
import com.example.domain.model.VisualPreset
import com.example.domain.model.EqualizerState
import com.example.domain.model.parseLrcLyrics
import com.example.feature.equalizer.EqualizerScreen
import com.example.feature.equalizer.SkeuoFiveBandEqualizer
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.toArgb
import com.example.feature.player.AlbumGlassPalette
import com.example.feature.player.NowPlayingBlurredBackdrop
import com.example.feature.player.NowPlayingQueueScreen
import com.example.feature.player.extractAlbumGlassPalette
import com.example.feature.settings.CustomizationActions
import com.example.feature.settings.ThreeDotCustomizationSheet
import com.example.playback.BeatHapticEngine
import com.example.playback.HiFiAudioFocusManager
import com.example.playback.SmartShuffleEngine
import com.example.playback.effects.AudioEffectsController
import com.example.playback.effects.FiveBandEqualizerAudioProcessor
import com.example.playback.effects.RealTimeAudioAnalyzer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MindMusicPersistenceAndUiTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private lateinit var db: MindMusicDatabase

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, MindMusicDatabase::class.java)
      .allowMainThreadQueries()
      .build()
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `Room database supports playlist creation, deduplication, reordering, and favorites`() = runTest {
    val track1 =
      TrackEntity(
        id = "local:1",
        providerId = "local",
        providerContentId = "1",
        title = "Midnight Vinyl",
        artist = "Studio A",
        album = "Obsidian",
        artworkUri = null,
        durationMs = 210_000L,
        sourceType = SourceType.LOCAL.name,
        localUri = "content://media/external/audio/media/1",
        availability = "AVAILABLE",
        dateAdded = 1000L,
      )
    val track2 =
      TrackEntity(
        id = "youtube:dQw4w9WgXcQ",
        providerId = "youtube",
        providerContentId = "dQw4w9WgXcQ",
        title = "Porcelain Echoes",
        artist = "Artist B",
        album = "YouTube Discovery",
        artworkUri = null,
        durationMs = 195_000L,
        sourceType = SourceType.YOUTUBE_EMBEDDED.name,
        localUri = null,
        availability = "REQUIRES_NETWORK",
        dateAdded = 2000L,
      )

    val playlistId = db.playlistDao().insertPlaylist(com.example.core.database.PlaylistEntity(name = "Late Night Mix"))
    db.playlistDao().addTrackToPlaylistSafe(playlistId, track1, db.trackDao())
    db.playlistDao().addTrackToPlaylistSafe(playlistId, track2, db.trackDao())
    // Attempt duplicate insert
    db.playlistDao().addTrackToPlaylistSafe(playlistId, track1, db.trackDao())

    val joined = db.playlistDao().observePlaylistTracks(playlistId).first()
    assertEquals(2, joined.size)
    assertEquals("local:1", joined[0].track.id)

    // Reorder
    db.playlistDao().reorderPlaylistTracks(playlistId, listOf("youtube:dQw4w9WgXcQ", "local:1"))
    val reordered = db.playlistDao().observePlaylistTracks(playlistId).first()
    assertEquals("youtube:dQw4w9WgXcQ", reordered[0].track.id)

    // Toggle favorite
    val favOn = db.favoriteDao().toggleFavorite(track1, db.trackDao())
    assertTrue(favOn)
    val favOff = db.favoriteDao().toggleFavorite(track1, db.trackDao())
    assertFalse(favOff)
  }

  @Test
  fun `DataStore persists ThemeMode and YouTube region`() = runTest {
    val tempFile = File.createTempFile("mind_prefs_test", ".preferences_pb")
    val ds = PreferenceDataStoreFactory.create(produceFile = { tempFile })
    val repo = UserPreferencesRepository(ds)

    repo.setThemeMode(ThemeMode.PORCELAIN_WHITE)
    repo.setYouTubeRegion("BD")
    val settings = repo.settingsFlow.first()
    assertEquals(ThemeMode.PORCELAIN_WHITE, settings.themeMode)
    assertEquals("BD", settings.youTubeRegion)
    tempFile.delete()
  }

  @Test
  fun `HomeScreen shows honest empty state when no local music exists`() {
    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.OBSIDIAN_BLACK) {
        HomeScreen(
          libraryState = LibraryUiState(),
          discoveryState = DiscoveryUiState(),
          playbackState = PlaybackState(),
          onOpenUnifiedSearch = {},
          onOpenDiscover = {},
          onOpenLibrary = {},
          onOpenPlaylists = {},
          onOpenNowPlaying = {},
          onScanLocalLibrary = {},
          onPickSafFolder = {},
          onPlayTrack = { _, _ -> },
          onTogglePlayPause = {},
          onToggleFavorite = {},
          onAddToPlaylist = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_empty_library_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_scan_music_btn").assertIsDisplayed()
  }

  @Test
  fun `NowPlayingScreen renders Vinyl deck, optional Visualizer, and switches deck mode via 3-dot menu`() {
    val sampleTrack =
      MusicTrack(
        id = "local:99",
        providerId = "local",
        providerContentId = "99",
        title = "Analogue Horizon",
        artist = "Mind Ensemble",
        album = "Hi-Fi Sessions",
        artworkUri = null,
        durationMs = 240_000L,
        sourceType = SourceType.LOCAL,
      )
    var latestVisualMode = PlayerVisualMode.VINYL

    composeTestRule.setContent {
      var modeState by remember { mutableStateOf(PlayerVisualMode.VINYL) }
      MindMusicTheme(themeMode = ThemeMode.PORCELAIN_WHITE) {
        NowPlayingScreen(
          playbackState = PlaybackState(currentTrack = sampleTrack, queue = listOf(sampleTrack), currentQueueIndex = 0, isPlaying = true),
          settings = AppSettings(
            themeMode = ThemeMode.PORCELAIN_WHITE,
            playerVisualMode = modeState,
            showNowPlayingVisualizer = true,
          ),
          onBack = {},
          onOpenEqualizer = {},
          onToggleFavorite = {},
          onVisualModeChange = {
            modeState = it
            latestVisualMode = it
          },
          onVisualizerModeChange = {},
          onTogglePlayPause = {},
          onPrevious = {},
          onNext = {},
          onSeekTo = {},
          onToggleShuffle = {},
          onCycleRepeat = {},
          onVolumeChange = {},
          onSkipToQueueIndex = {},
          onRemoveFromQueue = {},
          onClearQueue = {},
          onStartSleepTimer = { _, _ -> },
          onStopAfterTrack = {},
          onCancelSleepTimer = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("vinyl_platter_deck").assertIsDisplayed()
    composeTestRule.onNodeWithTag("now_playing_visualizer").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("more_overflow_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cat_chip_APPEARANCE").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("deck_mode_CASSETTE").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(PlayerVisualMode.CASSETTE, latestVisualMode)
  }

  @Test
  fun `SettingsScreen switches theme mode cleanly`() {
    var currentTheme = ThemeMode.OBSIDIAN_BLACK
    composeTestRule.setContent {
      MindMusicTheme(themeMode = currentTheme) {
        SettingsScreen(
          settings = AppSettings(themeMode = currentTheme),
          connectedDevices = emptyList(),
          excludedFolders = emptyList(),
          hasAudioPermission = false,
          onThemeModeChange = { currentTheme = it },
          onAnimationIntensityChange = {},
          onVisualModeChange = {},
          onVisualizerModeChange = {},
          onArtworkStyleChange = {},
          onResumePlaybackChange = {},
          onDefaultShuffleChange = {},
          onGaplessChange = {},
          onCrossfadeChange = {},
          onNormalizationChange = {},
          onYouTubeRegionChange = {},
          onPreferredLanguageChange = {},
          onSaveSearchHistoryChange = {},
          onAutoplayRelatedChange = {},
          onBackendUrlChange = {},
          onScanLibrary = {},
          onPickSafFolder = {},
          onAddExcludedFolder = {},
          onRemoveExcludedFolder = {},
          onOpenEqualizer = {},
          onRefreshAudioDevices = {},
          onClearSearchHistory = {},
          onClearPlaybackHistory = {},
          onExportPlaylists = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("theme_btn_PORCELAIN_WHITE").performClick()
    assertEquals(ThemeMode.PORCELAIN_WHITE, currentTheme)
    composeTestRule.onNodeWithText("Settings").assertIsDisplayed()
  }

  @Test
  fun `RotaryVolumeKnob displays volume percentage`() {
    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.OBSIDIAN_BLACK) {
        RotaryVolumeKnob(volumeFraction = 0.75f, onVolumeChange = {})
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Master gain · 75%").assertIsDisplayed()
  }

  @Test
  fun `Room database stores Song, Album, and Artist entities with offline sync and orphan pruning`() = runTest {
    val artistId = Artist.stableId("Mind Ensemble")
    val albumId = Album.stableId("Nocturne Sessions", "Mind Ensemble")

    val song1 =
      Song(
        id = "local:101",
        title = "Obsidian Prelude",
        albumId = albumId,
        artistId = artistId,
        albumTitle = "Nocturne Sessions",
        artistName = "Mind Ensemble",
        durationMs = 205_000L,
        localUri = "content://media/external/audio/media/101",
      )
    val song2 =
      Song(
        id = "local:102",
        title = "Porcelain Rain",
        albumId = albumId,
        artistId = artistId,
        albumTitle = "Nocturne Sessions",
        artistName = "Mind Ensemble",
        durationMs = 190_000L,
        localUri = "content://media/external/audio/media/102",
      )

    db.songDao().upsertNormalizedSongs(
      songs = listOf(song1, song2),
      artistDao = db.artistDao(),
      albumDao = db.albumDao(),
      pruneMissing = true,
    )

    val artists = db.artistDao().observeAllArtists().first()
    val albums = db.albumDao().observeAlbumsWithSongs().first()
    val songs = db.songDao().observeAllSongs().first()

    assertEquals(1, artists.size)
    assertEquals("Mind Ensemble", artists.first().name)
    assertEquals(1, albums.size)
    assertEquals("Nocturne Sessions", albums.first().album.title)
    assertEquals(2, albums.first().songs.size)
    assertEquals(2, songs.size)

    // Remove song2 during incremental sync and verify song1 remains intact
    db.songDao().upsertNormalizedSongs(
      songs = listOf(song1),
      artistDao = db.artistDao(),
      albumDao = db.albumDao(),
      pruneMissing = true,
    )
    assertEquals(1, db.songDao().observeAllSongs().first().size)

    // Empty rescan prunes orphaned albums and artists cleanly
    db.songDao().upsertNormalizedSongs(
      songs = emptyList(),
      artistDao = db.artistDao(),
      albumDao = db.albumDao(),
      pruneMissing = true,
    )
    assertEquals(0, db.albumDao().observeAllAlbums().first().size)
    assertEquals(0, db.artistDao().observeAllArtists().first().size)
  }

  @Test
  fun `ThemeManager and ThemeProvider toggle between Obsidian Black and Porcelain White across UI components`() {
    val themeManager = ThemeManager(initialThemeMode = ThemeMode.OBSIDIAN_BLACK)
    var observedPaletteIsDark = true

    composeTestRule.setContent {
      ThemeProvider(themeManager = themeManager) {
        val colors = LocalMindColors.current
        val manager = LocalThemeManager.current
        observedPaletteIsDark = colors.isDark
        SkeuoPanel(style = ChassisStyle.ELEVATED) {
          Column {
            Text(
              text = if (colors.isDark) "Obsidian Black" else "Porcelain White",
              modifier = Modifier.testTag("active_scheme_label"),
            )
            SkeuoChipButton(
              label = "Toggle Theme",
              selected = !colors.isDark,
              onClick = { manager?.toggleTheme(isSystemInDarkTheme = true) },
              modifier = Modifier.testTag("provider_toggle_btn"),
            )
          }
        }
      }
    }

    composeTestRule.waitForIdle()
    assertTrue(observedPaletteIsDark)
    assertEquals(ObsidianPalette, themeManager.resolvePalette())
    composeTestRule.onNodeWithText("Obsidian Black").assertIsDisplayed()

    composeTestRule.onNodeWithTag("provider_toggle_btn").performClick()
    composeTestRule.waitForIdle()

    assertFalse(observedPaletteIsDark)
    assertEquals(PorcelainPalette, themeManager.resolvePalette())
    composeTestRule.onNodeWithText("Porcelain White").assertIsDisplayed()

    // Toggle back to Obsidian Black
    composeTestRule.onNodeWithTag("provider_toggle_btn").performClick()
    composeTestRule.waitForIdle()
    assertTrue(observedPaletteIsDark)
    composeTestRule.onNodeWithText("Obsidian Black").assertIsDisplayed()
  }

  @Test
  fun `MediaStore sync pruning preserves SAF-imported tracks and songs in Room`() = runTest {
    val safTrack =
      TrackEntity(
        id = "local_saf:999",
        providerId = "local",
        providerContentId = "content://com.android.externalstorage.documents/tree/primary/saf999",
        title = "SAF Master Tape",
        artist = "Tape Studio",
        album = "External Reels",
        artworkUri = null,
        durationMs = 220_000L,
        sourceType = SourceType.LOCAL.name,
        localUri = "content://com.android.externalstorage.documents/tree/primary/saf999",
        availability = "AVAILABLE",
        dateAdded = 1500L,
      )
    val mediaStoreTrack =
      TrackEntity(
        id = "local:200",
        providerId = "local",
        providerContentId = "200",
        title = "Device Audio Track",
        artist = "Device Artist",
        album = "Device Album",
        artworkUri = null,
        durationMs = 180_000L,
        sourceType = SourceType.LOCAL.name,
        localUri = "content://media/external/audio/media/200",
        availability = "AVAILABLE",
        dateAdded = 2000L,
      )

    db.trackDao().upsertTracks(listOf(safTrack))
    db.songDao().upsertNormalizedSongs(
      songs = listOf(Song.fromTrackEntity(safTrack)),
      artistDao = db.artistDao(),
      albumDao = db.albumDao(),
      pruneMissing = false,
    )

    // MediaStore rescan with only mediaStoreTrack should keep safTrack intact
    db.trackDao().syncLocalTracks(listOf(mediaStoreTrack))
    db.songDao().upsertNormalizedSongs(
      songs = listOf(Song.fromTrackEntity(mediaStoreTrack)),
      artistDao = db.artistDao(),
      albumDao = db.albumDao(),
      pruneMissing = true,
    )

    val allTracks = db.trackDao().observeLocalTracks().first()
    val allSongs = db.songDao().observeAllSongs().first()
    assertEquals(2, allTracks.size)
    assertEquals(2, allSongs.size)
    assertTrue(allSongs.any { it.id == "local_saf:999" })
  }

  @Test
  fun `LibraryScreen displays Songs, Albums, and Artists from Room and drills into details`() {
    val song =
      MusicTrack(
        id = "local:501",
        providerId = "local",
        providerContentId = "501",
        title = "Velvet Resonance",
        artist = "Analog Quartet",
        album = "Obsidian Sessions",
        artworkUri = null,
        durationMs = 215_000L,
        sourceType = SourceType.LOCAL,
        localUri = "content://media/external/audio/media/501",
      )
    val album =
      AlbumGroup(
        id = Album.stableId("Obsidian Sessions", "Analog Quartet"),
        name = "Obsidian Sessions",
        artist = "Analog Quartet",
        artworkUri = null,
        tracks = listOf(song),
      )
    val artist =
      ArtistGroup(
        id = Artist.stableId("Analog Quartet"),
        name = "Analog Quartet",
        tracks = listOf(song),
        albumCount = 1,
      )
    var playedTrack: MusicTrack? = null

    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.OBSIDIAN_BLACK) {
        LibraryScreen(
          uiState = LibraryUiState(
            tracks = listOf(song),
            albums = listOf(album),
            artists = listOf(artist),
            hasAudioPermission = true,
          ),
          currentSortOrder = LibrarySortOrder.DATE_ADDED_DESC,
          currentTrackId = null,
          onRequestAudioPermission = {},
          onScanDeviceMusic = {},
          onPickSafFolder = {},
          onSortOrderChange = {},
          onPlayTrack = { t, _ -> playedTrack = t },
          onShufflePlayAll = {},
          onPlayNext = {},
          onAddToQueue = {},
          onToggleFavorite = {},
          onAddToPlaylist = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("library_screen").performScrollToNode(hasText("Velvet Resonance"))
    composeTestRule.onNodeWithText("Velvet Resonance").assertIsDisplayed()

    // Switch to Albums tab and drill into album
    composeTestRule.onNodeWithTag("library_screen").performScrollToNode(hasTestTag("lib_tab_ALBUMS"))
    composeTestRule.onNodeWithTag("lib_tab_ALBUMS").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("library_screen").performScrollToNode(hasText("Obsidian Sessions"))
    composeTestRule.onNodeWithText("Obsidian Sessions").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("album_detail_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("album_detail_screen").performScrollToNode(hasText("Velvet Resonance"))
    composeTestRule.onNodeWithText("Velvet Resonance").performClick()
    assertEquals("local:501", playedTrack?.id)

    // Go back and inspect Artists tab
    composeTestRule.onNodeWithTag("library_detail_back_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("library_screen").performScrollToNode(hasTestTag("lib_tab_ARTISTS"))
    composeTestRule.onNodeWithTag("lib_tab_ARTISTS").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("library_screen").performScrollToNode(hasText("Analog Quartet"))
    composeTestRule.onNodeWithText("Analog Quartet").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("artist_detail_screen").assertIsDisplayed()
  }

  @Test
  fun `PlaybackControlBar renders compact transport controls and progress hairline cleanly`() {
    val track =
      MusicTrack(
        id = "local:777",
        providerId = "local",
        providerContentId = "777",
        title = "Studio Reference",
        artist = "Mind Ensemble",
        album = "Test Mastering",
        artworkUri = null,
        durationMs = 200_000L,
        sourceType = SourceType.LOCAL,
      )
    var toggleCount = 0
    var nextCount = 0

    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.PORCELAIN_WHITE) {
        Box(modifier = Modifier.width(420.dp)) {
          PlaybackControlBar(
            playbackState = PlaybackState(
              currentTrack = track,
              queue = listOf(track),
              currentQueueIndex = 0,
              isPlaying = false,
              positionMs = 65_000L,
              durationMs = 200_000L,
            ),
            onOpenNowPlaying = {},
            onPrevious = {},
            onTogglePlayPause = { toggleCount++ },
            onNext = { nextCount++ },
            onSeekTo = {},
            hasPlayableLibrary = true,
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("playback_control_bar").assertIsDisplayed()
    composeTestRule.onNodeWithText("Studio Reference").assertIsDisplayed()
    composeTestRule.onNodeWithTag("playback_bar_progress").assertIsDisplayed()
    composeTestRule.onNodeWithTag("playback_bar_play_pause").performClick()
    composeTestRule.onNodeWithTag("playback_bar_next").performClick()

    assertEquals(1, toggleCount)
    assertEquals(1, nextCount)
  }

  @Test
  @Config(sdk = [36], qualifiers = "w800dp-h600dp")
  fun `PlaybackControlBar wide layout renders timestamps, scrubber, and previous button`() {
    val track =
      MusicTrack(
        id = "local:778",
        providerId = "local",
        providerContentId = "778",
        title = "Wide Studio Reference",
        artist = "Mind Ensemble",
        album = "Test Mastering",
        artworkUri = null,
        durationMs = 200_000L,
        sourceType = SourceType.LOCAL,
      )
    var previousCount = 0
    var toggleCount = 0
    var nextCount = 0

    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.PORCELAIN_WHITE) {
        Box(modifier = Modifier.width(720.dp)) {
          PlaybackControlBar(
            playbackState = PlaybackState(
              currentTrack = track,
              queue = listOf(track),
              currentQueueIndex = 0,
              isPlaying = false,
              positionMs = 65_000L,
              durationMs = 200_000L,
            ),
            onOpenNowPlaying = {},
            onPrevious = { previousCount++ },
            onTogglePlayPause = { toggleCount++ },
            onNext = { nextCount++ },
            onSeekTo = {},
            hasPlayableLibrary = true,
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("01:05").assertIsDisplayed()
    composeTestRule.onNodeWithText("03:20").assertIsDisplayed()
    composeTestRule.onNodeWithTag("playback_bar_previous").performClick()
    composeTestRule.onNodeWithTag("playback_bar_play_pause").performClick()
    composeTestRule.onNodeWithTag("playback_bar_next").performClick()

    assertEquals(1, previousCount)
    assertEquals(1, toggleCount)
    assertEquals(1, nextCount)
  }

  @Test
  fun `Room database real-time search filters Song, Album, and Artist entities accurately`() = runTest {
    val artistA = Artist.stableId("Mind Ensemble")
    val artistB = Artist.stableId("Analog Quartet")
    val albumA = Album.stableId("Obsidian Nocturne", "Mind Ensemble")
    val albumB = Album.stableId("Porcelain Echoes", "Analog Quartet")

    val songA =
      Song(
        id = "local:601",
        title = "Midnight Jazz",
        albumId = albumA,
        artistId = artistA,
        albumTitle = "Obsidian Nocturne",
        artistName = "Mind Ensemble",
        durationMs = 190_000L,
        localUri = "content://media/external/audio/media/601",
      )
    val songB =
      Song(
        id = "local:602",
        title = "Morning Porcelain",
        albumId = albumB,
        artistId = artistB,
        albumTitle = "Porcelain Echoes",
        artistName = "Analog Quartet",
        durationMs = 210_000L,
        localUri = "content://media/external/audio/media/602",
      )

    db.songDao().upsertNormalizedSongs(
      songs = listOf(songA, songB),
      artistDao = db.artistDao(),
      albumDao = db.albumDao(),
      pruneMissing = true,
    )

    val matchedSongs = db.songDao().searchSongs("Jazz").first()
    val matchedAlbums = db.albumDao().searchAlbumsWithSongs("Porcelain").first()
    val matchedArtists = db.artistDao().searchArtistsWithAlbumsAndSongs("Ensemble").first()

    assertEquals(1, matchedSongs.size)
    assertEquals("Midnight Jazz", matchedSongs.first().title)
    assertEquals(1, matchedAlbums.size)
    assertEquals("Porcelain Echoes", matchedAlbums.first().album.title)
    assertEquals(1, matchedArtists.size)
    assertEquals("Mind Ensemble", matchedArtists.first().artist.name)
  }

  @Test
  fun `LibraryScreen real-time search invokes callback and updates visible Room results`() {
    var currentQuery = ""
    val allSongs =
      listOf(
        MusicTrack(
          id = "local:701",
          providerId = "local",
          providerContentId = "701",
          title = "Silver Flute",
          artist = "Ensemble One",
          album = "Studio Gold",
          artworkUri = null,
          durationMs = 180_000L,
          sourceType = SourceType.LOCAL,
        ),
        MusicTrack(
          id = "local:702",
          providerId = "local",
          providerContentId = "702",
          title = "Copper Drum",
          artist = "Analog Quartet",
          album = "Warm Tape",
          artworkUri = null,
          durationMs = 200_000L,
          sourceType = SourceType.LOCAL,
        ),
      )

    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.OBSIDIAN_BLACK) {
        val visible =
          if (currentQuery.isBlank()) allSongs
          else allSongs.filter { it.title.contains(currentQuery, ignoreCase = true) }
        LibraryScreen(
          uiState = LibraryUiState(
            tracks = visible,
            searchQuery = currentQuery,
            hasAudioPermission = true,
          ),
          currentSortOrder = LibrarySortOrder.TITLE_ASC,
          currentTrackId = null,
          onRequestAudioPermission = {},
          onScanDeviceMusic = {},
          onPickSafFolder = {},
          onSortOrderChange = {},
          onPlayTrack = { _, _ -> },
          onShufflePlayAll = {},
          onPlayNext = {},
          onAddToQueue = {},
          onToggleFavorite = {},
          onAddToPlaylist = {},
          onSearchQueryChange = { currentQuery = it },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("library_filter_input").performTextInput("Copper")
    composeTestRule.waitForIdle()
    assertEquals("Copper", currentQuery)
    // Verify neutral charcoal/white ramp stays studio-balanced without neon saturation
    assertTrue(kotlin.math.abs(ObsidianPalette.surface.red - ObsidianPalette.surface.blue) < 0.07f)
    assertTrue(kotlin.math.abs(PorcelainPalette.background.red - PorcelainPalette.background.blue) < 0.03f)
  }

  @Test
  fun `NowPlayingScreen 3-dot playback menu updates playback speed cleanly`() {
    val sampleTrack =
      MusicTrack(
        id = "local:901",
        providerId = "local",
        providerContentId = "901",
        title = "Reference Tone",
        artist = "Mind Ensemble",
        album = "Neutral",
        artworkUri = null,
        durationMs = 240_000L,
        sourceType = SourceType.LOCAL,
      )
    var latestSpeed = 1.0f

    composeTestRule.setContent {
      var selectedSpeed by remember { mutableStateOf(1.0f) }
      MindMusicTheme(themeMode = ThemeMode.PORCELAIN_WHITE) {
        NowPlayingScreen(
          playbackState = PlaybackState(
            currentTrack = sampleTrack,
            queue = listOf(sampleTrack),
            currentQueueIndex = 0,
            isPlaying = false,
            playbackSpeed = selectedSpeed,
          ),
          settings = AppSettings(themeMode = ThemeMode.PORCELAIN_WHITE),
          onBack = {},
          onOpenEqualizer = {},
          onToggleFavorite = {},
          onVisualModeChange = {},
          onVisualizerModeChange = {},
          onTogglePlayPause = {},
          onPrevious = {},
          onNext = {},
          onSeekTo = {},
          onPlaybackSpeedChange = {
            selectedSpeed = it
            latestSpeed = it
          },
          onToggleShuffle = {},
          onCycleRepeat = {},
          onVolumeChange = {},
          onSkipToQueueIndex = {},
          onRemoveFromQueue = {},
          onClearQueue = {},
          onStartSleepTimer = { _, _ -> },
          onStopAfterTrack = {},
          onCancelSleepTimer = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("MIND MUSIC").assertIsDisplayed()
    composeTestRule.onNodeWithTag("more_overflow_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cat_chip_PLAYBACK").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("menu_speed_0.5x").performScrollTo().performClick()
    assertEquals(0.5f, latestSpeed, 0.001f)
    composeTestRule.onNodeWithTag("menu_speed_2.0x").performScrollTo().performClick()
    assertEquals(2.0f, latestSpeed, 0.001f)
  }

  @Test
  fun `FiveBandEqualizerAudioProcessor boosts and attenuates 60 Hz PCM signal and bypasses when disabled`() {
    val controller = AudioEffectsController()
    val processor = controller.audioProcessor
    val sampleRate = 48_000
    val format = AudioFormat(sampleRate, 2, C.ENCODING_PCM_16BIT)
    processor.configure(format)
    processor.flush()

    // Generate 1024 stereo frames of a 60 Hz sine wave at 0.25 amplitude
    val frameCount = 1024
    fun create60HzBuffer(): ByteBuffer {
      val buf = ByteBuffer.allocateDirect(frameCount * 2 * 2).order(ByteOrder.LITTLE_ENDIAN)
      for (i in 0 until frameCount) {
        val sample = (0.25 * sin(2.0 * PI * 60.0 * i / sampleRate) * 32767.0).toInt().toShort()
        buf.putShort(sample)
        buf.putShort(sample)
      }
      buf.flip()
      return buf
    }

    fun measureRms(buf: ByteBuffer): Double {
      val copy = buf.duplicate().order(ByteOrder.LITTLE_ENDIAN)
      var sumSq = 0.0
      var count = 0
      while (copy.remaining() >= 2) {
        val s = copy.short.toDouble() / 32768.0
        sumSq += s * s
        count++
      }
      return if (count == 0) 0.0 else sqrt(sumSq / count)
    }

    val baselineInput = create60HzBuffer()
    val baselineRms = measureRms(baselineInput)

    // 1) Bypassed (disabled) should pass audio through untouched
    controller.setEnabled(false)
    controller.setBandLevel(0, 1200)
    processor.queueInput(create60HzBuffer())
    val bypassedRms = measureRms(processor.output)
    assertEquals(baselineRms, bypassedRms, 0.002)

    // 2) Enabled with +12 dB on 60 Hz should measurably boost RMS and theoretical response
    processor.flush()
    controller.setEnabled(true)
    controller.setBandLevel(0, 1200)
    assertTrue(processor.computeMagnitudeResponseDb(60.0, sampleRate) > 10.0)
    processor.queueInput(create60HzBuffer())
    val boostedRms = measureRms(processor.output)
    assertTrue("Expected boosted RMS ($boostedRms) > baseline ($baselineRms)", boostedRms > baselineRms * 1.8)

    // 3) Enabled with -12 dB on 60 Hz should measurably attenuate RMS
    processor.flush()
    controller.setBandLevel(0, -1200)
    assertTrue(processor.computeMagnitudeResponseDb(60.0, sampleRate) < -10.0)
    processor.queueInput(create60HzBuffer())
    val cutRms = measureRms(processor.output)
    assertTrue("Expected cut RMS ($cutRms) < baseline ($baselineRms)", cutRms < baselineRms * 0.55)
  }

  @Test
  fun `SkeuoFiveBandEqualizer displays all 5 physical faders and updates Media3 band gains`() {
    val controller = AudioEffectsController()
    controller.setEnabled(true)
    var latestBands = controller.state.value.bands

    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.OBSIDIAN_BLACK) {
        SkeuoFiveBandEqualizer(
          bands = latestBands,
          enabled = true,
          isMedia3ProcessorActive = true,
          onBandLevelChange = { idx, mb ->
            controller.setBandLevel(idx, mb)
            latestBands = controller.state.value.bands
          },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("skeuo_five_band_equalizer").assertIsDisplayed()
    composeTestRule.onNodeWithText("60 Hz").assertIsDisplayed()
    composeTestRule.onNodeWithText("230 Hz").assertIsDisplayed()
    composeTestRule.onNodeWithText("910 Hz").assertIsDisplayed()
    composeTestRule.onNodeWithText("3.6 kHz").assertIsDisplayed()
    composeTestRule.onNodeWithText("14 kHz").assertIsDisplayed()

    for (i in 0..4) {
      composeTestRule.onNodeWithTag("eq_band_fader_$i").assertIsDisplayed()
    }

    composeTestRule.onNodeWithTag("eq_band_fader_2").performSemanticsAction(SemanticsActions.SetProgress) {
      it(900f)
    }
    composeTestRule.waitForIdle()

    assertEquals(900, controller.audioProcessor.getBandLevelsMb()[2])
    assertEquals(900, latestBands[2].levelMb)
  }

  @Test
  fun `LibraryScreen minimal sorting menu displays Date added, Name, and Duration and applies sort order`() {
    val tracks =
      listOf(
        MusicTrack(
          id = "local:1",
          providerId = "local",
          providerContentId = "1",
          title = "Zeta Echo",
          artist = "Studio A",
          album = "Tape 1",
          artworkUri = null,
          durationMs = 120_000L,
          sourceType = SourceType.LOCAL,
          dateAdded = 100L,
        ),
        MusicTrack(
          id = "local:2",
          providerId = "local",
          providerContentId = "2",
          title = "Alpha Wave",
          artist = "Studio B",
          album = "Tape 2",
          artworkUri = null,
          durationMs = 300_000L,
          sourceType = SourceType.LOCAL,
          dateAdded = 200L,
        ),
      )

    var sortOrder = LibrarySortOrder.DATE_ADDED_DESC

    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.PORCELAIN_WHITE) {
        LibraryScreen(
          uiState = LibraryUiState(tracks = tracks, hasAudioPermission = true),
          currentSortOrder = sortOrder,
          currentTrackId = null,
          onRequestAudioPermission = {},
          onScanDeviceMusic = {},
          onPickSafFolder = {},
          onSortOrderChange = { sortOrder = it },
          onPlayTrack = { _, _ -> },
          onShufflePlayAll = {},
          onPlayNext = {},
          onAddToQueue = {},
          onToggleFavorite = {},
          onAddToPlaylist = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("library_sort_btn").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("library_sort_menu").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sort_option_DATE_ADDED_DESC").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sort_option_TITLE_ASC").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sort_option_DURATION_DESC").assertIsDisplayed()

    composeTestRule.onNodeWithTag("sort_option_TITLE_ASC").performClick()
    composeTestRule.waitForIdle()
    assertEquals(LibrarySortOrder.TITLE_ASC, sortOrder)

    composeTestRule.onNodeWithTag("library_sort_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("sort_option_DURATION_DESC").performClick()
    composeTestRule.waitForIdle()
    assertEquals(LibrarySortOrder.DURATION_DESC, sortOrder)
  }

  @Test
  fun `SmartShuffleEngine prioritizes less-played tracks and dampens recently played tracks`() {
    val unplayed =
      MusicTrack(
        id = "local:unplayed",
        providerId = "local",
        providerContentId = "1",
        title = "Fresh Track",
        artist = "Artist A",
        album = "Album A",
        artworkUri = null,
        durationMs = 180_000L,
        sourceType = SourceType.LOCAL,
      )
    val heavyPlayed = unplayed.copy(id = "local:heavy", providerContentId = "2", title = "Overplayed")
    val stats =
      mapOf(
        "local:heavy" to TrackPlayStats(trackId = "local:heavy", playCount = 10, lastPlayedAt = 5_000L),
      )

    val wUnplayed = SmartShuffleEngine.computeTrackWeight(unplayed.id, stats, emptySet())
    val wHeavyRecent = SmartShuffleEngine.computeTrackWeight(heavyPlayed.id, stats, setOf(heavyPlayed.id))
    assertTrue(wUnplayed > wHeavyRecent * 20.0)

    var unplayedFirstCount = 0
    val rng = kotlin.random.Random(42)
    repeat(30) {
      val ordered =
        SmartShuffleEngine.buildWeightedQueue(
          candidates = listOf(heavyPlayed, unplayed),
          playStats = stats,
          recentTrackIds = listOf(heavyPlayed.id),
          random = rng,
        )
      if (ordered.first().id == unplayed.id) unplayedFirstCount++
    }
    assertTrue("Expected unplayed track first most runs, got $unplayedFirstCount/30", unplayedFirstCount >= 24)
  }

  @Test
  fun `Room updates track metadata across Song Album Artist with orphan cleanup and persists LRC lyrics`() = runTest {
    val artistOld = Artist.stableId("Old Artist")
    val albumOld = Album.stableId("Old Album", "Old Artist")
    val trackEntity =
      TrackEntity(
        id = "local:301",
        providerId = "local",
        providerContentId = "301",
        title = "Draft Song",
        artist = "Old Artist",
        album = "Old Album",
        artworkUri = null,
        durationMs = 200_000L,
        sourceType = SourceType.LOCAL.name,
        localUri = "content://media/external/audio/media/301",
        availability = "AVAILABLE",
        dateAdded = 1000L,
      )
    db.trackDao().upsertTrack(trackEntity)
    db.songDao().upsertNormalizedSongs(
      songs = listOf(Song.fromTrackEntity(trackEntity)),
      artistDao = db.artistDao(),
      albumDao = db.albumDao(),
      pruneMissing = true,
    )
    assertEquals(artistOld, db.songDao().getSongById("local:301")?.artistId)
    assertEquals(albumOld, db.songDao().getSongById("local:301")?.albumId)

    db.songDao().updateSongMetadata(
      songId = "local:301",
      newTitle = "Mastered Song",
      newArtist = "New Quartet",
      newAlbum = "Porcelain LP",
      artistDao = db.artistDao(),
      albumDao = db.albumDao(),
      trackDao = db.trackDao(),
    )

    val updatedTrack = db.trackDao().getTrackById("local:301")
    val updatedSong = db.songDao().getSongById("local:301")
    val artists = db.artistDao().observeAllArtists().first()
    val albums = db.albumDao().observeAllAlbums().first()
    assertEquals("Mastered Song", updatedTrack?.title)
    assertEquals("New Quartet", updatedSong?.artistName)
    assertEquals("Porcelain LP", updatedSong?.albumTitle)
    assertEquals(1, artists.size)
    assertEquals("New Quartet", artists.first().name)
    assertEquals(1, albums.size)
    assertEquals("Porcelain LP", albums.first().title)

    val lrc = "[00:05.50] First line\n[00:12.00] Second line"
    db.trackDao().updateTrackLyrics("local:301", lrc)
    db.songDao().updateSongLyrics("local:301", lrc)
    val parsed = parseLrcLyrics(db.songDao().getSongById("local:301")?.lyrics.orEmpty())
    assertEquals(2, parsed.size)
    assertEquals(5_500L, parsed[0].timestampMs)
    assertEquals("First line", parsed[0].text)
  }

  @Test
  fun `LibraryScreen displays minimal Library Stats and opens Edit Metadata dialog to save tags`() {
    val track =
      MusicTrack(
        id = "local:401",
        providerId = "local",
        providerContentId = "401",
        title = "Studio Sketch",
        artist = "Original Artist",
        album = "Original Album",
        artworkUri = null,
        durationMs = 1_800_000L, // 0.5 hrs
        sourceType = SourceType.LOCAL,
      )
    val artist = ArtistGroup(name = "Original Artist", tracks = listOf(track), albumCount = 1)
    var savedTuple: Triple<String, String, String>? = null

    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.OBSIDIAN_BLACK) {
        LibraryScreen(
          uiState = LibraryUiState(
            tracks = listOf(track),
            artists = listOf(artist),
            totalLocalSongCount = 1,
            hasAudioPermission = true,
          ),
          currentSortOrder = LibrarySortOrder.DATE_ADDED_DESC,
          currentTrackId = null,
          onRequestAudioPermission = {},
          onScanDeviceMusic = {},
          onPickSafFolder = {},
          onSortOrderChange = {},
          onPlayTrack = { _, _ -> },
          onShufflePlayAll = {},
          onPlayNext = {},
          onAddToQueue = {},
          onToggleFavorite = {},
          onAddToPlaylist = {},
          onUpdateTrackMetadata = { _, title, art, alb ->
            savedTuple = Triple(title, art, alb)
          },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("library_stats_section").assertIsDisplayed()
    composeTestRule.onNodeWithText("0.5 hrs").assertIsDisplayed()
    composeTestRule.onNodeWithText("Total hours").assertIsDisplayed()

    composeTestRule.onNodeWithTag("library_screen").performScrollToNode(hasTestTag("more_btn_local:401"))
    composeTestRule.onNodeWithTag("more_btn_local:401").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("edit_metadata_menu_local:401").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("edit_metadata_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("edit_metadata_artist_input").performTextReplacement("Edited Artist")
    composeTestRule.onNodeWithTag("edit_metadata_album_input").performTextReplacement("Edited Album")
    composeTestRule.onNodeWithTag("edit_metadata_save_btn").performClick()
    composeTestRule.waitForIdle()

    assertEquals(Triple("Studio Sketch", "Edited Artist", "Edited Album"), savedTuple)
  }

  @Test
  fun `PlaybackControlBar displays waveform and NowPlaying 3-dot menu toggles waveform, auto-shuffle, and Sleep Timer dial`() {
    val track =
      MusicTrack(
        id = "local:790",
        providerId = "local",
        providerContentId = "790",
        title = "Signal Test",
        artist = "Mind Unit",
        album = "Diagnostics",
        artworkUri = null,
        durationMs = 210_000L,
        sourceType = SourceType.LOCAL,
      )
    var waveformLatest = false
    var autoShuffleClicks = 0
    var startedTimer: Pair<Int, Boolean>? = null

    composeTestRule.setContent {
      var waveformEnabled by remember { mutableStateOf(false) }
      MindMusicTheme(themeMode = ThemeMode.OBSIDIAN_BLACK) {
        Column {
          Box(modifier = Modifier.width(420.dp)) {
            PlaybackControlBar(
              playbackState = PlaybackState(
                currentTrack = track,
                queue = listOf(track),
                currentQueueIndex = 0,
                isPlaying = true,
                positionMs = 40_000L,
                durationMs = 210_000L,
                waveformBarEnabled = waveformEnabled,
                visualizerSamples = listOf(0.2f, 0.7f, 0.4f, 0.9f),
              ),
              onOpenNowPlaying = {},
              onPrevious = {},
              onTogglePlayPause = {},
              onNext = {},
              onSeekTo = {},
              hasPlayableLibrary = true,
            )
          }
          NowPlayingScreen(
            playbackState = PlaybackState(
              currentTrack = track,
              queue = listOf(track),
              currentQueueIndex = 0,
              isPlaying = true,
              positionMs = 40_000L,
              durationMs = 210_000L,
              waveformBarEnabled = waveformEnabled,
              visualizerSamples = listOf(0.2f, 0.7f, 0.4f, 0.9f),
            ),
            settings = AppSettings(themeMode = ThemeMode.OBSIDIAN_BLACK),
            onBack = {},
            onOpenEqualizer = {},
            onToggleFavorite = {},
            onVisualModeChange = {},
            onVisualizerModeChange = {},
            onTogglePlayPause = {},
            onPrevious = {},
            onNext = {},
            onSeekTo = {},
            onToggleShuffle = {},
            onCycleRepeat = {},
            onSkipToQueueIndex = {},
            onRemoveFromQueue = {},
            onClearQueue = {},
            onStartSleepTimer = { mins, fade -> startedTimer = mins to fade },
            onStopAfterTrack = {},
            onCancelSleepTimer = {},
            onToggleAutoShuffle = { autoShuffleClicks++ },
            onToggleWaveformBar = {
              waveformEnabled = !waveformEnabled
              waveformLatest = waveformEnabled
            },
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("more_overflow_btn").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("cat_chip_AUDIO_EQ").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_waveform_toggle").performScrollTo().performClick()
    composeTestRule.mainClock.advanceTimeBy(800L)
    composeTestRule.waitForIdle()
    assertTrue(waveformLatest)
    composeTestRule.onNodeWithTag("playback_bar_waveform_canvas").assertIsDisplayed()

    composeTestRule.onNodeWithTag("cat_chip_PLAYBACK").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_auto_shuffle_toggle").performScrollTo().performClick()
    assertEquals(1, autoShuffleClicks)

    composeTestRule.onNodeWithTag("menu_sleep_timer_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("sleep_timer_dial").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sleep_preset_45m").performClick()
    composeTestRule.onNodeWithTag("sleep_start_btn").performClick()
    composeTestRule.waitForIdle()

    assertEquals(45 to true, startedTimer)
  }

  @Test
  fun `NowPlayingQueueScreen displays queue items with drag handles and triggers queue controls`() {
    val t1 = MusicTrack("local:1", "local", "1", "Track Alpha", "Artist 1", "Album", null, 180_000L, SourceType.LOCAL)
    val t2 = MusicTrack("local:2", "local", "2", "Track Beta", "Artist 2", "Album", null, 200_000L, SourceType.LOCAL)
    var skippedIndex = -1
    var cleared = false

    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.PORCELAIN_WHITE) {
        NowPlayingQueueScreen(
          playbackState = PlaybackState(currentTrack = t1, queue = listOf(t1, t2), currentQueueIndex = 0),
          onBack = {},
          onSkipToQueueIndex = { skippedIndex = it },
          onMoveQueueItem = { _, _ -> },
          onRemoveFromQueue = {},
          onClearQueue = { cleared = true },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("now_playing_queue_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("now_playing_queue_screen").performScrollToNode(hasTestTag("queue_drag_handle_0"))
    composeTestRule.onNodeWithTag("queue_drag_handle_0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("now_playing_queue_screen").performScrollToNode(hasTestTag("queue_item_1"))
    composeTestRule.onNodeWithTag("queue_drag_handle_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("queue_item_1").performClick()
    assertEquals(1, skippedIndex)
    composeTestRule.onNodeWithTag("now_playing_queue_screen").performScrollToIndex(0)
    composeTestRule.onNodeWithTag("queue_clear_btn").performClick()
    assertTrue(cleared)
  }

  @Test
  fun `NowPlayingScreen opens paper-texture SkeuoLyricsSheet and seeks on LRC line tap`() {
    val sampleTrack =
      MusicTrack(
        id = "local:950",
        providerId = "local",
        providerContentId = "950",
        title = "Paper Folio",
        artist = "Mind Ensemble",
        album = "Studio Notes",
        artworkUri = null,
        durationMs = 240_000L,
        sourceType = SourceType.LOCAL,
        lyrics = "[00:15.00] Line one\n[00:45.00] Line two",
      )
    var seekTargetMs = -1L

    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.PORCELAIN_WHITE) {
        NowPlayingScreen(
          playbackState = PlaybackState(
            currentTrack = sampleTrack,
            queue = listOf(sampleTrack),
            currentQueueIndex = 0,
            positionMs = 16_000L,
            durationMs = 240_000L,
          ),
          settings = AppSettings(themeMode = ThemeMode.PORCELAIN_WHITE),
          onBack = {},
          onOpenEqualizer = {},
          onToggleFavorite = {},
          onVisualModeChange = {},
          onVisualizerModeChange = {},
          onTogglePlayPause = {},
          onPrevious = {},
          onNext = {},
          onSeekTo = { seekTargetMs = it },
          onToggleShuffle = {},
          onCycleRepeat = {},
          onVolumeChange = {},
          onSkipToQueueIndex = {},
          onRemoveFromQueue = {},
          onClearQueue = {},
          onStartSleepTimer = { _, _ -> },
          onStopAfterTrack = {},
          onCancelSleepTimer = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("more_overflow_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cat_chip_QUEUE_PLAYLIST").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("menu_open_lyrics_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lyrics_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("lyrics_line_1").performClick()
    assertEquals(45_000L, seekTargetMs)
  }

  @Test
  fun `SettingsScreen Playback dynamics section toggles gapless, crossfade slider, and fade transitions`() {
    var latestSettings = AppSettings()

    composeTestRule.setContent {
      var settings by remember { mutableStateOf(AppSettings()) }
      MindMusicTheme(themeMode = ThemeMode.OBSIDIAN_BLACK) {
        SettingsScreen(
          settings = settings,
          connectedDevices = emptyList(),
          excludedFolders = emptyList(),
          hasAudioPermission = true,
          onThemeModeChange = {},
          onAnimationIntensityChange = {},
          onVisualModeChange = {},
          onVisualizerModeChange = {},
          onArtworkStyleChange = {},
          onResumePlaybackChange = {},
          onDefaultShuffleChange = {},
          onGaplessChange = {
            settings = settings.copy(gaplessPlayback = it)
            latestSettings = settings
          },
          onCrossfadeChange = {
            settings = settings.copy(crossfadeMs = it)
            latestSettings = settings
          },
          onNormalizationChange = {},
          onYouTubeRegionChange = {},
          onPreferredLanguageChange = {},
          onSaveSearchHistoryChange = {},
          onAutoplayRelatedChange = {},
          onBackendUrlChange = {},
          onScanLibrary = {},
          onPickSafFolder = {},
          onAddExcludedFolder = {},
          onRemoveExcludedFolder = {},
          onOpenEqualizer = {},
          onRefreshAudioDevices = {},
          onClearSearchHistory = {},
          onClearPlaybackHistory = {},
          onExportPlaylists = {},
          onFadeTransitionsChange = {
            settings = settings.copy(fadeTransitionsEnabled = it)
            latestSettings = settings
          },
          onFadeDurationChange = {
            settings = settings.copy(fadeDurationMs = it)
            latestSettings = settings
          },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("settings_playback_dynamics_section"))
    composeTestRule.onNodeWithTag("settings_playback_dynamics_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_crossfade_slider").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) {
      it(6000f)
    }
    composeTestRule.waitForIdle()
    assertEquals(6000, latestSettings.crossfadeMs)
    assertFalse(latestSettings.gaplessPlayback)

    composeTestRule.onNodeWithTag("settings_fade_toggle").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertFalse(latestSettings.fadeTransitionsEnabled)
  }

  @Test
  fun `LibrarySyncScheduler registers periodic WorkManager library scan safely`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    runCatching {
      WorkManager.initialize(
        context,
        Configuration.Builder()
          .setMinimumLoggingLevel(Log.DEBUG)
          .build(),
      )
    }
    LibrarySyncScheduler.schedulePeriodicSync(context)
    val workInfos = WorkManager.getInstance(context).getWorkInfosForUniqueWork(LibrarySyncScheduler.PERIODIC_WORK_NAME).get()
    assertTrue(workInfos.isNotEmpty())
    assertEquals(WorkInfo.State.ENQUEUED, workInfos.first().state)
    WorkManager.getInstance(context).cancelUniqueWork(LibrarySyncScheduler.PERIODIC_WORK_NAME).result.get()
  }

  @Test
  fun `FiveBandEqualizerAudioProcessor volume normalization boosts quiet PCM and attenuates hot PCM`() {
    val controller = AudioEffectsController()
    val processor = controller.audioProcessor
    val sampleRate = 48_000
    val format = AudioFormat(sampleRate, 2, C.ENCODING_PCM_16BIT)
    processor.configure(format)
    processor.flush()

    val frameCount = 1024
    fun create440HzBuffer(amplitude: Double, blockIndex: Int): ByteBuffer {
      val buf = ByteBuffer.allocateDirect(frameCount * 2 * 2).order(ByteOrder.LITTLE_ENDIAN)
      val offset = blockIndex * frameCount
      for (i in 0 until frameCount) {
        val sample = (amplitude * sin(2.0 * PI * 440.0 * (offset + i) / sampleRate) * 32767.0).toInt().toShort()
        buf.putShort(sample)
        buf.putShort(sample)
      }
      buf.flip()
      return buf
    }

    fun measureRms(buf: ByteBuffer): Double {
      val copy = buf.duplicate().order(ByteOrder.LITTLE_ENDIAN)
      var sumSq = 0.0
      var count = 0
      while (copy.remaining() >= 2) {
        val s = copy.short.toDouble() / 32768.0
        sumSq += s * s
        count++
      }
      return if (count == 0) 0.0 else sqrt(sumSq / count)
    }

    // 1) Disabled: quiet signal passes untouched
    controller.setEnabled(false)
    controller.setVolumeNormalizationEnabled(false)
    val quietRef = create440HzBuffer(0.04, 0)
    val quietInputRms = measureRms(quietRef)
    processor.queueInput(create440HzBuffer(0.04, 0))
    val bypassedQuietRms = measureRms(processor.output)
    assertEquals(quietInputRms, bypassedQuietRms, 0.002)

    // 2) Enabled: quiet signal (0.04 amp) is boosted toward -14 dBFS RMS target (~0.20)
    processor.flush()
    controller.setVolumeNormalizationEnabled(true)
    var lastQuietOutRms = 0.0
    for (block in 0 until 50) {
      processor.queueInput(create440HzBuffer(0.04, block))
      lastQuietOutRms = measureRms(processor.output)
    }
    assertTrue(
      "Expected quiet RMS ($lastQuietOutRms) to be boosted vs input ($quietInputRms)",
      lastQuietOutRms > quietInputRms * 1.8,
    )

    // 3) New hot track (0.85 amp): reset envelope and verify hot signal is attenuated
    controller.resetNormalizationForNewTrack()
    val hotInputRms = measureRms(create440HzBuffer(0.85, 0))
    var lastHotOutRms = 0.0
    for (block in 0 until 50) {
      processor.queueInput(create440HzBuffer(0.85, block))
      lastHotOutRms = measureRms(processor.output)
    }
    assertTrue(
      "Expected hot RMS ($lastHotOutRms) to be attenuated vs input ($hotInputRms)",
      lastHotOutRms < hotInputRms * 0.72,
    )
  }

  @Test
  fun `Room FavoriteDao supports pinning favorites and orders pinned tracks first`() = runTest {
    val trackA =
      TrackEntity(
        id = "local:11",
        providerId = "local",
        providerContentId = "11",
        title = "First Favorite",
        artist = "Artist A",
        album = "Album A",
        artworkUri = null,
        durationMs = 180_000L,
        sourceType = SourceType.LOCAL.name,
        localUri = "content://media/external/audio/media/11",
        availability = "AVAILABLE",
        dateAdded = 1000L,
      )
    val trackB =
      trackA.copy(
        id = "local:12",
        providerContentId = "12",
        title = "Pinned Track",
        dateAdded = 2000L,
      )

    db.favoriteDao().toggleFavorite(trackA, db.trackDao())
    db.favoriteDao().toggleFavorite(trackB, db.trackDao())
    val pinnedNow = db.favoriteDao().togglePinFavorite(trackA, db.trackDao())
    assertTrue(pinnedNow)

    val pinnedIds = db.favoriteDao().observePinnedFavoriteIds().first()
    assertEquals(listOf("local:11"), pinnedIds)

    val orderedFavorites = db.favoriteDao().observeFavoriteTracks().first()
    assertEquals(listOf("local:11", "local:12"), orderedFavorites.map { it.id })

    val unpinnedNow = db.favoriteDao().togglePinFavorite(trackA, db.trackDao())
    assertFalse(unpinnedNow)
    assertTrue(db.favoriteDao().observePinnedFavoriteIds().first().isEmpty())
    assertEquals(2, db.favoriteDao().observeFavoriteTracks().first().size)
  }

  @Test
  fun `SettingsScreen Volume normalization toggle updates state and displays comparison`() {
    var normalized = false

    composeTestRule.setContent {
      var settings by remember { mutableStateOf(AppSettings(volumeNormalization = false)) }
      MindMusicTheme(themeMode = ThemeMode.OBSIDIAN_BLACK) {
        SettingsScreen(
          settings = settings,
          connectedDevices = emptyList(),
          excludedFolders = emptyList(),
          hasAudioPermission = true,
          onThemeModeChange = {},
          onAnimationIntensityChange = {},
          onVisualModeChange = {},
          onVisualizerModeChange = {},
          onArtworkStyleChange = {},
          onResumePlaybackChange = {},
          onDefaultShuffleChange = {},
          onGaplessChange = {},
          onCrossfadeChange = {},
          onNormalizationChange = { enabled ->
            normalized = enabled
            settings = settings.copy(volumeNormalization = enabled)
          },
          onYouTubeRegionChange = {},
          onPreferredLanguageChange = {},
          onSaveSearchHistoryChange = {},
          onAutoplayRelatedChange = {},
          onBackendUrlChange = {},
          onScanLibrary = {},
          onPickSafFolder = {},
          onAddExcludedFolder = {},
          onRemoveExcludedFolder = {},
          onOpenEqualizer = {},
          onRefreshAudioDevices = {},
          onClearSearchHistory = {},
          onClearPlaybackHistory = {},
          onExportPlaylists = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("settings_volume_normalization_toggle"))
    composeTestRule.onNodeWithText("Volume normalization").assertIsDisplayed()
    composeTestRule.onNodeWithText("Balances loudness across tracks (vs original level)").assertIsDisplayed()

    composeTestRule.onNodeWithTag("settings_volume_normalization_toggle").performClick()
    composeTestRule.waitForIdle()

    assertTrue(normalized)
    composeTestRule.onNodeWithText("Active · -14 dBFS RMS target (vs original level)").assertIsDisplayed()
  }

  @Test
  fun `LibraryScreen Favorites tab shows Pinned and Top rated sections and quick-pins tracks`() {
    val pinnedTrack =
      MusicTrack(
        id = "local:1",
        providerId = "local",
        providerContentId = "1",
        title = "Pinned Master",
        artist = "Mind Quartet",
        album = "Studio Gold",
        artworkUri = null,
        durationMs = 210_000L,
        sourceType = SourceType.LOCAL,
        isFavorite = true,
        isPinnedFavorite = true,
        playCount = 12,
      )
    val savedTrack =
      MusicTrack(
        id = "local:2",
        providerId = "local",
        providerContentId = "2",
        title = "Saved Melody",
        artist = "Analog Ensemble",
        album = "Warm Tape",
        artworkUri = null,
        durationMs = 195_000L,
        sourceType = SourceType.LOCAL,
        isFavorite = true,
        isPinnedFavorite = false,
        playCount = 5,
      )
    val topOnlyTrack =
      MusicTrack(
        id = "local:3",
        providerId = "local",
        providerContentId = "3",
        title = "Most Played Tape",
        artist = "Tape Studio",
        album = "Reels",
        artworkUri = null,
        durationMs = 240_000L,
        sourceType = SourceType.LOCAL,
        isFavorite = false,
        isPinnedFavorite = false,
        playCount = 18,
      )
    var lastPinnedTrackId: String? = null

    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.PORCELAIN_WHITE) {
        LibraryScreen(
          uiState = LibraryUiState(
            tracks = listOf(pinnedTrack, savedTrack, topOnlyTrack),
            favorites = listOf(pinnedTrack, savedTrack),
            pinnedFavorites = listOf(pinnedTrack),
            topRatedTracks = listOf(pinnedTrack, topOnlyTrack, savedTrack),
            hasAudioPermission = true,
          ),
          currentSortOrder = LibrarySortOrder.DATE_ADDED_DESC,
          currentTrackId = null,
          onRequestAudioPermission = {},
          onScanDeviceMusic = {},
          onPickSafFolder = {},
          onSortOrderChange = {},
          onPlayTrack = { _, _ -> },
          onShufflePlayAll = {},
          onPlayNext = {},
          onAddToQueue = {},
          onToggleFavorite = {},
          onAddToPlaylist = {},
          onTogglePinFavorite = { lastPinnedTrackId = it.id },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("library_screen").performScrollToNode(hasTestTag("lib_tab_FAVORITES"))
    composeTestRule.onNodeWithTag("lib_tab_FAVORITES").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("favorites_overview_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("library_screen").performScrollToNode(hasTestTag("favorites_pinned_section"))
    composeTestRule.onNodeWithTag("favorites_pinned_section").assertIsDisplayed()

    composeTestRule.onNodeWithTag("library_screen").performScrollToNode(hasTestTag("pin_btn_local:2"))
    composeTestRule.onNodeWithTag("pin_btn_local:2").performClick()
    assertEquals("local:2", lastPinnedTrackId)

    composeTestRule.onNodeWithTag("library_screen").performScrollToNode(hasTestTag("favorites_filter_TOP_RATED"))
    composeTestRule.onNodeWithTag("favorites_filter_TOP_RATED").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("library_screen").performScrollToNode(hasTestTag("favorites_top_rated_section"))
    composeTestRule.onNodeWithTag("favorites_top_rated_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("library_screen").performScrollToNode(hasText("Most Played Tape"))
    composeTestRule.onNodeWithText("Most Played Tape").assertIsDisplayed()
    composeTestRule.onNodeWithText("18 plays", substring = true).assertIsDisplayed()
  }

  @Test
  fun `FiveBandEqualizerAudioProcessor meters stereo left and right output levels accurately`() {
    val controller = AudioEffectsController()
    val processor = controller.audioProcessor
    val sampleRate = 48_000
    val format = AudioFormat(sampleRate, 2, C.ENCODING_PCM_16BIT)
    processor.configure(format)
    processor.flush()

    val frameCount = 512
    fun createStereoBuffer(leftAmp: Double, rightAmp: Double): ByteBuffer {
      val buf = ByteBuffer.allocateDirect(frameCount * 2 * 2).order(ByteOrder.LITTLE_ENDIAN)
      for (i in 0 until frameCount) {
        val phase = 2.0 * PI * 440.0 * i / sampleRate
        val lSample = (leftAmp * sin(phase) * 32767.0).toInt().toShort()
        val rSample = (rightAmp * sin(phase) * 32767.0).toInt().toShort()
        buf.putShort(lSample)
        buf.putShort(rSample)
      }
      buf.flip()
      return buf
    }

    // 1) Bypassed path: loud Left (0.75) vs quiet Right (0.08)
    controller.setEnabled(false)
    processor.queueInput(createStereoBuffer(leftAmp = 0.75, rightAmp = 0.08))
    val (lBypass, rBypass) = controller.getStereoOutputLevels()
    assertTrue("Expected left ($lBypass) > right ($rBypass)", lBypass > rBypass + 0.25f)

    // 2) Active DSP path with right channel balance (+0.8f attenuates left)
    controller.setEnabled(true)
    controller.setBalance(0.8f)
    processor.queueInput(createStereoBuffer(leftAmp = 0.60, rightAmp = 0.60))
    val (lBal, rBal) = controller.getStereoOutputLevels()
    assertTrue("Expected right ($rBal) > balanced-down left ($lBal)", rBal > lBal + 0.20f)

    // 3) Flush resets stereo VU levels to silence
    processor.flush()
    val (lReset, rReset) = controller.getStereoOutputLevels()
    assertEquals(0f, lReset, 0.001f)
    assertEquals(0f, rReset, 0.001f)
  }

  @Test
  fun `NowPlayingScreen Analog mode switches digital visualizer to dual stereo needle VU meters`() {
    val sampleTrack =
      MusicTrack(
        id = "local:970",
        providerId = "local",
        providerContentId = "970",
        title = "Analog Tape",
        artist = "Studio Unit",
        album = "VU Calibration",
        artworkUri = null,
        durationMs = 200_000L,
        sourceType = SourceType.LOCAL,
      )

    composeTestRule.setContent {
      var visMode by remember { mutableStateOf(VisualizerMode.SPECTRUM_BARS) }
      MindMusicTheme(themeMode = ThemeMode.OBSIDIAN_BLACK) {
        NowPlayingScreen(
          playbackState = PlaybackState(
            currentTrack = sampleTrack,
            queue = listOf(sampleTrack),
            currentQueueIndex = 0,
            isPlaying = true,
            leftChannelLevel = 0.82f,
            rightChannelLevel = 0.36f,
          ),
          settings = AppSettings(
            themeMode = ThemeMode.OBSIDIAN_BLACK,
            visualizerMode = visMode,
            showNowPlayingVisualizer = true,
          ),
          onBack = {},
          onOpenEqualizer = {},
          onToggleFavorite = {},
          onVisualModeChange = {},
          onVisualizerModeChange = { visMode = it },
          onTogglePlayPause = {},
          onPrevious = {},
          onNext = {},
          onSeekTo = {},
          onToggleShuffle = {},
          onCycleRepeat = {},
          onVolumeChange = {},
          onSkipToQueueIndex = {},
          onRemoveFromQueue = {},
          onClearQueue = {},
          onStartSleepTimer = { _, _ -> },
          onStopAfterTrack = {},
          onCancelSleepTimer = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("digital_visualizer_canvas").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("more_overflow_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cat_chip_AUDIO_EQ").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("vis_mode_ANALOG").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("three_dot_close_btn").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("digital_visualizer_canvas").assertDoesNotExist()
    composeTestRule.onNodeWithTag("analog_vu_meters").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("vu_meter_left").assertIsDisplayed()
    composeTestRule.onNodeWithTag("vu_meter_right").assertIsDisplayed()
    composeTestRule.onNodeWithText("Stereo analog VU").assertIsDisplayed()
    composeTestRule.onNodeWithText("L").assertIsDisplayed()
    composeTestRule.onNodeWithText("R").assertIsDisplayed()
  }

  @Test
  fun `LibraryScreen renders dynamic 2x2 album cover collage backdrop with subtle texture overlay`() {
    val albums =
      (1..4).map { idx ->
        val t =
          MusicTrack(
            id = "local:$idx",
            providerId = "local",
            providerContentId = "$idx",
            title = "Track $idx",
            artist = "Artist $idx",
            album = "Album $idx",
            artworkUri = "content://media/external/audio/albumart/$idx",
            durationMs = 180_000L,
            sourceType = SourceType.LOCAL,
          )
        AlbumGroup(
          name = "Album $idx",
          artist = "Artist $idx",
          artworkUri = t.artworkUri,
          tracks = listOf(t),
        )
      }

    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.OBSIDIAN_BLACK) {
        LibraryScreen(
          uiState = LibraryUiState(
            tracks = albums.flatMap { it.tracks },
            albums = albums,
            hasAudioPermission = true,
          ),
          currentSortOrder = LibrarySortOrder.DATE_ADDED_DESC,
          currentTrackId = null,
          onRequestAudioPermission = {},
          onScanDeviceMusic = {},
          onPickSafFolder = {},
          onSortOrderChange = {},
          onPlayTrack = { _, _ -> },
          onShufflePlayAll = {},
          onPlayNext = {},
          onAddToQueue = {},
          onToggleFavorite = {},
          onAddToPlaylist = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("library_collage_background").assertIsDisplayed()
    composeTestRule.onNodeWithTag("library_collage_tile_0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("library_collage_tile_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("library_collage_tile_2").assertIsDisplayed()
    composeTestRule.onNodeWithTag("library_collage_tile_3").assertIsDisplayed()
    composeTestRule.onNodeWithTag("library_collage_texture_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("library_screen").assertIsDisplayed()
  }

  @Test
  fun `HiFiAudioFocusManager gracefully ducks ExoPlayer on transient duck focus and restores on gain`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val focusManager = HiFiAudioFocusManager(context = context, rampStepDelayMs = 0L)
    val player =
      ExoPlayer.Builder(context)
        .setAudioAttributes(focusManager.media3AudioAttributes, /* handleAudioFocus = */ false)
        .setLooper(Looper.getMainLooper())
        .build()

    try {
      assertEquals(C.USAGE_MEDIA, focusManager.media3AudioAttributes.usage)
      assertEquals(C.AUDIO_CONTENT_TYPE_MUSIC, focusManager.media3AudioAttributes.contentType)

      focusManager.attachPlayer(player)
      player.playWhenReady = true
      assertEquals(1.0f, player.volume, 0.01f)

      // 1) Navigation / voice prompt requests transient ducking
      focusManager.handleAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
      assertEquals(AudioFocusStatus.DUCKED, focusManager.focusStatus.value)
      assertEquals(HiFiAudioFocusManager.DUCK_VOLUME_MULTIPLIER, player.volume, 0.01f)
      assertTrue(player.playWhenReady)
      assertEquals(0.20f, focusManager.computeEffectiveVolume(0.8f), 0.01f)

      // 2) Focus regained smoothly restores full Hi-Fi level
      focusManager.handleAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
      assertEquals(AudioFocusStatus.FOCUSED, focusManager.focusStatus.value)
      assertEquals(1.0f, player.volume, 0.01f)

      // 3) Transient focus loss pauses and auto-resumes on gain
      focusManager.handleAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
      assertEquals(AudioFocusStatus.PAUSED_TRANSIENT, focusManager.focusStatus.value)
      assertFalse(player.playWhenReady)

      focusManager.handleAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
      assertEquals(AudioFocusStatus.FOCUSED, focusManager.focusStatus.value)
      assertTrue(player.playWhenReady)
      assertEquals(1.0f, player.volume, 0.01f)

      // 4) Permanent focus loss pauses and does not auto-resume on subsequent focus gain
      focusManager.handleAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
      assertEquals(AudioFocusStatus.LOST, focusManager.focusStatus.value)
      assertFalse(player.playWhenReady)
    } finally {
      focusManager.detachPlayer()
      player.release()
    }
  }

  @Test
  fun `NowPlayingScreen renders dynamic blurred album art backdrop with soft translucent overlay and duck badge`() {
    val sampleTrack =
      MusicTrack(
        id = "local:990",
        providerId = "local",
        providerContentId = "990",
        title = "Glass Studio",
        artist = "Mind Ensemble",
        album = "Soft Veil",
        artworkUri = "content://media/external/audio/albumart/990",
        durationMs = 220_000L,
        sourceType = SourceType.LOCAL,
      )

    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.OBSIDIAN_BLACK) {
        NowPlayingScreen(
          playbackState = PlaybackState(
            currentTrack = sampleTrack,
            queue = listOf(sampleTrack),
            currentQueueIndex = 0,
            isPlaying = true,
            audioFocusStatus = AudioFocusStatus.DUCKED,
          ),
          settings = AppSettings(themeMode = ThemeMode.OBSIDIAN_BLACK),
          onBack = {},
          onOpenEqualizer = {},
          onToggleFavorite = {},
          onVisualModeChange = {},
          onVisualizerModeChange = {},
          onTogglePlayPause = {},
          onPrevious = {},
          onNext = {},
          onSeekTo = {},
          onToggleShuffle = {},
          onCycleRepeat = {},
          onVolumeChange = {},
          onSkipToQueueIndex = {},
          onRemoveFromQueue = {},
          onClearQueue = {},
          onStartSleepTimer = { _, _ -> },
          onStopAfterTrack = {},
          onCancelSleepTimer = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("now_playing_blurred_background").assertIsDisplayed()
    composeTestRule.onNodeWithTag("now_playing_blurred_art").assertIsDisplayed()
    composeTestRule.onNodeWithTag("now_playing_translucent_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("audio_focus_status_badge").assertIsDisplayed()
    composeTestRule.onNodeWithText("Audio focus: Ducked (-12 dB)").assertIsDisplayed()
  }

  @Test
  fun `NowPlayingScreen keeps minimal flagship layout and ThreeDotCustomizationSheet supports search, presets, and live preview`() {
    val sampleTrack =
      MusicTrack(
        id = "local:995",
        providerId = "local",
        providerContentId = "995",
        title = "Glass Studio",
        artist = "Mind Ensemble",
        album = "Minimal Edition",
        artworkUri = null,
        durationMs = 215_000L,
        sourceType = SourceType.LOCAL,
      )
    var committedSettings = AppSettings()

    composeTestRule.setContent {
      var saved by remember { mutableStateOf(AppSettings()) }
      var preview by remember { mutableStateOf<AppSettings?>(null) }
      val effective = preview ?: saved
      var showMenu by remember { mutableStateOf(false) }

      val actions =
        CustomizationActions(
          onUpdateSettings = { transform ->
            if (preview != null) {
              preview = transform(preview!!)
            } else {
              saved = transform(saved)
              committedSettings = saved
            }
          },
          onApplyVisualPreset = { preset ->
            val next = effective.applyVisualPreset(preset)
            if (preview != null) {
              preview = next
            } else {
              saved = next
              committedSettings = saved
            }
          },
          onApplyTimeWarpPreset = { preset ->
            val next = effective.applyTimeWarpPreset(preset)
            if (preview != null) {
              preview = next
            } else {
              saved = next
              committedSettings = saved
            }
          },
          onResetAppearance = {},
          onResetMasterGrid = {},
          onResetTimeWarp = {},
          onRestoreAllDefaults = {
            preview = null
            saved = AppSettings()
            committedSettings = saved
          },
          onStartPreview = { preview = saved },
          onApplyPreview = {
            preview?.let {
              saved = it
              committedSettings = it
            }
            preview = null
          },
          onDiscardPreview = { preview = null },
          onDismissMenu = { showMenu = false },
        )

      MindMusicTheme(themeMode = effective.themeMode, visualSettings = effective) {
        NowPlayingScreen(
          playbackState = PlaybackState(
            currentTrack = sampleTrack,
            queue = listOf(sampleTrack),
            currentQueueIndex = 0,
            isPlaying = false,
            positionMs = 45_000L,
            durationMs = 215_000L,
          ),
          settings = effective,
          onBack = {},
          onOpenEqualizer = {},
          onToggleFavorite = {},
          onVisualModeChange = {},
          onVisualizerModeChange = {},
          onTogglePlayPause = {},
          onPrevious = {},
          onNext = {},
          onSeekTo = {},
          onToggleShuffle = {},
          onCycleRepeat = {},
          onSkipToQueueIndex = {},
          onRemoveFromQueue = {},
          onClearQueue = {},
          onStartSleepTimer = { _, _ -> },
          onStopAfterTrack = {},
          onCancelSleepTimer = {},
          onOpenThreeDotMenu = { showMenu = true },
          customizationActions = actions,
          isPreviewActive = preview != null,
        )

        ThreeDotCustomizationSheet(
          visible = showMenu,
          settings = effective,
          playbackState = PlaybackState(currentTrack = sampleTrack, queue = listOf(sampleTrack)),
          equalizerState = EqualizerState(),
          connectedDevices = emptyList(),
          excludedFolders = emptyList(),
          hasAudioPermission = true,
          isPreviewActive = preview != null,
          actions = actions,
          onDismiss = { showMenu = false },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("now_playing_artwork").assertIsDisplayed()
    composeTestRule.onNodeWithTag("playback_scrubber").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("playback_elapsed_time").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("playback_total_time").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("now_playing_transport_cluster").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("shuffle_btn").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("previous_btn").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("play_pause_btn").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("next_btn").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("repeat_btn").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("more_overflow_btn").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("three_dot_menu_sheet").assertIsDisplayed()

    // Search filters down to Master Grid and activates safe Live Preview + Apply
    composeTestRule.onNodeWithTag("three_dot_search_input").performTextReplacement("grid")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("category_card_MASTER_GRID").assertIsDisplayed()
    composeTestRule.onNodeWithTag("master_grid_preview_btn").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("three_dot_preview_banner").assertIsDisplayed()

    // Apply Visual Preset during preview and commit via Apply
    composeTestRule.onNodeWithTag("three_dot_search_input").performTextReplacement("")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cat_chip_APPEARANCE").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("visual_preset_CINEMATIC").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("preview_apply_btn").performClick()
    composeTestRule.waitForIdle()
    assertEquals(VisualPreset.CINEMATIC, committedSettings.visualPreset)

    // Toggle Reduce Motion inside Time Warp
    composeTestRule.onNodeWithTag("cat_chip_TIME_WARP").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("time_warp_reduce_motion_switch").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue(committedSettings.reduceMotion)
  }

  @Test
  fun `LiquidGlassBottomNavigationBar maps Home Library Search Playlists and handles transitions`() {
    val tabs =
      listOf(
        LiquidGlassNavTab("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
        LiquidGlassNavTab("library", "Library", Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic, "nav_library"),
        LiquidGlassNavTab("search", "Search", Icons.Rounded.Search, Icons.Outlined.Search, "nav_search"),
        LiquidGlassNavTab("playlists", "Playlists", Icons.AutoMirrored.Rounded.PlaylistPlay, Icons.AutoMirrored.Rounded.PlaylistPlay, "nav_playlists"),
      )
    var selectedId by mutableStateOf("home")

    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.OBSIDIAN_BLACK) {
        LiquidGlassBottomNavigationBar(
          tabs = tabs,
          selectedTabId = selectedId,
          onSelectTab = { selectedId = it.id },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("liquid_glass_bottom_nav").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_home").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_library").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_search").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_playlists").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_search").performClick()
    composeTestRule.waitForIdle()
    assertEquals("search", selectedId)

    composeTestRule.onNodeWithTag("nav_playlists").performClick()
    composeTestRule.waitForIdle()
    assertEquals("playlists", selectedId)

    composeTestRule.onNodeWithTag("nav_library").performClick()
    composeTestRule.waitForIdle()
    assertEquals("library", selectedId)
  }

  @Test
  fun `Permanent Equalizer and one-click Theme Changer work on music sections and floating 3-dot groups spec sections`() {
    val themeManager = ThemeManager(initialThemeMode = ThemeMode.OBSIDIAN_BLACK)
    var eqOpenedCount = 0
    var showSheet by mutableStateOf(false)
    val track =
      MusicTrack(
        id = "local:901",
        providerId = "local",
        providerContentId = "901",
        title = "Obsidian Waves",
        artist = "Mind Studio",
        album = "Glass Sessions",
        artworkUri = null,
        durationMs = 195_000L,
        sourceType = SourceType.LOCAL,
      )

    composeTestRule.setContent {
      ThemeProvider(themeManager = themeManager) {
        NowPlayingScreen(
          playbackState = PlaybackState(
            currentTrack = track,
            queue = listOf(track),
            currentQueueIndex = 0,
            isPlaying = false,
            positionMs = 30_000L,
            durationMs = 195_000L,
          ),
          settings = AppSettings(themeMode = themeManager.themeMode.value),
          onBack = {},
          onOpenEqualizer = { eqOpenedCount++ },
          onToggleFavorite = {},
          onVisualModeChange = {},
          onVisualizerModeChange = {},
          onTogglePlayPause = {},
          onPrevious = {},
          onNext = {},
          onSeekTo = {},
          onToggleShuffle = {},
          onCycleRepeat = {},
          onSkipToQueueIndex = {},
          onRemoveFromQueue = {},
          onClearQueue = {},
          onStartSleepTimer = { _, _ -> },
          onStopAfterTrack = {},
          onCancelSleepTimer = {},
          onOpenThreeDotMenu = { showSheet = true },
          onToggleTheme = { themeManager.toggleTheme(false) },
        )

        ThreeDotCustomizationSheet(
          visible = showSheet,
          settings = AppSettings(themeMode = themeManager.themeMode.value),
          playbackState = PlaybackState(currentTrack = track, queue = listOf(track)),
          equalizerState = EqualizerState(),
          connectedDevices = emptyList(),
          excludedFolders = emptyList(),
          hasAudioPermission = true,
          isPreviewActive = false,
          actions =
            CustomizationActions(
              onUpdateSettings = {},
              onApplyVisualPreset = {},
              onApplyTimeWarpPreset = {},
              onResetAppearance = {},
              onResetMasterGrid = {},
              onResetTimeWarp = {},
              onRestoreAllDefaults = {},
            ),
          onDismiss = { showSheet = false },
        )
      }
    }

    composeTestRule.waitForIdle()
    // Permanent Equalizer & 1-Click Theme buttons are visible immediately in Now Playing top bar
    composeTestRule.onNodeWithTag("music_equalizer_btn").assertIsDisplayed().performClick()
    assertEquals(1, eqOpenedCount)

    assertEquals(ThemeMode.OBSIDIAN_BLACK, themeManager.themeMode.value)
    composeTestRule.onNodeWithTag("theme_toggle_btn").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertEquals(ThemeMode.PORCELAIN_WHITE, themeManager.themeMode.value)

    // Second click switches straight back
    composeTestRule.onNodeWithTag("theme_toggle_btn").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ThemeMode.OBSIDIAN_BLACK, themeManager.themeMode.value)

    // Floating glass 3-dot sheet groups Appearance, Master Grid, Time Warp, Playback, Audio
    composeTestRule.onNodeWithTag("more_overflow_btn").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("three_dot_menu_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cat_chip_APPEARANCE").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cat_chip_MASTER_GRID").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cat_chip_TIME_WARP").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cat_chip_PLAYBACK").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cat_chip_AUDIO_EQ").assertIsDisplayed()
  }

  @Test
  fun `RealTimeAudioAnalyzer and Media3 FiveBandEqualizerAudioProcessor capture spectrum waveform and beat events`() {
    val processor = FiveBandEqualizerAudioProcessor()
    val sampleRate = 48_000
    processor.configure(AudioFormat(sampleRate, 2, C.ENCODING_PCM_16BIT))
    processor.flush()

    // 1) Feed quiet baseline frames to seed adaptive average
    val frameCount = 1024
    fun buildToneBuffer(freqHz: Double, amplitude: Double): ByteBuffer {
      val buf = ByteBuffer.allocateDirect(frameCount * 2 * 2).order(ByteOrder.LITTLE_ENDIAN)
      for (i in 0 until frameCount) {
        val sample = (amplitude * sin(2.0 * PI * freqHz * i / sampleRate) * 32767.0).toInt().toShort()
        buf.putShort(sample)
        buf.putShort(sample)
      }
      buf.flip()
      return buf
    }

    repeat(4) {
      processor.queueInput(buildToneBuffer(80.0, 0.04))
    }

    // 2) Feed strong 80 Hz kick drum transient
    processor.queueInput(buildToneBuffer(80.0, 0.85))
    val telemetry = processor.getRealtimeTelemetry()
    assertTrue(telemetry.isFresh())
    assertEquals(RealTimeAudioAnalyzer.SPECTRUM_BINS, telemetry.spectrumBars.size)
    assertEquals(RealTimeAudioAnalyzer.WAVEFORM_POINTS, telemetry.waveformPoints.size)
    assertTrue("Expected measurable bass energy from 80 Hz kick, got ${telemetry.bassEnergy}", telemetry.bassEnergy > 0.15f)
    assertTrue("Expected beat impulse after transient, got ${telemetry.beatPulse}", telemetry.beatPulse > 0.2f)
    assertTrue("Expected non-zero PCM waveform capture", telemetry.waveformPoints.any { kotlin.math.abs(it) > 0.05f })
  }

  @Test
  fun `BeatHapticEngine triggers device vibration pulses with cooldown and cancels cleanly`() {
    val appContext = ApplicationProvider.getApplicationContext<Context>()
    val engine = BeatHapticEngine(appContext)
    val firedInitial = engine.triggerBeatPulse(beatIntensity = 0.85f, userScale = 0.80f, bassEnergy = 0.70f, nowMs = 1_000L)
    if (engine.hasHardwareVibrator()) {
      assertTrue(firedInitial)
      assertEquals(1L, engine.pulseCount)
      // Within 190ms cooldown should not double-pulse
      val suppressed = engine.triggerBeatPulse(beatIntensity = 0.90f, userScale = 0.80f, bassEnergy = 0.75f, nowMs = 1_100L)
      assertFalse(suppressed)
      assertEquals(1L, engine.pulseCount)
      // After cooldown, next beat fires
      val firedNext = engine.triggerBeatPulse(beatIntensity = 0.75f, userScale = 0.80f, bassEnergy = 0.65f, nowMs = 1_250L)
      assertTrue(firedNext)
      assertEquals(2L, engine.pulseCount)
    }
    engine.cancel()
  }

  @Test
  fun `NowPlayingScreen renders Canvas background visualizer layer and 3-dot Audio toggles beat haptics`() {
    val track =
      MusicTrack(
        id = "local:777",
        providerId = "local",
        providerContentId = "777",
        title = "Sub Bass Pulse",
        artist = "Mind Ensemble",
        album = "Haptic Sessions",
        artworkUri = null,
        durationMs = 210_000L,
        sourceType = SourceType.LOCAL,
      )
    var settingsState by mutableStateOf(
      AppSettings(
        themeMode = ThemeMode.OBSIDIAN_BLACK,
        backgroundVisualizerEnabled = true,
        beatHapticsEnabled = true,
      )
    )
    var showSheet by mutableStateOf(false)

    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.OBSIDIAN_BLACK) {
        NowPlayingScreen(
          playbackState =
            PlaybackState(
              currentTrack = track,
              queue = listOf(track),
              currentQueueIndex = 0,
              isPlaying = true,
              positionMs = 45_000L,
              durationMs = 210_000L,
              visualizerSamples = List(24) { idx -> if (idx < 5) 0.85f else 0.35f },
              waveformSamples = List(32) { idx -> kotlin.math.sin(idx * 0.4).toFloat() * 0.7f },
              isLiveFftVisualizer = true,
              beatPulse = 0.78f,
              bassEnergy = 0.72f,
              estimatedBpm = 124,
            ),
          settings = settingsState,
          onBack = {},
          onOpenEqualizer = {},
          onToggleFavorite = {},
          onVisualModeChange = {},
          onVisualizerModeChange = {},
          onTogglePlayPause = {},
          onPrevious = {},
          onNext = {},
          onSeekTo = {},
          onToggleShuffle = {},
          onCycleRepeat = {},
          onSkipToQueueIndex = {},
          onRemoveFromQueue = {},
          onClearQueue = {},
          onStartSleepTimer = { _, _ -> },
          onStopAfterTrack = {},
          onCancelSleepTimer = {},
          onOpenThreeDotMenu = { showSheet = true },
        )

        ThreeDotCustomizationSheet(
          visible = showSheet,
          settings = settingsState,
          playbackState = PlaybackState(currentTrack = track, queue = listOf(track), isPlaying = true, estimatedBpm = 124),
          equalizerState = EqualizerState(),
          connectedDevices = emptyList(),
          excludedFolders = emptyList(),
          hasAudioPermission = true,
          isPreviewActive = false,
          actions =
            CustomizationActions(
              onUpdateSettings = { transform -> settingsState = transform(settingsState) },
              onApplyVisualPreset = {},
              onApplyTimeWarpPreset = {},
              onResetAppearance = {},
              onResetMasterGrid = {},
              onResetTimeWarp = {},
              onRestoreAllDefaults = {},
            ),
          onDismiss = { showSheet = false },
        )
      }
    }

    composeTestRule.waitForIdle()
    // Canvas background audio visualizer layer is visible on NowPlayingScreen
    composeTestRule.onNodeWithTag("now_playing_canvas_visualizer_bg").assertIsDisplayed()

    // Open 3-dot sheet -> Audio section -> toggle Beat-synced haptics & Background visualizer
    composeTestRule.onNodeWithTag("more_overflow_btn").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("cat_chip_AUDIO_EQ").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("settings_beat_haptics_toggle").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertFalse(settingsState.beatHapticsEnabled)

    composeTestRule.onNodeWithTag("settings_bg_visualizer_toggle").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertFalse(settingsState.backgroundVisualizerEnabled)
    composeTestRule.onNodeWithTag("now_playing_canvas_visualizer_bg").assertDoesNotExist()
  }

  @Test
  fun `NowPlayingScreen horizontal swipe skips tracks and vertical swipe controls volume with skeuomorphic HUD`() {
    val track =
      MusicTrack(
        id = "local:888",
        providerId = "local",
        providerContentId = "888",
        title = "Glass Resonance",
        artist = "Mind Ensemble",
        album = "Tactile Studio",
        artworkUri = null,
        durationMs = 200_000L,
        sourceType = SourceType.LOCAL,
      )
    var nextCalls = 0
    var previousCalls = 0
    var currentVol by mutableStateOf(0.50f)

    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.OBSIDIAN_BLACK) {
        NowPlayingScreen(
          playbackState =
            PlaybackState(
              currentTrack = track,
              queue = listOf(track),
              currentQueueIndex = 0,
              isPlaying = true,
              positionMs = 20_000L,
              durationMs = 200_000L,
              volumeFraction = currentVol,
            ),
          settings = AppSettings(themeMode = ThemeMode.OBSIDIAN_BLACK),
          onBack = {},
          onOpenEqualizer = {},
          onToggleFavorite = {},
          onVisualModeChange = {},
          onVisualizerModeChange = {},
          onTogglePlayPause = {},
          onPrevious = { previousCalls++ },
          onNext = { nextCalls++ },
          onSeekTo = {},
          onVolumeChange = { currentVol = it },
          onToggleShuffle = {},
          onCycleRepeat = {},
          onSkipToQueueIndex = {},
          onRemoveFromQueue = {},
          onClearQueue = {},
          onStartSleepTimer = { _, _ -> },
          onStopAfterTrack = {},
          onCancelSleepTimer = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    val gestureSurface = composeTestRule.onNodeWithTag("now_playing_gesture_surface")

    // Horizontal swipe left skips to next track
    gestureSurface.performTouchInput { swipeLeft() }
    composeTestRule.waitForIdle()
    assertEquals(1, nextCalls)
    assertEquals(0, previousCalls)

    // Horizontal swipe right skips to previous track
    gestureSurface.performTouchInput { swipeRight() }
    composeTestRule.waitForIdle()
    assertEquals(1, previousCalls)

    // Vertical swipe up increases volume and surfaces the skeuomorphic volume HUD
    gestureSurface.performTouchInput { swipeUp() }
    composeTestRule.waitForIdle()
    assertTrue("Expected volume to increase above 0.50, was $currentVol", currentVol > 0.65f)
    composeTestRule.onNodeWithTag("player_vertical_volume_hud").assertIsDisplayed()

    // Vertical swipe down decreases volume
    val peakVol = currentVol
    gestureSurface.performTouchInput { swipeDown() }
    composeTestRule.waitForIdle()
    assertTrue("Expected volume to decrease below $peakVol, was $currentVol", currentVol < peakVol - 0.15f)
  }

  @Test
  fun `extractAlbumGlassPalette computes dominant vibrant and secondary colors from album artwork bitmap`() {
    // Crimson + warm amber split album cover bitmap
    val bitmap = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
    for (y in 0 until 40) {
      for (x in 0 until 40) {
        val px = if (y < 28) AndroidColor.rgb(196, 36, 58) else AndroidColor.rgb(244, 176, 48)
        bitmap.setPixel(x, y, px)
      }
    }

    val darkPalette = extractAlbumGlassPalette(bitmap, ObsidianPalette)
    assertTrue(darkPalette.isExtractedFromArt)
    val domArgb = darkPalette.dominant.toArgb()
    val domR = AndroidColor.red(domArgb)
    val domB = AndroidColor.blue(domArgb)
    assertTrue("Expected red-dominant color from crimson cover, got R=$domR B=$domB", domR > domB + 40)

    val lightPalette = extractAlbumGlassPalette(bitmap, PorcelainPalette)
    assertTrue(lightPalette.isExtractedFromArt)
    assertTrue(darkPalette.muted != darkPalette.dominant)
  }

  @Test
  fun `NowPlayingScreen displays dynamic glass-morphism dominant-color backdrop layers`() {
    val customPalette =
      AlbumGlassPalette(
        dominant = androidx.compose.ui.graphics.Color(0xFFA62A3E),
        vibrant = androidx.compose.ui.graphics.Color(0xFFE58F32),
        muted = androidx.compose.ui.graphics.Color(0xFF4B2840),
        deepTint = androidx.compose.ui.graphics.Color(0xFF1F0E15),
        isExtractedFromArt = true,
      )

    composeTestRule.setContent {
      MindMusicTheme(themeMode = ThemeMode.OBSIDIAN_BLACK) {
        NowPlayingBlurredBackdrop(
          artworkUri = "https://example.com/crimson-cover.jpg",
          animationIntensity = com.example.domain.model.AnimationIntensity.FULL,
          albumPalette = customPalette,
          isPlaying = true,
          modifier = Modifier.width(320.dp).height(640.dp),
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("now_playing_blurred_background").assertIsDisplayed()
    composeTestRule.onNodeWithTag("now_playing_blurred_art").assertIsDisplayed()
    composeTestRule.onNodeWithTag("now_playing_dominant_color_glow").assertIsDisplayed()
    composeTestRule.onNodeWithTag("now_playing_translucent_overlay").assertIsDisplayed()
  }

  @Test
  fun `CredentialStatusProvider rejects OAuth Client IDs mistaken for YouTube API keys`() {
    assertTrue(
      com.example.core.security.CredentialStatusProvider.isOAuthClientIdValue(
        "1234567890-abcdefg.apps.googleusercontent.com"
      )
    )
    assertFalse(
      com.example.core.security.CredentialStatusProvider.isOAuthClientIdValue(
        "AIzaSyDemoPublicPlaceholderValue"
      )
    )
  }

  @Test
  fun `YouTubePlayerController isolates playback from Media3 and maps restricted errors`() {
    var localMediaPaused = 0
    val controller =
      com.example.feature.youtube.YouTubePlayerController(
        onYouTubePlaybackStarted = { localMediaPaused++ },
      )

    // Invalid ID immediately sets error state
    controller.cueVideo("bad_id")
    assertEquals(com.example.feature.youtube.EmbedPlayerState.ERROR, controller.uiState.value.embedState)

    // Valid 11-char ID cues player and pauses local Media3 when playback starts
    controller.cueVideo("dQw4w9WgXcQ")
    assertEquals(com.example.feature.youtube.EmbedPlayerState.LOADING, controller.uiState.value.embedState)
    controller.onPlayerReady()
    assertEquals(com.example.feature.youtube.EmbedPlayerState.PAUSED, controller.uiState.value.embedState)

    controller.onStateChange(1) // Playing
    assertEquals(com.example.feature.youtube.EmbedPlayerState.PLAYING, controller.uiState.value.embedState)
    assertEquals(1, localMediaPaused)

    controller.onPlayerError(150)
    assertEquals(com.example.feature.youtube.EmbedPlayerState.ERROR, controller.uiState.value.embedState)
    assertTrue(controller.uiState.value.errorDetail.orEmpty().contains("restricted", ignoreCase = true))
  }

  @Test
  fun `AudioEffectsController attaches session safely via Media3 AudioProcessor without native Visualizer`() {
    val controller = AudioEffectsController()
    controller.attachToAudioSession(42)
    assertTrue(controller.state.value.hardwareAttached)
    assertTrue(controller.state.value.statusMessage.contains("Session #42"))
    controller.release()
    assertFalse(controller.isLiveFft.value)
  }
}
