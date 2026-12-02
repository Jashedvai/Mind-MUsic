package com.example.feature.equalizer

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ChassisStyle
import com.example.core.designsystem.HardwareLed
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.SkeuoPanel
import com.example.domain.model.EqualizerBandState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Skeuomorphic 5-band equalizer hardware console with vertical calibrated faders.
 * Maps directly to Media3 [FiveBandEqualizerAudioProcessor] band levels (-15.0 dB to +15.0 dB).
 */
@Composable
fun SkeuoFiveBandEqualizer(
  bands: List<EqualizerBandState>,
  enabled: Boolean,
  onBandLevelChange: (bandIndex: Int, levelMb: Int) -> Unit,
  modifier: Modifier = Modifier,
  isMedia3ProcessorActive: Boolean = true,
) {
  val colors = LocalMindColors.current
  val bayShape = RoundedCornerShape(12.dp)

  SkeuoPanel(
    style = ChassisStyle.ELEVATED,
    cornerRadius = 16.dp,
    modifier = modifier.fillMaxWidth().testTag("skeuo_five_band_equalizer"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "5-band equalizer",
          style = MaterialTheme.typography.titleSmall,
          color = colors.primaryText,
        )
        HardwareLed(
          active = enabled && isMedia3ProcessorActive,
          label = if (enabled && isMedia3ProcessorActive) "Media3 DSP active" else "Bypassed",
        )
      }

      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(bayShape)
            .background(colors.insetSurface)
            .border(1.dp, colors.border, bayShape)
            .padding(horizontal = 8.dp, vertical = 12.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth(),
        ) {
          // Calibrated dB reference scale aligned to the vertical fader travel
          Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.width(36.dp).padding(end = 4.dp),
          ) {
            Spacer(modifier = Modifier.height(20.dp))
            Column(
              verticalArrangement = Arrangement.SpaceBetween,
              horizontalAlignment = Alignment.End,
              modifier = Modifier.height(176.dp).padding(vertical = 8.dp),
            ) {
              Text("+15", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
              Text("0 dB", style = MaterialTheme.typography.labelSmall, color = colors.primaryText)
              Text("-15", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
            }
            Spacer(modifier = Modifier.height(20.dp))
          }

          bands.take(5).forEach { band ->
            SkeuoBandFaderColumn(
              band = band,
              enabled = enabled,
              onBandLevelChange = onBandLevelChange,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = "Gain vs 0.0 dB flat curve",
          style = MaterialTheme.typography.labelSmall,
          color = colors.secondaryText,
        )
        Text(
          text = "-15.0 to +15.0 dB",
          style = MaterialTheme.typography.labelSmall,
          color = colors.secondaryText,
        )
      }
    }
  }
}

@Composable
private fun SkeuoBandFaderColumn(
  band: EqualizerBandState,
  enabled: Boolean,
  onBandLevelChange: (bandIndex: Int, levelMb: Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current
  val minMb = band.minLevelMb.toFloat()
  val maxMb = band.maxLevelMb.toFloat().coerceAtLeast(minMb + 1f)
  val clampedMb = band.levelMb.toFloat().coerceIn(minMb, maxMb)
  val targetFraction = ((clampedMb - minMb) / (maxMb - minMb)).coerceIn(0f, 1f)
  val isAdjusted = band.levelMb != 0

  var isDragging by remember { mutableStateOf(false) }
  var lastHapticBucket by remember { mutableIntStateOf(band.levelMb / 100) }

  val animatedFraction by
    animateFloatAsState(
      targetValue = targetFraction,
      animationSpec =
        spring(
          dampingRatio = Spring.DampingRatioNoBouncy,
          stiffness = if (isDragging) Spring.StiffnessHigh else Spring.StiffnessMedium,
        ),
      label = "eq_fader_${band.index}",
    )

  val dbText = String.format(Locale.US, "%+.1f", band.levelMb / 100f)

  fun updateFromY(pointerY: Float, totalHeightPx: Float, thumbHeightPx: Float) {
    val trackTop = thumbHeightPx / 2f
    val trackBottom = (totalHeightPx - thumbHeightPx / 2f).coerceAtLeast(trackTop + 1f)
    val fraction = (1f - ((pointerY - trackTop) / (trackBottom - trackTop))).coerceIn(0f, 1f)
    var nextMb = (minMb + fraction * (maxMb - minMb)).roundToInt()
    if (abs(nextMb) <= 40) {
      nextMb = 0
    }
    val bucket = nextMb / 100
    if (bucket != lastHapticBucket || (nextMb == 0 && band.levelMb != 0)) {
      lastHapticBucket = bucket
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    onBandLevelChange(band.index, nextMb.coerceIn(band.minLevelMb, band.maxLevelMb))
  }

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier.defaultMinSize(minWidth = 48.dp),
  ) {
    Text(
      text = dbText,
      style = MaterialTheme.typography.labelSmall,
      color = if (enabled && isAdjusted) colors.accentCyan else colors.secondaryText,
      maxLines = 1,
    )
    Spacer(modifier = Modifier.height(4.dp))

    Box(
      modifier =
        Modifier
          .defaultMinSize(minWidth = 48.dp)
          .fillMaxWidth()
          .height(176.dp)
          .testTag("eq_band_fader_${band.index}")
          .semantics {
            contentDescription = "${band.label} equalizer band $dbText dB"
            progressBarRangeInfo = ProgressBarRangeInfo(clampedMb, minMb..maxMb)
            setProgress { target ->
              onBandLevelChange(band.index, target.roundToInt().coerceIn(band.minLevelMb, band.maxLevelMb))
              true
            }
          }
          .pointerInput(band.index, enabled, band.minLevelMb, band.maxLevelMb) {
            if (!enabled) return@pointerInput
            detectTapGestures { offset ->
              val thumbH = 20.dp.toPx()
              updateFromY(offset.y, size.height.toFloat(), thumbH)
            }
          }
          .pointerInput(band.index, enabled, band.minLevelMb, band.maxLevelMb) {
            if (!enabled) return@pointerInput
            detectVerticalDragGestures(
              onDragStart = { startOffset ->
                isDragging = true
                val thumbH = 20.dp.toPx()
                updateFromY(startOffset.y, size.height.toFloat(), thumbH)
              },
              onDragEnd = { isDragging = false },
              onDragCancel = { isDragging = false },
              onVerticalDrag = { change, _ ->
                change.consume()
                val thumbH = 20.dp.toPx()
                updateFromY(change.position.y, size.height.toFloat(), thumbH)
              },
            )
          },
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val centerX = size.width / 2f
        val thumbW = 28.dp.toPx()
        val thumbH = 20.dp.toPx()
        val trackTop = thumbH / 2f
        val trackBottom = (size.height - thumbH / 2f).coerceAtLeast(trackTop + 1f)
        val trackLen = trackBottom - trackTop

        // Calibration tick lines across the slot
        val tickFractions = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        tickFractions.forEach { tick ->
          val y = trackBottom - tick * trackLen
          val isCenterZero = tick == 0.5f
          val halfWidth = if (isCenterZero) 18.dp.toPx() else 12.dp.toPx()
          drawLine(
            color = if (isCenterZero) colors.secondaryText.copy(alpha = 0.6f) else colors.border,
            start = Offset(centerX - halfWidth, y),
            end = Offset(centerX + halfWidth, y),
            strokeWidth = if (isCenterZero) 1.5.dp.toPx() else 1.dp.toPx(),
          )
        }

        // Recessed fader channel groove
        val slotW = 8.dp.toPx()
        val slotCorner = 4.dp.toPx()
        drawRoundRect(
          color = colors.background,
          topLeft = Offset(centerX - slotW / 2f, trackTop - 2.dp.toPx()),
          size = Size(slotW, trackLen + 4.dp.toPx()),
          cornerRadius = CornerRadius(slotCorner, slotCorner),
        )
        drawRoundRect(
          color = colors.border,
          topLeft = Offset(centerX - slotW / 2f, trackTop - 2.dp.toPx()),
          size = Size(slotW, trackLen + 4.dp.toPx()),
          cornerRadius = CornerRadius(slotCorner, slotCorner),
          style = Stroke(width = 1.dp.toPx()),
        )

        // Active gain indicator bar anchored at 0 dB center detent
        val zeroY = trackBottom - 0.5f * trackLen
        val thumbY = trackBottom - animatedFraction * trackLen
        if (abs(thumbY - zeroY) > 1.dp.toPx()) {
          val barTop = minOf(zeroY, thumbY)
          val barHeight = abs(thumbY - zeroY)
          val barW = 4.dp.toPx()
          drawRoundRect(
            color = if (enabled) colors.accentCyan else colors.secondaryText.copy(alpha = 0.4f),
            topLeft = Offset(centerX - barW / 2f, barTop),
            size = Size(barW, barHeight),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
          )
        }

        // Physical machined fader cap
        val capLeft = centerX - thumbW / 2f
        val capTop = thumbY - thumbH / 2f
        val capCorner = CornerRadius(4.dp.toPx(), 4.dp.toPx())

        // Neutral drop shadow beneath physical cap
        drawRoundRect(
          color = colors.shadowEdge,
          topLeft = Offset(capLeft, capTop + 2.dp.toPx()),
          size = Size(thumbW, thumbH),
          cornerRadius = capCorner,
        )

        // Cap chassis
        drawRoundRect(
          color = if (enabled) colors.elevatedSurface else colors.surface,
          topLeft = Offset(capLeft, capTop),
          size = Size(thumbW, thumbH),
          cornerRadius = capCorner,
        )
        drawRoundRect(
          color = if (enabled && isAdjusted) colors.accentCyan else colors.border,
          topLeft = Offset(capLeft, capTop),
          size = Size(thumbW, thumbH),
          cornerRadius = capCorner,
          style = Stroke(width = 1.dp.toPx()),
        )

        // Top specular bevel line
        drawLine(
          color = colors.highlightEdge,
          start = Offset(capLeft + 3.dp.toPx(), capTop + 1.dp.toPx()),
          end = Offset(capLeft + thumbW - 3.dp.toPx(), capTop + 1.dp.toPx()),
          strokeWidth = 1.dp.toPx(),
        )

        // Three horizontal grip ridges on the fader cap
        val gripHalfW = thumbW * 0.30f
        val centerRidgeColor =
          when {
            !enabled -> colors.border
            isAdjusted -> colors.accentCyan
            else -> colors.secondaryText
          }
        drawLine(
          color = colors.border,
          start = Offset(centerX - gripHalfW, thumbY - 4.dp.toPx()),
          end = Offset(centerX + gripHalfW, thumbY - 4.dp.toPx()),
          strokeWidth = 1.dp.toPx(),
        )
        drawLine(
          color = centerRidgeColor,
          start = Offset(centerX - gripHalfW, thumbY),
          end = Offset(centerX + gripHalfW, thumbY),
          strokeWidth = 2.dp.toPx(),
        )
        drawLine(
          color = colors.border,
          start = Offset(centerX - gripHalfW, thumbY + 4.dp.toPx()),
          end = Offset(centerX + gripHalfW, thumbY + 4.dp.toPx()),
          strokeWidth = 1.dp.toPx(),
        )
      }
    }

    Spacer(modifier = Modifier.height(4.dp))
    Text(
      text = band.label,
      style = MaterialTheme.typography.labelSmall,
      color = colors.primaryText,
      maxLines = 1,
    )
  }
}
