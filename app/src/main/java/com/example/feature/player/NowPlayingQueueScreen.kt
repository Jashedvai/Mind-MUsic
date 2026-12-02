package com.example.feature.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.core.designsystem.ChassisStyle
import com.example.core.designsystem.HardwareLed
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.SkeuoChipButton
import com.example.core.designsystem.SkeuoPanel
import com.example.core.designsystem.SkeuoPhysicalButton
import com.example.domain.model.PlaybackState
import com.example.feature.common.TrackArtwork

private val queuePlacementSpec =
  spring<IntOffset>(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessMediumLow,
  )

@Composable
fun NowPlayingQueueScreen(
  playbackState: PlaybackState,
  onBack: () -> Unit,
  onSkipToQueueIndex: (Int) -> Unit,
  onMoveQueueItem: (fromIndex: Int, toIndex: Int) -> Unit,
  onRemoveFromQueue: (Int) -> Unit,
  onClearQueue: () -> Unit,
  onToggleAutoShuffle: () -> Unit = {},
) {
  BackHandler(onBack = onBack)
  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current
  val density = LocalDensity.current
  val rowStridePx = with(density) { 88.dp.toPx() }

  var draggedIndex by remember { mutableIntStateOf(-1) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier =
      Modifier
        .fillMaxSize()
        .background(colors.background)
        .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    LazyColumn(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("now_playing_queue_screen"),
    ) {
      item(key = "queue_header") {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          SkeuoPhysicalButton(
            onClick = onBack,
            size = 48.dp,
            contentDescription = stringResource(R.string.cd_back),
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            modifier = Modifier.testTag("queue_back_btn"),
          )
          Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
            Text("Now playing queue", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
            Spacer(modifier = Modifier.height(4.dp))
            HardwareLed(
              active = playbackState.queue.isNotEmpty(),
              label = "${playbackState.queue.size} tracks · drag handle to reorder",
            )
          }
          SkeuoChipButton(
            label = "Clear",
            selected = false,
            onClick = {
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              onClearQueue()
            },
            modifier = Modifier.testTag("queue_clear_btn"),
          )
        }
      }

      item(key = "queue_controls") {
        SkeuoPanel(style = ChassisStyle.RECESSED, cornerRadius = 12.dp, modifier = Modifier.fillMaxWidth()) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(12.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Smart queue order", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
              Text(
                text = if (playbackState.autoShuffleEnabled) "Prioritizing less-played tracks" else "Manual queue sequence",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            SkeuoChipButton(
              label = if (playbackState.autoShuffleEnabled) "Auto-shuffle on" else "Auto-shuffle",
              selected = playbackState.autoShuffleEnabled,
              leadingIcon = Icons.Rounded.Shuffle,
              onClick = onToggleAutoShuffle,
              modifier = Modifier.testTag("queue_auto_shuffle_btn"),
            )
          }
        }
      }

      if (playbackState.queue.isEmpty()) {
        item(key = "queue_empty") {
          SkeuoPanel(style = ChassisStyle.RECESSED, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth().padding(24.dp),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = null,
                tint = colors.secondaryText,
                modifier = Modifier.size(32.dp),
              )
              Text("Queue is empty", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
              Text(
                "Add songs from your Library or tap Play all to build a listening session.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
              )
            }
          }
        }
      } else {
        itemsIndexed(
          items = playbackState.queue,
          key = { idx, item -> "${item.id}_$idx" },
        ) { index, qTrack ->
          val isCurrent = index == playbackState.currentQueueIndex
          val isDragging = draggedIndex == index
          val dragScale by
            animateFloatAsState(
              targetValue = if (isDragging) 1.02f else 1f,
              animationSpec = spring(stiffness = Spring.StiffnessMedium),
              label = "queue_drag_scale",
            )

          SkeuoPanel(
            style = if (isCurrent || isDragging) ChassisStyle.ELEVATED else ChassisStyle.RECESSED,
            cornerRadius = 16.dp,
            onClick = {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onSkipToQueueIndex(index)
            },
            modifier =
              Modifier
                .fillMaxWidth()
                .zIndex(if (isDragging) 2f else 0f)
                .graphicsLayer {
                  translationY = if (isDragging) dragOffsetY else 0f
                  scaleX = dragScale
                  scaleY = dragScale
                }
                .animateItem(placementSpec = queuePlacementSpec)
                .pointerInput(playbackState.queue.size, index) {
                  detectDragGesturesAfterLongPress(
                    onDragStart = {
                      draggedIndex = index
                      dragOffsetY = 0f
                      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onDragEnd = {
                      draggedIndex = -1
                      dragOffsetY = 0f
                    },
                    onDragCancel = {
                      draggedIndex = -1
                      dragOffsetY = 0f
                    },
                    onDrag = { change, dragAmount ->
                      change.consume()
                      if (draggedIndex !in playbackState.queue.indices) return@detectDragGesturesAfterLongPress
                      dragOffsetY += dragAmount.y
                      while (dragOffsetY > rowStridePx * 0.65f && draggedIndex < playbackState.queue.lastIndex) {
                        val from = draggedIndex
                        val to = from + 1
                        onMoveQueueItem(from, to)
                        draggedIndex = to
                        dragOffsetY -= rowStridePx
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      }
                      while (dragOffsetY < -rowStridePx * 0.65f && draggedIndex > 0) {
                        val from = draggedIndex
                        val to = from - 1
                        onMoveQueueItem(from, to)
                        draggedIndex = to
                        dragOffsetY += rowStridePx
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      }
                    },
                  )
                }
                .testTag("queue_item_$index"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth().padding(12.dp),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.insetSurface)
                    .border(1.dp, if (isDragging) colors.accentCyan else colors.border, RoundedCornerShape(8.dp))
                    .pointerInput(playbackState.queue.size, index) {
                      detectVerticalDragGestures(
                        onDragStart = {
                          draggedIndex = index
                          dragOffsetY = 0f
                          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDragEnd = {
                          draggedIndex = -1
                          dragOffsetY = 0f
                        },
                        onDragCancel = {
                          draggedIndex = -1
                          dragOffsetY = 0f
                        },
                        onVerticalDrag = { change, dragAmount ->
                          change.consume()
                          if (draggedIndex !in playbackState.queue.indices) return@detectVerticalDragGestures
                          dragOffsetY += dragAmount
                          while (dragOffsetY > rowStridePx * 0.65f && draggedIndex < playbackState.queue.lastIndex) {
                            val from = draggedIndex
                            val to = from + 1
                            onMoveQueueItem(from, to)
                            draggedIndex = to
                            dragOffsetY -= rowStridePx
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          }
                          while (dragOffsetY < -rowStridePx * 0.65f && draggedIndex > 0) {
                            val from = draggedIndex
                            val to = from - 1
                            onMoveQueueItem(from, to)
                            draggedIndex = to
                            dragOffsetY += rowStridePx
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          }
                        },
                      )
                    }
                    .semantics(mergeDescendants = true) {}
                    .testTag("queue_drag_handle_$index"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.DragHandle,
                  contentDescription = "Drag to reorder ${qTrack.title}",
                  tint = if (isDragging) colors.accentCyan else colors.secondaryText,
                  modifier = Modifier.size(20.dp),
                )
              }

              Spacer(modifier = Modifier.width(12.dp))

              TrackArtwork(
                artworkUri = qTrack.artworkUri,
                contentDescription = qTrack.title,
                size = 44.dp,
                cornerRadius = 8.dp,
              )

              Spacer(modifier = Modifier.width(12.dp))

              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = qTrack.title,
                  style = MaterialTheme.typography.titleSmall,
                  color = if (isCurrent) colors.accentCyan else colors.primaryText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "${index + 1} · ${qTrack.artist} · ${qTrack.formattedDuration}",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.secondaryText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }

              IconButton(
                onClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onRemoveFromQueue(index)
                },
                modifier = Modifier.defaultMinSize(48.dp, 48.dp).testTag("queue_remove_$index"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.DeleteOutline,
                  contentDescription = "Remove ${qTrack.title} from queue",
                  tint = colors.secondaryText,
                )
              }
            }
          }
        }
      }
    }
  }
}
