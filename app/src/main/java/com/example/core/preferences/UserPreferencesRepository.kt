package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AccentTone
import com.example.domain.model.AnimationIntensity
import com.example.domain.model.AppSettings
import com.example.domain.model.ArtworkStyle
import com.example.domain.model.ButtonAppearance
import com.example.domain.model.ComponentAlignment
import com.example.domain.model.IconAppearance
import com.example.domain.model.LibrarySortOrder
import com.example.domain.model.NavigationPlacement
import com.example.domain.model.PlayerVisualMode
import com.example.domain.model.RepeatMode
import com.example.domain.model.ScreenDensity
import com.example.domain.model.ThemeMode
import com.example.domain.model.TimeWarpPreset
import com.example.domain.model.VisualPreset
import com.example.domain.model.VisualizerMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.mindDataStore: DataStore<Preferences> by preferencesDataStore(name = "mind_music_prefs")

data class StoredPlaybackSession(
  val lastTrackId: String?,
  val lastPositionMs: Long,
  val queueTrackIds: List<String>,
  val shuffleEnabled: Boolean,
  val repeatMode: RepeatMode,
)

data class StoredEqualizerPrefs(
  val enabled: Boolean,
  val presetName: String,
  val bandLevelsMb: List<Int>,
  val bassStrength: Int,
  val trebleMb: Int,
  val balance: Float,
)

class UserPreferencesRepository(private val dataStore: DataStore<Preferences>) {

  private object Keys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val ANIMATION_INTENSITY = stringPreferencesKey("animation_intensity")
    val PLAYER_VISUAL_MODE = stringPreferencesKey("player_visual_mode")
    val VISUALIZER_MODE = stringPreferencesKey("visualizer_mode")
    val ARTWORK_STYLE = stringPreferencesKey("artwork_style")
    val RESUME_PLAYBACK = booleanPreferencesKey("resume_playback")
    val DEFAULT_SHUFFLE = booleanPreferencesKey("default_shuffle")
    val REPEAT_MODE = stringPreferencesKey("repeat_mode")
    val GAPLESS_PLAYBACK = booleanPreferencesKey("gapless_playback")
    val CROSSFADE_MS = intPreferencesKey("crossfade_ms")
    val VOLUME_NORMALIZATION = booleanPreferencesKey("volume_normalization")
    val YOUTUBE_REGION = stringPreferencesKey("youtube_region")
    val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
    val SAVE_SEARCH_HISTORY = booleanPreferencesKey("save_search_history")
    val AUTOPLAY_YOUTUBE_RELATED = booleanPreferencesKey("autoplay_youtube_related")
    val LIBRARY_SORT_ORDER = stringPreferencesKey("library_sort_order")
    val BACKEND_BASE_URL = stringPreferencesKey("backend_base_url")
    val AUTO_SHUFFLE_ENABLED = booleanPreferencesKey("auto_shuffle_enabled")
    val WAVEFORM_BAR_ENABLED = booleanPreferencesKey("waveform_bar_enabled")
    val FADE_TRANSITIONS_ENABLED = booleanPreferencesKey("fade_transitions_enabled")
    val FADE_DURATION_MS = intPreferencesKey("fade_duration_ms")

    // Appearance & Personalization
    val VISUAL_PRESET = stringPreferencesKey("visual_preset")
    val GLASS_INTENSITY = floatPreferencesKey("glass_intensity")
    val ARTWORK_BLUR_INTENSITY = floatPreferencesKey("artwork_blur_intensity")
    val SURFACE_TRANSPARENCY = floatPreferencesKey("surface_transparency")
    val UI_CORNER_RADIUS_DP = intPreferencesKey("ui_corner_radius_dp")
    val BUTTON_APPEARANCE = stringPreferencesKey("button_appearance")
    val ACCENT_TONE = stringPreferencesKey("accent_tone")
    val ICON_APPEARANCE = stringPreferencesKey("icon_appearance")
    val SHOW_NOW_PLAYING_VISUALIZER = booleanPreferencesKey("show_now_playing_visualizer")

    // Master Grid
    val SCREEN_SPACING_DP = intPreferencesKey("screen_spacing_dp")
    val HORIZONTAL_MARGIN_DP = intPreferencesKey("horizontal_margin_dp")
    val COMPONENT_ALIGNMENT = stringPreferencesKey("component_alignment")
    val ARTWORK_SIZE_DP = intPreferencesKey("artwork_size_dp")
    val ARTWORK_CORNER_RADIUS_DP = intPreferencesKey("artwork_corner_radius_dp")
    val CONTROL_SPACING_DP = intPreferencesKey("control_spacing_dp")
    val BUTTON_DIMENSION_SCALE = floatPreferencesKey("button_dimension_scale")
    val TYPOGRAPHY_SCALE = floatPreferencesKey("typography_scale")
    val NAVIGATION_PLACEMENT = stringPreferencesKey("navigation_placement")
    val SCREEN_DENSITY = stringPreferencesKey("screen_density")

    // Time Warp Frames
    val TIME_WARP_PRESET = stringPreferencesKey("time_warp_preset")
    val ARTWORK_ANIMATION_ENABLED = booleanPreferencesKey("artwork_animation_enabled")
    val PLAYBACK_TRANSITION_MS = intPreferencesKey("playback_transition_ms")
    val VISUALIZER_FPS = intPreferencesKey("visualizer_fps")
    val MOTION_INTENSITY = floatPreferencesKey("motion_intensity")
    val ANIMATION_SPEED_SCALE = floatPreferencesKey("animation_speed_scale")
    val BACKGROUND_TRANSITION_ENABLED = booleanPreferencesKey("background_transition_enabled")
    val MOTION_BLUR_ENABLED = booleanPreferencesKey("motion_blur_enabled")
    val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")

    // Playback & Privacy extras
    val DUCK_ON_AUDIO_FOCUS = booleanPreferencesKey("duck_on_audio_focus")
    val PAUSE_ON_HEADPHONE_DISCONNECT = booleanPreferencesKey("pause_on_headphone_disconnect")
    val DIAGNOSTIC_LOGGING = booleanPreferencesKey("diagnostic_logging")
    val BEAT_HAPTICS_ENABLED = booleanPreferencesKey("beat_haptics_enabled")
    val BEAT_HAPTIC_INTENSITY = floatPreferencesKey("beat_haptic_intensity")
    val BACKGROUND_VISUALIZER_ENABLED = booleanPreferencesKey("background_visualizer_enabled")

    // Session
    val LAST_TRACK_ID = stringPreferencesKey("last_track_id")
    val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
    val QUEUE_TRACK_IDS = stringPreferencesKey("queue_track_ids")
    val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")

    // Equalizer
    val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
    val EQ_PRESET_NAME = stringPreferencesKey("eq_preset_name")
    val EQ_BANDS_CSV = stringPreferencesKey("eq_bands_csv")
    val EQ_BASS_STRENGTH = intPreferencesKey("eq_bass_strength")
    val EQ_TREBLE_MB = intPreferencesKey("eq_treble_mb")
    val EQ_BALANCE = floatPreferencesKey("eq_balance")
  }

  val settingsFlow: Flow<AppSettings> =
    dataStore.data.map { prefs -> mapPrefsToAppSettings(prefs) }

  private fun mapPrefsToAppSettings(prefs: Preferences): AppSettings =
    AppSettings(
      themeMode = parseEnum(prefs[Keys.THEME_MODE], ThemeMode.OBSIDIAN_BLACK),
      animationIntensity = parseEnum(prefs[Keys.ANIMATION_INTENSITY], AnimationIntensity.FULL),
      playerVisualMode = parseEnum(prefs[Keys.PLAYER_VISUAL_MODE], PlayerVisualMode.ARTWORK),
      visualizerMode = parseEnum(prefs[Keys.VISUALIZER_MODE], VisualizerMode.SPECTRUM_BARS),
      artworkStyle = parseEnum(prefs[Keys.ARTWORK_STYLE], ArtworkStyle.ROUNDED_HARDWARE),
      resumePlayback = prefs[Keys.RESUME_PLAYBACK] ?: true,
      defaultShuffle = prefs[Keys.DEFAULT_SHUFFLE] ?: false,
      repeatMode = parseEnum(prefs[Keys.REPEAT_MODE], RepeatMode.OFF),
      gaplessPlayback = prefs[Keys.GAPLESS_PLAYBACK] ?: true,
      crossfadeMs = prefs[Keys.CROSSFADE_MS] ?: 0,
      volumeNormalization = prefs[Keys.VOLUME_NORMALIZATION] ?: false,
      youTubeRegion = prefs[Keys.YOUTUBE_REGION] ?: "BD",
      preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE] ?: "en",
      saveSearchHistory = prefs[Keys.SAVE_SEARCH_HISTORY] ?: true,
      autoplayYouTubeRelated = prefs[Keys.AUTOPLAY_YOUTUBE_RELATED] ?: false,
      librarySortOrder = parseEnum(prefs[Keys.LIBRARY_SORT_ORDER], LibrarySortOrder.DATE_ADDED_DESC),
      backendBaseUrl = prefs[Keys.BACKEND_BASE_URL] ?: "",
      autoShuffleEnabled = prefs[Keys.AUTO_SHUFFLE_ENABLED] ?: false,
      waveformBarEnabled = prefs[Keys.WAVEFORM_BAR_ENABLED] ?: false,
      fadeTransitionsEnabled = prefs[Keys.FADE_TRANSITIONS_ENABLED] ?: true,
      fadeDurationMs = (prefs[Keys.FADE_DURATION_MS] ?: 400).coerceIn(0, 2000),
      visualPreset = parseEnum(prefs[Keys.VISUAL_PRESET], VisualPreset.CINEMATIC),
      glassIntensity = (prefs[Keys.GLASS_INTENSITY] ?: 0.72f).coerceIn(0.15f, 1.0f),
      artworkBlurIntensity = (prefs[Keys.ARTWORK_BLUR_INTENSITY] ?: 0.70f).coerceIn(0.0f, 1.0f),
      surfaceTransparency = (prefs[Keys.SURFACE_TRANSPARENCY] ?: 0.80f).coerceIn(0.45f, 0.96f),
      uiCornerRadiusDp = (prefs[Keys.UI_CORNER_RADIUS_DP] ?: 20).coerceIn(12, 28),
      buttonAppearance = parseEnum(prefs[Keys.BUTTON_APPEARANCE], ButtonAppearance.LIQUID_GLASS),
      accentTone = parseEnum(prefs[Keys.ACCENT_TONE], AccentTone.DEFAULT_TEAL),
      iconAppearance = parseEnum(prefs[Keys.ICON_APPEARANCE], IconAppearance.ROUNDED),
      showNowPlayingVisualizer = prefs[Keys.SHOW_NOW_PLAYING_VISUALIZER] ?: false,
      screenSpacingDp = (prefs[Keys.SCREEN_SPACING_DP] ?: 16).coerceIn(12, 24),
      horizontalMarginDp = (prefs[Keys.HORIZONTAL_MARGIN_DP] ?: 20).coerceIn(16, 28),
      componentAlignment = parseEnum(prefs[Keys.COMPONENT_ALIGNMENT], ComponentAlignment.CENTERED),
      artworkSizeDp = (prefs[Keys.ARTWORK_SIZE_DP] ?: 220).coerceIn(180, 260),
      artworkCornerRadiusDp = (prefs[Keys.ARTWORK_CORNER_RADIUS_DP] ?: 24).coerceIn(12, 28),
      controlSpacingDp = (prefs[Keys.CONTROL_SPACING_DP] ?: 20).coerceIn(12, 24),
      buttonDimensionScale = (prefs[Keys.BUTTON_DIMENSION_SCALE] ?: 1.0f).coerceIn(0.90f, 1.15f),
      typographyScale = (prefs[Keys.TYPOGRAPHY_SCALE] ?: 1.0f).coerceIn(0.90f, 1.15f),
      navigationPlacement = parseEnum(prefs[Keys.NAVIGATION_PLACEMENT], NavigationPlacement.BOTTOM),
      screenDensity = parseEnum(prefs[Keys.SCREEN_DENSITY], ScreenDensity.STANDARD),
      timeWarpPreset = parseEnum(prefs[Keys.TIME_WARP_PRESET], TimeWarpPreset.SMOOTH),
      artworkAnimationEnabled = prefs[Keys.ARTWORK_ANIMATION_ENABLED] ?: true,
      playbackTransitionMs = (prefs[Keys.PLAYBACK_TRANSITION_MS] ?: 260).coerceIn(0, 450),
      visualizerFrameRateFps = (prefs[Keys.VISUALIZER_FPS] ?: 30).coerceIn(15, 60),
      motionIntensity = (prefs[Keys.MOTION_INTENSITY] ?: 0.75f).coerceIn(0f, 1f),
      animationSpeedScale = (prefs[Keys.ANIMATION_SPEED_SCALE] ?: 1.0f).coerceIn(0.5f, 1.5f),
      backgroundTransitionEnabled = prefs[Keys.BACKGROUND_TRANSITION_ENABLED] ?: true,
      motionBlurEnabled = prefs[Keys.MOTION_BLUR_ENABLED] ?: true,
      reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
      duckOnAudioFocus = prefs[Keys.DUCK_ON_AUDIO_FOCUS] ?: true,
      pauseOnHeadphoneDisconnect = prefs[Keys.PAUSE_ON_HEADPHONE_DISCONNECT] ?: true,
      diagnosticLogging = prefs[Keys.DIAGNOSTIC_LOGGING] ?: false,
      beatHapticsEnabled = prefs[Keys.BEAT_HAPTICS_ENABLED] ?: true,
      beatHapticIntensity = (prefs[Keys.BEAT_HAPTIC_INTENSITY] ?: 0.72f).coerceIn(0.2f, 1.0f),
      backgroundVisualizerEnabled = prefs[Keys.BACKGROUND_VISUALIZER_ENABLED] ?: true,
    )

  val playbackSessionFlow: Flow<StoredPlaybackSession> =
    dataStore.data.map { prefs ->
      val rawQueue = prefs[Keys.QUEUE_TRACK_IDS].orEmpty()
      val ids = if (rawQueue.isBlank()) emptyList() else rawQueue.split("|").filter { it.isNotBlank() }
      StoredPlaybackSession(
        lastTrackId = prefs[Keys.LAST_TRACK_ID],
        lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
        queueTrackIds = ids,
        shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
        repeatMode = parseEnum(prefs[Keys.REPEAT_MODE], RepeatMode.OFF),
      )
    }

  val equalizerPrefsFlow: Flow<StoredEqualizerPrefs> =
    dataStore.data.map { prefs ->
      val bandsCsv = prefs[Keys.EQ_BANDS_CSV].orEmpty()
      val parsedBands =
        if (bandsCsv.isBlank()) {
          listOf(0, 0, 0, 0, 0)
        } else {
          bandsCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.ifEmpty { listOf(0, 0, 0, 0, 0) }
        }
      StoredEqualizerPrefs(
        enabled = prefs[Keys.EQ_ENABLED] ?: false,
        presetName = prefs[Keys.EQ_PRESET_NAME] ?: "Flat",
        bandLevelsMb = parsedBands,
        bassStrength = prefs[Keys.EQ_BASS_STRENGTH] ?: 0,
        trebleMb = prefs[Keys.EQ_TREBLE_MB] ?: 0,
        balance = prefs[Keys.EQ_BALANCE] ?: 0f,
      )
    }

  suspend fun applySettings(settings: AppSettings) {
    dataStore.edit { prefs ->
      prefs[Keys.THEME_MODE] = settings.themeMode.name
      prefs[Keys.ANIMATION_INTENSITY] = settings.animationIntensity.name
      prefs[Keys.PLAYER_VISUAL_MODE] = settings.playerVisualMode.name
      prefs[Keys.VISUALIZER_MODE] = settings.visualizerMode.name
      prefs[Keys.ARTWORK_STYLE] = settings.artworkStyle.name
      prefs[Keys.RESUME_PLAYBACK] = settings.resumePlayback
      prefs[Keys.DEFAULT_SHUFFLE] = settings.defaultShuffle
      prefs[Keys.REPEAT_MODE] = settings.repeatMode.name
      prefs[Keys.GAPLESS_PLAYBACK] = settings.gaplessPlayback
      prefs[Keys.CROSSFADE_MS] = settings.crossfadeMs.coerceIn(0, 12000)
      prefs[Keys.VOLUME_NORMALIZATION] = settings.volumeNormalization
      prefs[Keys.YOUTUBE_REGION] = settings.youTubeRegion.uppercase().take(2).ifBlank { "BD" }
      prefs[Keys.PREFERRED_LANGUAGE] = settings.preferredLanguage.lowercase().take(5).ifBlank { "en" }
      prefs[Keys.SAVE_SEARCH_HISTORY] = settings.saveSearchHistory
      prefs[Keys.AUTOPLAY_YOUTUBE_RELATED] = settings.autoplayYouTubeRelated
      prefs[Keys.LIBRARY_SORT_ORDER] = settings.librarySortOrder.name
      prefs[Keys.BACKEND_BASE_URL] = settings.backendBaseUrl.trim()
      prefs[Keys.AUTO_SHUFFLE_ENABLED] = settings.autoShuffleEnabled
      prefs[Keys.WAVEFORM_BAR_ENABLED] = settings.waveformBarEnabled
      prefs[Keys.FADE_TRANSITIONS_ENABLED] = settings.fadeTransitionsEnabled
      prefs[Keys.FADE_DURATION_MS] = settings.fadeDurationMs.coerceIn(0, 2000)

      prefs[Keys.VISUAL_PRESET] = settings.visualPreset.name
      prefs[Keys.GLASS_INTENSITY] = settings.glassIntensity.coerceIn(0.15f, 1.0f)
      prefs[Keys.ARTWORK_BLUR_INTENSITY] = settings.artworkBlurIntensity.coerceIn(0.0f, 1.0f)
      prefs[Keys.SURFACE_TRANSPARENCY] = settings.surfaceTransparency.coerceIn(0.45f, 0.96f)
      prefs[Keys.UI_CORNER_RADIUS_DP] = settings.uiCornerRadiusDp.coerceIn(12, 28)
      prefs[Keys.BUTTON_APPEARANCE] = settings.buttonAppearance.name
      prefs[Keys.ACCENT_TONE] = settings.accentTone.name
      prefs[Keys.ICON_APPEARANCE] = settings.iconAppearance.name
      prefs[Keys.SHOW_NOW_PLAYING_VISUALIZER] = settings.showNowPlayingVisualizer

      prefs[Keys.SCREEN_SPACING_DP] = settings.screenSpacingDp.coerceIn(12, 24)
      prefs[Keys.HORIZONTAL_MARGIN_DP] = settings.horizontalMarginDp.coerceIn(16, 28)
      prefs[Keys.COMPONENT_ALIGNMENT] = settings.componentAlignment.name
      prefs[Keys.ARTWORK_SIZE_DP] = settings.artworkSizeDp.coerceIn(180, 260)
      prefs[Keys.ARTWORK_CORNER_RADIUS_DP] = settings.artworkCornerRadiusDp.coerceIn(12, 28)
      prefs[Keys.CONTROL_SPACING_DP] = settings.controlSpacingDp.coerceIn(12, 24)
      prefs[Keys.BUTTON_DIMENSION_SCALE] = settings.buttonDimensionScale.coerceIn(0.90f, 1.15f)
      prefs[Keys.TYPOGRAPHY_SCALE] = settings.typographyScale.coerceIn(0.90f, 1.15f)
      prefs[Keys.NAVIGATION_PLACEMENT] = settings.navigationPlacement.name
      prefs[Keys.SCREEN_DENSITY] = settings.screenDensity.name

      prefs[Keys.TIME_WARP_PRESET] = settings.timeWarpPreset.name
      prefs[Keys.ARTWORK_ANIMATION_ENABLED] = settings.artworkAnimationEnabled
      prefs[Keys.PLAYBACK_TRANSITION_MS] = settings.playbackTransitionMs.coerceIn(0, 450)
      prefs[Keys.VISUALIZER_FPS] = settings.visualizerFrameRateFps.coerceIn(15, 60)
      prefs[Keys.MOTION_INTENSITY] = settings.motionIntensity.coerceIn(0f, 1f)
      prefs[Keys.ANIMATION_SPEED_SCALE] = settings.animationSpeedScale.coerceIn(0.5f, 1.5f)
      prefs[Keys.BACKGROUND_TRANSITION_ENABLED] = settings.backgroundTransitionEnabled
      prefs[Keys.MOTION_BLUR_ENABLED] = settings.motionBlurEnabled
      prefs[Keys.REDUCE_MOTION] = settings.reduceMotion

      prefs[Keys.DUCK_ON_AUDIO_FOCUS] = settings.duckOnAudioFocus
      prefs[Keys.PAUSE_ON_HEADPHONE_DISCONNECT] = settings.pauseOnHeadphoneDisconnect
      prefs[Keys.DIAGNOSTIC_LOGGING] = settings.diagnosticLogging
      prefs[Keys.BEAT_HAPTICS_ENABLED] = settings.beatHapticsEnabled
      prefs[Keys.BEAT_HAPTIC_INTENSITY] = settings.beatHapticIntensity.coerceIn(0.2f, 1.0f)
      prefs[Keys.BACKGROUND_VISUALIZER_ENABLED] = settings.backgroundVisualizerEnabled
    }
  }

  suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
    val current = mapPrefsToAppSettings(dataStore.data.first())
    applySettings(transform(current))
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    dataStore.edit { it[Keys.THEME_MODE] = mode.name }
  }

  suspend fun setAnimationIntensity(intensity: AnimationIntensity) {
    dataStore.edit { it[Keys.ANIMATION_INTENSITY] = intensity.name }
  }

  suspend fun setPlayerVisualMode(mode: PlayerVisualMode) {
    dataStore.edit { it[Keys.PLAYER_VISUAL_MODE] = mode.name }
  }

  suspend fun setVisualizerMode(mode: VisualizerMode) {
    dataStore.edit { it[Keys.VISUALIZER_MODE] = mode.name }
  }

  suspend fun setArtworkStyle(style: ArtworkStyle) {
    dataStore.edit { it[Keys.ARTWORK_STYLE] = style.name }
  }

  suspend fun setResumePlayback(enabled: Boolean) {
    dataStore.edit { it[Keys.RESUME_PLAYBACK] = enabled }
  }

  suspend fun setDefaultShuffle(enabled: Boolean) {
    dataStore.edit { it[Keys.DEFAULT_SHUFFLE] = enabled }
  }

  suspend fun setRepeatMode(mode: RepeatMode) {
    dataStore.edit { it[Keys.REPEAT_MODE] = mode.name }
  }

  suspend fun setGaplessPlayback(enabled: Boolean) {
    dataStore.edit { it[Keys.GAPLESS_PLAYBACK] = enabled }
  }

  suspend fun setCrossfadeMs(ms: Int) {
    dataStore.edit { it[Keys.CROSSFADE_MS] = ms.coerceIn(0, 12000) }
  }

  suspend fun setVolumeNormalization(enabled: Boolean) {
    dataStore.edit { it[Keys.VOLUME_NORMALIZATION] = enabled }
  }

  suspend fun setYouTubeRegion(region: String) {
    dataStore.edit { it[Keys.YOUTUBE_REGION] = region.uppercase().take(2).ifBlank { "BD" } }
  }

  suspend fun setPreferredLanguage(lang: String) {
    dataStore.edit { it[Keys.PREFERRED_LANGUAGE] = lang.lowercase().take(5).ifBlank { "en" } }
  }

  suspend fun setSaveSearchHistory(enabled: Boolean) {
    dataStore.edit { it[Keys.SAVE_SEARCH_HISTORY] = enabled }
  }

  suspend fun setAutoplayYouTubeRelated(enabled: Boolean) {
    dataStore.edit { it[Keys.AUTOPLAY_YOUTUBE_RELATED] = enabled }
  }

  suspend fun setLibrarySortOrder(order: LibrarySortOrder) {
    dataStore.edit { it[Keys.LIBRARY_SORT_ORDER] = order.name }
  }

  suspend fun setBackendBaseUrl(url: String) {
    dataStore.edit { it[Keys.BACKEND_BASE_URL] = url.trim() }
  }

  suspend fun setAutoShuffleEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.AUTO_SHUFFLE_ENABLED] = enabled }
  }

  suspend fun setWaveformBarEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.WAVEFORM_BAR_ENABLED] = enabled }
  }

  suspend fun setFadeTransitionsEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.FADE_TRANSITIONS_ENABLED] = enabled }
  }

  suspend fun setFadeDurationMs(ms: Int) {
    dataStore.edit { it[Keys.FADE_DURATION_MS] = ms.coerceIn(0, 2000) }
  }

  suspend fun savePlaybackSession(
    trackId: String?,
    positionMs: Long,
    queueIds: List<String>,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
  ) {
    dataStore.edit { prefs ->
      if (trackId != null) {
        prefs[Keys.LAST_TRACK_ID] = trackId
      } else {
        prefs.remove(Keys.LAST_TRACK_ID)
      }
      prefs[Keys.LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
      prefs[Keys.QUEUE_TRACK_IDS] = queueIds.joinToString("|")
      prefs[Keys.SHUFFLE_ENABLED] = shuffleEnabled
      prefs[Keys.REPEAT_MODE] = repeatMode.name
    }
  }

  suspend fun saveEqualizerPrefs(eq: StoredEqualizerPrefs) {
    dataStore.edit { prefs ->
      prefs[Keys.EQ_ENABLED] = eq.enabled
      prefs[Keys.EQ_PRESET_NAME] = eq.presetName
      prefs[Keys.EQ_BANDS_CSV] = eq.bandLevelsMb.joinToString(",")
      prefs[Keys.EQ_BASS_STRENGTH] = eq.bassStrength
      prefs[Keys.EQ_TREBLE_MB] = eq.trebleMb
      prefs[Keys.EQ_BALANCE] = eq.balance
    }
  }

  private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
    if (raw.isNullOrBlank()) return fallback
    return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
  }
}
