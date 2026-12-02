package com.example.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.domain.model.SleepTimerState
import com.example.domain.model.SourceType
import com.example.domain.model.formatPlaybackSpeed
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class ChassisStyle {
  ELEVATED,
  RECESSED,
  LIQUID_GLASS,
}

@Composable
fun SkeuoPanel(
  modifier: Modifier = Modifier,
  style: ChassisStyle = ChassisStyle.ELEVATED,
  cornerRadius: Dp = 16.dp,
  onClick: (() -> Unit)? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val colors = LocalMindColors.current
  val visual = LocalMindVisualSettings.current
  val resolvedCorner = if (cornerRadius == 16.dp) visual.uiCornerRadiusDp.dp else cornerRadius
  val shape: Shape = RoundedCornerShape(resolvedCorner)

  val backgroundColor =
    when (style) {
      ChassisStyle.ELEVATED -> colors.elevatedSurface.copy(alpha = visual.surfaceTransparency.coerceIn(0.55f, 0.98f))
      ChassisStyle.RECESSED -> colors.insetSurface.copy(alpha = (visual.surfaceTransparency * 0.85f).coerceIn(0.42f, 0.94f))
      ChassisStyle.LIQUID_GLASS -> colors.glassOverlay.copy(alpha = visual.surfaceTransparency.coerceIn(0.45f, 0.95f))
    }

  val borderColor =
    when (style) {
      ChassisStyle.LIQUID_GLASS -> colors.glassBorder
      else -> colors.border.copy(alpha = if (colors.isDark) 0.72f else 0.82f)
    }

  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by
    animateFloatAsState(
      targetValue = if (onClick != null && isPressed && !visual.reduceMotion) 0.985f else 1f,
      animationSpec =
        spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMedium,
        ),
      label = "panel_press_scale",
    )
  val animatedElevation by
    animateDpAsState(
      targetValue =
        when {
          style != ChassisStyle.ELEVATED -> 0.dp
          onClick != null && isPressed -> 0.dp
          else -> 3.dp
        },
      animationSpec = spring(stiffness = Spring.StiffnessMedium),
      label = "panel_elevation",
    )

  val clickModifier =
    if (onClick != null) {
      Modifier.clickable(
        interactionSource = interactionSource,
        indication = ripple(color = colors.accentCyan),
        onClick = onClick,
      )
    } else {
      Modifier
    }

  Box(
    modifier =
      modifier
        .graphicsLayer {
          if (onClick != null) {
            scaleX = pressScale
            scaleY = pressScale
          }
        }
        .then(
          if (style == ChassisStyle.ELEVATED) {
            Modifier.shadow(
              elevation = animatedElevation,
              shape = shape,
              ambientColor = colors.shadowEdge,
              spotColor = colors.shadowEdge,
            )
          } else {
            Modifier
          }
        )
        .clip(shape)
        .background(backgroundColor)
        .border(width = 0.85.dp, color = borderColor, shape = shape)
        .drawBehind {
          val radiusPx = resolvedCorner.toPx()
          if (style == ChassisStyle.RECESSED) {
            drawRoundRect(
              color = colors.shadowEdge.copy(alpha = if (colors.isDark) 0.20f else 0.06f),
              topLeft = Offset(0f, 0f),
              size = Size(size.width, 3.dp.toPx()),
              cornerRadius = CornerRadius(radiusPx, radiusPx),
            )
          } else {
            val edgeAlpha = (0.10f + visual.glassIntensity * 0.20f).coerceIn(0.08f, 0.45f)
            drawLine(
              color = colors.highlightEdge.copy(alpha = edgeAlpha),
              start = Offset(radiusPx, 1.dp.toPx()),
              end = Offset((size.width - radiusPx).coerceAtLeast(radiusPx), 1.dp.toPx()),
              strokeWidth = 1.dp.toPx(),
            )
          }
        }
        .then(clickModifier),
    content = content,
  )
}

@Composable
fun SkeuoPhysicalButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 56.dp,
  isPrimaryAccent: Boolean = false,
  isActive: Boolean = false,
  enabled: Boolean = true,
  contentDescription: String? = null,
  icon: ImageVector,
) {
  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val shape = RoundedCornerShape(12.dp)

  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.92f else 1f,
      animationSpec =
        spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMedium,
        ),
      label = "physical_btn_scale",
    )

  val activeTint by
    animateColorAsState(
      targetValue =
        when {
          !enabled -> colors.secondaryText.copy(alpha = 0.4f)
          isPrimaryAccent -> if (colors.isDark) Color(0xFF0A0A0B) else Color.White
          isActive -> colors.accentCyan
          else -> colors.primaryText
        },
      label = "physical_btn_tint",
    )

  val surfaceColor =
    when {
      isPrimaryAccent -> colors.accentCyan
      isPressed -> colors.insetSurface
      else -> colors.elevatedSurface
    }

  val borderColor =
    when {
      isPrimaryAccent -> colors.accentCyan
      isActive -> colors.accentCyan
      else -> colors.border
    }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .size(size)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .shadow(
          elevation = if (isPressed || !enabled) 0.dp else 4.dp,
          shape = shape,
          ambientColor = colors.shadowEdge,
          spotColor = colors.shadowEdge,
        )
        .clip(shape)
        .background(surfaceColor)
        .border(width = 1.dp, color = borderColor, shape = shape)
        .clickable(
          enabled = enabled,
          interactionSource = interactionSource,
          indication = ripple(bounded = true, color = colors.accentCyan),
          role = Role.Button,
          onClickLabel = contentDescription,
        ) {
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onClick()
        },
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = activeTint,
      modifier = Modifier.size(size * 0.44f),
    )
  }
}

@Composable
fun SkeuoSpeedSelector(
  speed: Float,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  showComparison: Boolean = false,
) {
  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val isAdjusted = kotlin.math.abs(speed - 1.0f) > 0.01f
  val shape = RoundedCornerShape(8.dp)

  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.92f else 1f,
      animationSpec =
        spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMedium,
        ),
      label = "speed_selector_scale",
    )

  val formatted = formatPlaybackSpeed(speed)
  val borderColor by
    animateColorAsState(
      targetValue = if (isAdjusted) colors.accentCyan else colors.border,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "speed_selector_border",
    )

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier =
      modifier
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .shadow(
          elevation = if (isPressed) 0.dp else 4.dp,
          shape = shape,
          ambientColor = colors.shadowEdge,
          spotColor = colors.shadowEdge,
        )
        .clip(shape)
        .background(if (isPressed) colors.insetSurface else colors.elevatedSurface)
        .border(width = 1.dp, color = borderColor, shape = shape)
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(bounded = true, color = colors.accentCyan),
          role = Role.Button,
          onClickLabel = "Playback speed $formatted, compared to 1.0x",
        ) {
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onClick()
        }
        .padding(horizontal = 8.dp, vertical = 4.dp),
  ) {
    Text(
      text = formatted,
      style = MaterialTheme.typography.labelMedium,
      color = if (isAdjusted) colors.accentCyan else colors.primaryText,
    )
    if (showComparison && isAdjusted) {
      Text(
        text = "vs 1.0x",
        style = MaterialTheme.typography.labelSmall,
        color = colors.secondaryText,
      )
    }
  }
}

@Composable
fun SkeuoChipButton(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leadingIcon: ImageVector? = null,
) {
  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current
  val shape = RoundedCornerShape(8.dp)
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val chipScale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.95f else 1f,
      animationSpec =
        spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMedium,
        ),
      label = "chip_scale",
    )
  val borderColor by
    animateColorAsState(
      targetValue = if (selected) colors.accentCyan else colors.border,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "chip_border",
    )
  val contentColor by
    animateColorAsState(
      targetValue = if (selected) colors.accentCyan else colors.primaryText,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "chip_content",
    )

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center,
    modifier =
      modifier
        .defaultMinSize(minHeight = 40.dp)
        .graphicsLayer {
          scaleX = chipScale
          scaleY = chipScale
        }
        .clip(shape)
        .background(if (selected) colors.insetSurface else colors.elevatedSurface)
        .border(width = 1.dp, color = borderColor, shape = shape)
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(color = colors.accentCyan),
        ) {
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onClick()
        }
        .padding(horizontal = 12.dp, vertical = 8.dp),
  ) {
    if (leadingIcon != null) {
      Icon(
        imageVector = leadingIcon,
        contentDescription = null,
        tint = if (selected) colors.accentCyan else colors.secondaryText,
        modifier = Modifier.size(16.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelLarge,
      color = contentColor,
    )
  }
}

@Composable
fun SkeuoKeycap(
  label: String,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  val shape = RoundedCornerShape(4.dp)
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .clip(shape)
        .background(colors.insetSurface)
        .border(width = 1.dp, color = colors.border, shape = shape)
        .padding(horizontal = 8.dp, vertical = 4.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = colors.secondaryText,
    )
  }
}

@Composable
fun SourceBadge(
  sourceType: SourceType,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  val (label, dotColor) =
    when (sourceType) {
      SourceType.LOCAL -> "Local" to colors.accentCyan
      SourceType.YOUTUBE_EMBEDDED -> "YouTube" to colors.secondaryText
      SourceType.LICENSED_STREAMING -> "Licensed" to colors.secondaryText
    }
  val shape = RoundedCornerShape(4.dp)

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier =
      modifier
        .clip(shape)
        .background(colors.insetSurface)
        .border(1.dp, colors.border, shape)
        .padding(horizontal = 8.dp, vertical = 4.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(8.dp)
          .clip(RoundedCornerShape(4.dp))
          .background(dotColor)
    )
    Spacer(modifier = Modifier.width(4.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = colors.secondaryText,
    )
  }
}

@Composable
fun HardwareLed(
  active: Boolean,
  label: String,
  modifier: Modifier = Modifier,
  activeColor: Color? = null,
) {
  val colors = LocalMindColors.current
  val ledColor = if (active) (activeColor ?: colors.accentCyan) else colors.border
  val ledShape = RoundedCornerShape(4.dp)
  Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
    Box(
      modifier =
        Modifier
          .size(8.dp)
          .clip(ledShape)
          .background(ledColor)
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = if (active) colors.primaryText else colors.secondaryText,
    )
  }
}

/**
 * Interactive rotary potentiometer knob.
 * Supports circular touch gestures, haptic step detents, and screen-reader accessibility actions.
 */
@Composable
fun RotaryVolumeKnob(
  volumeFraction: Float,
  onVolumeChange: (Float) -> Unit,
  modifier: Modifier = Modifier,
  knobSize: Dp = 112.dp,
  label: String = "Master gain",
) {
  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current
  val clamped = volumeFraction.coerceIn(0f, 1f)
  var lastHapticBucket by remember { mutableFloatStateOf((clamped * 20).roundToInt().toFloat()) }

  val startAngleDeg = 135f
  val sweepMaxDeg = 270f
  val currentAngleDeg = startAngleDeg + clamped * sweepMaxDeg
  val percent = (clamped * 100).roundToInt()

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier,
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier
          .size(knobSize)
          .testTag("rotary_volume_knob")
          .semantics {
            contentDescription = "$label $percent percent"
            progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
            setProgress { target ->
              onVolumeChange(target.coerceIn(0f, 1f))
              true
            }
          }
          .pointerInput(Unit) {
            detectDragGestures { change, _ ->
              change.consume()
              val center = Offset(size.width / 2f, size.height / 2f)
              val dx = change.position.x - center.x
              val dy = change.position.y - center.y
              var angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
              if (angleDeg < 0f) angleDeg += 360f
              var relative = angleDeg - startAngleDeg
              if (relative < 0f) relative += 360f
              val fraction =
                when {
                  relative <= sweepMaxDeg -> relative / sweepMaxDeg
                  relative <= sweepMaxDeg + 45f -> 1f
                  else -> 0f
                }.coerceIn(0f, 1f)

              val bucket = (fraction * 20).roundToInt().toFloat()
              if (bucket != lastHapticBucket) {
                lastHapticBucket = bucket
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
              onVolumeChange(fraction)
            }
          },
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val strokeWidth = 4.dp.toPx()
        val arcPadding = 8.dp.toPx()
        val arcSize = Size(size.width - arcPadding * 2, size.height - arcPadding * 2)
        val topLeft = Offset(arcPadding, arcPadding)

        // Track groove
        drawArc(
          color = colors.insetSurface,
          startAngle = startAngleDeg,
          sweepAngle = sweepMaxDeg,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )

        // Single accent arc
        if (clamped > 0.01f) {
          drawArc(
            color = colors.accentCyan,
            startAngle = startAngleDeg,
            sweepAngle = sweepMaxDeg * clamped,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
          )
        }

        // Physical dial cap
        val capRadius = size.minDimension * 0.34f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
          color = colors.elevatedSurface,
          radius = capRadius,
          center = center,
        )
        drawCircle(
          color = colors.border,
          radius = capRadius,
          center = center,
          style = Stroke(width = 1.dp.toPx()),
        )

        // Indicator notch
        val rad = currentAngleDeg * (PI / 180.0)
        val innerR = capRadius * 0.35f
        val outerR = capRadius * 0.80f
        drawLine(
          color = colors.accentCyan,
          start = Offset(
            center.x + (innerR * cos(rad)).toFloat(),
            center.y + (innerR * sin(rad)).toFloat(),
          ),
          end = Offset(
            center.x + (outerR * cos(rad)).toFloat(),
            center.y + (outerR * sin(rad)).toFloat(),
          ),
          strokeWidth = 4.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }
    }
    Text(
      text = "$label · $percent%",
      style = MaterialTheme.typography.labelMedium,
      color = colors.secondaryText,
    )
  }
}

/**
 * Physical non-pill rocker switch with recessed housing, spring-sliding machined cap,
 * center notch, and tactile haptic click.
 */
@Composable
fun SkeuoToggleSwitch(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  contentDescription: String? = null,
) {
  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current
  val trackShape = RoundedCornerShape(8.dp)
  val capShape = RoundedCornerShape(6.dp)

  val thumbOffset by
    animateDpAsState(
      targetValue = if (checked) 24.dp else 0.dp,
      animationSpec =
        spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessMedium,
        ),
      label = "skeuo_switch_offset",
    )
  val trackBorder by
    animateColorAsState(
      targetValue = if (checked && enabled) colors.accentCyan else colors.border,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "skeuo_switch_border",
    )

  Box(
    contentAlignment = Alignment.CenterStart,
    modifier =
      modifier
        .defaultMinSize(minWidth = 56.dp, minHeight = 48.dp)
        .semantics {
          toggleableState = if (checked) ToggleableState.On else ToggleableState.Off
          if (contentDescription != null) {
            this.contentDescription = contentDescription
          }
        }
        .clickable(
          enabled = enabled,
          role = Role.Switch,
          onClickLabel = contentDescription,
        ) {
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onCheckedChange(!checked)
        },
  ) {
    Box(
      contentAlignment = Alignment.CenterStart,
      modifier =
        Modifier
          .width(56.dp)
          .height(32.dp)
          .clip(trackShape)
          .background(colors.insetSurface)
          .border(1.dp, trackBorder, trackShape)
          .padding(3.dp),
    ) {
      // Status indicator dot on the recessed left side when active
      if (checked && enabled) {
        Box(
          modifier =
            Modifier
              .padding(start = 6.dp)
              .size(6.dp)
              .clip(RoundedCornerShape(2.dp))
              .background(colors.accentCyan)
        )
      }

      // Machined rectangular switch cap
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier
            .offset(x = thumbOffset)
            .width(26.dp)
            .height(26.dp)
            .shadow(
              elevation = if (enabled) 3.dp else 0.dp,
              shape = capShape,
              ambientColor = colors.shadowEdge,
              spotColor = colors.shadowEdge,
            )
            .clip(capShape)
            .background(if (enabled) colors.elevatedSurface else colors.surface)
            .border(1.dp, if (checked && enabled) colors.accentCyan else colors.border, capShape),
      ) {
        Box(
          modifier =
            Modifier
              .width(2.dp)
              .height(10.dp)
              .clip(RoundedCornerShape(1.dp))
              .background(if (checked && enabled) colors.accentCyan else colors.secondaryText)
        )
      }
    }
  }
}

/**
 * Physical horizontal machined fader slider with recessed channel, tick marks,
 * single-accent active trace, and tactile haptic detents.
 */
@Composable
fun SkeuoHorizontalSlider(
  value: Float,
  onValueChange: (Float) -> Unit,
  valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  onValueChangeFinished: () -> Unit = {},
  contentDescription: String = "Slider",
) {
  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current
  val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
  val clamped = value.coerceIn(valueRange.start, valueRange.endInclusive)
  val targetFraction = ((clamped - valueRange.start) / span).coerceIn(0f, 1f)
  var isDragging by remember { mutableStateOf(false) }
  var lastBucket by remember { mutableIntStateOf((targetFraction * 20).roundToInt()) }

  val animatedFraction by
    animateFloatAsState(
      targetValue = targetFraction,
      animationSpec =
        spring(
          dampingRatio = Spring.DampingRatioNoBouncy,
          stiffness = if (isDragging) Spring.StiffnessHigh else Spring.StiffnessMedium,
        ),
      label = "horizontal_fader_fraction",
    )

  fun emitFromX(pointerX: Float, totalWidthPx: Float, thumbWidthPx: Float) {
    val startX = thumbWidthPx / 2f
    val endX = (totalWidthPx - thumbWidthPx / 2f).coerceAtLeast(startX + 1f)
    val frac = ((pointerX - startX) / (endX - startX)).coerceIn(0f, 1f)
    val bucket = (frac * 20).roundToInt()
    if (bucket != lastBucket) {
      lastBucket = bucket
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    onValueChange((valueRange.start + frac * span).coerceIn(valueRange.start, valueRange.endInclusive))
  }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 48.dp)
        .height(48.dp)
        .semantics {
          this.contentDescription = contentDescription
          progressBarRangeInfo = ProgressBarRangeInfo(clamped, valueRange)
          setProgress { target ->
            onValueChange(target.coerceIn(valueRange.start, valueRange.endInclusive))
            true
          }
        }
        .pointerInput(enabled, valueRange) {
          if (!enabled) return@pointerInput
          detectTapGestures { offset ->
            emitFromX(offset.x, size.width.toFloat(), 24.dp.toPx())
            onValueChangeFinished()
          }
        }
        .pointerInput(enabled, valueRange) {
          if (!enabled) return@pointerInput
          detectHorizontalDragGestures(
            onDragStart = { startOffset ->
              isDragging = true
              emitFromX(startOffset.x, size.width.toFloat(), 24.dp.toPx())
            },
            onDragEnd = {
              isDragging = false
              onValueChangeFinished()
            },
            onDragCancel = {
              isDragging = false
              onValueChangeFinished()
            },
            onHorizontalDrag = { change, _ ->
              change.consume()
              emitFromX(change.position.x, size.width.toFloat(), 24.dp.toPx())
            },
          )
        },
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val centerY = size.height / 2f
      val thumbW = 24.dp.toPx()
      val thumbH = 28.dp.toPx()
      val trackStart = thumbW / 2f
      val trackEnd = (size.width - thumbW / 2f).coerceAtLeast(trackStart + 1f)
      val trackLen = trackEnd - trackStart

      // Calibration ticks
      listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { tick ->
        val x = trackStart + tick * trackLen
        drawLine(
          color = colors.border,
          start = Offset(x, centerY - 12.dp.toPx()),
          end = Offset(x, centerY + 12.dp.toPx()),
          strokeWidth = 1.dp.toPx(),
        )
      }

      // Recessed groove
      val grooveH = 8.dp.toPx()
      val grooveCorner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
      drawRoundRect(
        color = colors.insetSurface,
        topLeft = Offset(trackStart, centerY - grooveH / 2f),
        size = Size(trackLen, grooveH),
        cornerRadius = grooveCorner,
      )
      drawRoundRect(
        color = colors.border,
        topLeft = Offset(trackStart, centerY - grooveH / 2f),
        size = Size(trackLen, grooveH),
        cornerRadius = grooveCorner,
        style = Stroke(width = 1.dp.toPx()),
      )

      // Active accent trace
      val activeWidth = (trackLen * animatedFraction).coerceAtLeast(0f)
      if (activeWidth > 2.dp.toPx()) {
        drawRoundRect(
          color = if (enabled) colors.accentCyan else colors.secondaryText.copy(alpha = 0.4f),
          topLeft = Offset(trackStart, centerY - 2.dp.toPx()),
          size = Size(activeWidth, 4.dp.toPx()),
          cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
        )
      }

      // Physical machined cap
      val thumbX = trackStart + animatedFraction * trackLen
      val capLeft = thumbX - thumbW / 2f
      val capTop = centerY - thumbH / 2f
      val capCorner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

      drawRoundRect(
        color = colors.shadowEdge,
        topLeft = Offset(capLeft, capTop + 2.dp.toPx()),
        size = Size(thumbW, thumbH),
        cornerRadius = capCorner,
      )
      drawRoundRect(
        color = if (enabled) colors.elevatedSurface else colors.surface,
        topLeft = Offset(capLeft, capTop),
        size = Size(thumbW, thumbH),
        cornerRadius = capCorner,
      )
      drawRoundRect(
        color = if (enabled && animatedFraction > 0.01f) colors.accentCyan else colors.border,
        topLeft = Offset(capLeft, capTop),
        size = Size(thumbW, thumbH),
        cornerRadius = capCorner,
        style = Stroke(width = 1.dp.toPx()),
      )
      drawLine(
        color = if (enabled) colors.accentCyan else colors.secondaryText,
        start = Offset(thumbX, centerY - thumbH * 0.25f),
        end = Offset(thumbX, centerY + thumbH * 0.25f),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
      )
    }
  }
}

/**
 * Physical rotary countdown dial for configuring the sleep timer (0..90 minutes).
 */
@Composable
fun SkeuoSleepTimerDial(
  minutes: Int,
  onMinutesChange: (Int) -> Unit,
  modifier: Modifier = Modifier,
  maxMinutes: Int = 90,
  dialSize: Dp = 180.dp,
) {
  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current
  val clampedMin = minutes.coerceIn(0, maxMinutes)
  val fraction = clampedMin.toFloat() / maxMinutes.toFloat().coerceAtLeast(1f)
  val startAngleDeg = 135f
  val sweepMaxDeg = 270f
  val currentAngleDeg = startAngleDeg + fraction * sweepMaxDeg
  var lastMinuteBucket by remember { mutableIntStateOf(clampedMin) }

  fun updateFromOffset(pos: Offset, width: Float, height: Float) {
    val center = Offset(width / 2f, height / 2f)
    val dx = pos.x - center.x
    val dy = pos.y - center.y
    var angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
    if (angleDeg < 0f) angleDeg += 360f
    var relative = angleDeg - startAngleDeg
    if (relative < 0f) relative += 360f
    val rawFrac =
      when {
        relative <= sweepMaxDeg -> relative / sweepMaxDeg
        relative <= sweepMaxDeg + 45f -> 1f
        else -> 0f
      }.coerceIn(0f, 1f)
    val nextMin = (rawFrac * maxMinutes).roundToInt().coerceIn(0, maxMinutes)
    if (nextMin != lastMinuteBucket) {
      lastMinuteBucket = nextMin
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    onMinutesChange(nextMin)
  }

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier,
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier
          .size(dialSize)
          .testTag("sleep_timer_dial")
          .semantics {
            contentDescription = "Sleep timer dial $clampedMin minutes"
            progressBarRangeInfo = ProgressBarRangeInfo(clampedMin.toFloat(), 0f..maxMinutes.toFloat())
            setProgress { target ->
              onMinutesChange(target.roundToInt().coerceIn(0, maxMinutes))
              true
            }
          }
          .pointerInput(maxMinutes) {
            detectTapGestures { offset ->
              updateFromOffset(offset, size.width.toFloat(), size.height.toFloat())
            }
          }
          .pointerInput(maxMinutes) {
            detectDragGestures { change, _ ->
              change.consume()
              updateFromOffset(change.position, size.width.toFloat(), size.height.toFloat())
            }
          },
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val strokeWidth = 6.dp.toPx()
        val arcPadding = 16.dp.toPx()
        val arcSize = Size(size.width - arcPadding * 2, size.height - arcPadding * 2)
        val topLeft = Offset(arcPadding, arcPadding)

        // Dial perimeter tick marks every 5 minutes
        val tickSteps = maxMinutes / 5
        for (step in 0..tickSteps) {
          val tickFrac = step.toFloat() / tickSteps.toFloat()
          val rad = (startAngleDeg + tickFrac * sweepMaxDeg) * (PI / 180.0)
          val isMajor = step % 3 == 0
          val rOuter = size.minDimension / 2f - 4.dp.toPx()
          val rInner = rOuter - if (isMajor) 8.dp.toPx() else 4.dp.toPx()
          drawLine(
            color = if (isMajor) colors.secondaryText else colors.border,
            start = Offset(
              center.x + (rInner * cos(rad)).toFloat(),
              center.y + (rInner * sin(rad)).toFloat(),
            ),
            end = Offset(
              center.x + (rOuter * cos(rad)).toFloat(),
              center.y + (rOuter * sin(rad)).toFloat(),
            ),
            strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
            cap = StrokeCap.Round,
          )
        }

        // Recessed dial arc groove
        drawArc(
          color = colors.insetSurface,
          startAngle = startAngleDeg,
          sweepAngle = sweepMaxDeg,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )

        // Single accent arc
        if (fraction > 0.01f) {
          drawArc(
            color = colors.accentCyan,
            startAngle = startAngleDeg,
            sweepAngle = sweepMaxDeg * fraction,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
          )
        }

        // Physical machined dial rotor
        val capRadius = size.minDimension * 0.31f
        drawCircle(
          color = colors.shadowEdge,
          radius = capRadius,
          center = center + Offset(0f, 3.dp.toPx()),
        )
        drawCircle(
          color = colors.elevatedSurface,
          radius = capRadius,
          center = center,
        )
        drawCircle(
          color = if (clampedMin > 0) colors.accentCyan else colors.border,
          radius = capRadius,
          center = center,
          style = Stroke(width = 1.dp.toPx()),
        )

        // Indicator pointer notch
        val rad = currentAngleDeg * (PI / 180.0)
        val innerR = capRadius * 0.45f
        val outerR = capRadius * 0.86f
        drawLine(
          color = if (clampedMin > 0) colors.accentCyan else colors.secondaryText,
          start = Offset(
            center.x + (innerR * cos(rad)).toFloat(),
            center.y + (innerR * sin(rad)).toFloat(),
          ),
          end = Offset(
            center.x + (outerR * cos(rad)).toFloat(),
            center.y + (outerR * sin(rad)).toFloat(),
          ),
          strokeWidth = 3.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }

      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = if (clampedMin == 0) "Off" else "$clampedMin min",
          style = MaterialTheme.typography.titleLarge,
          color = if (clampedMin > 0) colors.accentCyan else colors.primaryText,
        )
        Text(
          text = if (clampedMin > 0) "vs 0 min" else "Rotate dial",
          style = MaterialTheme.typography.labelSmall,
          color = colors.secondaryText,
        )
      }
    }
  }
}

/**
 * Skeuomorphic dialog housing the Sleep Timer rotary dial, quick detents, and fade-out switch.
 */
@Composable
fun SleepTimerDialDialog(
  sleepTimerState: SleepTimerState,
  onStartSleepTimer: (Int, Boolean) -> Unit,
  onStopAfterTrack: (Boolean) -> Unit,
  onCancelSleepTimer: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current
  val initialMinutes =
    if (sleepTimerState.isActive && sleepTimerState.remainingSeconds > 0L) {
      ((sleepTimerState.remainingSeconds + 59L) / 60L).toInt().coerceIn(1, 90)
    } else {
      30
    }
  var dialMinutes by remember { mutableIntStateOf(initialMinutes) }
  var fadeOut by remember { mutableStateOf(sleepTimerState.fadeOutEnabled) }

  Dialog(onDismissRequest = onDismiss) {
    SkeuoPanel(
      style = ChassisStyle.ELEVATED,
      cornerRadius = 16.dp,
      modifier = Modifier.fillMaxWidth().testTag("sleep_timer_dialog"),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(16.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = colors.accentCyan)
            Text("Sleep timer", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
          }
          if (sleepTimerState.isActive) {
            val statusText =
              if (sleepTimerState.stopAfterCurrentTrack) "End of track"
              else "${sleepTimerState.remainingSeconds / 60}m ${sleepTimerState.remainingSeconds % 60}s"
            Text(statusText, style = MaterialTheme.typography.labelMedium, color = colors.accentCyan)
          }
        }

        SkeuoSleepTimerDial(
          minutes = dialMinutes,
          onMinutesChange = { dialMinutes = it },
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          listOf(15, 30, 45, 60).forEach { preset ->
            SkeuoChipButton(
              label = "${preset}m",
              selected = dialMinutes == preset,
              onClick = { dialMinutes = preset },
              modifier = Modifier.weight(1f).testTag("sleep_preset_${preset}m"),
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Fade out before stop", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
          SkeuoToggleSwitch(
            checked = fadeOut,
            onCheckedChange = { fadeOut = it },
            contentDescription = "Fade out before sleep stop",
            modifier = Modifier.testTag("sleep_fade_out_switch"),
          )
        }

        SkeuoChipButton(
          label = "Stop after current track",
          selected = sleepTimerState.stopAfterCurrentTrack,
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onStopAfterTrack(true)
            onDismiss()
          },
          modifier = Modifier.fillMaxWidth().testTag("sleep_stop_after_track_btn"),
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          if (sleepTimerState.isActive) {
            SkeuoChipButton(
              label = "Turn off",
              selected = false,
              onClick = {
                onCancelSleepTimer()
                onDismiss()
              },
              modifier = Modifier.weight(1f).testTag("sleep_turn_off_btn"),
            )
          } else {
            SkeuoChipButton(
              label = "Close",
              selected = false,
              onClick = onDismiss,
              modifier = Modifier.weight(1f).testTag("sleep_close_btn"),
            )
          }
          SkeuoChipButton(
            label = if (dialMinutes > 0) "Start ${dialMinutes}m" else "Turn off",
            selected = dialMinutes > 0,
            onClick = {
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              if (dialMinutes > 0) {
                onStartSleepTimer(dialMinutes, fadeOut)
              } else {
                onCancelSleepTimer()
              }
              onDismiss()
            },
            modifier = Modifier.weight(1f).testTag("sleep_start_btn"),
          )
        }
      }
    }
  }
}

/**
 * Compact neutral real-time waveform strip synced to [PlaybackState.visualizerSamples].
 */
@Composable
fun RealtimeWaveformStrip(
  samples: List<Float>,
  isPlaying: Boolean,
  isLiveFft: Boolean,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  val safeSamples = if (samples.isEmpty()) List(24) { 0.08f } else samples
  val shape = RoundedCornerShape(8.dp)

  Column(
    verticalArrangement = Arrangement.spacedBy(4.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .clip(shape)
        .background(colors.insetSurface)
        .border(1.dp, colors.border, shape)
        .padding(horizontal = 8.dp, vertical = 8.dp)
        .semantics(mergeDescendants = true) {}
        .testTag("playback_bar_waveform_canvas"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth(),
    ) {
      HardwareLed(
        active = isPlaying,
        label = if (isLiveFft) "Live FFT waveform" else "Synced waveform",
      )
      Text(
        text = if (isPlaying) "Active" else "Standby",
        style = MaterialTheme.typography.labelSmall,
        color = colors.secondaryText,
      )
    }

    Canvas(modifier = Modifier.fillMaxWidth().height(36.dp)) {
      val midY = size.height / 2f
      drawLine(
        color = colors.border,
        start = Offset(0f, midY),
        end = Offset(size.width, midY),
        strokeWidth = 1.dp.toPx(),
      )

      val path = Path()
      val count = safeSamples.size.coerceAtLeast(2)
      val stepX = size.width / (count - 1).toFloat()
      safeSamples.forEachIndexed { idx, amp ->
        val clamped = amp.coerceIn(0.05f, 1f)
        val sign = if (idx % 2 == 0) -1f else 1f
        val y = midY + sign * clamped * (size.height * 0.44f)
        val x = idx * stepX
        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
      }
      drawPath(
        path = path,
        color = if (isPlaying) colors.accentCyan else colors.secondaryText,
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
      )
    }
  }
}
