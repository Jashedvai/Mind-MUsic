package com.example.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.domain.model.AccentTone

@Immutable
data class MindColors(
  val isDark: Boolean,
  val background: Color,
  val surface: Color,
  val elevatedSurface: Color,
  val insetSurface: Color,
  val primaryText: Color,
  val secondaryText: Color,
  val accentCyan: Color,
  val border: Color,
  val highlightEdge: Color,
  val shadowEdge: Color,
  val danger: Color,
  val warning: Color,
  val success: Color,
  val glassOverlay: Color,
  val glassBorder: Color,
)

// Obsidian Black — deep slate glass with crisp high-contrast silver text & subtle cyan accent
val ObsidianPalette =
  MindColors(
    isDark = true,
    background = Color(0xFF090C12),
    surface = Color(0xFF141A22),
    elevatedSurface = Color(0xFF202936),
    insetSurface = Color(0xFF0E131B),
    primaryText = Color(0xFFF4F6F8),
    secondaryText = Color(0xFFA5AFBA),
    accentCyan = Color(0xFF80DCD7),
    border = Color(0xFF25303E),
    highlightEdge = Color(0x28FFFFFF),
    shadowEdge = Color(0x88000000),
    danger = Color(0xFFE07A7A),
    warning = Color(0xFFD8B066),
    success = Color(0xFF80DCD7),
    glassOverlay = Color(0xCC141A22),
    glassBorder = Color(0x24F4F6F8),
  )

// Porcelain White — calm architectural stone white with pure liquid-glass highlights & deep teal accent
val PorcelainPalette =
  MindColors(
    isDark = false,
    background = Color(0xFFF1F2F4),
    surface = Color(0xFFFFFFFF),
    elevatedSurface = Color(0xFFE7EBEF),
    insetSurface = Color(0xFFE1E6EC),
    primaryText = Color(0xFF151A20),
    secondaryText = Color(0xFF68727D),
    accentCyan = Color(0xFF277E80),
    border = Color(0xFFD2D9E1),
    highlightEdge = Color(0xEBFFFFFF),
    shadowEdge = Color(0x16090C12),
    danger = Color(0xFFC23B3B),
    warning = Color(0xFFA67416),
    success = Color(0xFF277E80),
    glassOverlay = Color(0xDBFFFFFF),
    glassBorder = Color(0x99FFFFFF),
  )

fun resolveMindPalette(
  isDark: Boolean,
  accentTone: AccentTone = AccentTone.DEFAULT_TEAL,
): MindColors {
  val base = if (isDark) ObsidianPalette else PorcelainPalette
  val resolvedAccent =
    when (accentTone) {
      AccentTone.DEFAULT_TEAL -> base.accentCyan
      AccentTone.ICE_SILVER -> if (isDark) Color(0xFFC8D7E6) else Color(0xFF425970)
      AccentTone.AMBER_STUDIO -> if (isDark) Color(0xFFE0B472) else Color(0xFF9E6418)
      AccentTone.SAGE_MIST -> if (isDark) Color(0xFF9BD4B8) else Color(0xFF2D7659)
    }
  return base.copy(accentCyan = resolvedAccent, success = resolvedAccent)
}
