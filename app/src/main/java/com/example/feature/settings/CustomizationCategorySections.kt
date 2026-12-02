package com.example.feature.settings

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LiquidGlassSurface
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.SkeuoChipButton
import com.example.core.designsystem.SkeuoHorizontalSlider
import com.example.core.designsystem.SkeuoToggleSwitch
import com.example.domain.model.AccentTone
import com.example.domain.model.AppSettings
import com.example.domain.model.AudioOutputDevice
import com.example.domain.model.ButtonAppearance
import com.example.domain.model.ComponentAlignment
import com.example.domain.model.EqualizerState
import com.example.domain.model.IconAppearance
import com.example.domain.model.NavigationPlacement
import com.example.domain.model.PLAYBACK_SPEED_PRESETS
import com.example.domain.model.PlaybackState
import com.example.domain.model.PlayerVisualMode
import com.example.domain.model.RepeatMode
import com.example.domain.model.ScreenDensity
import com.example.domain.model.ThemeMode
import com.example.domain.model.TimeWarpPreset
import com.example.domain.model.VisualPreset
import com.example.domain.model.VisualizerMode
import com.example.domain.model.formatPlaybackSpeed
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class CustomizationCategory(
  val code: String,
  val title: String,
  val subtitle: String,
  val keywords: String,
) {
  APPEARANCE("A", "Appearance", "Theme, liquid glass, blur, presets & style", "theme obsidian porcelain glass blur preset accent corner button icon deck"),
  MASTER_GRID("B", "Master Grid", "Spacing, margins, artwork size & typography", "grid margin spacing artwork size radius typography scale density preview reset"),
  TIME_WARP("C", "Time Warp", "Motion timing, frame rate & reduce motion", "time warp animation frame fps motion blur reduce speed"),
  PLAYBACK("D", "Playback", "Speed, sleep timer, gapless, crossfade & focus", "speed sleep timer gapless crossfade fade shuffle repeat focus ducking headphone"),
  AUDIO_EQ("E", "Audio", "5-band EQ, volume normalization & meters", "equalizer eq preset normalization loudness analog vu waveform audio"),
  QUEUE_PLAYLIST("F", "Queue & Playlist", "Queue controls, save playlist & lyrics", "queue save playlist clear lyrics favorite"),
  AUDIO_OUTPUT("G", "Audio Output", "Connected headphones, Bluetooth & routing", "output speaker bluetooth wired device headphones sound settings"),
  PRIVACY("H", "Privacy & Security", "Permissions, cache, history & playlist export", "privacy permission cache clear history export library folder exclude"),
}

data class CustomizationActions(
  val onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
  val onApplyVisualPreset: (VisualPreset) -> Unit,
  val onApplyTimeWarpPreset: (TimeWarpPreset) -> Unit,
  val onResetAppearance: () -> Unit,
  val onResetMasterGrid: () -> Unit,
  val onResetTimeWarp: () -> Unit,
  val onRestoreAllDefaults: () -> Unit,
  val onStartPreview: () -> Unit = {},
  val onApplyPreview: () -> Unit = {},
  val onDiscardPreview: () -> Unit = {},
  val onPlaybackSpeedChange: (Float) -> Unit = {},
  val onToggleShuffle: () -> Unit = {},
  val onToggleAutoShuffle: () -> Unit = {},
  val onCycleRepeat: () -> Unit = {},
  val onToggleWaveformBar: () -> Unit = {},
  val onOpenSleepTimer: () -> Unit = {},
  val onOpenEqualizer: () -> Unit = {},
  val onOpenQueue: () -> Unit = {},
  val onSaveQueueAsPlaylist: (String) -> Unit = {},
  val onClearQueue: () -> Unit = {},
  val onOpenLyrics: () -> Unit = {},
  val onToggleCurrentFavorite: () -> Unit = {},
  val onRefreshAudioDevices: () -> Unit = {},
  val onScanLibrary: () -> Unit = {},
  val onPickSafFolder: () -> Unit = {},
  val onAddExcludedFolder: (String) -> Unit = {},
  val onRemoveExcludedFolder: (String) -> Unit = {},
  val onClearSearchHistory: () -> Unit = {},
  val onClearPlaybackHistory: () -> Unit = {},
  val onExportPlaylists: () -> Unit = {},
  val onDismissMenu: () -> Unit = {},
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSectionContent(
  settings: AppSettings,
  actions: CustomizationActions,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    SectionSubLabel("Theme")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      ThemeMode.entries.forEach { mode ->
        SkeuoChipButton(
          label =
            when (mode) {
              ThemeMode.SYSTEM -> "System"
              ThemeMode.OBSIDIAN_BLACK -> "Obsidian"
              ThemeMode.PORCELAIN_WHITE -> "Porcelain"
            },
          selected = settings.themeMode == mode,
          onClick = { actions.onUpdateSettings { it.copy(themeMode = mode) } },
          modifier = Modifier.weight(1f).testTag("theme_btn_${mode.name}"),
        )
      }
    }

    SectionSubLabel("Visual presets")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      VisualPreset.entries.forEach { preset ->
        SkeuoChipButton(
          label = preset.label,
          selected = settings.visualPreset == preset,
          onClick = { actions.onApplyVisualPreset(preset) },
          modifier = Modifier.testTag("visual_preset_${preset.name}"),
        )
      }
    }

    SliderSettingRow(
      label = "Liquid glass intensity",
      valueLabel = "${(settings.glassIntensity * 100).roundToInt()}%",
      value = settings.glassIntensity,
      valueRange = 0.15f..1.0f,
      onValueChange = { v -> actions.onUpdateSettings { it.copy(glassIntensity = v) } },
      testTag = "appearance_glass_slider",
    )

    SliderSettingRow(
      label = "Background blur intensity",
      valueLabel = "${(settings.artworkBlurIntensity * 100).roundToInt()}%",
      value = settings.artworkBlurIntensity,
      valueRange = 0.0f..1.0f,
      onValueChange = { v -> actions.onUpdateSettings { it.copy(artworkBlurIntensity = v) } },
      testTag = "appearance_blur_slider",
    )

    SliderSettingRow(
      label = "Surface transparency",
      valueLabel = "${(settings.surfaceTransparency * 100).roundToInt()}%",
      value = settings.surfaceTransparency,
      valueRange = 0.45f..0.96f,
      onValueChange = { v -> actions.onUpdateSettings { it.copy(surfaceTransparency = v) } },
      testTag = "appearance_transparency_slider",
    )

    SliderSettingRow(
      label = "Corner radius",
      valueLabel = "${settings.uiCornerRadiusDp} dp",
      value = settings.uiCornerRadiusDp.toFloat(),
      valueRange = 12f..28f,
      onValueChange = { v -> actions.onUpdateSettings { it.copy(uiCornerRadiusDp = v.roundToInt().coerceIn(12, 28)) } },
      testTag = "appearance_corner_slider",
    )

    SectionSubLabel("Button style")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      ButtonAppearance.entries.forEach { style ->
        SkeuoChipButton(
          label = style.label,
          selected = settings.buttonAppearance == style,
          onClick = { actions.onUpdateSettings { it.copy(buttonAppearance = style) } },
        )
      }
    }

    SectionSubLabel("Accent tone")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      AccentTone.entries.forEach { tone ->
        SkeuoChipButton(
          label = tone.label,
          selected = settings.accentTone == tone,
          onClick = { actions.onUpdateSettings { it.copy(accentTone = tone) } },
        )
      }
    }

    SectionSubLabel("Icon style")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      IconAppearance.entries.forEach { iconStyle ->
        SkeuoChipButton(
          label = iconStyle.label,
          selected = settings.iconAppearance == iconStyle,
          onClick = { actions.onUpdateSettings { it.copy(iconAppearance = iconStyle) } },
          modifier = Modifier.weight(1f),
        )
      }
    }

    SectionSubLabel("Now Playing deck")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      PlayerVisualMode.entries.forEach { mode ->
        SkeuoChipButton(
          label = mode.label.substringBefore(" "),
          selected = settings.playerVisualMode == mode,
          onClick = { actions.onUpdateSettings { it.copy(playerVisualMode = mode) } },
          modifier = Modifier.weight(1f).testTag("deck_mode_${mode.name}"),
        )
      }
    }

    SwitchSettingRow(
      label = "Show visualizer in Now Playing",
      subtitle = "Optional real-time meter overlay below controls",
      checked = settings.showNowPlayingVisualizer,
      onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(showNowPlayingVisualizer = checked) } },
      testTag = "appearance_show_visualizer_switch",
    )

    SkeuoChipButton(
      label = "Reset appearance",
      selected = false,
      leadingIcon = Icons.Rounded.RestartAlt,
      onClick = actions.onResetAppearance,
      modifier = Modifier.fillMaxWidth().testTag("reset_appearance_btn"),
    )
  }
}

@Composable
fun MasterGridSectionContent(
  settings: AppSettings,
  isPreviewActive: Boolean,
  actions: CustomizationActions,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      SkeuoChipButton(
        label = if (isPreviewActive) "Preview active" else "Preview changes",
        selected = isPreviewActive,
        onClick = {
          if (isPreviewActive) actions.onApplyPreview() else actions.onStartPreview()
        },
        modifier = Modifier.weight(1f).testTag("master_grid_preview_btn"),
      )
      if (isPreviewActive) {
        SkeuoChipButton(
          label = "Apply",
          selected = true,
          onClick = actions.onApplyPreview,
          modifier = Modifier.weight(1f).testTag("master_grid_apply_btn"),
        )
      }
    }

    SliderSettingRow(
      label = "Screen spacing",
      valueLabel = "${settings.screenSpacingDp} dp",
      value = settings.screenSpacingDp.toFloat(),
      valueRange = 12f..24f,
      onValueChange = { v -> actions.onUpdateSettings { it.copy(screenSpacingDp = v.roundToInt().coerceIn(12, 24)) } },
      testTag = "master_grid_spacing_slider",
    )

    SliderSettingRow(
      label = "Horizontal margins",
      valueLabel = "${settings.horizontalMarginDp} dp",
      value = settings.horizontalMarginDp.toFloat(),
      valueRange = 16f..28f,
      onValueChange = { v -> actions.onUpdateSettings { it.copy(horizontalMarginDp = v.roundToInt().coerceIn(16, 28)) } },
      testTag = "master_grid_margin_slider",
    )

    SliderSettingRow(
      label = "Album artwork size",
      valueLabel = "${settings.artworkSizeDp} dp",
      value = settings.artworkSizeDp.toFloat(),
      valueRange = 180f..260f,
      onValueChange = { v -> actions.onUpdateSettings { it.copy(artworkSizeDp = v.roundToInt().coerceIn(180, 260)) } },
      testTag = "master_grid_artwork_size_slider",
    )

    SliderSettingRow(
      label = "Artwork corner radius",
      valueLabel = "${settings.artworkCornerRadiusDp} dp",
      value = settings.artworkCornerRadiusDp.toFloat(),
      valueRange = 12f..28f,
      onValueChange = { v -> actions.onUpdateSettings { it.copy(artworkCornerRadiusDp = v.roundToInt().coerceIn(12, 28)) } },
      testTag = "master_grid_artwork_radius_slider",
    )

    SliderSettingRow(
      label = "Playback control spacing",
      valueLabel = "${settings.controlSpacingDp} dp",
      value = settings.controlSpacingDp.toFloat(),
      valueRange = 12f..24f,
      onValueChange = { v -> actions.onUpdateSettings { it.copy(controlSpacingDp = v.roundToInt().coerceIn(12, 24)) } },
    )

    SliderSettingRow(
      label = "Button dimension scale",
      valueLabel = String.format(Locale.US, "%.2fx", settings.buttonDimensionScale),
      value = settings.buttonDimensionScale,
      valueRange = 0.90f..1.15f,
      onValueChange = { v -> actions.onUpdateSettings { it.copy(buttonDimensionScale = v.coerceIn(0.90f, 1.15f)) } },
    )

    SliderSettingRow(
      label = "Typography scale",
      valueLabel = String.format(Locale.US, "%.2fx", settings.typographyScale),
      value = settings.typographyScale,
      valueRange = 0.90f..1.15f,
      onValueChange = { v -> actions.onUpdateSettings { it.copy(typographyScale = v.coerceIn(0.90f, 1.15f)) } },
      testTag = "master_grid_typography_slider",
    )

    SectionSubLabel("Component alignment")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      ComponentAlignment.entries.forEach { align ->
        SkeuoChipButton(
          label = align.label,
          selected = settings.componentAlignment == align,
          onClick = { actions.onUpdateSettings { it.copy(componentAlignment = align) } },
          modifier = Modifier.weight(1f),
        )
      }
    }

    SectionSubLabel("Navigation bar style")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      NavigationPlacement.entries.forEach { nav ->
        SkeuoChipButton(
          label = nav.label,
          selected = settings.navigationPlacement == nav,
          onClick = { actions.onUpdateSettings { it.copy(navigationPlacement = nav) } },
          modifier = Modifier.weight(1f),
        )
      }
    }

    SectionSubLabel("Main screen density")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      ScreenDensity.entries.forEach { density ->
        SkeuoChipButton(
          label = density.label,
          selected = settings.screenDensity == density,
          onClick = { actions.onUpdateSettings { it.copy(screenDensity = density) } },
          modifier = Modifier.weight(1f),
        )
      }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      SkeuoChipButton(
        label = "Reset layout",
        selected = false,
        onClick = actions.onResetMasterGrid,
        modifier = Modifier.weight(1f).testTag("reset_master_grid_btn"),
      )
      SkeuoChipButton(
        label = "Restore defaults",
        selected = false,
        onClick = actions.onRestoreAllDefaults,
        modifier = Modifier.weight(1f).testTag("restore_all_defaults_btn"),
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeWarpSectionContent(
  settings: AppSettings,
  actions: CustomizationActions,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    SectionSubLabel("Visual animation presets")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      TimeWarpPreset.entries.forEach { preset ->
        SkeuoChipButton(
          label = preset.label,
          selected = settings.timeWarpPreset == preset,
          onClick = { actions.onApplyTimeWarpPreset(preset) },
          modifier = Modifier.testTag("time_warp_preset_${preset.name}"),
        )
      }
    }

    SwitchSettingRow(
      label = "Reduce motion",
      subtitle = "Disables continuous motion & simplifies transitions",
      checked = settings.reduceMotion,
      onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(reduceMotion = checked) } },
      testTag = "time_warp_reduce_motion_switch",
    )

    SwitchSettingRow(
      label = "Artwork transition",
      checked = settings.artworkAnimationEnabled,
      onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(artworkAnimationEnabled = checked) } },
    )

    SwitchSettingRow(
      label = "Background crossfade",
      checked = settings.backgroundTransitionEnabled,
      onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(backgroundTransitionEnabled = checked) } },
    )

    SwitchSettingRow(
      label = "Motion blur",
      checked = settings.motionBlurEnabled,
      onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(motionBlurEnabled = checked) } },
    )

    SliderSettingRow(
      label = "Playback transition timing",
      valueLabel = "${settings.playbackTransitionMs} ms",
      value = settings.playbackTransitionMs.toFloat(),
      valueRange = 80f..450f,
      enabled = !settings.reduceMotion,
      onValueChange = { v -> actions.onUpdateSettings { it.copy(playbackTransitionMs = v.roundToInt().coerceIn(80, 450)) } },
    )

    SliderSettingRow(
      label = "Motion intensity",
      valueLabel = "${(settings.motionIntensity * 100).roundToInt()}%",
      value = settings.motionIntensity,
      valueRange = 0f..1f,
      enabled = !settings.reduceMotion,
      onValueChange = { v -> actions.onUpdateSettings { it.copy(motionIntensity = v.coerceIn(0f, 1f)) } },
    )

    SliderSettingRow(
      label = "Animation speed scale",
      valueLabel = String.format(Locale.US, "%.2fx", settings.animationSpeedScale),
      value = settings.animationSpeedScale,
      valueRange = 0.5f..1.5f,
      enabled = !settings.reduceMotion,
      onValueChange = { v -> actions.onUpdateSettings { it.copy(animationSpeedScale = v.coerceIn(0.5f, 1.5f)) } },
    )

    SectionSubLabel("Visualizer frame rate")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      listOf(15, 30, 60).forEach { fps ->
        SkeuoChipButton(
          label = "$fps fps",
          selected = settings.visualizerFrameRateFps == fps,
          onClick = { actions.onUpdateSettings { it.copy(visualizerFrameRateFps = fps) } },
          modifier = Modifier.weight(1f),
        )
      }
    }

    SkeuoChipButton(
      label = "Reset time warp frames",
      selected = false,
      leadingIcon = Icons.Rounded.RestartAlt,
      onClick = actions.onResetTimeWarp,
      modifier = Modifier.fillMaxWidth().testTag("reset_time_warp_btn"),
    )
  }
}

@Composable
fun PlaybackSettingsSectionContent(
  settings: AppSettings,
  playbackState: PlaybackState,
  actions: CustomizationActions,
) {
  val colors = LocalMindColors.current
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    SectionSubLabel("Playback speed (${formatPlaybackSpeed(playbackState.playbackSpeed)})")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      PLAYBACK_SPEED_PRESETS.forEach { preset ->
        val selected = abs(playbackState.playbackSpeed - preset) < 0.01f
        SkeuoChipButton(
          label = formatPlaybackSpeed(preset),
          selected = selected,
          onClick = { actions.onPlaybackSpeedChange(preset) },
          modifier = Modifier.weight(1f).testTag("menu_speed_${formatPlaybackSpeed(preset)}"),
        )
      }
    }

    val sleepSubtitle =
      when {
        !playbackState.sleepTimer.isActive -> "Off"
        playbackState.sleepTimer.stopAfterCurrentTrack -> "Stops after current track"
        else -> "${playbackState.sleepTimer.remainingSeconds / 60}m ${playbackState.sleepTimer.remainingSeconds % 60}s remaining"
      }
    ActionItemRow(
      title = "Sleep timer dial",
      subtitle = sleepSubtitle,
      icon = Icons.Rounded.Bedtime,
      onClick = actions.onOpenSleepTimer,
      testTag = "menu_sleep_timer_btn",
    )

    SwitchSettingRow(
      label = "Gapless playback",
      subtitle = "Seamless local track transitions",
      checked = settings.gaplessPlayback,
      onCheckedChange = { enabled ->
        actions.onUpdateSettings {
          it.copy(
            gaplessPlayback = enabled,
            crossfadeMs = if (enabled) 0 else it.crossfadeMs,
          )
        }
      },
      testTag = "settings_gapless_toggle",
    )

    SliderSettingRow(
      label = "Crossfade duration",
      valueLabel = "${settings.crossfadeMs / 1000} s",
      value = settings.crossfadeMs.toFloat(),
      valueRange = 0f..12000f,
      onValueChange = { rawMs ->
        val roundedMs = (rawMs / 1000f).roundToInt().coerceIn(0, 12) * 1000
        actions.onUpdateSettings {
          it.copy(
            crossfadeMs = roundedMs,
            gaplessPlayback = if (roundedMs > 0) false else it.gaplessPlayback,
          )
        }
      },
      testTag = "settings_crossfade_slider",
    )

    SwitchSettingRow(
      label = "Smooth fade-in & fade-out",
      checked = settings.fadeTransitionsEnabled,
      onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(fadeTransitionsEnabled = checked) } },
      testTag = "settings_fade_toggle",
    )

    SliderSettingRow(
      label = "Fade duration",
      valueLabel = String.format(Locale.US, "%.1f s", settings.fadeDurationMs / 1000f),
      value = settings.fadeDurationMs.toFloat(),
      valueRange = 0f..2000f,
      enabled = settings.fadeTransitionsEnabled,
      onValueChange = { rawMs ->
        val stepped = (rawMs / 100f).roundToInt().coerceIn(0, 20) * 100
        actions.onUpdateSettings { it.copy(fadeDurationMs = stepped) }
      },
      testTag = "settings_fade_duration_slider",
    )

    SwitchSettingRow(
      label = "Resume last session",
      checked = settings.resumePlayback,
      onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(resumePlayback = checked) } },
    )

    SwitchSettingRow(
      label = "Smart auto-shuffle",
      subtitle = "Prioritize less-played tracks automatically",
      checked = playbackState.autoShuffleEnabled,
      onCheckedChange = { actions.onToggleAutoShuffle() },
      testTag = "menu_auto_shuffle_toggle",
    )

    SwitchSettingRow(
      label = "Smooth audio focus ducking",
      subtitle = "Lower volume (-12 dB) during maps or voice prompts",
      checked = settings.duckOnAudioFocus,
      onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(duckOnAudioFocus = checked) } },
      testTag = "menu_duck_focus_toggle",
    )

    SwitchSettingRow(
      label = "Pause on headphone disconnect",
      subtitle = "Stops playback automatically when headphones unplug",
      checked = settings.pauseOnHeadphoneDisconnect,
      onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(pauseOnHeadphoneDisconnect = checked) } },
    )

    SectionSubLabel("Default repeat mode")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      RepeatMode.entries.forEach { mode ->
        SkeuoChipButton(
          label = mode.label,
          selected = playbackState.repeatMode == mode,
          onClick = {
            if (playbackState.repeatMode != mode) {
              actions.onCycleRepeat()
            }
          },
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioEqualizerSectionContent(
  settings: AppSettings,
  playbackState: PlaybackState,
  equalizerState: EqualizerState,
  actions: CustomizationActions,
) {
  val colors = LocalMindColors.current
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    ActionItemRow(
      title = "5-Band Graphic Equalizer",
      subtitle = if (equalizerState.enabled) "Active · ${equalizerState.activePresetName}" else "Bypassed · Flat",
      icon = Icons.Rounded.Equalizer,
      onClick = {
        actions.onDismissMenu()
        actions.onOpenEqualizer()
      },
      testTag = "menu_open_eq_btn",
    )

    SwitchSettingRow(
      label = "Volume normalization",
      subtitle =
        if (settings.volumeNormalization) {
          "Active · -14 dBFS RMS target (vs original level)"
        } else {
          "Balances loudness across tracks (vs original level)"
        },
      checked = settings.volumeNormalization,
      onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(volumeNormalization = checked) } },
      testTag = "settings_volume_normalization_toggle",
    )

    SwitchSettingRow(
      label = "Beat-synced haptics",
      subtitle =
        when {
          !settings.beatHapticsEnabled -> "Off · Vibration pulses muted"
          playbackState.estimatedBpm > 0 && playbackState.isPlaying ->
            "Active · ${playbackState.estimatedBpm} BPM · Vibration engine"
          else -> "Vibration engine pulses in rhythm with bass & beats"
        },
      checked = settings.beatHapticsEnabled,
      onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(beatHapticsEnabled = checked) } },
      testTag = "settings_beat_haptics_toggle",
    )

    SliderSettingRow(
      label = "Beat haptic intensity",
      valueLabel = "${(settings.beatHapticIntensity * 100).roundToInt()}%",
      value = settings.beatHapticIntensity,
      valueRange = 0.2f..1.0f,
      enabled = settings.beatHapticsEnabled,
      onValueChange = { v -> actions.onUpdateSettings { it.copy(beatHapticIntensity = v.coerceIn(0.2f, 1.0f)) } },
      testTag = "settings_beat_haptic_intensity_slider",
    )

    SwitchSettingRow(
      label = "Background audio visualizer",
      subtitle = "Live Media3 Canvas layer behind player screen",
      checked = settings.backgroundVisualizerEnabled,
      onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(backgroundVisualizerEnabled = checked) } },
      testTag = "settings_bg_visualizer_toggle",
    )

    SwitchSettingRow(
      label = "Compact waveform visualizer",
      checked = playbackState.waveformBarEnabled,
      onCheckedChange = { actions.onToggleWaveformBar() },
      testTag = "menu_waveform_toggle",
    )

    SectionSubLabel("Visualizer & Analog VU style")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      VisualizerMode.entries.forEach { vis ->
        SkeuoChipButton(
          label = vis.label,
          selected = settings.visualizerMode == vis,
          onClick = { actions.onUpdateSettings { it.copy(visualizerMode = vis, showNowPlayingVisualizer = true) } },
          modifier = Modifier.testTag("vis_mode_${vis.name}"),
        )
      }
    }

    Text(
      text =
        if (equalizerState.isSupportedByCurrentSource) {
          "DSP status: ${equalizerState.statusMessage}"
        } else {
          "Hardware EQ applies to local device audio sessions."
        },
      style = MaterialTheme.typography.bodySmall,
      color = colors.secondaryText,
    )
  }
}

@Composable
fun QueuePlaylistSectionContent(
  playbackState: PlaybackState,
  actions: CustomizationActions,
) {
  var showSavePlaylistDialog by remember { mutableStateOf(false) }
  var playlistName by remember { mutableStateOf("") }
  val activeTrack = playbackState.currentTrack

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    ActionItemRow(
      title = "Now Playing Queue",
      subtitle = "${playbackState.queue.size} ${if (playbackState.queue.size == 1) "track" else "tracks"} in queue",
      icon = Icons.AutoMirrored.Rounded.QueueMusic,
      onClick = {
        actions.onDismissMenu()
        actions.onOpenQueue()
      },
      testTag = "menu_open_queue_btn",
    )

    if (activeTrack != null) {
      ActionItemRow(
        title = if (activeTrack.isFavorite) "Remove from Favorites" else "Add to Favorites",
        subtitle = activeTrack.title,
        icon = if (activeTrack.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
        onClick = actions.onToggleCurrentFavorite,
        testTag = "menu_toggle_fav_btn",
      )
      ActionItemRow(
        title = "Synced Lyrics",
        subtitle = if (activeTrack.lyrics.isNotBlank()) "Tap to read or edit LRC" else "Add or paste synced lyrics",
        icon = Icons.Rounded.Subtitles,
        onClick = actions.onOpenLyrics,
        testTag = "menu_open_lyrics_btn",
      )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      SkeuoChipButton(
        label = "Save as playlist",
        selected = playbackState.queue.isNotEmpty(),
        leadingIcon = Icons.AutoMirrored.Rounded.PlaylistAdd,
        onClick = { if (playbackState.queue.isNotEmpty()) showSavePlaylistDialog = true },
        modifier = Modifier.weight(1f).testTag("menu_save_queue_playlist_btn"),
      )
      SkeuoChipButton(
        label = "Clear queue",
        selected = false,
        leadingIcon = Icons.Rounded.DeleteOutline,
        onClick = actions.onClearQueue,
        modifier = Modifier.weight(1f).testTag("menu_clear_queue_btn"),
      )
    }
  }

  if (showSavePlaylistDialog) {
    AlertDialog(
      onDismissRequest = { showSavePlaylistDialog = false },
      title = { Text("Save queue as playlist") },
      text = {
        OutlinedTextField(
          value = playlistName,
          onValueChange = { playlistName = it },
          label = { Text("Playlist name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("save_queue_playlist_input"),
        )
      },
      confirmButton = {
        TextButton(
          enabled = playlistName.isNotBlank(),
          onClick = {
            actions.onSaveQueueAsPlaylist(playlistName.trim())
            playlistName = ""
            showSavePlaylistDialog = false
          },
          modifier = Modifier.testTag("confirm_save_queue_playlist_btn"),
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { showSavePlaylistDialog = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
fun AudioOutputSectionContent(
  connectedDevices: List<AudioOutputDevice>,
  activeDevice: AudioOutputDevice?,
  actions: CustomizationActions,
) {
  val colors = LocalMindColors.current
  val context = LocalContext.current

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = activeDevice?.name ?: "Device Speaker",
          style = MaterialTheme.typography.titleSmall,
          color = colors.primaryText,
        )
        Text(
          text = activeDevice?.typeLabel ?: "Built-in output",
          style = MaterialTheme.typography.bodySmall,
          color = colors.accentCyan,
        )
      }
      IconButton(onClick = actions.onRefreshAudioDevices, modifier = Modifier.defaultMinSize(48.dp, 48.dp)) {
        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh audio outputs", tint = colors.accentCyan)
      }
    }

    if (connectedDevices.isEmpty()) {
      Text("Built-in speaker active", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
    } else {
      connectedDevices.forEach { dev ->
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        ) {
          Icon(
            imageVector =
              when {
                dev.isBluetooth -> Icons.Rounded.BluetoothAudio
                dev.isWired -> Icons.Rounded.Headphones
                else -> Icons.Rounded.Speaker
              },
            contentDescription = null,
            tint = if (dev.isBluetooth || dev.isWired) colors.accentCyan else colors.secondaryText,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = "${dev.name} · ${dev.typeLabel}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.primaryText,
          )
        }
      }
    }

    ActionItemRow(
      title = "System sound & Bluetooth settings",
      subtitle = "Opens Android audio output routing",
      icon = Icons.AutoMirrored.Rounded.OpenInNew,
      onClick = {
        runCatching {
          context.startActivity(
            Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          )
        }
      },
      testTag = "menu_system_sound_settings_btn",
    )
  }
}

@Composable
fun PrivacySecuritySectionContent(
  settings: AppSettings,
  hasAudioPermission: Boolean,
  excludedFolders: List<String>,
  actions: CustomizationActions,
) {
  val colors = LocalMindColors.current
  val context = LocalContext.current
  var cacheSizeLabel by remember { mutableStateOf(formatCacheSize(computeDirectoryBytes(context.cacheDir))) }
  var excludeDraft by remember { mutableStateOf("") }
  var showPrivacyDialog by remember { mutableStateOf(false) }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      Icon(Icons.Rounded.Shield, contentDescription = null, tint = if (hasAudioPermission) colors.accentCyan else colors.warning)
      Column {
        Text(
          text = if (hasAudioPermission) "Audio access granted" else "Audio permission required for scan",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.primaryText,
        )
        Text("Cache size: $cacheSizeLabel", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
      }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      SkeuoChipButton(
        label = "Rescan",
        selected = false,
        leadingIcon = Icons.Rounded.Refresh,
        onClick = actions.onScanLibrary,
        modifier = Modifier.weight(1f),
      )
      SkeuoChipButton(
        label = "Add folder",
        selected = false,
        leadingIcon = Icons.Rounded.CreateNewFolder,
        onClick = actions.onPickSafFolder,
        modifier = Modifier.weight(1f),
      )
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = excludeDraft,
        onValueChange = { excludeDraft = it },
        label = { Text("Exclude folder") },
        singleLine = true,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.weight(1f),
      )
      SkeuoChipButton(
        label = "Exclude",
        selected = false,
        onClick = {
          if (excludeDraft.isNotBlank()) {
            actions.onAddExcludedFolder(excludeDraft)
            excludeDraft = ""
          }
        },
      )
    }

    excludedFolders.forEach { path ->
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(path, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        IconButton(onClick = { actions.onRemoveExcludedFolder(path) }) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove excluded folder", tint = colors.danger)
        }
      }
    }

    SwitchSettingRow(
      label = "Save search history",
      checked = settings.saveSearchHistory,
      onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(saveSearchHistory = checked) } },
    )

    SwitchSettingRow(
      label = "Diagnostic logging",
      subtitle = "Local playback diagnostics only",
      checked = settings.diagnosticLogging,
      onCheckedChange = { checked -> actions.onUpdateSettings { it.copy(diagnosticLogging = checked) } },
    )

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      SkeuoChipButton(
        label = "Clear cache",
        selected = false,
        leadingIcon = Icons.Rounded.CleaningServices,
        onClick = {
          clearDirectoryContents(context.cacheDir)
          cacheSizeLabel = formatCacheSize(computeDirectoryBytes(context.cacheDir))
        },
        modifier = Modifier.weight(1f).testTag("menu_clear_cache_btn"),
      )
      SkeuoChipButton(
        label = "Clear history",
        selected = false,
        onClick = {
          actions.onClearSearchHistory()
          actions.onClearPlaybackHistory()
        },
        modifier = Modifier.weight(1f),
      )
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      SkeuoChipButton(
        label = "Export playlists",
        selected = false,
        leadingIcon = Icons.Rounded.Download,
        onClick = actions.onExportPlaylists,
        modifier = Modifier.weight(1f),
      )
      SkeuoChipButton(
        label = "Privacy summary",
        selected = false,
        onClick = { showPrivacyDialog = true },
        modifier = Modifier.weight(1f),
      )
    }
  }

  if (showPrivacyDialog) {
    AlertDialog(
      onDismissRequest = { showPrivacyDialog = false },
      title = { Text("Privacy summary") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Local audio files, playlists, favorites, and preferences stay on-device in Room and DataStore.", style = MaterialTheme.typography.bodySmall)
          Text("No account is required, and no local library metadata is uploaded.", style = MaterialTheme.typography.bodySmall)
          Text("Discovery queries send only your explicit search query and region code.", style = MaterialTheme.typography.bodySmall)
        }
      },
      confirmButton = {
        TextButton(onClick = { showPrivacyDialog = false }) { Text("Done") }
      },
    )
  }
}

@Composable
private fun SectionSubLabel(text: String) {
  val colors = LocalMindColors.current
  Text(
    text = text,
    style = MaterialTheme.typography.bodySmall,
    color = colors.secondaryText,
  )
}

@Composable
private fun SwitchSettingRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  subtitle: String? = null,
  testTag: String? = null,
) {
  val colors = LocalMindColors.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
      if (!subtitle.isNullOrBlank()) {
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
      }
    }
    SkeuoToggleSwitch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      contentDescription = label,
      modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
    )
  }
}

@Composable
private fun SliderSettingRow(
  label: String,
  valueLabel: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit,
  enabled: Boolean = true,
  testTag: String? = null,
) {
  val colors = LocalMindColors.current
  Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
      Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
      Text(
        text = valueLabel,
        style = MaterialTheme.typography.labelMedium,
        color = colors.accentCyan,
      )
    }
    SkeuoHorizontalSlider(
      value = value,
      onValueChange = onValueChange,
      valueRange = valueRange,
      enabled = enabled,
      contentDescription = label,
      modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
    )
  }
}

@Composable
private fun ActionItemRow(
  title: String,
  subtitle: String,
  icon: ImageVector,
  onClick: () -> Unit,
  testTag: String? = null,
) {
  val colors = LocalMindColors.current
  val shape = RoundedCornerShape(14.dp)
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 52.dp)
        .clip(shape)
        .background(colors.insetSurface.copy(alpha = 0.55f))
        .border(0.8.dp, colors.border.copy(alpha = 0.65f), shape)
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 10.dp)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
  ) {
    Icon(icon, contentDescription = null, tint = colors.accentCyan, modifier = Modifier.size(20.dp))
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
      Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
    }
  }
}

@Composable
fun GroupedSettingsCard(
  category: CustomizationCategory,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit,
) {
  val colors = LocalMindColors.current
  LiquidGlassSurface(
    cornerRadius = 18.dp,
    elevated = true,
    modifier = modifier.fillMaxWidth().testTag("category_card_${category.name}"),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxWidth().padding(16.dp),
    ) {
      Column {
        Text(
          text = category.title,
          style = MaterialTheme.typography.titleLarge,
          color = colors.primaryText,
        )
        Text(
          text = category.subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = colors.secondaryText,
        )
      }
      Box(modifier = Modifier.fillMaxWidth().height(0.8.dp).background(colors.border.copy(alpha = 0.5f)))
      content()
    }
  }
}

private fun computeDirectoryBytes(dir: File?): Long {
  if (dir == null || !dir.exists()) return 0L
  return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}

private fun clearDirectoryContents(dir: File?) {
  if (dir == null || !dir.exists()) return
  dir.listFiles()?.forEach { child ->
    child.deleteRecursively()
  }
}

private fun formatCacheSize(bytes: Long): String {
  val kb = bytes / 1024.0
  val mb = kb / 1024.0
  return when {
    mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
    kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
    else -> "$bytes B"
  }
}
