package com.example.core.designsystem

import com.example.core.preferences.UserPreferencesRepository
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

enum class SkeuoColorScheme(val displayName: String, val themeMode: ThemeMode) {
  OBSIDIAN_BLACK("Obsidian Black", ThemeMode.OBSIDIAN_BLACK),
  PORCELAIN_WHITE("Porcelain White", ThemeMode.PORCELAIN_WHITE),
  SYSTEM("System", ThemeMode.SYSTEM),
}

/**
 * Centralized ThemeManager controlling skeuomorphic 'Obsidian Black' and 'Porcelain White'
 * color schemes across the app, optionally backed by DataStore preferences for persistence.
 */
class ThemeManager(
  private val preferencesRepository: UserPreferencesRepository? = null,
  private val scope: CoroutineScope? = null,
  initialThemeMode: ThemeMode = ThemeMode.OBSIDIAN_BLACK,
) {
  private val _themeMode = MutableStateFlow(initialThemeMode)
  val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

  private val _activeScheme = MutableStateFlow(schemeFromMode(initialThemeMode))
  val activeScheme: StateFlow<SkeuoColorScheme> = _activeScheme.asStateFlow()

  init {
    if (preferencesRepository != null && scope != null) {
      scope.launch {
        preferencesRepository.settingsFlow
          .map { it.themeMode }
          .distinctUntilChanged()
          .collect { persistedMode ->
            _themeMode.value = persistedMode
            _activeScheme.value = schemeFromMode(persistedMode)
          }
      }
    }
  }

  fun setThemeMode(mode: ThemeMode) {
    _themeMode.value = mode
    _activeScheme.value = schemeFromMode(mode)
    if (preferencesRepository != null && scope != null) {
      scope.launch { preferencesRepository.setThemeMode(mode) }
    }
  }

  fun setScheme(scheme: SkeuoColorScheme) = setThemeMode(scheme.themeMode)

  fun setObsidianBlack() = setThemeMode(ThemeMode.OBSIDIAN_BLACK)

  fun setPorcelainWhite() = setThemeMode(ThemeMode.PORCELAIN_WHITE)

  /**
   * Toggles directly between 'Obsidian Black' and 'Porcelain White'.
   */
  fun toggleTheme(isSystemInDarkTheme: Boolean = false) {
    val nextMode =
      if (isDarkActive(isSystemInDarkTheme)) {
        ThemeMode.PORCELAIN_WHITE
      } else {
        ThemeMode.OBSIDIAN_BLACK
      }
    setThemeMode(nextMode)
  }

  fun isDarkActive(isSystemInDarkTheme: Boolean = false): Boolean =
    when (_themeMode.value) {
      ThemeMode.SYSTEM -> isSystemInDarkTheme
      ThemeMode.OBSIDIAN_BLACK -> true
      ThemeMode.PORCELAIN_WHITE -> false
    }

  fun resolvePalette(isSystemInDarkTheme: Boolean = false): MindColors =
    if (isDarkActive(isSystemInDarkTheme)) ObsidianPalette else PorcelainPalette

  fun currentSchemeLabel(isSystemInDarkTheme: Boolean = false): String =
    if (isDarkActive(isSystemInDarkTheme)) {
      SkeuoColorScheme.OBSIDIAN_BLACK.displayName
    } else {
      SkeuoColorScheme.PORCELAIN_WHITE.displayName
    }

  private fun schemeFromMode(mode: ThemeMode): SkeuoColorScheme =
    when (mode) {
      ThemeMode.OBSIDIAN_BLACK -> SkeuoColorScheme.OBSIDIAN_BLACK
      ThemeMode.PORCELAIN_WHITE -> SkeuoColorScheme.PORCELAIN_WHITE
      ThemeMode.SYSTEM -> SkeuoColorScheme.SYSTEM
    }
}
