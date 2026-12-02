package com.example.feature.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.designsystem.LiquidGlassSeekBar
import com.example.core.designsystem.LiquidGlassSurface
import com.example.core.designsystem.LiquidGlassTransportButton
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.LocalMindVisualSettings
import com.example.core.designsystem.MusicHeaderActionCluster
import com.example.core.designsystem.PlaybackTimestampStyle
import com.example.core.designsystem.RealtimeWaveformStrip
import com.example.core.designsystem.SleepTimerDialDialog
import com.example.domain.model.AppSettings
import com.example.domain.model.AudioFocusStatus
import com.example.domain.model.AudioOutputDevice
import com.example.domain.model.ComponentAlignment
import com.example.domain.model.EqualizerState
import com.example.domain.model.MusicTrack
import com.example.domain.model.PlaybackState
import com.example.domain.model.PlayerVisualMode
import com.example.domain.model.RepeatMode
import com.example.domain.model.SourceType
import com.example.domain.model.VisualizerMode
import com.example.domain.model.formatDurationMs
import com.example.feature.settings.CustomizationActions
import com.example.feature.settings.ThreeDotCustomizationSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
  playbackState: PlaybackState,
  settings: AppSettings,
  onBack: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onToggleFavorite: (MusicTrack) -> Unit,
  onVisualModeChange: (PlayerVisualMode) -> Unit,
  onVisualizerModeChange: (VisualizerMode) -> Unit,
  onTogglePlayPause: () -> Unit,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onPlaybackSpeedChange: (Float) -> Unit = {},
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit,
  onVolumeChange: (Float) -> Unit = {},
  onSkipToQueueIndex: (Int) -> Unit,
  onRemoveFromQueue: (Int) -> Unit,
  onClearQueue: () -> Unit,
  onStartSleepTimer: (Int, Boolean) -> Unit,
  onStopAfterTrack: (Boolean) -> Unit,
  onCancelSleepTimer: () -> Unit,
  onToggleAutoShuffle: () -> Unit = {},
  onToggleWaveformBar: () -> Unit = {},
  onSaveTrackLyrics: (String, String) -> Unit = { _, _ -> },
  onOpenQueueScreen: (() -> Unit)? = null,
  onOpenThreeDotMenu: (() -> Unit)? = null,
  onToggleTheme: (() -> Unit)? = null,
  customizationActions: CustomizationActions? = null,
  equalizerState: EqualizerState = EqualizerState(),
  connectedDevices: List<AudioOutputDevice> = emptyList(),
  excludedFolders: List<String> = emptyList(),
  hasAudioPermission: Boolean = true,
  isPreviewActive: Boolean = false,
) {
  BackHandler(onBack = onBack)

  val colors = LocalMindColors.current
  val visual = settings
  val haptics = LocalHapticFeedback.current
  val track = playbackState.currentTrack
  val albumPalette = rememberAlbumGlassPalette(artworkUri = track?.artworkUri, fallbackColors = colors)

  var showLocalThreeDotMenu by remember { mutableStateOf(false) }
  var showQueueSheet by remember { mutableStateOf(false) }
  var showSleepDialog by remember { mutableStateOf(false) }
  var showLyricsSheet by remember { mutableStateOf(false) }
  var swipeDragOffsetPx by remember { mutableFloatStateOf(0f) }
  var swipeThresholdMet by remember { mutableStateOf(false) }
  var verticalVolumeGestureActive by remember { mutableStateOf(false) }
  var showVolumeHud by remember { mutableStateOf(false) }
  var liveVolumeFraction by remember { mutableFloatStateOf(playbackState.volumeFraction) }

  LaunchedEffect(playbackState.volumeFraction, verticalVolumeGestureActive) {
    if (!verticalVolumeGestureActive) {
      liveVolumeFraction = playbackState.volumeFraction
    }
  }

  LaunchedEffect(showVolumeHud, verticalVolumeGestureActive) {
    if (showVolumeHud && !verticalVolumeGestureActive) {
      kotlinx.coroutines.delay(950L)
      showVolumeHud = false
    }
  }

  val animatedSwipeShiftX by
    animateFloatAsState(
      targetValue =
        if (visual.reduceMotion) 0f
        else (swipeDragOffsetPx * 0.40f).coerceIn(-110f, 110f),
      animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
      label = "now_playing_swipe_shift",
    )

  val progressFraction =
    if (playbackState.durationMs > 0L) {
      (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
      0f
    }

  val fallbackActions =
    remember(
      settings,
      customizationActions,
      onOpenEqualizer,
      onVisualModeChange,
      onVisualizerModeChange,
      onPlaybackSpeedChange,
      onToggleShuffle,
      onCycleRepeat,
      onToggleAutoShuffle,
      onToggleWaveformBar,
      onOpenQueueScreen,
      track,
    ) {
      customizationActions
        ?: CustomizationActions(
          onUpdateSettings = { transform ->
            val updated = transform(settings)
            if (updated.playerVisualMode != settings.playerVisualMode) {
              onVisualModeChange(updated.playerVisualMode)
            }
            if (updated.visualizerMode != settings.visualizerMode) {
              onVisualizerModeChange(updated.visualizerMode)
            }
          },
          onApplyVisualPreset = {},
          onApplyTimeWarpPreset = {},
          onResetAppearance = {},
          onResetMasterGrid = {},
          onResetTimeWarp = {},
          onRestoreAllDefaults = {},
          onPlaybackSpeedChange = onPlaybackSpeedChange,
          onToggleShuffle = onToggleShuffle,
          onToggleAutoShuffle = onToggleAutoShuffle,
          onCycleRepeat = onCycleRepeat,
          onToggleWaveformBar = onToggleWaveformBar,
          onOpenSleepTimer = {
            showLocalThreeDotMenu = false
            showSleepDialog = true
          },
          onOpenEqualizer = {
            showLocalThreeDotMenu = false
            onOpenEqualizer()
          },
          onOpenQueue = {
            showLocalThreeDotMenu = false
            if (onOpenQueueScreen != null) onOpenQueueScreen() else showQueueSheet = true
          },
          onClearQueue = onClearQueue,
          onOpenLyrics = {
            showLocalThreeDotMenu = false
            showLyricsSheet = true
          },
          onToggleCurrentFavorite = { track?.let(onToggleFavorite) },
          onDismissMenu = { showLocalThreeDotMenu = false },
        )
    }

  CompositionLocalProvider(LocalMindVisualSettings provides settings) {
  Box(
    contentAlignment = Alignment.TopCenter,
    modifier =
      Modifier
        .fillMaxSize()
        .background(colors.background)
        .testTag("now_playing_screen"),
  ) {
    NowPlayingBlurredBackdrop(
      artworkUri = track?.artworkUri,
      animationIntensity = visual.animationIntensity,
      albumPalette = albumPalette,
      isPlaying = playbackState.isPlaying,
      modifier = Modifier.fillMaxSize(),
    )

    if (visual.backgroundVisualizerEnabled) {
      NowPlayingAudioBackgroundVisualizer(
        spectrumSamples = playbackState.visualizerSamples,
        waveformSamples = playbackState.waveformSamples,
        beatPulse = playbackState.beatPulse,
        bassEnergy = playbackState.bassEnergy,
        isPlaying = playbackState.isPlaying,
        motionIntensity = visual.motionIntensity,
        reduceMotion = visual.reduceMotion,
        albumPalette = albumPalette,
        modifier = Modifier.fillMaxSize(),
      )
    }

    val portraitScrollState = rememberScrollState()
    val landscapeScrollState = rememberScrollState()

    val onSwipeNextAction = { onNext() }
    val onSwipePrevAction = { onPrevious() }
    val onSwipeVolumeUpdate: (Float) -> Unit = { vol ->
      liveVolumeFraction = vol
      onVolumeChange(vol)
    }

    BoxWithConstraints(
      contentAlignment = Alignment.TopCenter,
      modifier =
        Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing)
          .playerSwipeGestures(
            enableHorizontal = true,
            enableVerticalProvider = { portraitScrollState.maxValue == 0 },
            volumeFraction = liveVolumeFraction,
            onHorizontalDrag = { offsetPx, met ->
              swipeDragOffsetPx = offsetPx
              swipeThresholdMet = met
            },
            onHorizontalEnd = {
              swipeDragOffsetPx = 0f
              swipeThresholdMet = false
            },
            onNext = onSwipeNextAction,
            onPrevious = onSwipePrevAction,
            onVolumeChange = onSwipeVolumeUpdate,
            onVerticalDragStateChange = { active ->
              verticalVolumeGestureActive = active
              if (active) showVolumeHud = true
            },
          ),
    ) {
      // Dedicated right-edge vertical volume swipe rail placed behind foreground controls
      Box(
        modifier =
          Modifier
            .align(Alignment.CenterEnd)
            .width(40.dp)
            .fillMaxHeight(0.50f)
            .playerSwipeGestures(
              enableHorizontal = true,
              enableVertical = true,
              volumeFraction = liveVolumeFraction,
              onHorizontalDrag = { offsetPx, met ->
                swipeDragOffsetPx = offsetPx
                swipeThresholdMet = met
              },
              onHorizontalEnd = {
                swipeDragOffsetPx = 0f
                swipeThresholdMet = false
              },
              onNext = onSwipeNextAction,
              onPrevious = onSwipePrevAction,
              onVolumeChange = onSwipeVolumeUpdate,
              onVerticalDragStateChange = { active ->
                verticalVolumeGestureActive = active
                if (active) showVolumeHud = true
              },
            )
            .testTag("now_playing_volume_swipe_zone"),
      )

      val isLandscape = maxWidth >= 600.dp && maxWidth > maxHeight
      val screenMaxHeight = maxHeight
      val horizontalPad =
        if (maxWidth < 360.dp) 12.dp
        else visual.horizontalMarginDp.dp.coerceIn(16.dp, 28.dp)
      val sectionGap = visual.screenSpacingDp.dp.coerceIn(12.dp, 24.dp)

      if (isLandscape) {
        Column(
          modifier =
            Modifier
              .widthIn(max = 920.dp)
              .fillMaxSize()
              .padding(horizontal = horizontalPad, vertical = 10.dp),
        ) {
          NowPlayingTopBar(
            playbackState = playbackState,
            isEqualizerEnabled = equalizerState.enabled,
            onBack = onBack,
            onOpenEqualizer = onOpenEqualizer,
            onToggleTheme = onToggleTheme,
            onMoreClick = {
              if (onOpenThreeDotMenu != null) onOpenThreeDotMenu() else showLocalThreeDotMenu = true
            },
          )
          Spacer(modifier = Modifier.height(12.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            modifier = Modifier.fillMaxSize().weight(1f),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.weight(0.46f).fillMaxHeight(),
            ) {
              val landscapeArtSize = (screenMaxHeight - 104.dp).coerceIn(180.dp, visual.artworkSizeDp.dp)
              NowPlayingVisualCenterpiece(
                track = track,
                playbackState = playbackState,
                settings = visual,
                progressFraction = progressFraction,
                artworkSize = landscapeArtSize,
                albumPalette = albumPalette,
                modifier =
                  Modifier
                    .graphicsLayer {
                      translationX = animatedSwipeShiftX
                      rotationZ = (animatedSwipeShiftX / 110f) * 3.0f
                    }
                    .playerSwipeGestures(
                      enableHorizontal = true,
                      enableVertical = true,
                      volumeFraction = liveVolumeFraction,
                      onHorizontalDrag = { offsetPx, met ->
                        swipeDragOffsetPx = offsetPx
                        swipeThresholdMet = met
                      },
                      onHorizontalEnd = {
                        swipeDragOffsetPx = 0f
                        swipeThresholdMet = false
                      },
                      onNext = onSwipeNextAction,
                      onPrevious = onSwipePrevAction,
                      onVolumeChange = onSwipeVolumeUpdate,
                      onVerticalDragStateChange = { active ->
                        verticalVolumeGestureActive = active
                        if (active) showVolumeHud = true
                      },
                    )
                    .testTag("now_playing_gesture_surface"),
              )
            }
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
              modifier = Modifier.weight(0.54f).fillMaxHeight().verticalScroll(landscapeScrollState),
            ) {
              NowPlayingControlsColumn(
                track = track,
                playbackState = playbackState,
                settings = visual,
                progressFraction = progressFraction,
                sectionGap = sectionGap,
                onToggleFavorite = onToggleFavorite,
                onTogglePlayPause = onTogglePlayPause,
                onPrevious = onPrevious,
                onNext = onNext,
                onSeekTo = onSeekTo,
                onToggleShuffle = onToggleShuffle,
                onCycleRepeat = onCycleRepeat,
              )
            }
          }
        }
      } else {
        val maxPortraitArt = (maxHeight * 0.34f).coerceIn(168.dp, 260.dp)
        val portraitArtSize = visual.artworkSizeDp.dp.coerceIn(168.dp, maxPortraitArt)

        Column(
          horizontalAlignment =
            when (visual.componentAlignment) {
              ComponentAlignment.CENTERED -> Alignment.CenterHorizontally
              ComponentAlignment.BALANCED -> Alignment.CenterHorizontally
            },
          modifier =
            Modifier
              .widthIn(max = 520.dp)
              .fillMaxSize()
              .verticalScroll(portraitScrollState)
              .padding(horizontal = horizontalPad, vertical = 10.dp),
        ) {
          NowPlayingTopBar(
            playbackState = playbackState,
            isEqualizerEnabled = equalizerState.enabled,
            onBack = onBack,
            onOpenEqualizer = onOpenEqualizer,
            onToggleTheme = onToggleTheme,
            onMoreClick = {
              if (onOpenThreeDotMenu != null) onOpenThreeDotMenu() else showLocalThreeDotMenu = true
            },
          )

          if (visual.componentAlignment == ComponentAlignment.CENTERED) {
            Spacer(modifier = Modifier.weight(0.45f, fill = true))
          } else {
            Spacer(modifier = Modifier.height(sectionGap))
          }

          NowPlayingVisualCenterpiece(
            track = track,
            playbackState = playbackState,
            settings = visual,
            progressFraction = progressFraction,
            artworkSize = portraitArtSize,
            albumPalette = albumPalette,
            modifier =
              Modifier
                .graphicsLayer {
                  translationX = animatedSwipeShiftX
                  rotationZ = (animatedSwipeShiftX / 110f) * 3.0f
                }
                .playerSwipeGestures(
                  enableHorizontal = true,
                  enableVertical = true,
                  volumeFraction = liveVolumeFraction,
                  onHorizontalDrag = { offsetPx, met ->
                    swipeDragOffsetPx = offsetPx
                    swipeThresholdMet = met
                  },
                  onHorizontalEnd = {
                    swipeDragOffsetPx = 0f
                    swipeThresholdMet = false
                  },
                  onNext = onSwipeNextAction,
                  onPrevious = onSwipePrevAction,
                  onVolumeChange = onSwipeVolumeUpdate,
                  onVerticalDragStateChange = { active ->
                    verticalVolumeGestureActive = active
                    if (active) showVolumeHud = true
                  },
                )
                .testTag("now_playing_gesture_surface"),
          )

          Spacer(modifier = Modifier.height(sectionGap + 4.dp))

          NowPlayingControlsColumn(
            track = track,
            playbackState = playbackState,
            settings = visual,
            progressFraction = progressFraction,
            sectionGap = sectionGap,
            onToggleFavorite = onToggleFavorite,
            onTogglePlayPause = onTogglePlayPause,
            onPrevious = onPrevious,
            onNext = onNext,
            onSeekTo = onSeekTo,
            onToggleShuffle = onToggleShuffle,
            onCycleRepeat = onCycleRepeat,
          )

          if (visual.componentAlignment == ComponentAlignment.CENTERED) {
            Spacer(modifier = Modifier.weight(0.55f, fill = true))
          } else {
            Spacer(modifier = Modifier.height(16.dp))
          }
        }
      }

      SkeuoSkipTrackGestureIndicator(
        visible = kotlin.math.abs(swipeDragOffsetPx) > 24f,
        isNext = swipeDragOffsetPx < 0f,
        thresholdMet = swipeThresholdMet,
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 64.dp),
      )

      SkeuoVerticalVolumeHud(
        visible = showVolumeHud,
        volumeFraction = liveVolumeFraction,
        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp),
      )
    }

    SkeuoLyricsSheet(
      visible = showLyricsSheet,
      track = track,
      positionMs = playbackState.positionMs,
      onSeekTo = onSeekTo,
      onSaveLyrics = onSaveTrackLyrics,
      onDismiss = { showLyricsSheet = false },
    )
  }

  if (onOpenThreeDotMenu == null) {
    ThreeDotCustomizationSheet(
      visible = showLocalThreeDotMenu,
      settings = visual,
      playbackState = playbackState,
      equalizerState = equalizerState,
      connectedDevices = connectedDevices,
      excludedFolders = excludedFolders,
      hasAudioPermission = hasAudioPermission,
      isPreviewActive = isPreviewActive,
      actions = fallbackActions,
      onDismiss = { showLocalThreeDotMenu = false },
    )
  }

  if (showQueueSheet) {
    ModalBottomSheet(
      onDismissRequest = { showQueueSheet = false },
      containerColor = colors.surface,
      contentColor = colors.primaryText,
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Up next (${playbackState.queue.size})", style = MaterialTheme.typography.titleLarge)
          if (playbackState.queue.isNotEmpty()) {
            TextButton(onClick = onClearQueue) { Text("Clear") }
          }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (playbackState.queue.isEmpty()) {
          Text("Queue is empty.", style = MaterialTheme.typography.bodyMedium, color = colors.secondaryText)
        } else {
          playbackState.queue.forEachIndexed { index, qTrack ->
            val isCurrent = index == playbackState.currentQueueIndex
            LiquidGlassSurface(
              cornerRadius = 14.dp,
              elevated = isCurrent,
              onClick = { onSkipToQueueIndex(index) },
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              ) {
                Text(
                  text = "${index + 1}",
                  style = PlaybackTimestampStyle,
                  color = if (isCurrent) colors.accentCyan else colors.secondaryText,
                  modifier = Modifier.width(24.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    qTrack.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isCurrent) colors.accentCyan else colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    qTrack.artist,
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
                ) {
                  Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove from queue", tint = colors.secondaryText)
                }
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(20.dp))
      }
    }
  }

  if (showSleepDialog) {
    SleepTimerDialDialog(
      sleepTimerState = playbackState.sleepTimer,
      onStartSleepTimer = onStartSleepTimer,
      onStopAfterTrack = onStopAfterTrack,
      onCancelSleepTimer = onCancelSleepTimer,
      onDismiss = { showSleepDialog = false },
    )
  }
  }
}

@Composable
private fun NowPlayingTopBar(
  playbackState: PlaybackState,
  isEqualizerEnabled: Boolean,
  onBack: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onToggleTheme: (() -> Unit)?,
  onMoreClick: () -> Unit,
) {
  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current
  val track = playbackState.currentTrack

  val hasFocusAlert =
    playbackState.audioFocusStatus == AudioFocusStatus.DUCKED ||
      playbackState.audioFocusStatus == AudioFocusStatus.PAUSED_TRANSIENT ||
      playbackState.audioFocusStatus == AudioFocusStatus.LOST

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
  ) {
    IconButton(
      onClick = {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onBack()
      },
      modifier = Modifier.defaultMinSize(48.dp, 48.dp).testTag("now_playing_back_btn"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
        contentDescription = stringResource(R.string.cd_back),
        tint = colors.primaryText,
      )
    }

    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
    ) {
      Text(
        text = "MIND MUSIC",
        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 15.sp, letterSpacing = 1.1.sp, fontWeight = FontWeight.SemiBold),
        color = colors.primaryText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      when {
        hasFocusAlert -> {
          Text(
            text = "Audio focus: ${playbackState.audioFocusStatus.label}",
            style = MaterialTheme.typography.labelSmall,
            color = if (playbackState.audioFocusStatus == AudioFocusStatus.DUCKED) colors.accentCyan else colors.warning,
            maxLines = 1,
            modifier = Modifier.testTag("audio_focus_status_badge"),
          )
        }
        playbackState.sleepTimer.isActive -> {
          val sleepText =
            if (playbackState.sleepTimer.stopAfterCurrentTrack) {
              "Sleep after track"
            } else {
              "Sleep · ${playbackState.sleepTimer.remainingSeconds / 60}m ${playbackState.sleepTimer.remainingSeconds % 60}s"
            }
          Text(
            text = sleepText,
            style = MaterialTheme.typography.labelSmall,
            color = colors.accentCyan,
            maxLines = 1,
          )
        }
        track != null -> {
          val sourceLabel =
            when (track.sourceType) {
              SourceType.LOCAL -> "LOCAL MUSIC"
              SourceType.YOUTUBE_EMBEDDED -> "YOUTUBE"
              SourceType.LICENSED_STREAMING -> "LICENSED"
            }
          Text(
            text = sourceLabel,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
            color = colors.secondaryText,
            maxLines = 1,
          )
        }
      }
    }

    MusicHeaderActionCluster(
      onOpenEqualizer = onOpenEqualizer,
      isEqualizerEnabled = isEqualizerEnabled,
      onToggleTheme = onToggleTheme,
      onOpenThreeDotMenu = onMoreClick,
    )
  }
}

@Composable
private fun NowPlayingVisualCenterpiece(
  track: MusicTrack?,
  playbackState: PlaybackState,
  settings: AppSettings,
  progressFraction: Float,
  artworkSize: Dp,
  albumPalette: AlbumGlassPalette,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current

  if (track == null) {
    val corner = settings.artworkCornerRadiusDp.dp
    LiquidGlassSurface(
      cornerRadius = corner,
      elevated = false,
      modifier = modifier.size(artworkSize),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize().padding(20.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Album,
          contentDescription = null,
          tint = colors.secondaryText.copy(alpha = 0.6f),
          modifier = Modifier.size(56.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
          text = "Select a track to play",
          style = MaterialTheme.typography.titleMedium,
          color = colors.secondaryText,
          textAlign = TextAlign.Center,
        )
      }
    }
    return
  }

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = modifier,
  ) {
    when (settings.playerVisualMode) {
      PlayerVisualMode.ARTWORK -> {
        val corner = settings.artworkCornerRadiusDp.dp
        val shape = RoundedCornerShape(corner)
        val transitionSpecDuration =
          if (settings.reduceMotion || !settings.artworkAnimationEnabled) 0
          else settings.playbackTransitionMs.coerceIn(100, 420)

        AnimatedContent(
          targetState = track.artworkUri,
          transitionSpec = {
            fadeIn(
              animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            ) togetherWith fadeOut(
              animationSpec = spring(stiffness = if (transitionSpecDuration == 0) Spring.StiffnessHigh else Spring.StiffnessMedium),
            )
          },
          label = "now_playing_single_artwork",
        ) { activeArtUri ->
          val ambientShadow =
            if (albumPalette.isExtractedFromArt) lerp(colors.shadowEdge, albumPalette.dominant, 0.36f)
            else colors.shadowEdge
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier
                .size(artworkSize)
                .shadow(
                  elevation = if (colors.isDark) 20.dp else 12.dp,
                  shape = shape,
                  ambientColor = ambientShadow,
                  spotColor = ambientShadow,
                )
                .clip(shape)
                .background(colors.insetSurface)
                .border(1.dp, colors.glassBorder, shape)
                .testTag("now_playing_artwork"),
          ) {
            if (!activeArtUri.isNullOrBlank()) {
              AsyncImage(
                model = activeArtUri,
                contentDescription = stringResource(R.string.cd_album_artwork),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.Album,
                contentDescription = stringResource(R.string.cd_album_artwork),
                tint = colors.secondaryText.copy(alpha = 0.55f),
                modifier = Modifier.size(artworkSize * 0.38f),
              )
            }
          }
        }
      }
      PlayerVisualMode.VINYL -> {
        VinylPlatterDeck(
          artworkUri = track.artworkUri,
          isPlaying = playbackState.isPlaying,
          animationIntensity = settings.animationIntensity,
        )
      }
      PlayerVisualMode.CASSETTE -> {
        CassetteDeckView(
          title = track.title,
          artist = track.artist,
          isPlaying = playbackState.isPlaying,
          progressFraction = progressFraction,
          animationIntensity = settings.animationIntensity,
        )
      }
    }

    if (settings.showNowPlayingVisualizer) {
      AudioVisualizerPanel(
        samples = playbackState.visualizerSamples,
        mode = settings.visualizerMode,
        isPlaying = playbackState.isPlaying,
        isLiveFft = playbackState.isLiveFftVisualizer,
        leftChannelLevel = playbackState.leftChannelLevel,
        rightChannelLevel = playbackState.rightChannelLevel,
        modifier = Modifier.fillMaxWidth().testTag("now_playing_visualizer"),
      )
    } else if (playbackState.waveformBarEnabled) {
      RealtimeWaveformStrip(
        samples = playbackState.visualizerSamples,
        isPlaying = playbackState.isPlaying,
        isLiveFft = playbackState.isLiveFftVisualizer,
        modifier = Modifier.fillMaxWidth().testTag("now_playing_waveform_strip"),
      )
    }
  }
}

@Composable
private fun NowPlayingControlsColumn(
  track: MusicTrack?,
  playbackState: PlaybackState,
  settings: AppSettings,
  progressFraction: Float,
  sectionGap: Dp,
  onToggleFavorite: (MusicTrack) -> Unit,
  onTogglePlayPause: () -> Unit,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit,
) {
  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current

  if (track == null) return

  // Centered track metadata with symmetrical 48.dp favorite icon balance
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Spacer(modifier = Modifier.size(48.dp))
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
    ) {
      Text(
        text = track.title,
        style = MaterialTheme.typography.headlineMedium,
        color = colors.primaryText,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = track.artist,
        style = MaterialTheme.typography.bodyMedium,
        color = colors.secondaryText,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (track.album.isNotBlank()) {
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = track.album,
          style = MaterialTheme.typography.bodySmall,
          color = colors.secondaryText.copy(alpha = 0.78f),
          textAlign = TextAlign.Center,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    IconButton(
      onClick = {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onToggleFavorite(track)
      },
      modifier = Modifier.defaultMinSize(48.dp, 48.dp).testTag("now_playing_fav_btn"),
    ) {
      Icon(
        imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
        contentDescription = stringResource(R.string.cd_favorite),
        tint = if (track.isFavorite) colors.accentCyan else colors.secondaryText,
      )
    }
  }

  if (playbackState.errorMessage != null) {
    Spacer(modifier = Modifier.height(8.dp))
    Text(
      text = playbackState.errorMessage,
      style = MaterialTheme.typography.bodySmall,
      color = colors.danger,
      textAlign = TextAlign.Center,
    )
  }

  Spacer(modifier = Modifier.height(sectionGap))

  // Precision Liquid Glass Seek Bar + Monospace Timestamps
  val durationMs = playbackState.durationMs.coerceAtLeast(1L)
  Column(modifier = Modifier.fillMaxWidth()) {
    LiquidGlassSeekBar(
      progress = progressFraction,
      onSeekFraction = { frac -> onSeekTo((frac * durationMs).toLong()) },
      enabled = playbackState.durationMs > 0L,
      contentDescription = "Playback position",
      modifier = Modifier.testTag("playback_scrubber"),
    )
    Row(
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
    ) {
      Text(
        text = formatDurationMs(playbackState.positionMs),
        style = PlaybackTimestampStyle,
        color = colors.secondaryText,
        modifier = Modifier.testTag("playback_elapsed_time"),
      )
      Text(
        text = formatDurationMs(playbackState.durationMs),
        style = PlaybackTimestampStyle,
        color = colors.secondaryText,
        modifier = Modifier.testTag("playback_total_time"),
      )
    }
  }

  Spacer(modifier = Modifier.height(sectionGap))

  // Centered Transport Cluster (296x84dp baseline, responsive on narrow viewports)
  BoxWithConstraints(
    contentAlignment = Alignment.Center,
    modifier = Modifier.fillMaxWidth(),
  ) {
    val desiredScale = settings.buttonDimensionScale.coerceIn(0.90f, 1.15f)
    val desiredSpacing = settings.controlSpacingDp.dp.coerceIn(8.dp, 20.dp)
    val baseClusterWidth =
      (48f + 52f * desiredScale + 76f * desiredScale + 52f * desiredScale + 48f).dp + desiredSpacing * 4
    val isNarrowViewport = maxWidth < baseClusterWidth
    val effectiveScale =
      when {
        maxWidth < 310.dp -> minOf(desiredScale, 0.86f)
        isNarrowViewport -> minOf(desiredScale, 0.94f)
        else -> desiredScale
      }
    val secondarySize = (52f * effectiveScale).dp.coerceAtLeast(48.dp)
    val primarySize = (76f * effectiveScale).dp.coerceAtLeast(62.dp)
    val buttonsTotal = 48.dp + secondarySize + primarySize + secondarySize + 48.dp
    val maxGapThatFits = ((maxWidth - buttonsTotal) / 4f).coerceAtLeast(2.dp)
    val effectiveSpacing = desiredSpacing.coerceAtMost(maxGapThatFits)

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(effectiveSpacing, Alignment.CenterHorizontally),
      modifier =
        Modifier
          .widthIn(max = 420.dp)
          .fillMaxWidth()
          .defaultMinSize(minHeight = 84.dp)
          .testTag("now_playing_transport_cluster"),
    ) {
      LiquidGlassTransportButton(
        onClick = onToggleShuffle,
        icon = Icons.Rounded.Shuffle,
        contentDescription = stringResource(R.string.cd_shuffle),
        buttonSize = 48.dp,
        iconSize = 24.dp,
        isActive = playbackState.shuffleEnabled,
        modifier = Modifier.clip(CircleShape).testTag("shuffle_btn"),
      )
      LiquidGlassTransportButton(
        onClick = onPrevious,
        icon = Icons.Rounded.SkipPrevious,
        contentDescription = stringResource(R.string.cd_previous),
        buttonSize = secondarySize,
        iconSize = 26.dp,
        modifier = Modifier.testTag("previous_btn"),
      )
      LiquidGlassTransportButton(
        onClick = onTogglePlayPause,
        icon = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        contentDescription = if (playbackState.isPlaying) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play),
        buttonSize = primarySize,
        iconSize = 34.dp,
        isPrimaryPlay = true,
        modifier = Modifier.testTag("play_pause_btn"),
      )
      LiquidGlassTransportButton(
        onClick = onNext,
        icon = Icons.Rounded.SkipNext,
        contentDescription = stringResource(R.string.cd_next),
        buttonSize = secondarySize,
        iconSize = 26.dp,
        modifier = Modifier.testTag("next_btn"),
      )
      LiquidGlassTransportButton(
        onClick = onCycleRepeat,
        icon = if (playbackState.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
        contentDescription = stringResource(R.string.cd_repeat),
        buttonSize = 48.dp,
        iconSize = 24.dp,
        isActive = playbackState.repeatMode != RepeatMode.OFF,
        modifier = Modifier.testTag("repeat_btn"),
      )
    }
  }
}
