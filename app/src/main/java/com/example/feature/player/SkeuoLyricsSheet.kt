package com.example.feature.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ChassisStyle
import com.example.core.designsystem.HardwareLed
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.SkeuoChipButton
import com.example.core.designsystem.SkeuoPanel
import com.example.core.designsystem.SkeuoPhysicalButton
import com.example.domain.model.MusicTrack
import com.example.domain.model.formatDurationMs
import com.example.domain.model.parseLrcLyrics

/**
 * Skeuomorphic slide-up paper-texture lyrics sheet with synced LRC highlighting,
 * tap-to-seek, and inline lyrics editing persisted to Room.
 */
@Composable
fun SkeuoLyricsSheet(
  visible: Boolean,
  track: MusicTrack?,
  positionMs: Long,
  onSeekTo: (Long) -> Unit,
  onSaveLyrics: (trackId: String, lyrics: String) -> Unit,
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(enabled = visible, onBack = onDismiss)

  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current
  var isEditing by remember(track?.id) { mutableStateOf(false) }
  var lyricsDraft by remember(track?.id, track?.lyrics) { mutableStateOf(track?.lyrics.orEmpty()) }
  val parsedLines = remember(track?.lyrics) { parseLrcLyrics(track?.lyrics.orEmpty()) }
  val listState = rememberLazyListState()

  val activeLineIndex =
    remember(parsedLines, positionMs) {
      if (parsedLines.isEmpty()) -1
      else {
        var matched = -1
        for (i in parsedLines.indices) {
          val ts = parsedLines[i].timestampMs ?: continue
          if (ts <= positionMs + 250L) matched = i
        }
        matched
      }
    }

  LaunchedEffect(activeLineIndex, visible, isEditing) {
    if (visible && !isEditing && activeLineIndex >= 0 && activeLineIndex < parsedLines.size) {
      listState.animateScrollToItem((activeLineIndex - 2).coerceAtLeast(0))
    }
  }

  // High-contrast archival paper stock tones
  val paperBase = if (colors.isDark) Color(0xFFEEECE5) else Color(0xFFF5F2E9)
  val paperInk = Color(0xFF15171A)
  val paperMutedInk = Color(0xFF565B62)
  val paperRuleLine = Color(0xFFDAD5C8)
  val paperMarginLine = Color(0xFFC5BEB0)
  val paperActiveBand = Color(0xFFE3E7E9)

  AnimatedVisibility(
    visible = visible,
    enter =
      slideInVertically(
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        initialOffsetY = { it },
      ) + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
    exit =
      slideOutVertically(
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        targetOffsetY = { it },
      ) + fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)),
    modifier = modifier.fillMaxSize(),
  ) {
    Box(
      contentAlignment = Alignment.BottomCenter,
      modifier =
        Modifier
          .fillMaxSize()
          .background(colors.background.copy(alpha = 0.85f))
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
      val sheetShape = RoundedCornerShape(16.dp)
      Box(
        modifier =
          Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize()
            .clip(sheetShape)
            .background(paperBase)
            .border(1.dp, colors.border, sheetShape)
            .testTag("lyrics_sheet"),
      ) {
        // Subtle tactile paper grain and ruled sheet lines
        Canvas(modifier = Modifier.fillMaxSize()) {
          val lineSpacing = 36.dp.toPx()
          val headerOffset = 92.dp.toPx()
          var y = headerOffset
          while (y < size.height) {
            drawLine(
              color = paperRuleLine,
              start = Offset(0f, y),
              end = Offset(size.width, y),
              strokeWidth = 1.dp.toPx(),
            )
            y += lineSpacing
          }
          // Vertical folio margin line
          val marginX = 28.dp.toPx()
          drawLine(
            color = paperMarginLine,
            start = Offset(marginX, headerOffset),
            end = Offset(marginX, size.height),
            strokeWidth = 1.dp.toPx(),
          )
          // Subtle paper fiber speckles
          var seed = 17
          val dotColor = paperMarginLine.copy(alpha = 0.35f)
          for (i in 0 until 120) {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val rx = (seed % 1000) / 1000f * size.width
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val ry = (seed % 1000) / 1000f * size.height
            drawCircle(
              color = dotColor,
              radius = 1.dp.toPx(),
              center = Offset(rx, ry),
            )
          }
        }

        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              HardwareLed(
                active = parsedLines.any { it.timestampMs != null },
                label = if (parsedLines.any { it.timestampMs != null }) "Synced lyrics" else "Lyrics sheet",
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = track?.title ?: "No track",
                style = MaterialTheme.typography.titleLarge,
                color = paperInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = track?.artist ?: "Unknown artist",
                style = MaterialTheme.typography.bodySmall,
                color = paperMutedInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              if (track != null) {
                SkeuoChipButton(
                  label = if (isEditing) "Cancel" else "Edit",
                  selected = isEditing,
                  leadingIcon = Icons.Rounded.Edit,
                  onClick = { isEditing = !isEditing },
                  modifier = Modifier.testTag("lyrics_edit_toggle_btn"),
                )
              }
              SkeuoPhysicalButton(
                onClick = onDismiss,
                size = 48.dp,
                contentDescription = "Close lyrics",
                icon = Icons.Rounded.Close,
                modifier = Modifier.testTag("lyrics_close_btn"),
              )
            }
          }

          Spacer(modifier = Modifier.height(16.dp))

          if (isEditing && track != null) {
            SkeuoPanel(
              style = ChassisStyle.ELEVATED,
              cornerRadius = 12.dp,
              modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
              Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().padding(12.dp),
              ) {
                Text(
                  text = "Paste plain or [mm:ss.xx] LRC lyrics",
                  style = MaterialTheme.typography.labelMedium,
                  color = colors.secondaryText,
                )
                OutlinedTextField(
                  value = lyricsDraft,
                  onValueChange = { lyricsDraft = it },
                  placeholder = { Text("[00:12.40] First verse line") },
                  shape = RoundedCornerShape(8.dp),
                  modifier = Modifier.fillMaxWidth().weight(1f).testTag("lyrics_editor_input"),
                )
                SkeuoChipButton(
                  label = "Save lyrics",
                  selected = true,
                  onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSaveLyrics(track.id, lyricsDraft)
                    isEditing = false
                  },
                  modifier = Modifier.fillMaxWidth().testTag("lyrics_save_btn"),
                )
              }
            }
          } else if (parsedLines.isEmpty()) {
            Column(
              verticalArrangement = Arrangement.Center,
              horizontalAlignment = Alignment.Start,
              modifier = Modifier.fillMaxSize().padding(start = 24.dp, end = 8.dp),
            ) {
              Text(
                text = "No lyrics stored for this track",
                style = MaterialTheme.typography.titleMedium,
                color = paperInk,
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = "Tap Edit above to add plain text or [mm:ss.xx] time-synced lyrics.",
                style = MaterialTheme.typography.bodyMedium,
                color = paperMutedInk,
              )
            }
          } else {
            LazyColumn(
              state = listState,
              contentPadding = PaddingValues(start = 24.dp, top = 8.dp, bottom = 24.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxSize().testTag("lyrics_lines_list"),
            ) {
              itemsIndexed(parsedLines) { index, line ->
                val isActive = index == activeLineIndex
                val rowShape = RoundedCornerShape(8.dp)
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clip(rowShape)
                      .then(
                        if (isActive) {
                          Modifier
                            .background(paperActiveBand)
                            .border(1.dp, colors.accentCyan, rowShape)
                        } else {
                          Modifier
                        }
                      )
                      .clickable(enabled = line.timestampMs != null) {
                        line.timestampMs?.let { ts ->
                          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          onSeekTo(ts)
                        }
                      }
                      .padding(horizontal = 12.dp, vertical = 8.dp)
                      .testTag("lyrics_line_$index"),
                ) {
                  if (line.timestampMs != null) {
                    Text(
                      text = formatDurationMs(line.timestampMs),
                      style = MaterialTheme.typography.labelSmall,
                      color = if (isActive) colors.accentCyan else paperMutedInk,
                      modifier = Modifier.width(48.dp),
                    )
                  }
                  Text(
                    text = line.text,
                    style =
                      if (isActive) MaterialTheme.typography.titleMedium
                      else MaterialTheme.typography.bodyLarge,
                    color = if (isActive) paperInk else paperMutedInk,
                    modifier = Modifier.weight(1f),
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
