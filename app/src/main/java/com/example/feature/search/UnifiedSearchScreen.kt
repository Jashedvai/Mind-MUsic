package com.example.feature.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ChassisStyle
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.MusicHeaderActionCluster
import com.example.core.designsystem.SkeuoChipButton
import com.example.core.designsystem.SkeuoPanel
import com.example.core.designsystem.SkeuoPhysicalButton
import com.example.domain.model.MusicTrack
import com.example.feature.common.TrackRowCard
import com.example.feature.discovery.DiscoveryUiState
import com.example.feature.library.LibraryUiState
import java.util.Locale

private enum class SearchProviderFilter(val label: String) {
  LOCAL("Local library"),
  YOUTUBE("YouTube discovery"),
  ALL("All sources"),
}

@Composable
fun UnifiedSearchScreen(
  libraryState: LibraryUiState,
  discoveryState: DiscoveryUiState,
  currentTrackId: String?,
  onBack: () -> Unit,
  onYouTubeQueryChange: (String) -> Unit,
  onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
  onToggleFavorite: (MusicTrack) -> Unit,
  onAddToPlaylist: (MusicTrack) -> Unit,
  onClearHistory: () -> Unit,
  showBackButton: Boolean = true,
  onOpenEqualizer: () -> Unit = {},
  isEqualizerEnabled: Boolean = false,
  onToggleTheme: (() -> Unit)? = null,
  onOpenThreeDotMenu: (() -> Unit)? = null,
) {
  BackHandler(enabled = showBackButton, onBack = onBack)
  val colors = LocalMindColors.current
  var query by remember { mutableStateOf("") }
  var filter by remember { mutableStateOf(SearchProviderFilter.LOCAL) }

  val localMatches =
    remember(query, libraryState.tracks) {
      if (query.isBlank()) emptyList()
      else {
        val q = query.trim().lowercase()
        libraryState.tracks.filter {
          it.title.lowercase().contains(q) ||
            it.artist.lowercase().contains(q) ||
            it.album.lowercase().contains(q)
        }
      }
    }

  val playlistMatches =
    remember(query, libraryState.playlists) {
      if (query.isBlank()) emptyList()
      else {
        val q = query.trim().lowercase()
        libraryState.playlists.filter { it.name.lowercase().contains(q) }
      }
    }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier =
      Modifier
        .fillMaxSize()
        .background(colors.background)
        .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    LazyColumn(
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("unified_search_screen"),
    ) {
      item {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
          ) {
            if (showBackButton) {
              SkeuoPhysicalButton(
                onClick = onBack,
                size = 48.dp,
                contentDescription = stringResource(R.string.cd_back),
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
              )
              Spacer(modifier = Modifier.width(12.dp))
            }
            Column {
              Text(
                text = "Search",
                style = if (showBackButton) MaterialTheme.typography.titleLarge else MaterialTheme.typography.displaySmall,
                color = colors.primaryText,
              )
              if (!showBackButton) {
                Text(
                  text = "Local tracks, playlists & YouTube",
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.secondaryText,
                )
              }
            }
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
        OutlinedTextField(
          value = query,
          onValueChange = { newVal ->
            query = newVal
            if (filter != SearchProviderFilter.LOCAL) {
              onYouTubeQueryChange(newVal)
            }
          },
          placeholder = { Text("Search tracks and playlists") },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon = {
            if (query.isNotEmpty()) {
              IconButton(onClick = {
                query = ""
                onYouTubeQueryChange("")
              }) {
                Icon(Icons.Rounded.Clear, contentDescription = "Clear")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("unified_search_input"),
        )
      }

      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(SearchProviderFilter.entries) { f ->
            SkeuoChipButton(
              label = f.label,
              selected = filter == f,
              onClick = {
                filter = f
                if (f != SearchProviderFilter.LOCAL && query.isNotBlank()) {
                  onYouTubeQueryChange(query)
                }
              },
              modifier = Modifier.testTag("search_filter_${f.name}"),
            )
          }
        }
      }

      if (query.isBlank() && libraryState.searchHistory.isNotEmpty()) {
        item {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text("Recent searches", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
            TextButton(onClick = onClearHistory) {
              Icon(Icons.Rounded.DeleteSweep, contentDescription = null)
              Spacer(modifier = Modifier.width(4.dp))
              Text("Clear")
            }
          }
        }
        items(
          libraryState.searchHistory.take(10),
          key = { "hist_${it.id}_${it.provider}_${it.query}" },
        ) { hist ->
          SkeuoPanel(
            style = ChassisStyle.RECESSED,
            cornerRadius = 16.dp,
            onClick = {
              query = hist.query
              if (filter != SearchProviderFilter.LOCAL) onYouTubeQueryChange(hist.query)
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
              Icon(Icons.Rounded.History, contentDescription = null, tint = colors.secondaryText)
              Spacer(modifier = Modifier.width(12.dp))
              Text(hist.query, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
              Text(
                text = hist.provider.replaceFirstChar { it.titlecase(Locale.US) },
                style = MaterialTheme.typography.labelSmall,
                color = colors.accentCyan,
              )
            }
          }
        }
      }

      if (query.isNotBlank() && (filter == SearchProviderFilter.LOCAL || filter == SearchProviderFilter.ALL)) {
        if (localMatches.isNotEmpty()) {
          item {
            Text("Local songs (${localMatches.size})", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
          }
          items(localMatches, key = { "search_local_${it.id}" }) { track ->
            TrackRowCard(
              track = track,
              onClick = { onPlayTrack(track, localMatches) },
              onToggleFavorite = { onToggleFavorite(track) },
              onAddToPlaylist = { onAddToPlaylist(track) },
              isCurrentlyPlaying = currentTrackId == track.id,
            )
          }
        }
        if (playlistMatches.isNotEmpty()) {
          item {
            Text("Playlists (${playlistMatches.size})", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
          }
          items(playlistMatches, key = { "search_pl_${it.id}" }) { pl ->
            SkeuoPanel(
              style = ChassisStyle.ELEVATED,
              cornerRadius = 16.dp,
              onClick = { pl.tracks.firstOrNull()?.let { onPlayTrack(it, pl.tracks) } },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(16.dp)) {
                Text(pl.name, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                Text("${pl.tracks.size} tracks", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
              }
            }
          }
        }
      }

      if (query.isNotBlank() && (filter == SearchProviderFilter.YOUTUBE || filter == SearchProviderFilter.ALL)) {
        item {
          Text("YouTube discovery", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
        }
        if (discoveryState.isLoading) {
          item {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
              CircularProgressIndicator(color = colors.accentCyan)
            }
          }
        } else if (discoveryState.errorMessage != null) {
          item {
            Text(discoveryState.errorMessage, style = MaterialTheme.typography.bodySmall, color = colors.warning)
          }
        } else {
          items(discoveryState.results, key = { "search_yt_${it.providerContentId}" }) { track ->
            TrackRowCard(
              track = track,
              onClick = { onPlayTrack(track, discoveryState.results) },
              onToggleFavorite = { onToggleFavorite(track) },
              onAddToPlaylist = { onAddToPlaylist(track) },
            )
          }
        }
      }
    }
  }
}
