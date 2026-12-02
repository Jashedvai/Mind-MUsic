package com.example.feature.playlists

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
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
import com.example.domain.model.Playlist
import com.example.feature.common.TrackRowCard

@Composable
fun PlaylistsScreen(
  playlists: List<Playlist>,
  favorites: List<MusicTrack>,
  currentTrackId: String?,
  onCreatePlaylist: (String, String) -> Unit,
  onRenamePlaylist: (Long, String) -> Unit,
  onDeletePlaylist: (Long) -> Unit,
  onRemoveTrackFromPlaylist: (Long, String) -> Unit,
  onReorderPlaylistTrack: (Playlist, Int, Int) -> Unit,
  onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
  onShufflePlaylist: (List<MusicTrack>) -> Unit,
  onToggleFavorite: (MusicTrack) -> Unit,
  onOpenEqualizer: () -> Unit = {},
  isEqualizerEnabled: Boolean = false,
  onToggleTheme: (() -> Unit)? = null,
  onOpenThreeDotMenu: (() -> Unit)? = null,
) {
  val colors = LocalMindColors.current
  val visual = LocalMindVisualSettings.current
  var selectedPlaylistId by remember { mutableStateOf<Long?>(null) }
  var showCreateDialog by remember { mutableStateOf(false) }
  var renamingPlaylist by remember { mutableStateOf<Playlist?>(null) }

  val activePlaylist = playlists.firstOrNull { it.id == selectedPlaylistId }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = Modifier.fillMaxSize().background(colors.background),
  ) {
    if (activePlaylist != null) {
      LazyColumn(
        contentPadding = PaddingValues(horizontal = visual.horizontalMarginDp.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("playlist_detail_view"),
      ) {
        item {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            IconButton(
              onClick = { selectedPlaylistId = null },
              modifier = Modifier.defaultMinSize(48.dp, 48.dp),
            ) {
              Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to playlists", tint = colors.primaryText)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
              Text(
                activePlaylist.name,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text("${activePlaylist.tracks.size} tracks", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
              IconButton(
                onClick = { renamingPlaylist = activePlaylist },
                modifier = Modifier.defaultMinSize(48.dp, 48.dp),
              ) {
                Icon(Icons.Rounded.Edit, contentDescription = "Rename playlist", tint = colors.primaryText)
              }
              IconButton(
                onClick = {
                  onDeletePlaylist(activePlaylist.id)
                  selectedPlaylistId = null
                },
                modifier = Modifier.defaultMinSize(48.dp, 48.dp),
              ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist", tint = colors.danger)
              }
            }
          }
        }

        if (activePlaylist.tracks.isNotEmpty()) {
          item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              SkeuoChipButton(
                label = "Play all",
                selected = true,
                leadingIcon = Icons.Rounded.PlayArrow,
                onClick = { onPlayTrack(activePlaylist.tracks.first(), activePlaylist.tracks) },
                modifier = Modifier.weight(1f),
              )
              SkeuoChipButton(
                label = "Shuffle",
                selected = false,
                leadingIcon = Icons.Rounded.Shuffle,
                onClick = { onShufflePlaylist(activePlaylist.tracks) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        if (activePlaylist.tracks.isEmpty()) {
          item {
            LiquidGlassSurface(cornerRadius = 16.dp, elevated = false, modifier = Modifier.fillMaxWidth()) {
              Text(
                text = "This playlist is empty. Use the track menu on any song to add it here.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.secondaryText,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          itemsIndexed(activePlaylist.tracks, key = { _, tr -> "pl_${activePlaylist.id}_${tr.id}" }) { index, track ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              TrackRowCard(
                track = track,
                onClick = { onPlayTrack(track, activePlaylist.tracks) },
                onToggleFavorite = { onToggleFavorite(track) },
                isCurrentlyPlaying = currentTrackId == track.id,
              )
              Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
              ) {
                IconButton(
                  enabled = index > 0,
                  onClick = { onReorderPlaylistTrack(activePlaylist, index, index - 1) },
                ) {
                  Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                }
                IconButton(
                  enabled = index < activePlaylist.tracks.lastIndex,
                  onClick = { onReorderPlaylistTrack(activePlaylist, index, index + 1) },
                ) {
                  Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                }
                IconButton(onClick = { onRemoveTrackFromPlaylist(activePlaylist.id, track.id) }) {
                  Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = "Remove from playlist", tint = colors.danger)
                }
              }
            }
          }
        }
      }
    } else {
      LazyColumn(
        contentPadding = PaddingValues(horizontal = visual.horizontalMarginDp.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("playlists_screen"),
      ) {
        item {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Playlists", style = MaterialTheme.typography.displaySmall, color = colors.primaryText)
              Text("${playlists.size} playlists · ${favorites.size} favorites", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            }
            MusicHeaderActionCluster(
              onOpenEqualizer = onOpenEqualizer,
              isEqualizerEnabled = isEqualizerEnabled,
              onToggleTheme = onToggleTheme,
              onOpenThreeDotMenu = onOpenThreeDotMenu,
            )
          }
        }

        item {
          SkeuoChipButton(
            label = "New playlist",
            selected = true,
            leadingIcon = Icons.Rounded.Add,
            onClick = { showCreateDialog = true },
            modifier = Modifier.fillMaxWidth().testTag("create_playlist_btn"),
          )
        }

        item {
          LiquidGlassSurface(
            cornerRadius = 16.dp,
            elevated = true,
            onClick = {
              favorites.firstOrNull()?.let { first -> onPlayTrack(first, favorites) }
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
              Icon(Icons.Rounded.Favorite, contentDescription = null, tint = colors.accentCyan)
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text("Favorites", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                Text("${favorites.size} tracks", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
              }
              if (favorites.isNotEmpty()) {
                SkeuoChipButton(
                  label = "Shuffle",
                  selected = false,
                  onClick = { onShufflePlaylist(favorites) },
                )
              }
            }
          }
        }

        if (playlists.isEmpty()) {
          item {
            LiquidGlassSurface(cornerRadius = 16.dp, elevated = false, modifier = Modifier.fillMaxWidth()) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth().padding(18.dp),
              ) {
                Text("No playlists yet", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  "Create a playlist with local tracks or YouTube picks.",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.secondaryText,
                )
              }
            }
          }
        } else {
          items(playlists, key = { it.id }) { pl ->
            LiquidGlassSurface(
              cornerRadius = 16.dp,
              elevated = true,
              onClick = { selectedPlaylistId = pl.id },
              modifier = Modifier.fillMaxWidth().testTag("playlist_card_${pl.id}"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(pl.name, style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                  if (pl.description.isNotBlank()) {
                    Text(pl.description, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText, maxLines = 1)
                  }
                  Text("${pl.tracks.size} tracks", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                }
                if (pl.tracks.isNotEmpty()) {
                  LiquidGlassTransportButton(
                    onClick = { onPlayTrack(pl.tracks.first(), pl.tracks) },
                    icon = Icons.Rounded.PlayArrow,
                    contentDescription = "Play ${pl.name}",
                    buttonSize = 48.dp,
                    iconSize = 22.dp,
                  )
                }
              }
            }
          }
        }
      }
    }
  }

  if (showCreateDialog) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showCreateDialog = false },
      title = { Text("Create playlist") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Playlist name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("playlist_name_input"),
          )
          OutlinedTextField(
            value = desc,
            onValueChange = { desc = it },
            label = { Text("Description") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        TextButton(
          enabled = name.isNotBlank(),
          onClick = {
            onCreatePlaylist(name.trim(), desc.trim())
            showCreateDialog = false
          },
          modifier = Modifier.testTag("confirm_create_playlist_btn"),
        ) { Text("Create") }
      },
      dismissButton = {
        TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
      },
    )
  }

  renamingPlaylist?.let { pl ->
    var newName by remember(pl.id) { mutableStateOf(pl.name) }
    AlertDialog(
      onDismissRequest = { renamingPlaylist = null },
      title = { Text("Rename playlist") },
      text = {
        OutlinedTextField(
          value = newName,
          onValueChange = { newName = it },
          label = { Text("New name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        TextButton(
          enabled = newName.isNotBlank(),
          onClick = {
            onRenamePlaylist(pl.id, newName.trim())
            renamingPlaylist = null
          },
        ) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { renamingPlaylist = null }) { Text("Cancel") }
      },
    )
  }
}
