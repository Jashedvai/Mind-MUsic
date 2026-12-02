package com.example.feature.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.designsystem.LiquidGlassSurface
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.SkeuoChipButton
import com.example.domain.model.AppSettings
import com.example.domain.model.AudioOutputDevice
import com.example.domain.model.EqualizerState
import com.example.domain.model.PlaybackState

/**
 * Persistent top-right Three-Dot floating Liquid Glass sheet organizing all advanced
 * MIND MUSIC controls into Appearance, Master Grid, Time Warp, Playback, Audio,
 * and supporting studio categories.
 */
@Composable
fun ThreeDotCustomizationSheet(
  visible: Boolean,
  settings: AppSettings,
  playbackState: PlaybackState,
  equalizerState: EqualizerState,
  connectedDevices: List<AudioOutputDevice>,
  excludedFolders: List<String>,
  hasAudioPermission: Boolean,
  isPreviewActive: Boolean,
  actions: CustomizationActions,
  onDismiss: () -> Unit,
) {
  if (!visible) return

  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current
  var searchQuery by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf<CustomizationCategory?>(null) }

  val filteredCategories =
    remember(searchQuery, selectedCategory) {
      val q = searchQuery.trim().lowercase()
      CustomizationCategory.entries.filter { cat ->
        val matchesCategory = selectedCategory == null || selectedCategory == cat
        val matchesQuery =
          q.isBlank() ||
            cat.title.lowercase().contains(q) ||
            cat.subtitle.lowercase().contains(q) ||
            cat.keywords.lowercase().contains(q)
        matchesCategory && matchesQuery
      }
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
  ) {
    BoxWithConstraints(
      contentAlignment = Alignment.BottomCenter,
      modifier =
        Modifier
          .fillMaxSize()
          .background(colors.background.copy(alpha = if (colors.isDark) 0.58f else 0.36f))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onDismiss()
            },
          )
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
      val maxSheetHeight = (maxHeight * 0.88f).coerceAtMost(660.dp)

      LiquidGlassSurface(
        cornerRadius = 26.dp,
        elevated = true,
        modifier =
          Modifier
            .widthIn(max = 580.dp)
            .fillMaxWidth()
            .heightIn(max = maxSheetHeight)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {},
            )
            .testTag("three_dot_menu_sheet"),
      ) {
        Column(
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
          // Subtle floating glass sheet handle pill
          Box(
            modifier =
              Modifier
                .align(Alignment.CenterHorizontally)
                .width(38.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(colors.glassBorder.copy(alpha = 0.75f)),
          )

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Player & Studio Controls",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.primaryText,
              )
              Text(
                text = "${settings.visualPreset.label} preset · ${if (colors.isDark) "Obsidian" else "Porcelain"}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText,
              )
            }
            IconButton(
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDismiss()
              },
              modifier = Modifier.defaultMinSize(48.dp, 48.dp).testTag("three_dot_close_btn"),
            ) {
              Icon(Icons.Rounded.Close, contentDescription = "Close menu", tint = colors.secondaryText)
            }
          }

          AnimatedVisibility(visible = isPreviewActive) {
            LiquidGlassSurface(
              cornerRadius = 14.dp,
              elevated = false,
              modifier = Modifier.fillMaxWidth().testTag("three_dot_preview_banner"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
              ) {
                Text(
                  text = "Live preview active",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.accentCyan,
                  modifier = Modifier.weight(1f),
                )
                SkeuoChipButton(
                  label = "Discard",
                  selected = false,
                  onClick = actions.onDiscardPreview,
                  modifier = Modifier.testTag("preview_discard_btn"),
                )
                Spacer(modifier = Modifier.width(8.dp))
                SkeuoChipButton(
                  label = "Apply",
                  selected = true,
                  onClick = actions.onApplyPreview,
                  modifier = Modifier.testTag("preview_apply_btn"),
                )
              }
            }
          }

          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search Appearance, Grid, Time Warp, Playback, Audio") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                IconButton(
                  onClick = { searchQuery = "" },
                  modifier = Modifier.testTag("three_dot_search_clear"),
                ) {
                  Icon(Icons.Rounded.Clear, contentDescription = "Clear filter")
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("three_dot_search_input"),
          )

          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(key = "cat_all") {
              SkeuoChipButton(
                label = "All",
                selected = selectedCategory == null,
                onClick = { selectedCategory = null },
                modifier = Modifier.testTag("cat_chip_ALL"),
              )
            }
            items(CustomizationCategory.entries, key = { it.name }) { cat ->
              SkeuoChipButton(
                label = cat.title.substringBefore(" &"),
                selected = selectedCategory == cat,
                onClick = {
                  selectedCategory = if (selectedCategory == cat) null else cat
                },
                modifier = Modifier.testTag("cat_chip_${cat.name}"),
              )
            }
          }

          LazyColumn(
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier =
              Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .testTag("three_dot_category_list"),
          ) {
            if (filteredCategories.isEmpty()) {
              item(key = "empty_search") {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                ) {
                  Text(
                    text = "No controls matched \"$searchQuery\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.secondaryText,
                  )
                }
              }
            } else {
              items(filteredCategories, key = { it.name }) { category ->
                GroupedSettingsCard(category = category) {
                  when (category) {
                    CustomizationCategory.APPEARANCE ->
                      AppearanceSectionContent(settings = settings, actions = actions)
                    CustomizationCategory.MASTER_GRID ->
                      MasterGridSectionContent(
                        settings = settings,
                        isPreviewActive = isPreviewActive,
                        actions = actions,
                      )
                    CustomizationCategory.TIME_WARP ->
                      TimeWarpSectionContent(settings = settings, actions = actions)
                    CustomizationCategory.PLAYBACK ->
                      PlaybackSettingsSectionContent(
                        settings = settings,
                        playbackState = playbackState,
                        actions = actions,
                      )
                    CustomizationCategory.AUDIO_EQ ->
                      AudioEqualizerSectionContent(
                        settings = settings,
                        playbackState = playbackState,
                        equalizerState = equalizerState,
                        actions = actions,
                      )
                    CustomizationCategory.QUEUE_PLAYLIST ->
                      QueuePlaylistSectionContent(
                        playbackState = playbackState,
                        actions = actions,
                      )
                    CustomizationCategory.AUDIO_OUTPUT ->
                      AudioOutputSectionContent(
                        connectedDevices = connectedDevices,
                        activeDevice = playbackState.activeOutputDevice,
                        actions = actions,
                      )
                    CustomizationCategory.PRIVACY ->
                      PrivacySecuritySectionContent(
                        settings = settings,
                        hasAudioPermission = hasAudioPermission,
                        excludedFolders = excludedFolders,
                        actions = actions,
                      )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
