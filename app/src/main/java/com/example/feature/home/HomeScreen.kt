package com.example.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LiquidGlassSurface
import com.example.core.designsystem.LiquidGlassTransportButton
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.LocalMindVisualSettings
import com.example.core.designsystem.MusicHeaderActionCluster
import com.example.core.designsystem.SkeuoChipButton
import com.example.domain.model.MusicTrack
import com.example.domain.model.PlaybackState
import com.example.feature.common.TrackArtwork
import com.example.feature.common.TrackRowCard
import com.example.feature.discovery.DiscoveryUiState
import com.example.feature.library.LibraryUiState

@Composable
fun HomeScreen(
  libraryState: LibraryUiState,
  discoveryState: DiscoveryUiState,
  playbackState: PlaybackState,
  onOpenUnifiedSearch: () -> Unit,
  onOpenDiscover: () -> Unit,
  onOpenLibrary: () -> Unit,
  onOpenPlaylists: () -> Unit,
  onOpenNowPlaying: () -> Unit,
  onScanLocalLibrary: () -> Unit,
  onPickSafFolder: () -> Unit,
  onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
  onTogglePlayPause: () -> Unit,
  onToggleFavorite: (MusicTrack) -> Unit,
  onAddToPlaylist: (MusicTrack) -> Unit,
  onOpenEqualizer: () -> Unit = {},
  isEqualizerEnabled: Boolean = false,
  onToggleTheme: (() -> Unit)? = null,
  onOpenThreeDotMenu: (() -> Unit)? = null,
) {
  val colors = LocalMindColors.current
  val visual = LocalMindVisualSettings.current

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = Modifier.fillMaxSize().background(colors.background),
  ) {
    LazyColumn(
      contentPadding = PaddingValues(horizontal = visual.horizontalMarginDp.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(visual.screenSpacingDp.dp),
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("home_screen"),
    ) {
      item(key = "home_header") {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("MIND MUSIC", style = MaterialTheme.typography.displaySmall, color = colors.primaryText)
            Text("Your audio studio", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
          }
          MusicHeaderActionCluster(
            onOpenEqualizer = onOpenEqualizer,
            isEqualizerEnabled = isEqualizerEnabled,
            onToggleTheme = onToggleTheme,
            onOpenThreeDotMenu = onOpenThreeDotMenu,
          )
        }
      }

      playbackState.currentTrack?.let { current ->
        item(key = "continue_listening") {
          LiquidGlassSurface(
            cornerRadius = 18.dp,
            elevated = true,
            onClick = onOpenNowPlaying,
            modifier = Modifier.fillMaxWidth().testTag("continue_listening_card"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.fillMaxWidth().padding(14.dp),
            ) {
              TrackArtwork(
                artworkUri = current.artworkUri,
                contentDescription = current.title,
                size = 54.dp,
                cornerRadius = 12.dp,
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = if (playbackState.isPlaying) "NOW PLAYING" else "PAUSED",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.accentCyan,
                )
                Text(
                  text = current.title,
                  style = MaterialTheme.typography.titleMedium,
                  color = colors.primaryText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = current.artist,
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.secondaryText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              LiquidGlassTransportButton(
                onClick = onTogglePlayPause,
                icon = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                buttonSize = 48.dp,
                iconSize = 24.dp,
                isPrimaryPlay = true,
              )
            }
          }
        }
      }

      item(key = "quick_hub") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
          LiquidGlassSurface(
            cornerRadius = 16.dp,
            elevated = true,
            onClick = onOpenLibrary,
            modifier = Modifier.weight(1f),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = colors.accentCyan)
              Text("Local music", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
              Text("${libraryState.tracks.size} tracks", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
            }
          }
          LiquidGlassSurface(
            cornerRadius = 16.dp,
            elevated = true,
            onClick = onOpenDiscover,
            modifier = Modifier.weight(1f),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Rounded.Explore, contentDescription = null, tint = colors.secondaryText)
              Text("Discover", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
              Text("Region ${discoveryState.regionCode}", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
            }
          }
        }
      }

      if (libraryState.tracks.isEmpty() && libraryState.recentHistory.isEmpty()) {
        item(key = "empty_library_card") {
          LiquidGlassSurface(
            cornerRadius = 18.dp,
            elevated = false,
            modifier = Modifier.fillMaxWidth().testTag("home_empty_library_card"),
          ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text("Local library is empty", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
              Text(
                text = "Scan device audio via MediaStore, import a folder, or explore streaming in Discover.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.secondaryText,
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SkeuoChipButton(
                  label = "Scan music",
                  selected = true,
                  leadingIcon = Icons.Rounded.Refresh,
                  onClick = onScanLocalLibrary,
                  modifier = Modifier.weight(1f).testTag("home_scan_music_btn"),
                )
                SkeuoChipButton(
                  label = "Add folder",
                  selected = false,
                  leadingIcon = Icons.Rounded.CreateNewFolder,
                  onClick = onPickSafFolder,
                  modifier = Modifier.weight(1f).testTag("home_add_folder_btn"),
                )
              }
            }
          }
        }
      }

      if (libraryState.recentHistory.isNotEmpty()) {
        item(key = "recent_header") {
          Text("Recently played", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
        }
        item(key = "recent_row") {
          val distinctRecent = libraryState.recentHistory.map { it.track }.distinctBy { it.id }.take(10)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(distinctRecent, key = { "recent_${it.id}" }) { track ->
              LiquidGlassSurface(
                cornerRadius = 16.dp,
                elevated = true,
                onClick = { onPlayTrack(track, distinctRecent) },
                modifier = Modifier.width(156.dp),
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  TrackArtwork(artworkUri = track.artworkUri, contentDescription = track.title, size = 132.dp, cornerRadius = 12.dp)
                  Text(
                    track.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }

      if (libraryState.favorites.isNotEmpty()) {
        item(key = "fav_header") {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Favorites", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
            IconButton(onClick = onOpenPlaylists, modifier = Modifier.defaultMinSize(48.dp, 48.dp)) {
              Icon(Icons.Rounded.Favorite, contentDescription = "View all favorites", tint = colors.secondaryText)
            }
          }
        }
        items(libraryState.favorites.take(4), key = { "fav_home_${it.id}" }) { track ->
          TrackRowCard(
            track = track,
            onClick = { onPlayTrack(track, libraryState.favorites) },
            onToggleFavorite = { onToggleFavorite(track) },
            onAddToPlaylist = { onAddToPlaylist(track) },
            isCurrentlyPlaying = playbackState.currentTrack?.id == track.id,
          )
        }
      }

      if (libraryState.playlists.isNotEmpty()) {
        item(key = "playlists_header") {
          Text("Your playlists", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
        }
        item(key = "playlists_row") {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(libraryState.playlists, key = { "pl_home_${it.id}" }) { pl ->
              LiquidGlassSurface(
                cornerRadius = 16.dp,
                elevated = true,
                onClick = onOpenPlaylists,
                modifier = Modifier.width(164.dp),
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(pl.name, style = MaterialTheme.typography.titleMedium, color = colors.primaryText, maxLines = 1)
                  Text("${pl.tracks.size} tracks", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                }
              }
            }
          }
        }
      }

      if (libraryState.tracks.isNotEmpty()) {
        item(key = "recent_added_header") {
          Text("Recently added", style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
        }
        items(libraryState.tracks.take(6), key = { "local_home_${it.id}" }) { track ->
          TrackRowCard(
            track = track,
            onClick = { onPlayTrack(track, libraryState.tracks) },
            onToggleFavorite = { onToggleFavorite(track) },
            onAddToPlaylist = { onAddToPlaylist(track) },
            isCurrentlyPlaying = playbackState.currentTrack?.id == track.id,
          )
        }
      }

      val firstRecSection = discoveryState.discoverySections.firstOrNull()
      if (firstRecSection != null && firstRecSection.items.isNotEmpty()) {
        item(key = "rec_header") {
          Text(firstRecSection.title, style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
        }
        item(key = "rec_row") {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(firstRecSection.items.take(8), key = { "home_yt_${it.providerContentId}" }) { yt ->
              LiquidGlassSurface(
                cornerRadius = 16.dp,
                elevated = true,
                onClick = { onPlayTrack(yt, firstRecSection.items) },
                modifier = Modifier.width(156.dp),
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  TrackArtwork(artworkUri = yt.artworkUri, contentDescription = yt.title, size = 132.dp, cornerRadius = 12.dp)
                  Text(yt.title, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, maxLines = 1)
                  Text(yt.artist, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText, maxLines = 1)
                }
              }
            }
          }
        }
      }
    }
  }
}
