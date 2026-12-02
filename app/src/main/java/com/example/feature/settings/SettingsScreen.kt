package com.example.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LiquidGlassSurface
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.LocalMindVisualSettings
import com.example.core.designsystem.MusicHeaderActionCluster
import com.example.core.designsystem.SkeuoChipButton
import com.example.core.designsystem.SkeuoToggleSwitch
import com.example.domain.model.AnimationIntensity
import com.example.domain.model.AppSettings
import com.example.domain.model.ArtworkStyle
import com.example.domain.model.AudioOutputDevice
import com.example.domain.model.EqualizerState
import com.example.domain.model.PlaybackState
import com.example.domain.model.PlayerVisualMode
import com.example.domain.model.ThemeMode
import com.example.domain.model.VisualizerMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  settings: AppSettings,
  connectedDevices: List<AudioOutputDevice>,
  excludedFolders: List<String>,
  hasAudioPermission: Boolean,
  onThemeModeChange: (ThemeMode) -> Unit,
  onAnimationIntensityChange: (AnimationIntensity) -> Unit,
  onVisualModeChange: (PlayerVisualMode) -> Unit,
  onVisualizerModeChange: (VisualizerMode) -> Unit,
  onArtworkStyleChange: (ArtworkStyle) -> Unit,
  onResumePlaybackChange: (Boolean) -> Unit,
  onDefaultShuffleChange: (Boolean) -> Unit,
  onGaplessChange: (Boolean) -> Unit,
  onCrossfadeChange: (Int) -> Unit,
  onNormalizationChange: (Boolean) -> Unit,
  onYouTubeRegionChange: (String) -> Unit,
  onPreferredLanguageChange: (String) -> Unit,
  onSaveSearchHistoryChange: (Boolean) -> Unit,
  onAutoplayRelatedChange: (Boolean) -> Unit,
  onBackendUrlChange: (String) -> Unit,
  onScanLibrary: () -> Unit,
  onPickSafFolder: () -> Unit,
  onAddExcludedFolder: (String) -> Unit,
  onRemoveExcludedFolder: (String) -> Unit,
  onOpenEqualizer: () -> Unit,
  onRefreshAudioDevices: () -> Unit,
  onClearSearchHistory: () -> Unit,
  onClearPlaybackHistory: () -> Unit,
  onExportPlaylists: () -> Unit,
  onFadeTransitionsChange: (Boolean) -> Unit = {},
  onFadeDurationChange: (Int) -> Unit = {},
  playbackState: PlaybackState = PlaybackState(),
  equalizerState: EqualizerState = EqualizerState(),
  isPreviewActive: Boolean = false,
  customizationActions: CustomizationActions? = null,
  onToggleTheme: (() -> Unit)? = null,
  onOpenThreeDotMenu: (() -> Unit)? = null,
) {
  val colors = LocalMindColors.current
  val visual = LocalMindVisualSettings.current
  var backendUrlDraft by remember(settings.backendBaseUrl) { mutableStateOf(settings.backendBaseUrl) }

  val resolvedActions =
    remember(
      settings,
      customizationActions,
      onThemeModeChange,
      onGaplessChange,
      onCrossfadeChange,
      onFadeTransitionsChange,
      onFadeDurationChange,
      onNormalizationChange,
      onResumePlaybackChange,
      onVisualModeChange,
      onVisualizerModeChange,
      onSaveSearchHistoryChange,
      onOpenEqualizer,
      onRefreshAudioDevices,
      onScanLibrary,
      onPickSafFolder,
      onAddExcludedFolder,
      onRemoveExcludedFolder,
      onClearSearchHistory,
      onClearPlaybackHistory,
      onExportPlaylists,
    ) {
      customizationActions
        ?: CustomizationActions(
          onUpdateSettings = { transform ->
            val updated = transform(settings)
            if (updated.themeMode != settings.themeMode) onThemeModeChange(updated.themeMode)
            if (updated.gaplessPlayback != settings.gaplessPlayback) onGaplessChange(updated.gaplessPlayback)
            if (updated.crossfadeMs != settings.crossfadeMs) onCrossfadeChange(updated.crossfadeMs)
            if (updated.fadeTransitionsEnabled != settings.fadeTransitionsEnabled) {
              onFadeTransitionsChange(updated.fadeTransitionsEnabled)
            }
            if (updated.fadeDurationMs != settings.fadeDurationMs) onFadeDurationChange(updated.fadeDurationMs)
            if (updated.volumeNormalization != settings.volumeNormalization) {
              onNormalizationChange(updated.volumeNormalization)
            }
            if (updated.resumePlayback != settings.resumePlayback) onResumePlaybackChange(updated.resumePlayback)
            if (updated.playerVisualMode != settings.playerVisualMode) onVisualModeChange(updated.playerVisualMode)
            if (updated.visualizerMode != settings.visualizerMode) onVisualizerModeChange(updated.visualizerMode)
            if (updated.saveSearchHistory != settings.saveSearchHistory) {
              onSaveSearchHistoryChange(updated.saveSearchHistory)
            }
          },
          onApplyVisualPreset = {},
          onApplyTimeWarpPreset = {},
          onResetAppearance = {},
          onResetMasterGrid = {},
          onResetTimeWarp = {},
          onRestoreAllDefaults = {},
          onOpenEqualizer = onOpenEqualizer,
          onRefreshAudioDevices = onRefreshAudioDevices,
          onScanLibrary = onScanLibrary,
          onPickSafFolder = onPickSafFolder,
          onAddExcludedFolder = onAddExcludedFolder,
          onRemoveExcludedFolder = onRemoveExcludedFolder,
          onClearSearchHistory = onClearSearchHistory,
          onClearPlaybackHistory = onClearPlaybackHistory,
          onExportPlaylists = onExportPlaylists,
        )
    }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = Modifier.fillMaxSize().background(colors.background),
  ) {
    LazyColumn(
      contentPadding = PaddingValues(horizontal = visual.horizontalMarginDp.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(visual.screenSpacingDp.dp),
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("settings_screen"),
    ) {
      item(key = "settings_header") {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Settings", style = MaterialTheme.typography.displaySmall, color = colors.primaryText)
            Text(
              text = "Appearance, audio DSP, discovery & privacy",
              style = MaterialTheme.typography.bodySmall,
              color = colors.secondaryText,
            )
          }
          MusicHeaderActionCluster(
            onOpenEqualizer = onOpenEqualizer,
            isEqualizerEnabled = equalizerState.enabled,
            onToggleTheme = onToggleTheme,
            onOpenThreeDotMenu = onOpenThreeDotMenu,
          )
        }
      }

      item(key = "cat_appearance") {
        GroupedSettingsCard(category = CustomizationCategory.APPEARANCE) {
          AppearanceSectionContent(settings = settings, actions = resolvedActions)
        }
      }

      item(key = "cat_master_grid") {
        GroupedSettingsCard(category = CustomizationCategory.MASTER_GRID) {
          MasterGridSectionContent(
            settings = settings,
            isPreviewActive = isPreviewActive,
            actions = resolvedActions,
          )
        }
      }

      item(key = "cat_time_warp") {
        GroupedSettingsCard(category = CustomizationCategory.TIME_WARP) {
          TimeWarpSectionContent(settings = settings, actions = resolvedActions)
        }
      }

      item(key = "cat_playback") {
        GroupedSettingsCard(
          category = CustomizationCategory.PLAYBACK,
          modifier = Modifier.testTag("settings_playback_dynamics_section"),
        ) {
          PlaybackSettingsSectionContent(
            settings = settings,
            playbackState = playbackState,
            actions = resolvedActions,
          )
        }
      }

      item(key = "cat_audio_eq") {
        GroupedSettingsCard(category = CustomizationCategory.AUDIO_EQ) {
          AudioEqualizerSectionContent(
            settings = settings,
            playbackState = playbackState,
            equalizerState = equalizerState,
            actions = resolvedActions,
          )
        }
      }

      item(key = "cat_audio_output") {
        GroupedSettingsCard(category = CustomizationCategory.AUDIO_OUTPUT) {
          AudioOutputSectionContent(
            connectedDevices = connectedDevices,
            activeDevice = playbackState.activeOutputDevice,
            actions = resolvedActions,
          )
        }
      }

      item(key = "discovery_api") {
        LiquidGlassSurface(
          cornerRadius = 18.dp,
          elevated = true,
          modifier = Modifier.fillMaxWidth().testTag("settings_discovery_section"),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(16.dp),
          ) {
            Column {
              Text("Discovery & Backend", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
              Text(
                "YouTube region, language & streaming server",
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText,
              )
            }
            Text("YouTube region", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf(
                "BD" to "Bangladesh (BD)",
                "US" to "United States (US)",
                "GB" to "UK (GB)",
                "IN" to "India (IN)",
                "JP" to "Japan (JP)",
              ).forEach { (code, label) ->
                SkeuoChipButton(
                  label = label,
                  selected = settings.youTubeRegion == code,
                  onClick = { onYouTubeRegionChange(code) },
                  modifier = Modifier.testTag("region_btn_$code"),
                )
              }
            }
            Text("Language", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf("en" to "English", "bn" to "Bengali").forEach { (lang, label) ->
                SkeuoChipButton(
                  label = label,
                  selected = settings.preferredLanguage == lang,
                  onClick = { onPreferredLanguageChange(lang) },
                )
              }
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Related tracks autoplay", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
              SkeuoToggleSwitch(
                checked = settings.autoplayYouTubeRelated,
                onCheckedChange = onAutoplayRelatedChange,
                contentDescription = "Related tracks autoplay",
              )
            }
            OutlinedTextField(
              value = backendUrlDraft,
              onValueChange = { backendUrlDraft = it },
              label = { Text("Backend URL") },
              placeholder = { Text("https://example.com") },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth(),
            )
            SkeuoChipButton(
              label = "Apply URL",
              selected = false,
              onClick = { onBackendUrlChange(backendUrlDraft) },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      item(key = "cat_privacy") {
        GroupedSettingsCard(category = CustomizationCategory.PRIVACY) {
          PrivacySecuritySectionContent(
            settings = settings,
            hasAudioPermission = hasAudioPermission,
            excludedFolders = excludedFolders,
            actions = resolvedActions,
          )
        }
      }
    }
  }
}
