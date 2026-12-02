package com.example.feature.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ChassisStyle
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.PlaybackTimestampStyle
import com.example.core.designsystem.SkeuoPanel
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PlayerSwipeAxis {
  HORIZONTAL,
  VERTICAL,
}

/**
 * Axis-locked gesture modifier for the Now Playing stage & artwork deck:
 * - Horizontal drag (left = next track, right = previous track) with physical detent haptic
 * - Vertical drag (up = volume +, down = volume -) with stepped rotary-style haptic detents
 *
 * Respects child consumers (e.g. seek bar) by aborting immediately if a child consumes pointer changes.
 */
fun Modifier.playerSwipeGestures(
  enableHorizontal: Boolean = true,
  enableVertical: Boolean = true,
  enableVerticalProvider: (() -> Boolean)? = null,
  volumeFraction: Float,
  onHorizontalDrag: (offsetPx: Float, thresholdMet: Boolean) -> Unit,
  onHorizontalEnd: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onVolumeChange: (Float) -> Unit,
  onVerticalDragStateChange: (active: Boolean) -> Unit,
): Modifier = composed {
  val density = LocalDensity.current
  val haptics: HapticFeedback = LocalHapticFeedback.current
  val latestVolume by rememberUpdatedState(volumeFraction)
  val latestAllowVertical by rememberUpdatedState(enableVerticalProvider ?: { enableVertical })
  val latestOnHorizontalDrag by rememberUpdatedState(onHorizontalDrag)
  val latestOnHorizontalEnd by rememberUpdatedState(onHorizontalEnd)
  val latestOnNext by rememberUpdatedState(onNext)
  val latestOnPrevious by rememberUpdatedState(onPrevious)
  val latestOnVolumeChange by rememberUpdatedState(onVolumeChange)
  val latestOnVerticalActive by rememberUpdatedState(onVerticalDragStateChange)

  pointerInput(Unit) {
    val skipThresholdPx = with(density) { 64.dp.toPx() }
    val volumeSpanPx = with(density) { 200.dp.toPx() }.coerceAtLeast(110f)

    awaitEachGesture {
      val down = awaitFirstDown(requireUnconsumed = false)
      val pointerId = down.id
      val slop = viewConfiguration.touchSlop
      var totalDx = 0f
      var totalDy = 0f
      var lockedAxis: PlayerSwipeAxis? = null
      var horizontalThresholdNotified = false
      val startVolume = latestVolume.coerceIn(0f, 1f)
      var lastVolumeDetentStep = (startVolume * 20f).roundToInt()

      while (true) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
        if (!change.pressed) {
          if (lockedAxis == PlayerSwipeAxis.HORIZONTAL) {
            when {
              totalDx <= -skipThresholdPx -> {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                latestOnNext()
              }
              totalDx >= skipThresholdPx -> {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                latestOnPrevious()
              }
            }
          }
          break
        }

        if (change.isConsumed) {
          // Child control (seek bar, scroll container, button) claimed the gesture
          break
        }

        val delta = change.positionChange()
        totalDx += delta.x
        totalDy += delta.y

        if (lockedAxis == null) {
          val absDx = abs(totalDx)
          val absDy = abs(totalDy)
          val allowVerticalNow = latestAllowVertical()
          when {
            enableHorizontal && absDx > slop && absDx > absDy * 1.1f -> {
              lockedAxis = PlayerSwipeAxis.HORIZONTAL
              horizontalThresholdNotified = false
            }
            allowVerticalNow && absDy > slop && absDy > absDx * 1.1f -> {
              lockedAxis = PlayerSwipeAxis.VERTICAL
              latestOnVerticalActive(true)
            }
          }
        }

        when (lockedAxis) {
          PlayerSwipeAxis.HORIZONTAL -> {
            change.consume()
            val crossed = abs(totalDx) >= skipThresholdPx
            latestOnHorizontalDrag(totalDx, crossed)
            if (crossed && !horizontalThresholdNotified) {
              horizontalThresholdNotified = true
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } else if (!crossed && horizontalThresholdNotified) {
              horizontalThresholdNotified = false
            }
          }
          PlayerSwipeAxis.VERTICAL -> {
            change.consume()
            // Dragging upward (negative totalDy) increases volume; downward decreases
            val updatedVolume = (startVolume - (totalDy / volumeSpanPx)).coerceIn(0f, 1f)
            latestOnVolumeChange(updatedVolume)
            val detentStep = (updatedVolume * 20f).roundToInt()
            if (detentStep != lastVolumeDetentStep) {
              lastVolumeDetentStep = detentStep
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
          }
          null -> Unit
        }
      }

      if (lockedAxis == PlayerSwipeAxis.HORIZONTAL) {
        latestOnHorizontalEnd()
      } else if (lockedAxis == PlayerSwipeAxis.VERTICAL) {
        latestOnVerticalActive(false)
      }
    }
  }
}

/**
 * Recessed skeuomorphic indicator pill shown while dragging horizontally to skip tracks.
 */
@Composable
fun SkeuoSkipTrackGestureIndicator(
  visible: Boolean,
  isNext: Boolean,
  thresholdMet: Boolean,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(),
    exit = fadeOut(),
    modifier = modifier,
  ) {
    SkeuoPanel(
      style = ChassisStyle.ELEVATED,
      cornerRadius = 20.dp,
      modifier = Modifier.testTag("player_horizontal_skip_hud"),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(8.dp)
              .clip(CircleShape)
              .background(if (thresholdMet) colors.accentCyan else colors.insetSurface)
              .border(0.75.dp, colors.border.copy(alpha = 0.7f), CircleShape)
        )
        Icon(
          imageVector = if (isNext) Icons.Rounded.SkipNext else Icons.Rounded.SkipPrevious,
          contentDescription = if (isNext) "Skip to next track" else "Skip to previous track",
          tint = if (thresholdMet) colors.accentCyan else colors.primaryText,
          modifier = Modifier.size(20.dp),
        )
        Column {
          Text(
            text = if (isNext) "Next track" else "Previous track",
            style = MaterialTheme.typography.labelLarge,
            color = colors.primaryText,
          )
          Text(
            text = if (thresholdMet) "Release to skip" else "Swipe further",
            style = MaterialTheme.typography.labelSmall,
            color = if (thresholdMet) colors.accentCyan else colors.secondaryText,
          )
        }
      }
    }
  }
}

/**
 * Tactile skeuomorphic vertical volume meter HUD shown during vertical swipe volume adjustments.
 */
@Composable
fun SkeuoVerticalVolumeHud(
  visible: Boolean,
  volumeFraction: Float,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  val clamped = volumeFraction.coerceIn(0f, 1f)
  val percent = (clamped * 100f).roundToInt()

  AnimatedVisibility(
    visible = visible,
    enter = fadeIn() + slideInHorizontally(initialOffsetX = { it / 2 }),
    exit = fadeOut() + slideOutHorizontally(targetOffsetX = { it / 2 }),
    modifier = modifier,
  ) {
    SkeuoPanel(
      style = ChassisStyle.ELEVATED,
      cornerRadius = 22.dp,
      modifier = Modifier.testTag("player_vertical_volume_hud"),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(8.dp)
              .clip(CircleShape)
              .background(if (clamped > 0.01f) colors.accentCyan else colors.insetSurface)
              .border(0.75.dp, colors.border.copy(alpha = 0.7f), CircleShape)
        )

        Icon(
          imageVector =
            when {
              clamped <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeOff
              clamped < 0.45f -> Icons.AutoMirrored.Rounded.VolumeDown
              else -> Icons.AutoMirrored.Rounded.VolumeUp
            },
          contentDescription = "Volume $percent%",
          tint = if (clamped > 0.01f) colors.accentCyan else colors.secondaryText,
          modifier = Modifier.size(20.dp),
        )

        // Recessed machined vertical track with graduated ticks and metallic level cap
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier
              .width(34.dp)
              .height(140.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(colors.insetSurface)
              .border(0.8.dp, colors.border.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
              .padding(vertical = 8.dp),
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val trackW = 6.dp.toPx()
            val trackLeft = (size.width - trackW) / 2f
            val trackH = size.height

            // Tick marks on left & right of machined groove
            for (step in 1..4) {
              val y = trackH * (step / 5f)
              drawLine(
                color = colors.border.copy(alpha = 0.75f),
                start = Offset(4.dp.toPx(), y),
                end = Offset(trackLeft - 3.dp.toPx(), y),
                strokeWidth = 1.dp.toPx(),
              )
              drawLine(
                color = colors.border.copy(alpha = 0.75f),
                start = Offset(trackLeft + trackW + 3.dp.toPx(), y),
                end = Offset(size.width - 4.dp.toPx(), y),
                strokeWidth = 1.dp.toPx(),
              )
            }

            // Recessed groove
            drawRoundRect(
              color = colors.border.copy(alpha = 0.42f),
              topLeft = Offset(trackLeft, 0f),
              size = Size(trackW, trackH),
              cornerRadius = CornerRadius(trackW / 2f, trackW / 2f),
            )

            // Active illuminated fill
            val fillH = trackH * clamped
            if (fillH > 0.5f) {
              drawRoundRect(
                color = colors.accentCyan,
                topLeft = Offset(trackLeft, trackH - fillH),
                size = Size(trackW, fillH),
                cornerRadius = CornerRadius(trackW / 2f, trackW / 2f),
              )
            }

            // Machined metallic fader cap
            val capY = (trackH - fillH).coerceIn(4.dp.toPx(), trackH - 4.dp.toPx())
            drawRoundRect(
              color = colors.elevatedSurface,
              topLeft = Offset(trackLeft - 5.dp.toPx(), capY - 3.dp.toPx()),
              size = Size(trackW + 10.dp.toPx(), 6.dp.toPx()),
              cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
            )
            drawCircle(
              color = colors.accentCyan,
              radius = 1.5.dp.toPx(),
              center = Offset(size.width / 2f, capY),
            )
          }
        }

        Text(
          text = "$percent%",
          style = PlaybackTimestampStyle,
          color = colors.primaryText,
          modifier = Modifier.testTag("player_volume_hud_percent"),
        )
      }
    }
  }
}
