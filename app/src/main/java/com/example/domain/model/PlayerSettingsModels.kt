package com.example.domain.model

import java.util.Locale

enum class ThemeMode(val label: String) {
  SYSTEM("System default"),
  OBSIDIAN_BLACK("Obsidian black"),
  PORCELAIN_WHITE("Porcelain white"),
}

enum class AnimationIntensity(val label: String) {
  FULL("Full motion"),
  REDUCED("Reduced motion"),
  MINIMAL("Static"),
}

enum class PlayerVisualMode(val label: String) {
  ARTWORK("Cover art"),
  VINYL("Vinyl platter"),
  CASSETTE("Cassette deck"),
}

enum class VisualizerMode(val label: String) {
  SPECTRUM_BARS("Spectrum bars"),
  WAVEFORM("Oscilloscope wave"),
  CIRCULAR_SPECTRUM("Circular spectrum"),
  BASS_PULSE("Bass pulse"),
  SPATIAL_FIELD("Spatial field"),
  ANALOG("Analog VU"),
}

enum class ArtworkStyle(val label: String) {
  ROUNDED_HARDWARE("Liquid glass"),
  VINYL_SLEEVE("Vinyl sleeve"),
  MINIMAL_SQUARE("Crisp edge"),
}

enum class VisualPreset(val label: String) {
  MINIMAL("Minimal"),
  CINEMATIC("Cinematic"),
  STUDIO("Studio"),
  SOFT_GLASS("Soft Glass"),
  CLASSIC_HIFI("Classic Hi-Fi"),
}

enum class ButtonAppearance(val label: String) {
  LIQUID_GLASS("Liquid Glass"),
  TACTILE_HARDWARE("Tactile Hardware"),
  FLAT_MINIMAL("Flat Minimal"),
}

enum class AccentTone(val label: String) {
  DEFAULT_TEAL("Mind Teal"),
  ICE_SILVER("Ice Silver"),
  AMBER_STUDIO("Studio Amber"),
  SAGE_MIST("Sage Mist"),
}

enum class IconAppearance(val label: String) {
  ROUNDED("Rounded"),
  OUTLINED("Outlined"),
  FILLED("Filled"),
}

enum class ComponentAlignment(val label: String) {
  CENTERED("Centered"),
  BALANCED("Balanced"),
}

enum class NavigationPlacement(val label: String) {
  BOTTOM("Bottom bar"),
  COMPACT("Compact"),
}

enum class ScreenDensity(val label: String) {
  COZY("Spacious"),
  STANDARD("Standard"),
  COMPACT("Compact"),
}

enum class TimeWarpPreset(val label: String) {
  SMOOTH("Smooth"),
  BALANCED("Balanced"),
  PERFORMANCE("Performance"),
  DISABLED("Disabled"),
}

enum class LibrarySortOrder(val label: String) {
  DATE_ADDED_DESC("Date added"),
  TITLE_ASC("Name"),
  DURATION_DESC("Duration"),
  ARTIST_ASC("Artist"),
  ;

  companion object {
    val primaryMenuOptions: List<LibrarySortOrder> =
      listOf(DATE_ADDED_DESC, TITLE_ASC, DURATION_DESC)
  }
}

enum class RepeatMode(val label: String) {
  OFF("Off"),
  ALL("Repeat all"),
  ONE("Repeat one"),
}

val PLAYBACK_SPEED_PRESETS = listOf(0.5f, 1.0f, 1.5f, 2.0f)

fun formatPlaybackSpeed(speed: Float): String =
  String.format(Locale.US, "%.1fx", speed)

fun nextPlaybackSpeed(current: Float): Float {
  val currentIdx =
    PLAYBACK_SPEED_PRESETS.indices.minByOrNull { idx ->
      kotlin.math.abs(PLAYBACK_SPEED_PRESETS[idx] - current)
    } ?: 1
  return PLAYBACK_SPEED_PRESETS[(currentIdx + 1) % PLAYBACK_SPEED_PRESETS.size]
}

data class AppSettings(
  val themeMode: ThemeMode = ThemeMode.OBSIDIAN_BLACK,
  val animationIntensity: AnimationIntensity = AnimationIntensity.FULL,
  val playerVisualMode: PlayerVisualMode = PlayerVisualMode.ARTWORK,
  val visualizerMode: VisualizerMode = VisualizerMode.SPECTRUM_BARS,
  val artworkStyle: ArtworkStyle = ArtworkStyle.ROUNDED_HARDWARE,
  val resumePlayback: Boolean = true,
  val defaultShuffle: Boolean = false,
  val repeatMode: RepeatMode = RepeatMode.OFF,
  val gaplessPlayback: Boolean = true,
  val crossfadeMs: Int = 0,
  val volumeNormalization: Boolean = false,
  val youTubeRegion: String = "BD",
  val preferredLanguage: String = "en",
  val saveSearchHistory: Boolean = true,
  val autoplayYouTubeRelated: Boolean = false,
  val librarySortOrder: LibrarySortOrder = LibrarySortOrder.DATE_ADDED_DESC,
  val backendBaseUrl: String = "",
  val autoShuffleEnabled: Boolean = false,
  val waveformBarEnabled: Boolean = false,
  val fadeTransitionsEnabled: Boolean = true,
  val fadeDurationMs: Int = 400,

  // A. Appearance & Personalization
  val visualPreset: VisualPreset = VisualPreset.CINEMATIC,
  val glassIntensity: Float = 0.72f,
  val artworkBlurIntensity: Float = 0.70f,
  val surfaceTransparency: Float = 0.80f,
  val uiCornerRadiusDp: Int = 20,
  val buttonAppearance: ButtonAppearance = ButtonAppearance.LIQUID_GLASS,
  val accentTone: AccentTone = AccentTone.DEFAULT_TEAL,
  val iconAppearance: IconAppearance = IconAppearance.ROUNDED,
  val showNowPlayingVisualizer: Boolean = false,

  // B. Master Grid
  val screenSpacingDp: Int = 16,
  val horizontalMarginDp: Int = 20,
  val componentAlignment: ComponentAlignment = ComponentAlignment.CENTERED,
  val artworkSizeDp: Int = 220,
  val artworkCornerRadiusDp: Int = 24,
  val controlSpacingDp: Int = 20,
  val buttonDimensionScale: Float = 1.0f,
  val typographyScale: Float = 1.0f,
  val navigationPlacement: NavigationPlacement = NavigationPlacement.BOTTOM,
  val screenDensity: ScreenDensity = ScreenDensity.STANDARD,

  // C. Time Warp Frames (visual animation timing only)
  val timeWarpPreset: TimeWarpPreset = TimeWarpPreset.SMOOTH,
  val artworkAnimationEnabled: Boolean = true,
  val playbackTransitionMs: Int = 260,
  val visualizerFrameRateFps: Int = 30,
  val motionIntensity: Float = 0.75f,
  val animationSpeedScale: Float = 1.0f,
  val backgroundTransitionEnabled: Boolean = true,
  val motionBlurEnabled: Boolean = true,
  val reduceMotion: Boolean = false,

  // D & H. Playback & Privacy extras
  val duckOnAudioFocus: Boolean = true,
  val pauseOnHeadphoneDisconnect: Boolean = true,
  val diagnosticLogging: Boolean = false,
  val beatHapticsEnabled: Boolean = true,
  val beatHapticIntensity: Float = 0.72f,
  val backgroundVisualizerEnabled: Boolean = true,
) {
  fun applyVisualPreset(preset: VisualPreset): AppSettings =
    when (preset) {
      VisualPreset.MINIMAL ->
        copy(
          visualPreset = preset,
          glassIntensity = 0.35f,
          artworkBlurIntensity = 0.30f,
          surfaceTransparency = 0.90f,
          uiCornerRadiusDp = 16,
          buttonAppearance = ButtonAppearance.FLAT_MINIMAL,
          playerVisualMode = PlayerVisualMode.ARTWORK,
          showNowPlayingVisualizer = false,
        )
      VisualPreset.CINEMATIC ->
        copy(
          visualPreset = preset,
          glassIntensity = 0.72f,
          artworkBlurIntensity = 0.75f,
          surfaceTransparency = 0.78f,
          uiCornerRadiusDp = 24,
          buttonAppearance = ButtonAppearance.LIQUID_GLASS,
          playerVisualMode = PlayerVisualMode.ARTWORK,
          showNowPlayingVisualizer = false,
        )
      VisualPreset.STUDIO ->
        copy(
          visualPreset = preset,
          glassIntensity = 0.55f,
          artworkBlurIntensity = 0.50f,
          surfaceTransparency = 0.86f,
          uiCornerRadiusDp = 16,
          buttonAppearance = ButtonAppearance.TACTILE_HARDWARE,
          visualizerMode = VisualizerMode.ANALOG,
          showNowPlayingVisualizer = true,
        )
      VisualPreset.SOFT_GLASS ->
        copy(
          visualPreset = preset,
          glassIntensity = 0.90f,
          artworkBlurIntensity = 0.88f,
          surfaceTransparency = 0.68f,
          uiCornerRadiusDp = 26,
          buttonAppearance = ButtonAppearance.LIQUID_GLASS,
          playerVisualMode = PlayerVisualMode.ARTWORK,
          showNowPlayingVisualizer = false,
        )
      VisualPreset.CLASSIC_HIFI ->
        copy(
          visualPreset = preset,
          glassIntensity = 0.45f,
          artworkBlurIntensity = 0.45f,
          surfaceTransparency = 0.88f,
          uiCornerRadiusDp = 14,
          buttonAppearance = ButtonAppearance.TACTILE_HARDWARE,
          playerVisualMode = PlayerVisualMode.VINYL,
          visualizerMode = VisualizerMode.ANALOG,
        )
    }

  fun applyTimeWarpPreset(preset: TimeWarpPreset): AppSettings =
    when (preset) {
      TimeWarpPreset.SMOOTH ->
        copy(
          timeWarpPreset = preset,
          animationIntensity = AnimationIntensity.FULL,
          artworkAnimationEnabled = true,
          playbackTransitionMs = 280,
          visualizerFrameRateFps = 60,
          motionIntensity = 0.85f,
          animationSpeedScale = 1.0f,
          backgroundTransitionEnabled = true,
          motionBlurEnabled = true,
          reduceMotion = false,
        )
      TimeWarpPreset.BALANCED ->
        copy(
          timeWarpPreset = preset,
          animationIntensity = AnimationIntensity.FULL,
          artworkAnimationEnabled = true,
          playbackTransitionMs = 220,
          visualizerFrameRateFps = 30,
          motionIntensity = 0.65f,
          animationSpeedScale = 1.0f,
          backgroundTransitionEnabled = true,
          motionBlurEnabled = true,
          reduceMotion = false,
        )
      TimeWarpPreset.PERFORMANCE ->
        copy(
          timeWarpPreset = preset,
          animationIntensity = AnimationIntensity.REDUCED,
          artworkAnimationEnabled = true,
          playbackTransitionMs = 140,
          visualizerFrameRateFps = 15,
          motionIntensity = 0.40f,
          animationSpeedScale = 0.85f,
          backgroundTransitionEnabled = true,
          motionBlurEnabled = false,
          reduceMotion = false,
        )
      TimeWarpPreset.DISABLED ->
        copy(
          timeWarpPreset = preset,
          animationIntensity = AnimationIntensity.MINIMAL,
          artworkAnimationEnabled = false,
          playbackTransitionMs = 0,
          visualizerFrameRateFps = 15,
          motionIntensity = 0f,
          animationSpeedScale = 0.5f,
          backgroundTransitionEnabled = false,
          motionBlurEnabled = false,
          reduceMotion = true,
        )
    }

  fun resetMasterGrid(): AppSettings =
    copy(
      screenSpacingDp = 16,
      horizontalMarginDp = 20,
      componentAlignment = ComponentAlignment.CENTERED,
      artworkSizeDp = 220,
      artworkCornerRadiusDp = 24,
      controlSpacingDp = 20,
      buttonDimensionScale = 1.0f,
      typographyScale = 1.0f,
      navigationPlacement = NavigationPlacement.BOTTOM,
      screenDensity = ScreenDensity.STANDARD,
    )

  fun resetAppearance(): AppSettings =
    copy(
      themeMode = ThemeMode.OBSIDIAN_BLACK,
      visualPreset = VisualPreset.CINEMATIC,
      glassIntensity = 0.72f,
      artworkBlurIntensity = 0.70f,
      surfaceTransparency = 0.80f,
      uiCornerRadiusDp = 20,
      buttonAppearance = ButtonAppearance.LIQUID_GLASS,
      accentTone = AccentTone.DEFAULT_TEAL,
      iconAppearance = IconAppearance.ROUNDED,
      playerVisualMode = PlayerVisualMode.ARTWORK,
      visualizerMode = VisualizerMode.SPECTRUM_BARS,
      artworkStyle = ArtworkStyle.ROUNDED_HARDWARE,
      showNowPlayingVisualizer = false,
    )

  fun resetTimeWarpFrames(): AppSettings = applyTimeWarpPreset(TimeWarpPreset.SMOOTH)
}

data class AudioOutputDevice(
  val id: Int,
  val name: String,
  val typeLabel: String,
  val isBluetooth: Boolean,
  val isWired: Boolean,
)

data class EqualizerBandState(
  val index: Int,
  val centerFreqHz: Int,
  val levelMb: Int,
  val minLevelMb: Int,
  val maxLevelMb: Int,
) {
  val label: String
    get() =
      if (centerFreqHz >= 1000) {
        if (centerFreqHz % 1000 == 0) {
          "${centerFreqHz / 1000} kHz"
        } else {
          String.format(Locale.US, "%.1f kHz", centerFreqHz / 1000f)
        }
      } else {
        "$centerFreqHz Hz"
      }
}

data class EqualizerPreset(
  val id: Long = 0L,
  val name: String,
  val bandLevelsMb: List<Int>,
  val bassBoostStrength: Int = 0,
  val trebleBoostMb: Int = 0,
  val balance: Float = 0f,
  val isCustom: Boolean = false,
)

data class EqualizerState(
  val enabled: Boolean = false,
  val isSupportedByCurrentSource: Boolean = true,
  val hardwareAttached: Boolean = false,
  val activePresetName: String = "Flat",
  val bands: List<EqualizerBandState> = defaultEqualizerBands(),
  val bassStrength: Int = 0,
  val trebleMb: Int = 0,
  val balance: Float = 0f,
  val builtInPresets: List<EqualizerPreset> = defaultBuiltInPresets(),
  val customPresets: List<EqualizerPreset> = emptyList(),
  val statusMessage: String = "Ready for local audio session",
) {
  companion object {
    fun defaultEqualizerBands(): List<EqualizerBandState> =
      listOf(
        EqualizerBandState(0, 60, 0, -1500, 1500),
        EqualizerBandState(1, 230, 0, -1500, 1500),
        EqualizerBandState(2, 910, 0, -1500, 1500),
        EqualizerBandState(3, 3600, 0, -1500, 1500),
        EqualizerBandState(4, 14000, 0, -1500, 1500),
      )

    fun defaultBuiltInPresets(): List<EqualizerPreset> =
      listOf(
        EqualizerPreset(name = "Flat", bandLevelsMb = listOf(0, 0, 0, 0, 0), bassBoostStrength = 0, trebleBoostMb = 0),
        EqualizerPreset(name = "Bass boost", bandLevelsMb = listOf(750, 500, 100, 0, 100), bassBoostStrength = 650, trebleBoostMb = 0),
        EqualizerPreset(name = "Treble boost", bandLevelsMb = listOf(0, 0, 200, 600, 850), bassBoostStrength = 0, trebleBoostMb = 700),
        EqualizerPreset(name = "Vocal", bandLevelsMb = listOf(-250, 100, 650, 550, 150), bassBoostStrength = 100, trebleBoostMb = 200),
        EqualizerPreset(name = "Rock", bandLevelsMb = listOf(600, 300, -150, 450, 700), bassBoostStrength = 400, trebleBoostMb = 350),
        EqualizerPreset(name = "Pop", bandLevelsMb = listOf(-150, 350, 600, 300, -100), bassBoostStrength = 250, trebleBoostMb = 150),
        EqualizerPreset(name = "Classical", bandLevelsMb = listOf(450, 250, -100, 350, 550), bassBoostStrength = 150, trebleBoostMb = 300),
        EqualizerPreset(name = "Jazz", bandLevelsMb = listOf(400, 200, -150, 400, 500), bassBoostStrength = 200, trebleBoostMb = 250),
        EqualizerPreset(name = "Electronic", bandLevelsMb = listOf(800, 550, 0, 450, 750), bassBoostStrength = 700, trebleBoostMb = 450),
      )
  }
}

enum class AudioFocusStatus(val label: String) {
  NONE("Idle"),
  FOCUSED("Focused"),
  DUCKED("Ducked (-12 dB)"),
  PAUSED_TRANSIENT("Paused for focus"),
  LOST("Focus lost"),
}

data class SleepTimerState(
  val isActive: Boolean = false,
  val remainingSeconds: Long = 0L,
  val stopAfterCurrentTrack: Boolean = false,
  val fadeOutEnabled: Boolean = true,
)

data class PlaybackState(
  val currentTrack: MusicTrack? = null,
  val queue: List<MusicTrack> = emptyList(),
  val currentQueueIndex: Int = -1,
  val isPlaying: Boolean = false,
  val isBuffering: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val playbackSpeed: Float = 1.0f,
  val shuffleEnabled: Boolean = false,
  val autoShuffleEnabled: Boolean = false,
  val waveformBarEnabled: Boolean = false,
  val repeatMode: RepeatMode = RepeatMode.OFF,
  val volumeFraction: Float = 0.7f,
  val errorMessage: String? = null,
  val sleepTimer: SleepTimerState = SleepTimerState(),
  val visualizerSamples: List<Float> = List(24) { 0.08f },
  val waveformSamples: List<Float> = List(32) { 0f },
  val isLiveFftVisualizer: Boolean = false,
  val beatPulse: Float = 0f,
  val bassEnergy: Float = 0f,
  val estimatedBpm: Int = 0,
  val beatHapticsActive: Boolean = false,
  val leftChannelLevel: Float = 0f,
  val rightChannelLevel: Float = 0f,
  val audioFocusStatus: AudioFocusStatus = AudioFocusStatus.NONE,
  val activeOutputDevice: AudioOutputDevice? = null,
)
