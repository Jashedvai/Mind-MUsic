package com.example.feature.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.core.designsystem.LiquidGlassSeekBar
import com.example.core.designsystem.LiquidGlassSurface
import com.example.core.designsystem.LiquidGlassTransportButton
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.LocalMindVisualSettings
import com.example.core.designsystem.PlaybackTimestampStyle
import com.example.core.designsystem.RealtimeWaveformStrip
import com.example.core.designsystem.SkeuoChipButton
import com.example.domain.model.MusicTrack
import com.example.domain.model.PlaybackState
import com.example.domain.model.Playlist
import com.example.domain.model.SourceType
import com.example.domain.model.TrackAvailability
import com.example.domain.model.formatDurationMs

@Composable
fun TrackArtwork(
  artworkUri: String?,
  contentDescription: String,
  size: Dp = 48.dp,
  cornerRadius: Dp = 10.dp,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  val shape = RoundedCornerShape(cornerRadius)
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .size(size)
        .clip(shape)
        .background(colors.insetSurface)
        .border(0.75.dp, colors.glassBorder, shape),
  ) {
    if (!artworkUri.isNullOrBlank()) {
      AsyncImage(
        model = artworkUri,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.matchParentSize(),
      )
    } else {
      Icon(
        imageVector = Icons.Rounded.Album,
        contentDescription = contentDescription,
        tint = colors.secondaryText.copy(alpha = 0.7f),
        modifier = Modifier.size(size * 0.50f),
      )
    }
  }
}

@Composable
fun TrackRowCard(
  track: MusicTrack,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
  onPlayNext: (() -> Unit)? = null,
  onAddToQueue: (() -> Unit)? = null,
  onAddToPlaylist: (() -> Unit)? = null,
  onEditMetadata: (() -> Unit)? = null,
  onTogglePin: (() -> Unit)? = null,
  onPinFromMenu: (() -> Unit)? = null,
  isCurrentlyPlaying: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current
  var showMenu by remember { mutableStateOf(false) }
  var showInfoDialog by remember { mutableStateOf(false) }

  LiquidGlassSurface(
    elevated = isCurrentlyPlaying,
    cornerRadius = 16.dp,
    onClick = {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      onClick()
    },
    modifier = modifier.fillMaxWidth().testTag("track_row_${track.id}"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      TrackArtwork(
        artworkUri = track.artworkUri,
        contentDescription = track.title,
        size = 48.dp,
        cornerRadius = 10.dp,
      )

      Spacer(modifier = Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        val titleColor by
          animateColorAsState(
            targetValue = if (isCurrentlyPlaying) colors.accentCyan else colors.primaryText,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "track_row_title_color",
          )
        Text(
          text = track.title,
          style = MaterialTheme.typography.titleMedium,
          color = titleColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(3.dp))
        val subtitleParts =
          buildList {
            add(track.artist)
            add(track.formattedDuration)
            if (track.isPinnedFavorite) add("Pinned")
            if (track.playCount > 0) add("${track.playCount} ${if (track.playCount == 1) "play" else "plays"}")
            if (track.availability == TrackAvailability.EMBED_RESTRICTED) add("Restricted")
          }
        Text(
          text = subtitleParts.joinToString(" · "),
          style = MaterialTheme.typography.bodySmall,
          color = if (track.availability == TrackAvailability.EMBED_RESTRICTED) colors.warning else colors.secondaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (onTogglePin != null) {
        IconButton(
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onTogglePin()
          },
          modifier = Modifier.defaultMinSize(48.dp, 48.dp).testTag("pin_btn_${track.id}"),
        ) {
          Icon(
            imageVector = if (track.isPinnedFavorite) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
            contentDescription = if (track.isPinnedFavorite) "Unpin track" else "Pin track",
            tint = if (track.isPinnedFavorite) colors.accentCyan else colors.secondaryText,
          )
        }
      }

      IconButton(
        onClick = {
          haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onToggleFavorite()
        },
        modifier = Modifier.defaultMinSize(48.dp, 48.dp).testTag("fav_btn_${track.id}"),
      ) {
        Icon(
          imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
          contentDescription = stringResource(R.string.cd_favorite),
          tint = if (track.isFavorite) colors.accentCyan else colors.secondaryText,
        )
      }

      Box {
        IconButton(
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            showMenu = true
          },
          modifier = Modifier.defaultMinSize(48.dp, 48.dp).testTag("more_btn_${track.id}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = "Track options",
            tint = colors.secondaryText,
          )
        }

        DropdownMenu(
          expanded = showMenu,
          onDismissRequest = { showMenu = false },
        ) {
          val menuPinHandler = onPinFromMenu ?: onTogglePin
          if (menuPinHandler != null) {
            DropdownMenuItem(
              text = { Text(if (track.isPinnedFavorite) "Unpin track" else "Pin track") },
              leadingIcon = {
                Icon(
                  if (track.isPinnedFavorite) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                  contentDescription = null,
                )
              },
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showMenu = false
                menuPinHandler()
              },
              modifier = Modifier.testTag("pin_menu_${track.id}"),
            )
          }
          if (onPlayNext != null && track.sourceType == SourceType.LOCAL) {
            DropdownMenuItem(
              text = { Text("Play next") },
              leadingIcon = { Icon(Icons.Rounded.QueuePlayNext, contentDescription = null) },
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showMenu = false
                onPlayNext()
              },
            )
          }
          if (onAddToQueue != null && track.sourceType == SourceType.LOCAL) {
            DropdownMenuItem(
              text = { Text("Add to queue") },
              leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showMenu = false
                onAddToQueue()
              },
            )
          }
          if (onAddToPlaylist != null) {
            DropdownMenuItem(
              text = { Text("Add to playlist") },
              leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showMenu = false
                onAddToPlaylist()
              },
            )
          }
          if (onEditMetadata != null && track.sourceType == SourceType.LOCAL) {
            DropdownMenuItem(
              text = { Text("Edit metadata") },
              leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
              onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showMenu = false
                onEditMetadata()
              },
              modifier = Modifier.testTag("edit_metadata_menu_${track.id}"),
            )
          }
          DropdownMenuItem(
            text = { Text("Track info") },
            leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
            onClick = {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              showMenu = false
              showInfoDialog = true
            },
          )
        }
      }
    }
  }

  if (showInfoDialog) {
    AlertDialog(
      onDismissRequest = { showInfoDialog = false },
      title = { Text(track.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Artist: ${track.artist}")
          Text("Album: ${track.album}")
          Text("Source: ${track.sourceType.name}")
          Text("Duration: ${track.formattedDuration}")
          if (track.mimeType.isNotBlank()) Text("Format: ${track.mimeType}")
          if (track.bitrateKbps > 0) Text("Bitrate: ${track.bitrateKbps} kbps")
          if (track.folderPath.isNotBlank()) Text("Folder: ${track.folderPath}")
          Text("Provider ID: ${track.providerContentId}")
        }
      },
      confirmButton = {
        TextButton(onClick = { showInfoDialog = false }) { Text("Close") }
      },
    )
  }
}

@Composable
fun EditMetadataDialog(
  track: MusicTrack,
  onDismiss: () -> Unit,
  onSave: (title: String, artist: String, album: String) -> Unit,
) {
  val colors = LocalMindColors.current
  val haptics = LocalHapticFeedback.current
  var titleDraft by remember(track.id) { mutableStateOf(track.title) }
  var artistDraft by remember(track.id) { mutableStateOf(track.artist) }
  var albumDraft by remember(track.id) { mutableStateOf(track.album) }

  Dialog(onDismissRequest = onDismiss) {
    LiquidGlassSurface(
      elevated = true,
      cornerRadius = 20.dp,
      modifier = Modifier.fillMaxWidth().testTag("edit_metadata_dialog"),
    ) {
      Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(18.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Rounded.Edit, contentDescription = null, tint = colors.accentCyan)
          Text("Edit metadata", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
        }

        OutlinedTextField(
          value = titleDraft,
          onValueChange = { titleDraft = it },
          label = { Text("Track title") },
          singleLine = true,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth().testTag("edit_metadata_title_input"),
        )
        OutlinedTextField(
          value = artistDraft,
          onValueChange = { artistDraft = it },
          label = { Text("Artist name") },
          singleLine = true,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth().testTag("edit_metadata_artist_input"),
        )
        OutlinedTextField(
          value = albumDraft,
          onValueChange = { albumDraft = it },
          label = { Text("Album title") },
          singleLine = true,
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth().testTag("edit_metadata_album_input"),
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          SkeuoChipButton(
            label = "Cancel",
            selected = false,
            onClick = {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onDismiss()
            },
            modifier = Modifier.weight(1f).testTag("edit_metadata_cancel_btn"),
          )
          SkeuoChipButton(
            label = "Save tags",
            selected = titleDraft.isNotBlank(),
            onClick = {
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              onSave(
                titleDraft.trim().ifBlank { track.title },
                artistDraft.trim().ifBlank { track.artist },
                albumDraft.trim().ifBlank { track.album },
              )
              onDismiss()
            },
            modifier = Modifier.weight(1f).testTag("edit_metadata_save_btn"),
          )
        }
      }
    }
  }
}

@Composable
fun PlaybackControlBar(
  playbackState: PlaybackState,
  onOpenNowPlaying: () -> Unit,
  onPrevious: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onNext: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onPlaybackSpeedChange: (Float) -> Unit = {},
  onToggleAutoShuffle: () -> Unit = {},
  onToggleWaveformBar: () -> Unit = {},
  onStartSleepTimer: (Int, Boolean) -> Unit = { _, _ -> },
  onStopAfterTrack: (Boolean) -> Unit = {},
  onCancelSleepTimer: () -> Unit = {},
  onOpenQueue: (() -> Unit)? = null,
  hasPlayableLibrary: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val track = playbackState.currentTrack
  if (track != null && track.sourceType == SourceType.YOUTUBE_EMBEDDED) {
    return
  }

  val colors = LocalMindColors.current
  val visual = LocalMindVisualSettings.current
  val hasActiveTrack = track != null
  val durationMs = playbackState.durationMs.coerceAtLeast(track?.durationMs ?: 0L)
  val progress =
    if (durationMs > 0L) {
      (playbackState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
      0f
    }

  val animatedProgress by
    animateFloatAsState(
      targetValue = progress,
      animationSpec =
        spring(
          dampingRatio = Spring.DampingRatioNoBouncy,
          stiffness = if (visual.reduceMotion) Spring.StiffnessHigh else Spring.StiffnessMediumLow,
        ),
      label = "mini_player_progress",
    )

  val artworkScale by
    animateFloatAsState(
      targetValue = if (playbackState.isPlaying && !visual.reduceMotion) 1.03f else 1.0f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
      label = "mini_player_artwork_scale",
    )

  BoxWithConstraints(
    contentAlignment = Alignment.Center,
    modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
  ) {
    val isWideScreen = maxWidth >= 600.dp

    LiquidGlassSurface(
      cornerRadius = 18.dp,
      elevated = true,
      onClick = { if (hasActiveTrack) onOpenNowPlaying() },
      modifier =
        Modifier
          .then(if (isWideScreen) Modifier.width(860.dp.coerceAtMost(maxWidth)) else Modifier.fillMaxWidth())
          .testTag("playback_control_bar"),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        // Subtle 3.dp luminous progress hairline across the top edge of the Liquid Glass mini-player
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp)
              .height(3.dp)
              .semantics(mergeDescendants = true) {
                progressBarRangeInfo = ProgressBarRangeInfo(animatedProgress, 0f..1f)
              }
              .testTag("playback_bar_progress")
              .clip(RoundedCornerShape(1.5.dp)),
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
              color = colors.primaryText.copy(alpha = if (colors.isDark) 0.10f else 0.08f),
              topLeft = Offset.Zero,
              size = Size(size.width, size.height),
            )
            if (hasActiveTrack && animatedProgress > 0f) {
              drawRect(
                color = colors.accentCyan,
                topLeft = Offset.Zero,
                size = Size(size.width * animatedProgress, size.height),
              )
            }
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 62.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
          TrackArtwork(
            artworkUri = track?.artworkUri,
            contentDescription = track?.title ?: "Standby deck",
            size = 44.dp,
            cornerRadius = 10.dp,
            modifier =
              Modifier.graphicsLayer {
                scaleX = artworkScale
                scaleY = artworkScale
              },
          )

          AnimatedContent(
            targetState = track,
            transitionSpec = {
              (slideInVertically(
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
                initialOffsetY = { it / 5 },
              ) + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))) togetherWith
                (slideOutVertically(
                  animationSpec = spring(stiffness = Spring.StiffnessMedium),
                  targetOffsetY = { -it / 5 },
                ) + fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)))
            },
            label = "mini_player_meta_transition",
            modifier = Modifier.weight(1f),
          ) { activeTrack ->
            Column {
              Text(
                text = activeTrack?.title ?: if (hasPlayableLibrary) "Ready to play" else "MIND MUSIC",
                style = MaterialTheme.typography.titleSmall,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = activeTrack?.artist ?: if (hasPlayableLibrary) "Tap play to listen" else "Select a track in Library",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          if (isWideScreen) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.weight(1f),
            ) {
              Text(
                text = formatDurationMs(playbackState.positionMs),
                style = PlaybackTimestampStyle,
                color = colors.secondaryText,
              )
              LiquidGlassSeekBar(
                progress = progress,
                onSeekFraction = { frac ->
                  if (hasActiveTrack && durationMs > 0L) onSeekTo((frac * durationMs).toLong())
                },
                enabled = hasActiveTrack && durationMs > 0L,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = formatDurationMs(durationMs),
                style = PlaybackTimestampStyle,
                color = colors.secondaryText,
              )
            }

            LiquidGlassTransportButton(
              onClick = onPrevious,
              icon = Icons.Rounded.SkipPrevious,
              contentDescription = stringResource(R.string.cd_previous),
              buttonSize = 48.dp,
              iconSize = 22.dp,
              enabled = hasActiveTrack,
              modifier = Modifier.testTag("playback_bar_previous"),
            )
          }

          LiquidGlassTransportButton(
            onClick = onTogglePlayPause,
            icon = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (playbackState.isPlaying) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play),
            buttonSize = 48.dp,
            iconSize = 24.dp,
            isPrimaryPlay = true,
            enabled = hasActiveTrack || hasPlayableLibrary,
            modifier = Modifier.testTag("playback_bar_play_pause"),
          )

          LiquidGlassTransportButton(
            onClick = onNext,
            icon = Icons.Rounded.SkipNext,
            contentDescription = stringResource(R.string.cd_next),
            buttonSize = 48.dp,
            iconSize = 22.dp,
            enabled = hasActiveTrack,
            modifier = Modifier.testTag("playback_bar_next"),
          )
        }

        AnimatedVisibility(
          visible = playbackState.waveformBarEnabled && hasActiveTrack,
          enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
          exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMedium)) + fadeOut(),
        ) {
          Box(modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp)) {
            RealtimeWaveformStrip(
              samples = playbackState.visualizerSamples,
              isPlaying = playbackState.isPlaying,
              isLiveFft = playbackState.isLiveFftVisualizer,
            )
          }
        }
      }
    }
  }
}

@Composable
fun MiniPlayerBar(
  playbackState: PlaybackState,
  onOpenNowPlaying: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit = {},
  onSeekTo: (Long) -> Unit = {},
  onPlaybackSpeedChange: (Float) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  PlaybackControlBar(
    playbackState = playbackState,
    onOpenNowPlaying = onOpenNowPlaying,
    onPrevious = onPrevious,
    onTogglePlayPause = onTogglePlayPause,
    onNext = onNext,
    onSeekTo = onSeekTo,
    onPlaybackSpeedChange = onPlaybackSpeedChange,
    modifier = modifier,
  )
}

@Composable
fun AddToPlaylistDialog(
  track: MusicTrack,
  playlists: List<Playlist>,
  onSelectPlaylist: (Long) -> Unit,
  onCreateAndAdd: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var newName by remember { mutableStateOf("") }
  val colors = LocalMindColors.current

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add to playlist") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = track.title,
          style = MaterialTheme.typography.bodyMedium,
          color = colors.secondaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        playlists.forEach { pl ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(colors.insetSurface)
                .clickable {
                  onSelectPlaylist(pl.id)
                  onDismiss()
                }
                .padding(horizontal = 12.dp, vertical = 12.dp),
          ) {
            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = colors.accentCyan)
            Spacer(modifier = Modifier.width(8.dp))
            Text(pl.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text("${pl.tracks.size} tracks", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
          }
        }
        OutlinedTextField(
          value = newName,
          onValueChange = { newName = it },
          label = { Text("New playlist") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      TextButton(
        enabled = newName.isNotBlank(),
        onClick = {
          onCreateAndAdd(newName.trim())
          onDismiss()
        },
      ) {
        Text("Create")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
