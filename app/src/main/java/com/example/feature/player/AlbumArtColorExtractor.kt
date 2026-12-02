package com.example.feature.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.ColorUtils
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.core.designsystem.MindColors
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class AlbumGlassPalette(
  val dominant: Color,
  val vibrant: Color,
  val muted: Color,
  val deepTint: Color,
  val isExtractedFromArt: Boolean,
)

fun defaultAlbumGlassPalette(colors: MindColors): AlbumGlassPalette {
  val dominant = lerp(colors.elevatedSurface, colors.accentCyan, if (colors.isDark) 0.42f else 0.30f)
  val vibrant = colors.accentCyan
  val muted = lerp(colors.surface, colors.accentCyan, if (colors.isDark) 0.22f else 0.16f)
  val deepTint = lerp(colors.background, colors.accentCyan, if (colors.isDark) 0.14f else 0.08f)
  return AlbumGlassPalette(
    dominant = dominant,
    vibrant = vibrant,
    muted = muted,
    deepTint = deepTint,
    isExtractedFromArt = false,
  )
}

private object AlbumGlassPaletteCache {
  private val cache = LruCache<String, AlbumGlassPalette>(32)

  fun get(key: String): AlbumGlassPalette? = cache.get(key)

  fun put(key: String, palette: AlbumGlassPalette) {
    cache.put(key, palette)
  }
}

private class ColorBucket {
  var count: Int = 0
  var sumR: Long = 0
  var sumG: Long = 0
  var sumB: Long = 0
  var avgSat: Float = 0f
  var avgLum: Float = 0f
}

/**
 * Extracts dominant, vibrant, muted, and atmospheric tint colors from an album cover bitmap
 * for dynamic liquid glass-morphism backdrop rendering.
 */
fun extractAlbumGlassPalette(
  bitmap: Bitmap,
  fallbackColors: MindColors,
): AlbumGlassPalette {
  val w = bitmap.width
  val h = bitmap.height
  if (w <= 0 || h <= 0) return defaultAlbumGlassPalette(fallbackColors)

  val stepX = (w / 40).coerceAtLeast(1)
  val stepY = (h / 40).coerceAtLeast(1)
  val buckets = HashMap<Int, ColorBucket>(128)
  val hsl = FloatArray(3)
  var totalPixels = 0

  var y = 0
  while (y < h) {
    var x = 0
    while (x < w) {
      val pixel = bitmap.getPixel(x, y)
      val alpha = (pixel ushr 24) and 0xFF
      if (alpha >= 40) {
        val r = (pixel ushr 16) and 0xFF
        val g = (pixel ushr 8) and 0xFF
        val b = pixel and 0xFF
        val key = ((r ushr 3) shl 10) or ((g ushr 3) shl 5) or (b ushr 3)
        val bucket = buckets.getOrPut(key) { ColorBucket() }
        bucket.count += 1
        bucket.sumR += r
        bucket.sumG += g
        bucket.sumB += b
        totalPixels += 1
      }
      x += stepX
    }
    y += stepY
  }

  if (totalPixels == 0 || buckets.isEmpty()) {
    return defaultAlbumGlassPalette(fallbackColors)
  }

  val scoredBuckets =
    buckets.values
      .map { bucket ->
        val avgR = (bucket.sumR / bucket.count).toInt().coerceIn(0, 255)
        val avgG = (bucket.sumG / bucket.count).toInt().coerceIn(0, 255)
        val avgB = (bucket.sumB / bucket.count).toInt().coerceIn(0, 255)
        val rgb = (0xFF shl 24) or (avgR shl 16) or (avgG shl 8) or avgB
        ColorUtils.RGBToHSL(avgR, avgG, avgB, hsl)
        bucket.avgSat = hsl[1]
        bucket.avgLum = hsl[2]
        Triple(rgb, bucket, hsl.copyOf())
      }

  // Dominant: balance pixel frequency with chromatic richness so black/white borders don't dominate
  val dominantTriple =
    scoredBuckets.maxByOrNull { (_, bucket, bucketHsl) ->
      val lumPenalty = if (bucketHsl[2] < 0.08f || bucketHsl[2] > 0.93f) 0.35f else 1.0f
      val chromaWeight = 0.45f + bucketHsl[1] * 1.15f
      bucket.count.toFloat() * chromaWeight * lumPenalty
    } ?: return defaultAlbumGlassPalette(fallbackColors)

  val rawDominantRgb = dominantTriple.first
  val dominantHsl = dominantTriple.third

  // Vibrant: prioritize colorful mid-tone highlight present in meaningful area
  val vibrantTriple =
    scoredBuckets
      .filter { (_, bucket, _) -> bucket.count >= (totalPixels * 0.012f).toInt().coerceAtLeast(1) }
      .maxByOrNull { (_, bucket, bucketHsl) ->
        val midLumScore = 1f - abs(bucketHsl[2] - 0.54f).coerceIn(0f, 0.54f)
        val satScore = bucketHsl[1] * bucketHsl[1] + 0.08f
        satScore * midLumScore * sqrt(bucket.count.toFloat())
      } ?: dominantTriple

  // Muted secondary: find distinct color away from dominant for two-tone frosted glass depth
  val mutedTriple =
    scoredBuckets
      .filter { (rgb, bucket, bucketHsl) ->
        bucket.count >= (totalPixels * 0.015f).toInt().coerceAtLeast(1) &&
          colorDistance(rgb, rawDominantRgb, bucketHsl, dominantHsl) >= 0.24f
      }
      .maxByOrNull { (_, bucket, bucketHsl) ->
        bucket.count.toFloat() * (0.65f + bucketHsl[1] * 0.7f)
      }

  val dominantColor = tuneColorForGlass(rawDominantRgb, fallbackColors.isDark, targetLumDark = 0.42f, targetLumLight = 0.62f, minSat = 0.16f)
  val vibrantColor = tuneColorForGlass(vibrantTriple.first, fallbackColors.isDark, targetLumDark = 0.56f, targetLumLight = 0.54f, minSat = 0.30f)

  val mutedColor =
    if (mutedTriple != null) {
      tuneColorForGlass(mutedTriple.first, fallbackColors.isDark, targetLumDark = 0.34f, targetLumLight = 0.70f, minSat = 0.12f)
    } else {
      // Harmonic analog shift when artwork is monochromatic
      val shiftedHsl = dominantHsl.copyOf()
      shiftedHsl[0] = (shiftedHsl[0] + 28f) % 360f
      shiftedHsl[1] = (shiftedHsl[1] * 0.78f).coerceIn(0.14f, 0.72f)
      shiftedHsl[2] = if (fallbackColors.isDark) 0.32f else 0.72f
      Color(ColorUtils.HSLToColor(shiftedHsl))
    }

  val deepTintHsl = dominantHsl.copyOf()
  deepTintHsl[1] = deepTintHsl[1].coerceIn(0.18f, 0.68f)
  deepTintHsl[2] = if (fallbackColors.isDark) 0.16f else 0.86f
  val deepTintColor =
    lerp(
      fallbackColors.background,
      Color(ColorUtils.HSLToColor(deepTintHsl)),
      if (fallbackColors.isDark) 0.72f else 0.64f,
    )

  return AlbumGlassPalette(
    dominant = dominantColor,
    vibrant = vibrantColor,
    muted = mutedColor,
    deepTint = deepTintColor,
    isExtractedFromArt = true,
  )
}

private fun tuneColorForGlass(
  rgb: Int,
  isDark: Boolean,
  targetLumDark: Float,
  targetLumLight: Float,
  minSat: Float,
): Color {
  val hsl = FloatArray(3)
  ColorUtils.colorToHSL(rgb, hsl)
  if (hsl[1] > 0.04f) {
    hsl[1] = hsl[1].coerceIn(minSat, 0.88f)
  }
  hsl[2] =
    if (isDark) {
      ((hsl[2] * 0.45f) + (targetLumDark * 0.55f)).coerceIn(0.24f, 0.68f)
    } else {
      ((hsl[2] * 0.40f) + (targetLumLight * 0.60f)).coerceIn(0.40f, 0.78f)
    }
  return Color(ColorUtils.HSLToColor(hsl))
}

private fun colorDistance(
  rgbA: Int,
  rgbB: Int,
  hslA: FloatArray,
  hslB: FloatArray,
): Float {
  val hueDiff = abs(hslA[0] - hslB[0]).let { minOf(it, 360f - it) } / 180f
  val dr = (((rgbA ushr 16) and 0xFF) - ((rgbB ushr 16) and 0xFF)) / 255f
  val dg = (((rgbA ushr 8) and 0xFF) - ((rgbB ushr 8) and 0xFF)) / 255f
  val db = ((rgbA and 0xFF) - (rgbB and 0xFF)) / 255f
  val rgbDist = sqrt(dr * dr + dg * dg + db * db) / 1.732f
  return maxOf(rgbDist, hueDiff * 0.8f)
}

@Composable
fun rememberAlbumGlassPalette(
  artworkUri: String?,
  fallbackColors: MindColors,
): AlbumGlassPalette {
  val context = LocalContext.current
  val defaultPalette =
    remember(fallbackColors.isDark, fallbackColors.accentCyan, fallbackColors.background) {
      defaultAlbumGlassPalette(fallbackColors)
    }
  val cacheKey =
    if (artworkUri.isNullOrBlank()) null
    else "${artworkUri}|dark=${fallbackColors.isDark}|bg=${fallbackColors.background.toArgb()}"

  var palette by
    remember(cacheKey, defaultPalette) {
      mutableStateOf(
        if (cacheKey != null) AlbumGlassPaletteCache.get(cacheKey) ?: defaultPalette
        else defaultPalette,
      )
    }

  LaunchedEffect(cacheKey, fallbackColors.isDark) {
    if (cacheKey == null || artworkUri.isNullOrBlank()) {
      palette = defaultPalette
      return@LaunchedEffect
    }
    AlbumGlassPaletteCache.get(cacheKey)?.let { cached ->
      palette = cached
      return@LaunchedEffect
    }
    val extracted = loadAndExtractPalette(context, artworkUri, fallbackColors)
    if (extracted != null) {
      AlbumGlassPaletteCache.put(cacheKey, extracted)
      palette = extracted
    } else {
      palette = defaultPalette
    }
  }

  return palette
}

private suspend fun loadAndExtractPalette(
  context: Context,
  artworkUri: String,
  fallbackColors: MindColors,
): AlbumGlassPalette? {
  return try {
    val request =
      ImageRequest.Builder(context)
        .data(artworkUri)
        .allowHardware(false)
        .size(64, 64)
        .build()
    val result = withContext(Dispatchers.IO) { context.imageLoader.execute(request) }
    val drawable = (result as? SuccessResult)?.drawable ?: return null
    val bitmap =
      if (drawable is BitmapDrawable && drawable.bitmap != null) {
        drawable.bitmap
      } else {
        val bw = drawable.intrinsicWidth.coerceIn(16, 64)
        val bh = drawable.intrinsicHeight.coerceIn(16, 64)
        Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also { bmp ->
          val canvas = Canvas(bmp)
          drawable.setBounds(0, 0, canvas.width, canvas.height)
          drawable.draw(canvas)
        }
      }
    withContext(Dispatchers.Default) {
      extractAlbumGlassPalette(bitmap, fallbackColors)
    }
  } catch (_: Throwable) {
    null
  }
}
