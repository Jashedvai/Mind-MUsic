package com.example.core.designsystem

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.AppSettings
import com.example.domain.model.ThemeMode

val LocalMindColors = staticCompositionLocalOf { ObsidianPalette }
val LocalThemeManager = staticCompositionLocalOf<ThemeManager?> { null }
val LocalMindVisualSettings = staticCompositionLocalOf { AppSettings() }

private fun buildMindShapes(cornerDp: Int): Shapes {
  val base = cornerDp.coerceIn(10, 28)
  return Shapes(
    extraSmall = RoundedCornerShape((base * 0.25f).dp),
    small = RoundedCornerShape((base * 0.50f).dp),
    medium = RoundedCornerShape((base * 0.75f).dp),
    large = RoundedCornerShape(base.dp),
    extraLarge = RoundedCornerShape((base + 4).dp),
  )
}

/**
 * Provides reactive 'Obsidian Black' and 'Porcelain White' Liquid Glass color schemes,
 * visual Master Grid / Appearance settings, and [ThemeManager] across all UI components.
 */
@Composable
fun ThemeProvider(
  themeManager: ThemeManager,
  visualSettings: AppSettings = AppSettings(),
  content: @Composable () -> Unit,
) {
  val themeMode by themeManager.themeMode.collectAsStateWithLifecycle()
  val resolvedSettings = visualSettings.copy(themeMode = themeMode)
  MindMusicThemeInternal(
    themeMode = themeMode,
    visualSettings = resolvedSettings,
    themeManager = themeManager,
    content = content,
  )
}

@Composable
fun MindMusicTheme(
  themeMode: ThemeMode = ThemeMode.OBSIDIAN_BLACK,
  visualSettings: AppSettings = AppSettings(themeMode = themeMode),
  content: @Composable () -> Unit,
) {
  MindMusicThemeInternal(
    themeMode = themeMode,
    visualSettings = visualSettings.copy(themeMode = themeMode),
    themeManager = LocalThemeManager.current,
    content = content,
  )
}

@Composable
private fun MindMusicThemeInternal(
  themeMode: ThemeMode,
  visualSettings: AppSettings,
  themeManager: ThemeManager?,
  content: @Composable () -> Unit,
) {
  val useDark =
    when (themeMode) {
      ThemeMode.SYSTEM -> isSystemInDarkTheme()
      ThemeMode.OBSIDIAN_BLACK -> true
      ThemeMode.PORCELAIN_WHITE -> false
    }

  val palette = resolveMindPalette(isDark = useDark, accentTone = visualSettings.accentTone)
  val typography = buildMindTypography(visualSettings.typographyScale)
  val shapes = buildMindShapes(visualSettings.uiCornerRadiusDp)

  val m3Scheme =
    if (useDark) {
      darkColorScheme(
        primary = palette.accentCyan,
        onPrimary = Color(0xFF090C12),
        primaryContainer = palette.elevatedSurface,
        onPrimaryContainer = palette.primaryText,
        secondary = palette.secondaryText,
        onSecondary = palette.surface,
        secondaryContainer = palette.insetSurface,
        onSecondaryContainer = palette.primaryText,
        tertiary = palette.accentCyan,
        background = palette.background,
        onBackground = palette.primaryText,
        surface = palette.surface,
        onSurface = palette.primaryText,
        surfaceVariant = palette.elevatedSurface,
        onSurfaceVariant = palette.secondaryText,
        outline = palette.border,
        error = palette.danger,
        onError = Color.White,
      )
    } else {
      lightColorScheme(
        primary = palette.accentCyan,
        onPrimary = Color.White,
        primaryContainer = palette.elevatedSurface,
        onPrimaryContainer = palette.primaryText,
        secondary = palette.secondaryText,
        onSecondary = palette.surface,
        secondaryContainer = palette.insetSurface,
        onSecondaryContainer = palette.primaryText,
        tertiary = palette.accentCyan,
        background = palette.background,
        onBackground = palette.primaryText,
        surface = palette.surface,
        onSurface = palette.primaryText,
        surfaceVariant = palette.elevatedSurface,
        onSurfaceVariant = palette.secondaryText,
        outline = palette.border,
        error = palette.danger,
        onError = Color.White,
      )
    }

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        val insetsController = WindowCompat.getInsetsController(window, view)
        insetsController.isAppearanceLightStatusBars = !useDark
        insetsController.isAppearanceLightNavigationBars = !useDark
      }
    }
  }

  CompositionLocalProvider(
    LocalMindColors provides palette,
    LocalThemeManager provides themeManager,
    LocalMindVisualSettings provides visualSettings,
  ) {
    MaterialTheme(
      colorScheme = m3Scheme,
      typography = typography,
      shapes = shapes,
      content = content,
    )
  }
}
