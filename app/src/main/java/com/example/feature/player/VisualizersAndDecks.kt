package com.example.feature.player

import android.graphics.Bitmap
import android.os.Build
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size as CoilSize
import coil.transform.Transformation
import com.example.core.designsystem.ChassisStyle
import com.example.core.designsystem.HardwareLed
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.SkeuoPanel
import com.example.domain.model.AnimationIntensity
import com.example.domain.model.VisualizerMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import java.util.Locale

@Composable
fun AudioVisualizerPanel(
  samples: List<Float>,
  mode: VisualizerMode,
  isPlaying: Boolean,
  isLiveFft: Boolean,
  modifier: Modifier = Modifier,
  leftChannelLevel: Float = 0f,
  rightChannelLevel: Float = 0f,
) {
  val colors = LocalMindColors.current
  val safeSamples = if (samples.isEmpty()) List(24) { 0.08f } else samples

  // Spotlight card uses ELEVATED chassis while secondary controls remain RECESSED.
  SkeuoPanel(
    style = ChassisStyle.ELEVATED,
    cornerRadius = 16.dp,
    modifier = modifier.fillMaxWidth().testTag("audio_visualizer_panel"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        HardwareLed(
          active = isPlaying,
          label =
            when {
              mode == VisualizerMode.ANALOG -> "Stereo analog VU"
              isLiveFft -> "Live audio FFT"
              else -> "Playback motion"
            },
          activeColor = colors.accentCyan,
        )
        Text(
          text = mode.label,
          style = MaterialTheme.typography.labelSmall,
          color = colors.secondaryText,
        )
      }
      Spacer(modifier = Modifier.height(12.dp))
      if (mode == VisualizerMode.ANALOG) {
        DualAnalogVuMeterPanel(
          leftLevel = leftChannelLevel,
          rightLevel = rightChannelLevel,
          isPlaying = isPlaying,
        )
      } else {
        Canvas(
          modifier = Modifier.fillMaxWidth().height(72.dp).testTag("digital_visualizer_canvas"),
        ) {
          // Single highlight color per chart; baseline bars/points stay neutral.
          when (mode) {
            VisualizerMode.SPECTRUM_BARS -> {
              val count = safeSamples.size
              val gap = 4.dp.toPx()
              val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
              safeSamples.forEachIndexed { idx, amp ->
                val clamped = amp.coerceIn(0.06f, 1f)
                val h = size.height * clamped
                val left = idx * (barWidth + gap)
                drawRoundRect(
                  color = if (clamped >= 0.45f) colors.accentCyan else colors.border,
                  topLeft = Offset(left, size.height - h),
                  size = Size(barWidth, h),
                  cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
              }
            }
            VisualizerMode.WAVEFORM -> {
              val path = Path()
              val midY = size.height / 2f
              val stepX = size.width / (safeSamples.size - 1).coerceAtLeast(1)
              safeSamples.forEachIndexed { idx, amp ->
                val sign = if (idx % 2 == 0) -1f else 1f
                val y = midY + sign * amp * (size.height * 0.44f)
                val x = idx * stepX
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
              }
              drawPath(
                path = path,
                color = colors.accentCyan,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
              )
            }
            VisualizerMode.CIRCULAR_SPECTRUM -> {
              val center = Offset(size.width / 2f, size.height / 2f)
              val baseR = size.minDimension * 0.22f
              val count = safeSamples.size
              safeSamples.forEachIndexed { idx, amp ->
                val angle = (2.0 * PI * idx) / count
                val outerR = baseR + amp * (size.minDimension * 0.26f)
                drawLine(
                  color = if (amp >= 0.45f) colors.accentCyan else colors.border,
                  start = Offset(
                    center.x + (baseR * cos(angle)).toFloat(),
                    center.y + (baseR * sin(angle)).toFloat(),
                  ),
                  end = Offset(
                    center.x + (outerR * cos(angle)).toFloat(),
                    center.y + (outerR * sin(angle)).toFloat(),
                  ),
                  strokeWidth = 2.dp.toPx(),
                  cap = StrokeCap.Round,
                )
              }
            }
            VisualizerMode.BASS_PULSE -> {
              val bassAvg = safeSamples.take(6).average().toFloat().coerceIn(0.08f, 1f)
              val center = Offset(size.width / 2f, size.height / 2f)
              val maxR = size.minDimension * 0.48f
              for (ring in 1..3) {
                val r = maxR * (ring / 3f) * (0.6f + bassAvg * 0.4f)
                drawCircle(
                  color = if (ring == 1) colors.accentCyan else colors.border,
                  radius = r,
                  center = center,
                  style = Stroke(width = 2.dp.toPx()),
                )
              }
            }
            VisualizerMode.SPATIAL_FIELD -> {
              val count = safeSamples.size
              val stepX = size.width / count.coerceAtLeast(1)
              safeSamples.forEachIndexed { idx, amp ->
                val x = idx * stepX + stepX / 2f
                val y = size.height * (1f - amp * 0.8f)
                drawCircle(
                  color = if (amp >= 0.45f) colors.accentCyan else colors.border,
                  radius = (3.dp.toPx() * (0.7f + amp)),
                  center = Offset(x, y),
                )
              }
            }
            VisualizerMode.ANALOG -> Unit
          }
        }
      }
    }
  }
}

@Composable
fun DualAnalogVuMeterPanel(
  leftLevel: Float,
  rightLevel: Float,
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier.fillMaxWidth().testTag("analog_vu_meters"),
  ) {
    SingleAnalogVuMeter(
      channelCode = "L",
      level = leftLevel,
      isPlaying = isPlaying,
      meterTestTag = "vu_meter_left",
      modifier = Modifier.weight(1f),
    )
    SingleAnalogVuMeter(
      channelCode = "R",
      level = rightLevel,
      isPlaying = isPlaying,
      meterTestTag = "vu_meter_right",
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun SingleAnalogVuMeter(
  channelCode: String,
  level: Float,
  isPlaying: Boolean,
  meterTestTag: String,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  val targetLevel = if (isPlaying) level.coerceIn(0f, 1f) else 0f
  val animatedLevel by
    animateFloatAsState(
      targetValue = targetLevel,
      animationSpec =
        spring(
          dampingRatio = 0.62f,
          stiffness = Spring.StiffnessMediumLow,
        ),
      label = "${meterTestTag}_needle",
    )

  val dbReadout =
    if (!isPlaying || animatedLevel <= 0.02f) {
      "-inf dB"
    } else {
      val dbVal = (animatedLevel * 23f - 20f).coerceIn(-20f, 3f)
      String.format(Locale.US, "%+.0f dB", dbVal)
    }
  val isOverload = isPlaying && animatedLevel >= 0.76f

  SkeuoPanel(
    style = ChassisStyle.RECESSED,
    cornerRadius = 12.dp,
    modifier = modifier.testTag(meterTestTag),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = channelCode,
            style = MaterialTheme.typography.labelLarge,
            color = colors.primaryText,
          )
          Text(
            text = "VU",
            style = MaterialTheme.typography.labelSmall,
            color = colors.secondaryText,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = dbReadout,
            style = MaterialTheme.typography.labelSmall,
            color = if (isOverload) colors.danger else colors.secondaryText,
          )
          Box(
            modifier =
              Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (isOverload) colors.danger else colors.border.copy(alpha = 0.45f))
                .border(1.dp, colors.border, CircleShape)
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      Canvas(
        modifier = Modifier.fillMaxWidth().height(88.dp),
      ) {
        val cornerPx = 8.dp.toPx()
        drawRoundRect(
          color = colors.background,
          topLeft = Offset.Zero,
          size = size,
          cornerRadius = CornerRadius(cornerPx, cornerPx),
        )
        drawRoundRect(
          color = colors.border,
          topLeft = Offset(0.5f, 0.5f),
          size = Size(size.width - 1f, size.height - 1f),
          cornerRadius = CornerRadius(cornerPx, cornerPx),
          style = Stroke(width = 1.dp.toPx()),
        )

        val pivot = Offset(size.width / 2f, size.height * 0.90f)
        val arcR = minOf(size.width * 0.54f, size.height * 0.78f)
        val arcTopLeft = Offset(pivot.x - arcR, pivot.y - arcR)
        val arcSize = Size(arcR * 2f, arcR * 2f)

        val startDeg = -138f
        val totalSweepDeg = 96f
        val zeroVuFraction = 0.76f
        val neutralSweep = totalSweepDeg * zeroVuFraction
        val dangerSweep = totalSweepDeg * (1f - zeroVuFraction)

        // Neutral calibrated scale (-20 to 0 dB)
        drawArc(
          color = colors.border,
          startAngle = startDeg,
          sweepAngle = neutralSweep,
          useCenter = false,
          topLeft = arcTopLeft,
          size = arcSize,
          style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )

        // Overload zone (0 to +3 dB)
        drawArc(
          color = colors.danger,
          startAngle = startDeg + neutralSweep,
          sweepAngle = dangerSweep,
          useCenter = false,
          topLeft = arcTopLeft,
          size = arcSize,
          style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
        )

        // Calibrated tick marks (-20, -10, -5, -3, 0, +3)
        val tickFractions = listOf(0f, 0.25f, 0.48f, 0.64f, zeroVuFraction, 1f)
        tickFractions.forEach { frac ->
          val angleRad = (startDeg + frac * totalSweepDeg) * (PI / 180.0)
          val innerR = arcR * 0.84f
          val outerR = arcR * 1.0f
          drawLine(
            color = if (frac >= zeroVuFraction) colors.danger else colors.secondaryText,
            start = Offset(
              pivot.x + (innerR * cos(angleRad)).toFloat(),
              pivot.y + (innerR * sin(angleRad)).toFloat(),
            ),
            end = Offset(
              pivot.x + (outerR * cos(angleRad)).toFloat(),
              pivot.y + (outerR * sin(angleRad)).toFloat(),
            ),
            strokeWidth = if (frac == zeroVuFraction || frac == 1f) 2.dp.toPx() else 1.2.dp.toPx(),
            cap = StrokeCap.Round,
          )
        }

        // Physical needle with ballistic spring deflection
        val needleDeg = startDeg + animatedLevel * totalSweepDeg
        val needleRad = needleDeg * (PI / 180.0)
        val needleLen = arcR * 0.94f
        drawLine(
          color = if (animatedLevel >= zeroVuFraction) colors.danger else colors.accentCyan,
          start = pivot,
          end = Offset(
            pivot.x + (needleLen * cos(needleRad)).toFloat(),
            pivot.y + (needleLen * sin(needleRad)).toFloat(),
          ),
          strokeWidth = 2.2.dp.toPx(),
          cap = StrokeCap.Round,
        )

        // Recessed metallic needle pivot cap
        drawCircle(
          color = colors.elevatedSurface,
          radius = 6.dp.toPx(),
          center = pivot,
        )
        drawCircle(
          color = colors.border,
          radius = 6.dp.toPx(),
          center = pivot,
          style = Stroke(width = 1.dp.toPx()),
        )
        drawCircle(
          color = colors.accentCyan,
          radius = 2.dp.toPx(),
          center = pivot,
        )
      }

      Spacer(modifier = Modifier.height(4.dp))
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
      ) {
        Text("-20", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        Text("-5", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        Text("0", style = MaterialTheme.typography.labelSmall, color = colors.primaryText)
        Text("+3 dB", style = MaterialTheme.typography.labelSmall, color = colors.danger)
      }
    }
  }
}

@Composable
fun VinylPlatterDeck(
  artworkUri: String?,
  isPlaying: Boolean,
  animationIntensity: AnimationIntensity,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  val allowSpin = isPlaying && animationIntensity != AnimationIntensity.MINIMAL

  val infiniteTransition = rememberInfiniteTransition(label = "vinyl_spin")
  val spinAngle by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec =
        infiniteRepeatable(
          animation =
            tween(
              durationMillis = if (animationIntensity == AnimationIntensity.REDUCED) 12000 else 6500,
              easing = LinearEasing,
            ),
          repeatMode = RepeatMode.Restart,
        ),
      label = "vinyl_angle",
    )

  val rotation = if (allowSpin) spinAngle else 0f

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier.fillMaxWidth(0.76f).aspectRatio(1f).testTag("vinyl_platter_deck"),
  ) {
    Canvas(modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = rotation }) {
      val center = Offset(size.width / 2f, size.height / 2f)
      val outerR = size.minDimension / 2f
      drawCircle(
        color = Color(0xFF121214),
        radius = outerR,
        center = center,
      )
      for (i in 1..6) {
        drawCircle(
          color = Color.White.copy(alpha = 0.06f),
          radius = outerR * (0.48f + i * 0.075f),
          center = center,
          style = Stroke(width = 1.dp.toPx()),
        )
      }
      drawArc(
        color = colors.accentCyan.copy(alpha = 0.16f),
        startAngle = -35f,
        sweepAngle = 55f,
        useCenter = false,
        style = Stroke(width = 4.dp.toPx()),
      )
    }

    Box(
      contentAlignment = Alignment.Center,
      modifier =
        Modifier
          .fillMaxSize(0.42f)
          .graphicsLayer { rotationZ = rotation }
          .clip(CircleShape)
          .background(colors.elevatedSurface)
          .border(2.dp, colors.accentCyan, CircleShape),
    ) {
      if (!artworkUri.isNullOrBlank()) {
        AsyncImage(
          model = artworkUri,
          contentDescription = "Vinyl center artwork",
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        Icon(
          imageVector = Icons.Rounded.Album,
          contentDescription = "Vinyl center disc",
          tint = colors.accentCyan,
          modifier = Modifier.size(44.dp),
        )
      }
      Box(
        modifier =
          Modifier
            .size(12.dp)
            .clip(CircleShape)
            .background(colors.background)
            .border(1.dp, colors.border, CircleShape)
      )
    }
  }
}

@Composable
fun CassetteDeckView(
  title: String,
  artist: String,
  isPlaying: Boolean,
  progressFraction: Float,
  animationIntensity: AnimationIntensity,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  val allowSpin = isPlaying && animationIntensity != AnimationIntensity.MINIMAL
  val infiniteTransition = rememberInfiniteTransition(label = "cassette_reels")
  val reelAngle by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec =
        infiniteRepeatable(
          animation =
            tween(
              durationMillis = if (animationIntensity == AnimationIntensity.REDUCED) 7000 else 3200,
              easing = LinearEasing,
            ),
          repeatMode = RepeatMode.Restart,
        ),
      label = "reel_angle",
    )
  val activeAngle = if (allowSpin) reelAngle else 0f

  SkeuoPanel(
    style = ChassisStyle.ELEVATED,
    cornerRadius = 16.dp,
    modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp).testTag("cassette_deck_view"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      SkeuoPanel(style = ChassisStyle.RECESSED, cornerRadius = 8.dp) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
          Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Mind audio · Type IV", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
            Text(
              text = if (isPlaying) "Tape running" else "Standby",
              style = MaterialTheme.typography.labelSmall,
              color = if (isPlaying) colors.accentCyan else colors.secondaryText,
            )
          }
          Spacer(modifier = Modifier.height(8.dp))
          Text(title, style = MaterialTheme.typography.titleMedium, color = colors.primaryText, maxLines = 1)
          Text(artist, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText, maxLines = 1)
        }
      }

      SkeuoPanel(style = ChassisStyle.RECESSED, cornerRadius = 8.dp) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceEvenly,
          modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 12.dp),
        ) {
          CassetteReel(angle = activeAngle, spoolFill = (1f - progressFraction).coerceIn(0.25f, 1f))
          Box(
            modifier =
              Modifier
                .width(64.dp)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.background)
                .border(1.dp, colors.border, RoundedCornerShape(4.dp))
          )
          CassetteReel(angle = activeAngle, spoolFill = progressFraction.coerceIn(0.25f, 1f))
        }
      }
    }
  }
}

@Composable
private fun CassetteReel(
  angle: Float,
  spoolFill: Float,
) {
  val colors = LocalMindColors.current
  Canvas(modifier = Modifier.size(64.dp).graphicsLayer { rotationZ = angle }) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val maxR = size.minDimension / 2f
    drawCircle(
      color = colors.border.copy(alpha = 0.55f),
      radius = maxR * spoolFill,
      center = center,
    )
    drawCircle(
      color = colors.elevatedSurface,
      radius = maxR * 0.44f,
      center = center,
      style = Stroke(width = 3.dp.toPx()),
    )
    for (i in 0 until 3) {
      val rad = (i * 120f) * (PI / 180.0)
      drawLine(
        color = colors.accentCyan,
        start = center,
        end = Offset(
          center.x + (maxR * 0.40f * cos(rad)).toFloat(),
          center.y + (maxR * 0.40f * sin(rad)).toFloat(),
        ),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round,
      )
    }
  }
}

@Composable
fun NowPlayingBlurredBackdrop(
  artworkUri: String?,
  animationIntensity: AnimationIntensity,
  modifier: Modifier = Modifier,
  albumPalette: AlbumGlassPalette = defaultAlbumGlassPalette(LocalMindColors.current),
  isPlaying: Boolean = false,
) {
  val colors = LocalMindColors.current
  val visual = com.example.core.designsystem.LocalMindVisualSettings.current
  val context = LocalContext.current
  val saturationLevel = if (colors.isDark) 1.22f else 0.94f
  val saturationMatrix =
    androidx.compose.runtime.remember(saturationLevel) {
      ColorMatrix().apply { setToSaturation(saturationLevel) }
    }
  val blurIntensity = visual.artworkBlurIntensity.coerceIn(0f, 1f)
  val glassIntensity = visual.glassIntensity.coerceIn(0.15f, 1f)
  val surfaceOpacity = visual.surfaceTransparency.coerceIn(0.45f, 0.96f)
  val softwareRadius = (3 + (blurIntensity * 7f).toInt()).coerceIn(3, 10)
  val blurTransform =
    androidx.compose.runtime.remember(softwareRadius) {
      listOf(SoftBlurTransformation(radius = softwareRadius, maxDimension = 112))
    }
  val crossfadeDurationMs =
    if (visual.reduceMotion || !visual.backgroundTransitionEnabled || animationIntensity == AnimationIntensity.MINIMAL) {
      0
    } else {
      (visual.playbackTransitionMs * 1.4f / visual.animationSpeedScale.coerceIn(0.5f, 1.5f)).toInt().coerceIn(140, 720)
    }
  val colorTransitionMs = if (crossfadeDurationMs == 0) 0 else (crossfadeDurationMs * 1.35f).toInt().coerceIn(240, 920)

  val animatedDominant by
    animateColorAsState(
      targetValue = albumPalette.dominant,
      animationSpec = tween(durationMillis = colorTransitionMs),
      label = "glass_dominant_color",
    )
  val animatedVibrant by
    animateColorAsState(
      targetValue = albumPalette.vibrant,
      animationSpec = tween(durationMillis = colorTransitionMs),
      label = "glass_vibrant_color",
    )
  val animatedMuted by
    animateColorAsState(
      targetValue = albumPalette.muted,
      animationSpec = tween(durationMillis = colorTransitionMs),
      label = "glass_muted_color",
    )
  val animatedDeepTint by
    animateColorAsState(
      targetValue = albumPalette.deepTint,
      animationSpec = tween(durationMillis = colorTransitionMs),
      label = "glass_deep_tint",
    )

  val allowDrift = isPlaying && !visual.reduceMotion && animationIntensity != AnimationIntensity.MINIMAL
  val driftTransition = rememberInfiniteTransition(label = "glass_mesh_drift")
  val driftPhase by
    driftTransition.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * PI).toFloat(),
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 14_000, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "glass_mesh_phase",
    )
  val activePhase = if (allowDrift) driftPhase else 0f

  val tintedBase =
    lerp(
      colors.background,
      animatedDeepTint,
      if (colors.isDark) 0.58f else 0.42f,
    )

  Box(modifier = modifier.background(tintedBase).testTag("now_playing_blurred_background")) {
    Crossfade(
      targetState = artworkUri,
      animationSpec = tween(durationMillis = crossfadeDurationMs),
      label = "now_playing_blur_crossfade",
      modifier = Modifier.fillMaxSize(),
    ) { activeUri ->
      if (!activeUri.isNullOrBlank()) {
        val request =
          androidx.compose.runtime.remember(activeUri, context, softwareRadius) {
            ImageRequest.Builder(context)
              .data(activeUri)
              .transformations(blurTransform)
              .crossfade(false)
              .build()
          }
        AsyncImage(
          model = request,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          colorFilter = ColorFilter.colorMatrix(saturationMatrix),
          alpha =
            if (colors.isDark) {
              (0.30f + blurIntensity * 0.28f).coerceIn(0.24f, 0.62f)
            } else {
              (0.22f + blurIntensity * 0.22f).coerceIn(0.18f, 0.46f)
            },
          modifier =
            Modifier
              .fillMaxSize()
              .graphicsLayer {
                scaleX = 1.24f
                scaleY = 1.24f
              }
              .then(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurIntensity > 0.04f) {
                  Modifier.blur(
                    radius = (18f + blurIntensity * 30f).dp,
                    edgeTreatment = BlurredEdgeTreatment.Rectangle,
                  )
                } else {
                  Modifier
                }
              )
              .testTag("now_playing_blurred_art"),
        )
      } else {
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .background(
                Brush.radialGradient(
                  colors =
                    listOf(
                      animatedDominant.copy(alpha = if (colors.isDark) 0.26f else 0.18f),
                      animatedDeepTint.copy(alpha = 0.22f),
                      colors.background.copy(alpha = 0.0f),
                    ),
                ),
              )
              .testTag("now_playing_blurred_fallback"),
        )
      }
    }

    // Dynamic dominant-color glass mesh orbs matching the active album cover
    Canvas(modifier = Modifier.fillMaxSize().testTag("now_playing_dominant_color_glow")) {
      val w = size.width
      val h = size.height
      if (w <= 1f || h <= 1f) return@Canvas

      val minDim = minOf(w, h)
      val driftX = cos(activePhase) * (w * 0.045f)
      val driftY = sin(activePhase) * (h * 0.035f)
      val colorStrength =
        (if (albumPalette.isExtractedFromArt) 1.0f else 0.72f) *
          (0.55f + glassIntensity * 0.45f)

      val domAlpha = (if (colors.isDark) 0.34f else 0.24f) * colorStrength
      val vibAlpha = (if (colors.isDark) 0.26f else 0.18f) * colorStrength
      val mutAlpha = (if (colors.isDark) 0.28f else 0.20f) * colorStrength

      val domCenter = Offset(w * 0.32f + driftX, h * 0.28f + driftY)
      val domRadius = minDim * (0.68f + blurIntensity * 0.16f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                animatedDominant.copy(alpha = domAlpha),
                animatedDominant.copy(alpha = domAlpha * 0.42f),
                Color.Transparent,
              ),
            center = domCenter,
            radius = domRadius,
          ),
        radius = domRadius,
        center = domCenter,
      )

      val vibCenter = Offset(w * 0.78f - driftX * 0.8f, h * 0.46f - driftY)
      val vibRadius = minDim * (0.58f + blurIntensity * 0.14f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                animatedVibrant.copy(alpha = vibAlpha),
                animatedVibrant.copy(alpha = vibAlpha * 0.35f),
                Color.Transparent,
              ),
            center = vibCenter,
            radius = vibRadius,
          ),
        radius = vibRadius,
        center = vibCenter,
      )

      val mutCenter = Offset(w * 0.26f - driftX * 0.5f, h * 0.80f + driftY * 0.7f)
      val mutRadius = minDim * (0.64f + blurIntensity * 0.12f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                animatedMuted.copy(alpha = mutAlpha),
                animatedMuted.copy(alpha = mutAlpha * 0.32f),
                Color.Transparent,
              ),
            center = mutCenter,
            radius = mutRadius,
          ),
        radius = mutRadius,
        center = mutCenter,
      )
    }

    // Frosted liquid-glass scrim & subtle diagonal specular refraction for calm legibility
    Canvas(modifier = Modifier.fillMaxSize().testTag("now_playing_translucent_overlay")) {
      val topColor = lerp(colors.background, animatedDeepTint, if (colors.isDark) 0.46f else 0.32f)
      val midColor = lerp(colors.surface, animatedDominant, if (colors.isDark) 0.28f else 0.18f)
      val bottomColor = lerp(colors.background, animatedDeepTint, if (colors.isDark) 0.60f else 0.40f)

      val topAlpha = ((if (colors.isDark) 0.54f else 0.64f) * surfaceOpacity).coerceIn(0.32f, 0.82f)
      val midAlpha = ((if (colors.isDark) 0.32f else 0.46f) * surfaceOpacity).coerceIn(0.18f, 0.68f)
      val bottomAlpha = ((if (colors.isDark) 0.76f else 0.80f) * surfaceOpacity).coerceIn(0.50f, 0.90f)

      drawRect(
        brush =
          Brush.verticalGradient(
            0.0f to topColor.copy(alpha = topAlpha),
            0.38f to midColor.copy(alpha = midAlpha),
            1.0f to bottomColor.copy(alpha = bottomAlpha),
          ),
      )

      // Subtle optical frosted sheen across upper-left -> lower-right glass plane
      val sheenAlpha = if (colors.isDark) 0.065f * glassIntensity else 0.22f * glassIntensity
      drawRect(
        brush =
          Brush.linearGradient(
            colors =
              listOf(
                Color.White.copy(alpha = sheenAlpha),
                animatedVibrant.copy(alpha = sheenAlpha * 0.45f),
                Color.Transparent,
              ),
            start = Offset.Zero,
            end = Offset(size.width * 0.90f, size.height * 0.55f),
          ),
      )
    }
  }
}

/**
 * Full-bleed Canvas background visualization layer driven by live Media3 PCM telemetry
 * (24-bin spectrum, 32-point waveform, bass energy, and beat impulse).
 */
@Composable
fun NowPlayingAudioBackgroundVisualizer(
  spectrumSamples: List<Float>,
  waveformSamples: List<Float>,
  beatPulse: Float,
  bassEnergy: Float,
  isPlaying: Boolean,
  motionIntensity: Float = 0.75f,
  reduceMotion: Boolean = false,
  albumPalette: AlbumGlassPalette? = null,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  val motionScale = if (reduceMotion) 0.25f else motionIntensity.coerceIn(0.25f, 1.0f)
  val targetTint =
    if (albumPalette != null && albumPalette.isExtractedFromArt) {
      lerp(colors.accentCyan, albumPalette.vibrant, 0.68f)
    } else {
      colors.accentCyan
    }
  val dynamicTint by
    animateColorAsState(
      targetValue = targetTint,
      animationSpec = tween(durationMillis = if (reduceMotion) 0 else 420),
      label = "bg_vis_dynamic_tint",
    )

  val smoothedBass by
    animateFloatAsState(
      targetValue = if (isPlaying) (bassEnergy * motionScale).coerceIn(0f, 1f) else 0.04f,
      animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
      label = "bg_vis_bass",
    )
  val smoothedPulse by
    animateFloatAsState(
      targetValue = if (isPlaying) (beatPulse * motionScale).coerceIn(0f, 1f) else 0f,
      animationSpec = tween(durationMillis = if (reduceMotion) 0 else 110),
      label = "bg_vis_pulse",
    )

  val safeSpectrum =
    if (spectrumSamples.isEmpty()) List(24) { 0.08f } else spectrumSamples
  val safeWaveform =
    if (waveformSamples.isEmpty()) List(32) { 0f } else waveformSamples

  Canvas(
    modifier = modifier.fillMaxSize().testTag("now_playing_canvas_visualizer_bg"),
  ) {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return@Canvas

    // 1. Subtle beat-synced radial aura behind upper artwork centerpiece
    val auraCenter = Offset(w * 0.5f, h * 0.36f)
    val auraRadius = (minOf(w, h) * (0.46f + smoothedBass * 0.24f + smoothedPulse * 0.14f)).coerceAtLeast(16f)
    val auraAlpha =
      if (colors.isDark) {
        (0.08f + smoothedBass * 0.11f + smoothedPulse * 0.12f).coerceIn(0.06f, 0.34f)
      } else {
        (0.06f + smoothedBass * 0.08f + smoothedPulse * 0.08f).coerceIn(0.04f, 0.22f)
      }
    drawCircle(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              dynamicTint.copy(alpha = auraAlpha),
              dynamicTint.copy(alpha = auraAlpha * 0.35f),
              Color.Transparent,
            ),
          center = auraCenter,
          radius = auraRadius,
        ),
      radius = auraRadius,
      center = auraCenter,
    )

    // 2. Dual flowing Media3 waveform spline ribbons behind controls
    val waveBaseY = h * 0.73f
    val maxAmp = h * (0.045f + smoothedBass * 0.055f + smoothedPulse * 0.035f) * motionScale
    val pointCount = safeWaveform.size.coerceAtLeast(2)
    val stepX = w / (pointCount - 1).toFloat()

    val primaryPath = Path()
    val fillPath = Path()
    val echoPath = Path()

    fun sampleWaveValue(idx: Int): Float {
      val raw = safeWaveform[idx]
      val spec = safeSpectrum.getOrElse((idx * safeSpectrum.size) / pointCount) { 0.1f }
      val sign = if (idx % 2 == 0) 1f else -1f
      val blended = if (kotlin.math.abs(raw) > 0.02f) raw else sign * spec * 0.35f
      val edgeEnvelope = sin((idx.toFloat() / (pointCount - 1)) * PI).toFloat().coerceIn(0.05f, 1f)
      return blended * edgeEnvelope * maxAmp
    }

    val firstY = waveBaseY - sampleWaveValue(0)
    primaryPath.moveTo(0f, firstY)
    fillPath.moveTo(0f, h)
    fillPath.lineTo(0f, firstY)
    echoPath.moveTo(0f, waveBaseY + sampleWaveValue(0) * 0.55f)

    var prevX = 0f
    var prevY = firstY
    var prevEchoY = waveBaseY + sampleWaveValue(0) * 0.55f

    for (i in 1 until pointCount) {
      val x = i * stepX
      val y = waveBaseY - sampleWaveValue(i)
      val echoY = waveBaseY + sampleWaveValue(i) * 0.55f
      val midX = (prevX + x) * 0.5f
      val midY = (prevY + y) * 0.5f
      val midEchoY = (prevEchoY + echoY) * 0.5f

      primaryPath.quadraticTo(prevX, prevY, midX, midY)
      fillPath.quadraticTo(prevX, prevY, midX, midY)
      echoPath.quadraticTo(prevX, prevEchoY, midX, midEchoY)

      if (i == pointCount - 1) {
        primaryPath.lineTo(x, y)
        fillPath.lineTo(x, y)
        echoPath.lineTo(x, echoY)
      }
      prevX = x
      prevY = y
      prevEchoY = echoY
    }

    fillPath.lineTo(w, h)
    fillPath.close()

    val fillAlpha = if (colors.isDark) 0.11f + smoothedPulse * 0.08f else 0.07f + smoothedPulse * 0.05f
    drawPath(
      path = fillPath,
      brush =
        Brush.verticalGradient(
          colors = listOf(dynamicTint.copy(alpha = fillAlpha), Color.Transparent),
          startY = waveBaseY - maxAmp,
          endY = h,
        ),
    )

    val lineAlpha = if (colors.isDark) 0.34f + smoothedPulse * 0.24f else 0.26f + smoothedPulse * 0.18f
    drawPath(
      path = primaryPath,
      brush =
        Brush.horizontalGradient(
          colors =
            listOf(
              Color.Transparent,
              dynamicTint.copy(alpha = lineAlpha),
              colors.highlightEdge.copy(alpha = (lineAlpha + 0.12f).coerceAtMost(0.75f)),
              dynamicTint.copy(alpha = lineAlpha),
              Color.Transparent,
            ),
        ),
      style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
    )

    drawPath(
      path = echoPath,
      brush =
        Brush.horizontalGradient(
          colors =
            listOf(
              Color.Transparent,
              dynamicTint.copy(alpha = lineAlpha * 0.45f),
              Color.Transparent,
            ),
        ),
      style = Stroke(width = 1.0.dp.toPx(), cap = StrokeCap.Round),
    )

    // 3. Precision ambient spectrum filaments along the lower horizon
    val barCount = safeSpectrum.size
    val horizonBottom = h * 0.96f
    val maxFilamentHeight = h * 0.11f * (0.65f + smoothedPulse * 0.35f) * motionScale
    val horizontalInset = w * 0.08f
    val usableWidth = (w - horizontalInset * 2f).coerceAtLeast(1f)
    val barStep = usableWidth / barCount.coerceAtLeast(1)
    val filamentStroke = 2.dp.toPx()

    safeSpectrum.forEachIndexed { idx, rawAmp ->
      val centerProgress = (idx + 0.5f) / barCount.toFloat()
      val edgeFade = sin(centerProgress * PI).toFloat().coerceIn(0.1f, 1f)
      val amp = rawAmp.coerceIn(0.05f, 1f)
      val barH = (maxFilamentHeight * amp * edgeFade).coerceAtLeast(3.dp.toPx())
      val x = horizontalInset + idx * barStep + barStep * 0.5f
      val alpha =
        ((0.14f + amp * 0.26f + smoothedPulse * 0.10f) * edgeFade)
          .coerceIn(0.05f, if (colors.isDark) 0.48f else 0.36f)
      drawLine(
        color = if (amp >= 0.48f) dynamicTint.copy(alpha = alpha) else colors.border.copy(alpha = alpha),
        start = Offset(x, horizonBottom),
        end = Offset(x, horizonBottom - barH),
        strokeWidth = filamentStroke,
        cap = StrokeCap.Round,
      )
    }
  }
}

private class SoftBlurTransformation(
  private val radius: Int = 6,
  private val maxDimension: Int = 96,
) : Transformation {
  override val cacheKey: String = "soft_blur_r${radius}_m$maxDimension"

  override suspend fun transform(input: Bitmap, size: CoilSize): Bitmap {
    val scale =
      minOf(
        maxDimension.toFloat() / input.width.coerceAtLeast(1),
        maxDimension.toFloat() / input.height.coerceAtLeast(1),
        1f,
      )
    val targetW = (input.width * scale).toInt().coerceAtLeast(1)
    val targetH = (input.height * scale).toInt().coerceAtLeast(1)
    val scaled =
      if (targetW != input.width || targetH != input.height) {
        Bitmap.createScaledBitmap(input, targetW, targetH, true)
      } else {
        input.copy(Bitmap.Config.ARGB_8888, true)
      }
    val mutable =
      if (scaled.isMutable && scaled.config == Bitmap.Config.ARGB_8888) {
        scaled
      } else {
        scaled.copy(Bitmap.Config.ARGB_8888, true).also {
          if (scaled != input && scaled != it) scaled.recycle()
        }
      }
    fastBoxBlur(mutable, radius)
    fastBoxBlur(mutable, radius)
    return mutable
  }

  private fun fastBoxBlur(bitmap: Bitmap, radius: Int) {
    if (radius < 1) return
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 1 || h <= 1) return

    val pixels = IntArray(w * h)
    val temp = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    val window = radius * 2 + 1

    // Horizontal pass
    for (y in 0 until h) {
      val rowOffset = y * w
      var rSum = 0
      var gSum = 0
      var bSum = 0
      var aSum = 0
      for (dx in -radius..radius) {
        val px = pixels[rowOffset + dx.coerceIn(0, w - 1)]
        aSum += (px ushr 24) and 0xFF
        rSum += (px ushr 16) and 0xFF
        gSum += (px ushr 8) and 0xFF
        bSum += px and 0xFF
      }
      for (x in 0 until w) {
        temp[rowOffset + x] =
          ((aSum / window) shl 24) or
            ((rSum / window) shl 16) or
            ((gSum / window) shl 8) or
            (bSum / window)
        val outIdx = rowOffset + (x - radius).coerceIn(0, w - 1)
        val inIdx = rowOffset + (x + radius + 1).coerceIn(0, w - 1)
        val outPx = pixels[outIdx]
        val inPx = pixels[inIdx]
        aSum += ((inPx ushr 24) and 0xFF) - ((outPx ushr 24) and 0xFF)
        rSum += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
        gSum += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
        bSum += (inPx and 0xFF) - (outPx and 0xFF)
      }
    }

    // Vertical pass
    for (x in 0 until w) {
      var rSum = 0
      var gSum = 0
      var bSum = 0
      var aSum = 0
      for (dy in -radius..radius) {
        val px = temp[dy.coerceIn(0, h - 1) * w + x]
        aSum += (px ushr 24) and 0xFF
        rSum += (px ushr 16) and 0xFF
        gSum += (px ushr 8) and 0xFF
        bSum += px and 0xFF
      }
      for (y in 0 until h) {
        pixels[y * w + x] =
          ((aSum / window) shl 24) or
            ((rSum / window) shl 16) or
            ((gSum / window) shl 8) or
            (bSum / window)
        val outIdx = (y - radius).coerceIn(0, h - 1) * w + x
        val inIdx = (y + radius + 1).coerceIn(0, h - 1) * w + x
        val outPx = temp[outIdx]
        val inPx = temp[inIdx]
        aSum += ((inPx ushr 24) and 0xFF) - ((outPx ushr 24) and 0xFF)
        rSum += ((inPx ushr 16) and 0xFF) - ((outPx ushr 16) and 0xFF)
        gSum += ((inPx ushr 8) and 0xFF) - ((outPx ushr 8) and 0xFF)
        bSum += (inPx and 0xFF) - (outPx and 0xFF)
      }
    }

    bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
  }
}
