package com.example.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.ButtonAppearance
import kotlin.math.roundToInt

/**
 * Translucent liquid glass container with calibrated specular edge highlight,
 * soft ambient elevation, and Master Grid / Appearance token sensitivity.
 */
@Composable
fun LiquidGlassSurface(
  modifier: Modifier = Modifier,
  cornerRadius: Dp? = null,
  elevated: Boolean = true,
  onClick: (() -> Unit)? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val colors = LocalMindColors.current
  val visual = LocalMindVisualSettings.current
  val effectiveCorner = cornerRadius ?: visual.uiCornerRadiusDp.dp
  val shape: Shape = RoundedCornerShape(effectiveCorner)

  val surfaceAlpha =
    if (elevated) {
      visual.surfaceTransparency.coerceIn(0.45f, 0.96f)
    } else {
      (visual.surfaceTransparency * 0.72f).coerceIn(0.32f, 0.85f)
    }
  val fillColor =
    if (elevated) {
      colors.surface.copy(alpha = surfaceAlpha)
    } else {
      colors.insetSurface.copy(alpha = surfaceAlpha)
    }
  val glassBorderAlpha = (0.14f + visual.glassIntensity * 0.24f).coerceIn(0.12f, 0.48f)
  val borderColor =
    if (colors.isDark) {
      colors.primaryText.copy(alpha = glassBorderAlpha * 0.45f)
    } else {
      colors.border.copy(alpha = (0.55f + visual.glassIntensity * 0.30f).coerceIn(0.4f, 0.9f))
    }

  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by
    animateFloatAsState(
      targetValue =
        if (onClick != null && isPressed && !visual.reduceMotion) 0.985f else 1f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      label = "liquid_glass_press_scale",
    )

  val clickMod =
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
          scaleX = scale
          scaleY = scale
        }
        .then(
          if (elevated) {
            Modifier.shadow(
              elevation = if (colors.isDark) 8.dp else 4.dp,
              shape = shape,
              ambientColor = colors.shadowEdge,
              spotColor = colors.shadowEdge,
            )
          } else {
            Modifier
          }
        )
        .clip(shape)
        .background(
          brush =
            Brush.verticalGradient(
              colors =
                listOf(
                  fillColor.copy(alpha = (surfaceAlpha + 0.06f).coerceAtMost(0.98f)),
                  fillColor,
                ),
            ),
        )
        .border(width = 0.85.dp, color = borderColor, shape = shape)
        .drawBehind {
          val edgeAlpha = (0.12f + visual.glassIntensity * 0.24f).coerceIn(0.08f, 0.55f)
          val inset = effectiveCorner.toPx().coerceAtMost(size.width * 0.45f)
          drawLine(
            color = colors.highlightEdge.copy(alpha = edgeAlpha),
            start = Offset(inset, 1.dp.toPx()),
            end = Offset((size.width - inset).coerceAtLeast(inset), 1.dp.toPx()),
            strokeWidth = 1.dp.toPx(),
          )
        }
        .then(clickMod),
    content = content,
  )
}

/**
 * Persistent top-right three-dot overflow trigger with >= 48.dp touch target and tactile click.
 */
@Composable
fun ThreeDotOverflowButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  contentDescription: String = "More options and customization",
) {
  val colors = LocalMindColors.current
  val visual = LocalMindVisualSettings.current
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (isPressed && !visual.reduceMotion) 0.92f else 1f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      label = "three_dot_scale",
    )

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .size(48.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .clip(CircleShape)
        .background(
          if (visual.buttonAppearance == ButtonAppearance.FLAT_MINIMAL) {
            Color.Transparent
          } else {
            colors.surface.copy(alpha = (visual.surfaceTransparency * 0.72f).coerceIn(0.35f, 0.88f))
          },
        )
        .then(
          if (visual.buttonAppearance != ButtonAppearance.FLAT_MINIMAL) {
            Modifier.border(
              width = 0.8.dp,
              color = colors.glassBorder.copy(alpha = (0.28f + visual.glassIntensity * 0.3f).coerceIn(0.2f, 0.7f)),
              shape = CircleShape,
            )
          } else {
            Modifier
          },
        )
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(bounded = true, color = colors.accentCyan),
          role = Role.Button,
          onClickLabel = contentDescription,
        ) {
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onClick()
        }
        .testTag("more_overflow_btn"),
  ) {
    Icon(
      imageVector = Icons.Rounded.MoreVert,
      contentDescription = contentDescription,
      tint = colors.primaryText,
      modifier = Modifier.size(22.dp),
    )
  }
}

/**
 * Tactile Liquid Glass circular / soft-capsule transport button for the centered Now Playing cluster.
 */
@Composable
fun LiquidGlassTransportButton(
  onClick: () -> Unit,
  icon: ImageVector,
  contentDescription: String,
  modifier: Modifier = Modifier,
  buttonSize: Dp = 52.dp,
  iconSize: Dp = 24.dp,
  isPrimaryPlay: Boolean = false,
  isActive: Boolean = false,
  enabled: Boolean = true,
) {
  val colors = LocalMindColors.current
  val visual = LocalMindVisualSettings.current
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val scale by
    animateFloatAsState(
      targetValue = if (isPressed && !visual.reduceMotion) 0.91f else 1f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      label = "transport_btn_scale",
    )

  val tint by
    animateColorAsState(
      targetValue =
        when {
          !enabled -> colors.secondaryText.copy(alpha = 0.35f)
          isPrimaryPlay -> if (colors.isDark) Color(0xFF090C12) else Color.White
          isActive -> colors.accentCyan
          else -> colors.primaryText
        },
      label = "transport_btn_tint",
    )

  val shape: Shape =
    when (visual.buttonAppearance) {
      ButtonAppearance.LIQUID_GLASS, ButtonAppearance.FLAT_MINIMAL -> CircleShape
      ButtonAppearance.TACTILE_HARDWARE -> RoundedCornerShape(16.dp)
    }

  val containerColor =
    when {
      isPrimaryPlay -> colors.accentCyan
      visual.buttonAppearance == ButtonAppearance.FLAT_MINIMAL -> Color.Transparent
      isPressed -> colors.insetSurface.copy(alpha = 0.92f)
      else -> colors.elevatedSurface.copy(alpha = visual.surfaceTransparency.coerceIn(0.45f, 0.92f))
    }

  val borderMod =
    when {
      isPrimaryPlay ->
        Modifier.border(1.dp, colors.highlightEdge.copy(alpha = 0.6f), shape)
      visual.buttonAppearance == ButtonAppearance.FLAT_MINIMAL -> Modifier
      else ->
        Modifier.border(
          width = 0.85.dp,
          color = if (isActive) colors.accentCyan.copy(alpha = 0.7f) else colors.glassBorder,
          shape = shape,
        )
    }

  val shadowMod =
    if (isPrimaryPlay && !isPressed && visual.buttonAppearance != ButtonAppearance.FLAT_MINIMAL) {
      Modifier.shadow(
        elevation = 10.dp,
        shape = shape,
        ambientColor = colors.accentCyan.copy(alpha = 0.35f),
        spotColor = colors.accentCyan.copy(alpha = 0.40f),
      )
    } else if (!isPressed && visual.buttonAppearance == ButtonAppearance.TACTILE_HARDWARE) {
      Modifier.shadow(elevation = 4.dp, shape = shape, ambientColor = colors.shadowEdge, spotColor = colors.shadowEdge)
    } else {
      Modifier
    }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .size(buttonSize)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .then(shadowMod)
        .clip(shape)
        .background(containerColor)
        .then(borderMod)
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
      tint = tint,
      modifier = Modifier.size(iconSize),
    )
  }
}

/**
 * Calibrated ~4.dp rounded Liquid Glass progress bar with luminous active trace
 * and full 48.dp vertical touch target for smooth seeking.
 */
@Composable
fun LiquidGlassSeekBar(
  progress: Float,
  onSeekFraction: (Float) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  contentDescription: String = "Playback position",
) {
  val colors = LocalMindColors.current
  val visual = LocalMindVisualSettings.current
  val haptics = LocalHapticFeedback.current
  val clamped = progress.coerceIn(0f, 1f)
  var isDragging by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableStateOf(clamped) }
  var lastBucket by remember { mutableIntStateOf((clamped * 25).roundToInt()) }

  val target = if (isDragging) dragFraction else clamped
  val animatedFraction by
    animateFloatAsState(
      targetValue = target,
      animationSpec =
        spring(
          dampingRatio = Spring.DampingRatioNoBouncy,
          stiffness = if (isDragging || visual.reduceMotion) Spring.StiffnessHigh else Spring.StiffnessMediumLow,
        ),
      label = "glass_seek_fraction",
    )

  fun emitFromPointer(pointerX: Float, widthPx: Float) {
    val safeW = widthPx.coerceAtLeast(1f)
    val frac = (pointerX / safeW).coerceIn(0f, 1f)
    dragFraction = frac
    val bucket = (frac * 25).roundToInt()
    if (bucket != lastBucket) {
      lastBucket = bucket
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    onSeekFraction(frac)
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 48.dp)
        .height(48.dp)
        .semantics {
          this.contentDescription = contentDescription
          progressBarRangeInfo = ProgressBarRangeInfo(target, 0f..1f)
          setProgress { desired ->
            onSeekFraction(desired.coerceIn(0f, 1f))
            true
          }
        }
        .pointerInput(enabled) {
          if (!enabled) return@pointerInput
          detectTapGestures { offset ->
            emitFromPointer(offset.x, size.width.toFloat())
          }
        }
        .pointerInput(enabled) {
          if (!enabled) return@pointerInput
          detectHorizontalDragGestures(
            onDragStart = { start ->
              isDragging = true
              emitFromPointer(start.x, size.width.toFloat())
            },
            onDragEnd = { isDragging = false },
            onDragCancel = { isDragging = false },
            onHorizontalDrag = { change, _ ->
              change.consume()
              emitFromPointer(change.position.x, size.width.toFloat())
            },
          )
        },
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val trackHeight = 4.dp.toPx()
      val centerY = size.height / 2f
      val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

      // Subtle translucent glass track
      drawRoundRect(
        color = colors.primaryText.copy(alpha = if (colors.isDark) 0.16f else 0.14f),
        topLeft = Offset(0f, centerY - trackHeight / 2f),
        size = Size(size.width, trackHeight),
        cornerRadius = corner,
      )

      // Luminous active trace
      val activeW = (size.width * animatedFraction).coerceIn(0f, size.width)
      if (activeW > 0f) {
        drawRoundRect(
          color = colors.accentCyan,
          topLeft = Offset(0f, centerY - trackHeight / 2f),
          size = Size(activeW, trackHeight),
          cornerRadius = corner,
        )
      }

      // Precision tactile dot handle
      val thumbRadius = if (isDragging) 7.dp.toPx() else 5.dp.toPx()
      drawCircle(
        color = colors.accentCyan.copy(alpha = 0.25f),
        radius = thumbRadius * 1.55f,
        center = Offset(activeW, centerY),
      )
      drawCircle(
        color = colors.accentCyan,
        radius = thumbRadius,
        center = Offset(activeW, centerY),
      )
    }
  }
}

/**
 * Permanent Equalizer trigger with active DSP accent glow and >= 48.dp touch target.
 */
@Composable
fun PermanentEqualizerButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  isEqualizerEnabled: Boolean = false,
  contentDescription: String = "Open 5-band equalizer",
) {
  val colors = LocalMindColors.current
  val visual = LocalMindVisualSettings.current
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (isPressed && !visual.reduceMotion) 0.92f else 1f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      label = "eq_btn_scale",
    )

  val borderColor =
    if (isEqualizerEnabled) colors.accentCyan.copy(alpha = 0.72f)
    else colors.glassBorder.copy(alpha = (0.28f + visual.glassIntensity * 0.3f).coerceIn(0.2f, 0.7f))

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .size(48.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .clip(CircleShape)
        .background(
          when {
            isEqualizerEnabled -> colors.accentCyan.copy(alpha = if (colors.isDark) 0.18f else 0.14f)
            visual.buttonAppearance == ButtonAppearance.FLAT_MINIMAL -> Color.Transparent
            else -> colors.surface.copy(alpha = (visual.surfaceTransparency * 0.72f).coerceIn(0.35f, 0.88f))
          },
        )
        .then(
          if (visual.buttonAppearance != ButtonAppearance.FLAT_MINIMAL || isEqualizerEnabled) {
            Modifier.border(width = 0.85.dp, color = borderColor, shape = CircleShape)
          } else {
            Modifier
          },
        )
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(bounded = true, color = colors.accentCyan),
          role = Role.Button,
          onClickLabel = contentDescription,
        ) {
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onClick()
        }
        .testTag("music_equalizer_btn"),
  ) {
    Icon(
      imageVector = Icons.Rounded.GraphicEq,
      contentDescription = contentDescription,
      tint = if (isEqualizerEnabled) colors.accentCyan else colors.primaryText,
      modifier = Modifier.size(21.dp),
    )
  }
}

/**
 * Permanent one-click Theme Changer button that switches instantaneously between
 * Obsidian Black and Porcelain White across the entire app.
 */
@Composable
fun OneClickThemeToggleButton(
  onClick: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
  contentDescription: String = "Switch theme",
) {
  val colors = LocalMindColors.current
  val visual = LocalMindVisualSettings.current
  val themeManager = LocalThemeManager.current
  val systemDark = isSystemInDarkTheme()
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by
    animateFloatAsState(
      targetValue = if (isPressed && !visual.reduceMotion) 0.92f else 1f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      label = "theme_btn_scale",
    )
  val iconRotation by
    animateFloatAsState(
      targetValue = if (colors.isDark) 0f else 180f,
      animationSpec =
        spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = if (visual.reduceMotion) Spring.StiffnessHigh else Spring.StiffnessMediumLow,
        ),
      label = "theme_icon_rotation",
    )

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .size(48.dp)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .clip(CircleShape)
        .background(
          if (visual.buttonAppearance == ButtonAppearance.FLAT_MINIMAL) {
            Color.Transparent
          } else {
            colors.surface.copy(alpha = (visual.surfaceTransparency * 0.72f).coerceIn(0.35f, 0.88f))
          },
        )
        .then(
          if (visual.buttonAppearance != ButtonAppearance.FLAT_MINIMAL) {
            Modifier.border(
              width = 0.8.dp,
              color = colors.glassBorder.copy(alpha = (0.28f + visual.glassIntensity * 0.3f).coerceIn(0.2f, 0.7f)),
              shape = CircleShape,
            )
          } else {
            Modifier
          },
        )
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(bounded = true, color = colors.accentCyan),
          role = Role.Button,
          onClickLabel = contentDescription,
        ) {
          haptics.performHapticFeedback(HapticFeedbackType.LongPress)
          if (onClick != null) {
            onClick()
          } else {
            themeManager?.toggleTheme(systemDark)
          }
        }
        .testTag("theme_toggle_btn"),
  ) {
    AnimatedContent(
      targetState = colors.isDark,
      transitionSpec = {
        fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMedium)) togetherWith
          fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium))
      },
      label = "theme_toggle_icon",
    ) { darkActive ->
      Icon(
        imageVector = if (darkActive) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
        contentDescription = if (darkActive) "Switch to Porcelain White theme" else "Switch to Obsidian Black theme",
        tint = if (darkActive) colors.accentCyan else colors.primaryText,
        modifier =
          Modifier
            .size(20.dp)
            .graphicsLayer {
              rotationZ = if (visual.reduceMotion) 0f else iconRotation
            },
      )
    }
  }
}

/**
 * Consistent top-right Liquid Glass header cluster for music screens:
 * Equalizer + 1-Click Theme Changer + Persistent Three-Dot Customization Menu.
 */
@Composable
fun MusicHeaderActionCluster(
  onOpenEqualizer: (() -> Unit)? = null,
  isEqualizerEnabled: Boolean = false,
  onToggleTheme: (() -> Unit)? = null,
  onOpenThreeDotMenu: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val themeManager = LocalThemeManager.current
  val systemDark = isSystemInDarkTheme()
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    modifier = modifier,
  ) {
    if (onOpenEqualizer != null) {
      PermanentEqualizerButton(
        onClick = onOpenEqualizer,
        isEqualizerEnabled = isEqualizerEnabled,
      )
    }
    if (onToggleTheme != null || themeManager != null) {
      OneClickThemeToggleButton(
        onClick = {
          if (onToggleTheme != null) onToggleTheme() else themeManager?.toggleTheme(systemDark)
        },
      )
    }
    if (onOpenThreeDotMenu != null) {
      ThreeDotOverflowButton(
        onClick = onOpenThreeDotMenu,
        contentDescription = "Open player customization menu",
      )
    }
  }
}

data class LiquidGlassNavTab(
  val id: String,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

/**
 * Persistent Apple-style floating Liquid Glass capsule dock with frosted active capsule,
 * specular glass rim, system navigation bar inset safety, >= 48.dp touch targets, and haptic transitions.
 */
@Composable
fun LiquidGlassBottomNavigationBar(
  tabs: List<LiquidGlassNavTab>,
  selectedTabId: String?,
  onSelectTab: (LiquidGlassNavTab) -> Unit,
  modifier: Modifier = Modifier,
  floatingDock: Boolean = true,
) {
  val colors = LocalMindColors.current
  val visual = LocalMindVisualSettings.current
  val haptics = LocalHapticFeedback.current
  val dockCorner = if (floatingDock) 32.dp else 24.dp
  val dockShape = RoundedCornerShape(dockCorner)
  val glassAlpha = (visual.surfaceTransparency * 0.88f).coerceIn(0.62f, 0.92f)

  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.navigationBars)
        .padding(
          horizontal = if (floatingDock) 18.dp else 12.dp,
          vertical = if (floatingDock) 8.dp else 6.dp,
        ),
  ) {
    Box(
      modifier =
        Modifier
          .widthIn(max = 420.dp)
          .fillMaxWidth()
          .shadow(
            elevation = if (colors.isDark) 18.dp else 12.dp,
            shape = dockShape,
            ambientColor = colors.shadowEdge,
            spotColor = colors.shadowEdge,
          )
          .clip(dockShape)
          .background(
            brush =
              Brush.verticalGradient(
                colors =
                  listOf(
                    colors.elevatedSurface.copy(alpha = (glassAlpha + 0.06f).coerceAtMost(0.96f)),
                    colors.surface.copy(alpha = glassAlpha),
                  ),
              ),
          )
          .border(
            width = 0.85.dp,
            color =
              if (colors.isDark) {
                colors.highlightEdge.copy(alpha = (0.16f + visual.glassIntensity * 0.14f).coerceIn(0.14f, 0.34f))
              } else {
                colors.border.copy(alpha = 0.72f)
              },
            shape = dockShape,
          )
          .drawBehind {
            val topGlowAlpha = (0.20f + visual.glassIntensity * 0.24f).coerceIn(0.15f, 0.50f)
            val inset = dockCorner.toPx().coerceAtMost(size.width * 0.42f)
            drawLine(
              color = colors.highlightEdge.copy(alpha = topGlowAlpha),
              start = Offset(inset, 1.dp.toPx()),
              end = Offset((size.width - inset).coerceAtLeast(inset), 1.dp.toPx()),
              strokeWidth = 1.1.dp.toPx(),
            )
          }
          .testTag("liquid_glass_bottom_nav"),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 64.dp).padding(horizontal = 6.dp, vertical = 6.dp),
      ) {
        tabs.forEach { tab ->
          val isSelected = tab.id == selectedTabId
          val interactionSource = remember { MutableInteractionSource() }
          val isPressed by interactionSource.collectIsPressedAsState()
          val pressScale by
            animateFloatAsState(
              targetValue = if (isPressed && !visual.reduceMotion) 0.93f else 1f,
              animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
              label = "nav_item_scale",
            )
          val iconScale by
            animateFloatAsState(
              targetValue = if (isSelected && !visual.reduceMotion) 1.08f else 1f,
              animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
              label = "nav_icon_pop",
            )
          val itemColor by
            animateColorAsState(
              targetValue = if (isSelected) colors.accentCyan else colors.secondaryText,
              animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
              label = "nav_item_color",
            )
          val pillAlpha by
            animateFloatAsState(
              targetValue = if (isSelected) 1f else 0f,
              animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
              label = "nav_pill_alpha",
            )
          val activeCapsuleShape = RoundedCornerShape(26.dp)
          val capsuleFill =
            if (colors.isDark) {
              colors.elevatedSurface.copy(alpha = 0.92f * pillAlpha)
            } else {
              Color.White.copy(alpha = 0.88f * pillAlpha)
            }

          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier
                .weight(1f)
                .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                .graphicsLayer {
                  scaleX = pressScale
                  scaleY = pressScale
                }
                .clip(activeCapsuleShape)
                .background(capsuleFill)
                .then(
                  if (isSelected) {
                    Modifier.border(
                      width = 0.75.dp,
                      color = colors.accentCyan.copy(alpha = 0.34f * pillAlpha),
                      shape = activeCapsuleShape,
                    )
                  } else {
                    Modifier
                  },
                )
                .semantics { this.selected = isSelected }
                .clickable(
                  interactionSource = interactionSource,
                  indication = ripple(bounded = true, color = colors.accentCyan),
                  role = Role.Tab,
                  onClickLabel = tab.label,
                ) {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onSelectTab(tab)
                }
                .padding(horizontal = 4.dp, vertical = 6.dp)
                .testTag(tab.testTag),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Icon(
                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = tab.label,
                tint = itemColor,
                modifier =
                  Modifier
                    .size(21.dp)
                    .graphicsLayer {
                      scaleX = iconScale
                      scaleY = iconScale
                    },
              )
              Text(
                text = tab.label,
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                  ),
                color = itemColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Adaptive Liquid Glass navigation rail for tablets & wide foldables (>= 720.dp).
 */
@Composable
fun LiquidGlassNavigationRail(
  tabs: List<LiquidGlassNavTab>,
  selectedTabId: String?,
  onSelectTab: (LiquidGlassNavTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current

  Box(
    modifier =
      modifier
        .fillMaxHeight()
        .windowInsetsPadding(WindowInsets.statusBars)
        .padding(start = 10.dp, top = 12.dp, bottom = 12.dp),
  ) {
    LiquidGlassSurface(
      cornerRadius = 24.dp,
      elevated = true,
      modifier = Modifier.fillMaxHeight().width(84.dp).testTag("liquid_glass_nav_rail"),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 12.dp),
      ) {
        tabs.forEach { tab ->
          val isSelected = tab.id == selectedTabId
          val itemColor = if (isSelected) colors.accentCyan else colors.secondaryText
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier
                .fillMaxWidth()
                .defaultMinSize(minWidth = 48.dp, minHeight = 56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                  if (isSelected) colors.accentCyan.copy(alpha = if (colors.isDark) 0.16f else 0.12f)
                  else Color.Transparent,
                )
                .semantics { this.selected = isSelected }
                .clickable(
                  role = Role.Tab,
                  onClickLabel = tab.label,
                ) {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onSelectTab(tab)
                }
                .padding(vertical = 8.dp)
                .testTag(tab.testTag),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = tab.label,
                tint = itemColor,
                modifier = Modifier.size(22.dp),
              )
              Text(
                text = tab.label,
                style = MaterialTheme.typography.labelSmall,
                color = itemColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}
