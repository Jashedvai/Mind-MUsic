package com.example.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.designsystem.LiquidGlassSurface
import com.example.core.designsystem.LiquidGlassTransportButton
import com.example.core.designsystem.LocalMindColors
import com.example.core.designsystem.LocalMindVisualSettings
import com.example.core.designsystem.MusicHeaderActionCluster
import com.example.core.designsystem.PlaybackTimestampStyle
import com.example.core.designsystem.SkeuoChipButton
import com.example.domain.model.AlbumGroup
import com.example.domain.model.ArtistGroup
import com.example.domain.model.LibrarySortOrder
import com.example.domain.model.MusicTrack
import com.example.feature.common.EditMetadataDialog
import com.example.feature.common.TrackArtwork
import com.example.feature.common.TrackRowCard
import java.util.Locale

private enum class LibraryTab(val label: String) {
  SONGS("Songs"),
  ALBUMS("Albums"),
  ARTISTS("Artists"),
  FOLDERS("Folders"),
  FAVORITES("Favorites"),
}

private enum class FavoritesFilter(val label: String) {
  ALL("All"),
  PINNED("Pinned"),
  TOP_RATED("Top rated"),
}

private val itemFadeInSpec = spring<Float>(stiffness = Spring.StiffnessMediumLow)
private val itemFadeOutSpec = spring<Float>(stiffness = Spring.StiffnessMedium)
private val itemPlacementSpec =
  spring<IntOffset>(
    dampingRatio = Spring.DampingRatioLowBouncy,
    stiffness = Spring.StiffnessMediumLow,
  )

@Composable
fun LibraryScreen(
  uiState: LibraryUiState,
  currentSortOrder: LibrarySortOrder,
  currentTrackId: String?,
  onRequestAudioPermission: () -> Unit,
  onScanDeviceMusic: () -> Unit,
  onPickSafFolder: () -> Unit,
  onSortOrderChange: (LibrarySortOrder) -> Unit,
  onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
  onShufflePlayAll: (List<MusicTrack>) -> Unit,
  onPlayNext: (MusicTrack) -> Unit,
  onAddToQueue: (MusicTrack) -> Unit,
  onToggleFavorite: (MusicTrack) -> Unit,
  onAddToPlaylist: (MusicTrack) -> Unit,
  onSearchQueryChange: ((String) -> Unit)? = null,
  onUpdateTrackMetadata: ((MusicTrack, String, String, String) -> Unit)? = null,
  onTogglePinFavorite: ((MusicTrack) -> Unit)? = null,
  onOpenEqualizer: () -> Unit = {},
  isEqualizerEnabled: Boolean = false,
  onToggleTheme: (() -> Unit)? = null,
  onOpenThreeDotMenu: (() -> Unit)? = null,
) {
  val colors = LocalMindColors.current
  val visual = LocalMindVisualSettings.current
  var selectedTab by remember { mutableStateOf(LibraryTab.SONGS) }
  var selectedFavoritesFilter by remember { mutableStateOf(FavoritesFilter.ALL) }
  var localFallbackQuery by remember { mutableStateOf("") }
  var showSortMenu by remember { mutableStateOf(false) }
  var selectedAlbumId by remember { mutableStateOf<String?>(null) }
  var selectedArtistId by remember { mutableStateOf<String?>(null) }
  var editingMetadataTrack by remember { mutableStateOf<MusicTrack?>(null) }

  val activeQuery = if (onSearchQueryChange != null) uiState.searchQuery else localFallbackQuery

  val selectedAlbum =
    remember(uiState.albums, selectedAlbumId) {
      selectedAlbumId?.let { id -> uiState.albums.firstOrNull { it.id == id } }
    }
  val selectedArtist =
    remember(uiState.artists, selectedArtistId) {
      selectedArtistId?.let { id -> uiState.artists.firstOrNull { it.id == id } }
    }

  BackHandler(enabled = selectedAlbum != null || selectedArtist != null) {
    if (selectedAlbum != null) {
      selectedAlbumId = null
    } else if (selectedArtist != null) {
      selectedArtistId = null
    }
  }

  val queryClean = activeQuery.trim().lowercase()

  val displayedTracks =
    remember(uiState.tracks, queryClean, currentSortOrder, onSearchQueryChange) {
      val filtered =
        if (onSearchQueryChange != null || queryClean.isBlank()) uiState.tracks
        else {
          uiState.tracks.filter {
            it.title.lowercase().contains(queryClean) ||
              it.artist.lowercase().contains(queryClean) ||
              it.album.lowercase().contains(queryClean)
          }
        }
      sortTracksForOrder(filtered, currentSortOrder)
    }

  val displayedAlbums =
    remember(uiState.albums, queryClean, currentSortOrder, onSearchQueryChange) {
      val filtered =
        if (onSearchQueryChange != null || queryClean.isBlank()) uiState.albums
        else {
          uiState.albums.filter {
            it.name.lowercase().contains(queryClean) ||
              it.artist.lowercase().contains(queryClean)
          }
        }
      when (currentSortOrder) {
        LibrarySortOrder.TITLE_ASC -> filtered.sortedBy { it.name.lowercase() }
        LibrarySortOrder.ARTIST_ASC -> filtered.sortedBy { it.artist.lowercase() }
        LibrarySortOrder.DATE_ADDED_DESC ->
          filtered.sortedByDescending { alb -> alb.tracks.maxOfOrNull { it.dateAdded } ?: 0L }
        LibrarySortOrder.DURATION_DESC ->
          filtered.sortedByDescending { alb -> alb.tracks.sumOf { it.durationMs } }
      }
    }

  val displayedArtists =
    remember(uiState.artists, queryClean, currentSortOrder, onSearchQueryChange) {
      val filtered =
        if (onSearchQueryChange != null || queryClean.isBlank()) uiState.artists
        else {
          uiState.artists.filter { artist ->
            artist.name.lowercase().contains(queryClean) ||
              artist.tracks.any { it.title.lowercase().contains(queryClean) }
          }
        }
      when (currentSortOrder) {
        LibrarySortOrder.TITLE_ASC, LibrarySortOrder.ARTIST_ASC ->
          filtered.sortedBy { it.name.lowercase() }
        LibrarySortOrder.DATE_ADDED_DESC ->
          filtered.sortedByDescending { art -> art.tracks.maxOfOrNull { it.dateAdded } ?: 0L }
        LibrarySortOrder.DURATION_DESC ->
          filtered.sortedByDescending { art -> art.tracks.sumOf { it.durationMs } }
      }
    }

  val displayedFolders =
    remember(uiState.folders, queryClean, onSearchQueryChange) {
      if (onSearchQueryChange != null || queryClean.isBlank()) uiState.folders
      else {
        uiState.folders.filter {
          it.name.lowercase().contains(queryClean) ||
            it.path.lowercase().contains(queryClean)
        }
      }
    }

  val displayedFavorites =
    remember(uiState.favorites, queryClean, currentSortOrder, onSearchQueryChange) {
      val filtered =
        if (onSearchQueryChange != null || queryClean.isBlank()) uiState.favorites
        else {
          uiState.favorites.filter {
            it.title.lowercase().contains(queryClean) ||
              it.artist.lowercase().contains(queryClean) ||
              it.album.lowercase().contains(queryClean)
          }
        }
      sortTracksForOrder(filtered, currentSortOrder)
    }

  val displayedPinnedFavorites =
    remember(uiState.pinnedFavorites, displayedFavorites, queryClean, onSearchQueryChange) {
      val explicitPinned =
        if (onSearchQueryChange != null || queryClean.isBlank()) uiState.pinnedFavorites
        else {
          uiState.pinnedFavorites.filter {
            it.title.lowercase().contains(queryClean) ||
              it.artist.lowercase().contains(queryClean) ||
              it.album.lowercase().contains(queryClean)
          }
        }
      (explicitPinned + displayedFavorites.filter { it.isPinnedFavorite }).distinctBy { it.id }
    }

  val displayedUnpinnedFavorites =
    remember(displayedFavorites, displayedPinnedFavorites) {
      val pinnedIds = displayedPinnedFavorites.map { it.id }.toSet()
      displayedFavorites.filterNot { pinnedIds.contains(it.id) }
    }

  val displayedTopRated =
    remember(uiState.topRatedTracks, displayedFavorites, displayedTracks, queryClean) {
      val base =
        if (uiState.topRatedTracks.isNotEmpty()) uiState.topRatedTracks
        else {
          (displayedFavorites + displayedTracks)
            .distinctBy { it.id }
            .filter { it.isPinnedFavorite || it.isFavorite || it.playCount > 0 }
            .sortedWith(
              compareByDescending<MusicTrack> { it.isPinnedFavorite }
                .thenByDescending { it.playCount }
                .thenByDescending { it.isFavorite }
                .thenByDescending { it.dateAdded }
            )
        }
      if (queryClean.isBlank()) base
      else {
        base.filter {
          it.title.lowercase().contains(queryClean) ||
            it.artist.lowercase().contains(queryClean) ||
            it.album.lowercase().contains(queryClean)
        }
      }
    }

  val collageCoverUris =
    remember(uiState.albums, uiState.tracks) {
      val albumCovers = uiState.albums.mapNotNull { it.artworkUri?.takeIf(String::isNotBlank) }
      val trackCovers = uiState.tracks.mapNotNull { it.artworkUri?.takeIf(String::isNotBlank) }
      (albumCovers + trackCovers).distinct().take(4)
    }

  Box(
    contentAlignment = Alignment.TopCenter,
    modifier = Modifier.fillMaxSize().background(colors.background),
  ) {
    if (selectedAlbum == null && selectedArtist == null) {
      LibraryCollageBackdrop(
        coverUris = collageCoverUris,
        modifier = Modifier.fillMaxSize(),
      )
    }

    when {
      selectedAlbum != null -> {
        AlbumDetailList(
          album = selectedAlbum,
          currentTrackId = currentTrackId,
          onBack = { selectedAlbumId = null },
          onPlayTrack = onPlayTrack,
          onShufflePlayAll = onShufflePlayAll,
          onPlayNext = onPlayNext,
          onAddToQueue = onAddToQueue,
          onToggleFavorite = onToggleFavorite,
          onAddToPlaylist = onAddToPlaylist,
          onEditMetadata = if (onUpdateTrackMetadata != null) { { editingMetadataTrack = it } } else null,
        )
      }

      selectedArtist != null -> {
        ArtistDetailList(
          artist = selectedArtist,
          albums = uiState.albums.filter { it.artist.equals(selectedArtist.name, ignoreCase = true) },
          currentTrackId = currentTrackId,
          onBack = { selectedArtistId = null },
          onSelectAlbum = { album ->
            selectedArtistId = null
            selectedAlbumId = album.id
          },
          onPlayTrack = onPlayTrack,
          onShufflePlayAll = onShufflePlayAll,
          onPlayNext = onPlayNext,
          onAddToQueue = onAddToQueue,
          onToggleFavorite = onToggleFavorite,
          onAddToPlaylist = onAddToPlaylist,
          onEditMetadata = if (onUpdateTrackMetadata != null) { { editingMetadataTrack = it } } else null,
        )
      }

      else -> {
        LazyColumn(
          contentPadding = PaddingValues(horizontal = visual.horizontalMarginDp.dp, vertical = 16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("library_screen"),
        ) {
          item(key = "header") {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Library", style = MaterialTheme.typography.displaySmall, color = colors.primaryText)
                Spacer(modifier = Modifier.height(2.dp))
                val summaryText =
                  if (queryClean.isNotBlank()) {
                    "Matches · ${displayedTracks.size} songs · ${displayedAlbums.size} albums · ${displayedArtists.size} artists"
                  } else {
                    "${displayedTracks.size} songs · ${displayedAlbums.size} albums · ${displayedArtists.size} artists"
                  }
                Text(
                  text = summaryText,
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.secondaryText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              MusicHeaderActionCluster(
                onOpenEqualizer = onOpenEqualizer,
                isEqualizerEnabled = isEqualizerEnabled,
                onToggleTheme = onToggleTheme,
                onOpenThreeDotMenu = onOpenThreeDotMenu,
              )
            }
          }

          item(key = "library_stats") {
            LibraryStatsSection(
              tracks = uiState.tracks,
              totalSongCount = uiState.totalLocalSongCount.coerceAtLeast(uiState.tracks.size),
              artistCount = uiState.artists.size,
            )
          }

          if (!uiState.hasAudioPermission) {
            item(key = "perm_banner") {
              LiquidGlassSurface(cornerRadius = 16.dp, elevated = true, modifier = Modifier.fillMaxWidth()) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                ) {
                  Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = colors.accentCyan)
                  Spacer(modifier = Modifier.width(12.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text("Audio permission needed", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                    Text(
                      "Allow audio access to scan device tracks, or import a folder.",
                      style = MaterialTheme.typography.bodySmall,
                      color = colors.secondaryText,
                    )
                  }
                  Spacer(modifier = Modifier.width(8.dp))
                  SkeuoChipButton(
                    label = "Allow",
                    selected = true,
                    onClick = onRequestAudioPermission,
                    modifier = Modifier.testTag("grant_audio_perm_btn"),
                  )
                }
              }
            }
          }

          if (uiState.isScanning) {
            item(key = "scanning_banner") {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = colors.accentCyan, strokeWidth = 2.dp)
                Text("Scanning local library...", style = MaterialTheme.typography.bodySmall, color = colors.accentCyan)
              }
            }
          }

          uiState.statusMessage?.let { msg ->
            item(key = "status_msg") {
              Text(msg, style = MaterialTheme.typography.labelMedium, color = colors.accentCyan)
            }
          }

          item(key = "search_bar") {
            OutlinedTextField(
              value = activeQuery,
              onValueChange = { newText ->
                if (onSearchQueryChange != null) onSearchQueryChange(newText)
                else localFallbackQuery = newText
              },
              placeholder = { Text("Search library") },
              leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
              trailingIcon = {
                if (activeQuery.isNotEmpty()) {
                  IconButton(
                    onClick = {
                      if (onSearchQueryChange != null) onSearchQueryChange("")
                      else localFallbackQuery = ""
                    },
                    modifier = Modifier.testTag("library_filter_clear_btn"),
                  ) {
                    Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                  }
                }
              },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("library_filter_input"),
            )
          }

          item(key = "tab_strip") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(LibraryTab.entries, key = { it.name }) { tab ->
                val count =
                  when (tab) {
                    LibraryTab.SONGS -> displayedTracks.size
                    LibraryTab.ALBUMS -> displayedAlbums.size
                    LibraryTab.ARTISTS -> displayedArtists.size
                    LibraryTab.FOLDERS -> displayedFolders.size
                    LibraryTab.FAVORITES -> displayedFavorites.size
                  }
                SkeuoChipButton(
                  label = if (count > 0) "${tab.label} ($count)" else tab.label,
                  selected = selectedTab == tab,
                  onClick = { selectedTab = tab },
                  modifier = Modifier.testTag("lib_tab_${tab.name}"),
                )
              }
            }
          }

          item(key = "sort_bar") {
            val activeCount =
              when (selectedTab) {
                LibraryTab.SONGS -> displayedTracks.size
                LibraryTab.ALBUMS -> displayedAlbums.size
                LibraryTab.ARTISTS -> displayedArtists.size
                LibraryTab.FOLDERS -> displayedFolders.size
                LibraryTab.FAVORITES -> displayedFavorites.size
              }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "${selectedTab.label} · $activeCount",
                style = MaterialTheme.typography.labelMedium,
                color = colors.secondaryText,
                modifier = Modifier.weight(1f),
              )
              Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                  onClick = onPickSafFolder,
                  modifier = Modifier.defaultMinSize(48.dp, 48.dp).testTag("library_saf_btn"),
                ) {
                  Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Add folder", tint = colors.secondaryText)
                }
                IconButton(
                  onClick = onScanDeviceMusic,
                  modifier = Modifier.defaultMinSize(48.dp, 48.dp).testTag("library_scan_btn"),
                ) {
                  Icon(Icons.Rounded.Refresh, contentDescription = "Rescan device music", tint = colors.secondaryText)
                }
                LibrarySortDropdown(
                  currentSortOrder = currentSortOrder,
                  expanded = showSortMenu,
                  onExpandedChange = { showSortMenu = it },
                  onSortOrderChange = onSortOrderChange,
                )
              }
            }
          }

          when (selectedTab) {
            LibraryTab.SONGS -> {
              if (displayedTracks.isNotEmpty()) {
                item(key = "songs_actions") {
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                  ) {
                    SkeuoChipButton(
                      label = "Play all (${displayedTracks.size})",
                      selected = true,
                      leadingIcon = Icons.Rounded.PlayArrow,
                      onClick = { onPlayTrack(displayedTracks.first(), displayedTracks) },
                      modifier = Modifier.weight(1f).testTag("library_play_all_btn"),
                    )
                    SkeuoChipButton(
                      label = "Shuffle all",
                      selected = false,
                      leadingIcon = Icons.Rounded.Shuffle,
                      onClick = { onShufflePlayAll(displayedTracks) },
                      modifier = Modifier.weight(1f).testTag("library_shuffle_all_btn"),
                    )
                  }
                }
              }
              if (displayedTracks.isEmpty()) {
                item(key = "songs_empty") {
                  EmptyLibraryBox(
                    title = if (queryClean.isBlank()) "No local songs found" else "No matching songs",
                    subtitle =
                      if (queryClean.isBlank()) {
                        "Tap Rescan or Add folder above to load MP3, FLAC, WAV, AAC, or OGG files."
                      } else {
                        "No songs matched \"$activeQuery\"."
                      },
                    modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                  )
                }
              } else {
                items(displayedTracks, key = { it.id }) { track ->
                  TrackRowCard(
                    track = track,
                    onClick = { onPlayTrack(track, displayedTracks) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) },
                    onAddToPlaylist = { onAddToPlaylist(track) },
                    onEditMetadata = if (onUpdateTrackMetadata != null) { { editingMetadataTrack = track } } else null,
                    onPinFromMenu = if (onTogglePinFavorite != null) { { onTogglePinFavorite(track) } } else null,
                    isCurrentlyPlaying = currentTrackId == track.id,
                    modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                  )
                }
              }
            }

            LibraryTab.ALBUMS -> {
              if (displayedAlbums.isEmpty()) {
                item(key = "albums_empty") {
                  EmptyLibraryBox(
                    title = if (queryClean.isBlank()) "No albums" else "No matching albums",
                    subtitle =
                      if (queryClean.isBlank()) "Scan local music to populate album records."
                      else "No albums matched \"$activeQuery\".",
                    modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                  )
                }
              } else {
                items(displayedAlbums, key = { "album_${it.id}" }) { album ->
                  AlbumLibraryCard(
                    album = album,
                    isPlayingAlbum = album.tracks.any { it.id == currentTrackId },
                    onOpenAlbum = { selectedAlbumId = album.id },
                    onPlayAlbum = {
                      album.tracks.firstOrNull()?.let { first -> onPlayTrack(first, album.tracks) }
                    },
                    modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                  )
                }
              }
            }

            LibraryTab.ARTISTS -> {
              if (displayedArtists.isEmpty()) {
                item(key = "artists_empty") {
                  EmptyLibraryBox(
                    title = if (queryClean.isBlank()) "No artists" else "No matching artists",
                    subtitle =
                      if (queryClean.isBlank()) "Scan local music to populate artist records."
                      else "No artists matched \"$activeQuery\".",
                    modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                  )
                }
              } else {
                items(displayedArtists, key = { "artist_${it.id}" }) { artist ->
                  ArtistLibraryCard(
                    artist = artist,
                    isPlayingArtist = artist.tracks.any { it.id == currentTrackId },
                    onOpenArtist = { selectedArtistId = artist.id },
                    onPlayArtist = {
                      artist.tracks.firstOrNull()?.let { first -> onPlayTrack(first, artist.tracks) }
                    },
                    modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                  )
                }
              }
            }

            LibraryTab.FOLDERS -> {
              if (displayedFolders.isEmpty()) {
                item(key = "folders_empty") {
                  EmptyLibraryBox(
                    title = if (queryClean.isBlank()) "No folders" else "No matching folders",
                    subtitle = "Scan MediaStore or pick a folder.",
                    modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                  )
                }
              } else {
                items(displayedFolders, key = { "folder_${it.path}" }) { folder ->
                  LiquidGlassSurface(
                    cornerRadius = 16.dp,
                    elevated = true,
                    onClick = {
                      folder.tracks.firstOrNull()?.let { first -> onPlayTrack(first, folder.tracks) }
                    },
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                      Icon(Icons.Rounded.Folder, contentDescription = null, tint = colors.accentCyan, modifier = Modifier.size(32.dp))
                      Spacer(modifier = Modifier.width(12.dp))
                      Column(modifier = Modifier.weight(1f)) {
                        Text(folder.name, style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                        Text(
                          "${folder.path} · ${folder.tracks.size} tracks",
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

            LibraryTab.FAVORITES -> {
              item(key = "fav_overview") {
                val quickPlayQueue =
                  when {
                    selectedFavoritesFilter == FavoritesFilter.PINNED -> displayedPinnedFavorites
                    selectedFavoritesFilter == FavoritesFilter.TOP_RATED -> displayedTopRated
                    displayedPinnedFavorites.isNotEmpty() -> displayedPinnedFavorites + displayedUnpinnedFavorites
                    else -> displayedFavorites.ifEmpty { displayedTopRated }
                  }
                LiquidGlassSurface(
                  cornerRadius = 16.dp,
                  elevated = true,
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec)
                      .testTag("favorites_overview_card"),
                ) {
                  Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = "Pinned and top tracks",
                          style = MaterialTheme.typography.titleMedium,
                          color = colors.primaryText,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                          text = "Pinned ${displayedPinnedFavorites.size} · Favorites ${displayedFavorites.size} · Top ${displayedTopRated.size}",
                          style = MaterialTheme.typography.bodySmall,
                          color = colors.secondaryText,
                        )
                      }
                    }

                    if (quickPlayQueue.isNotEmpty()) {
                      Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                      ) {
                        SkeuoChipButton(
                          label =
                            if (displayedPinnedFavorites.isNotEmpty() && selectedFavoritesFilter != FavoritesFilter.TOP_RATED) {
                              "Play pinned (${displayedPinnedFavorites.size})"
                            } else {
                              "Play list (${quickPlayQueue.size})"
                            },
                          selected = true,
                          leadingIcon = Icons.Rounded.PlayArrow,
                          onClick = { quickPlayQueue.firstOrNull()?.let { onPlayTrack(it, quickPlayQueue) } },
                          modifier = Modifier.weight(1f).testTag("favorites_play_btn"),
                        )
                        SkeuoChipButton(
                          label = "Shuffle",
                          selected = false,
                          leadingIcon = Icons.Rounded.Shuffle,
                          onClick = { onShufflePlayAll(quickPlayQueue) },
                          modifier = Modifier.weight(1f).testTag("favorites_shuffle_btn"),
                        )
                      }
                    }

                    Row(
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      modifier = Modifier.fillMaxWidth(),
                    ) {
                      FavoritesFilter.entries.forEach { filter ->
                        SkeuoChipButton(
                          label = filter.label,
                          selected = selectedFavoritesFilter == filter,
                          onClick = { selectedFavoritesFilter = filter },
                          modifier = Modifier.weight(1f).testTag("favorites_filter_${filter.name}"),
                        )
                      }
                    }
                  }
                }
              }

              when (selectedFavoritesFilter) {
                FavoritesFilter.ALL -> {
                  val extraTopRated =
                    displayedTopRated.filterNot { tr ->
                      displayedPinnedFavorites.any { it.id == tr.id } || displayedUnpinnedFavorites.any { it.id == tr.id }
                    }
                  if (displayedPinnedFavorites.isEmpty() && displayedUnpinnedFavorites.isEmpty() && extraTopRated.isEmpty()) {
                    item(key = "fav_empty") {
                      EmptyLibraryBox(
                        title = if (queryClean.isBlank()) "No favorites yet" else "No matching favorites",
                        subtitle = "Tap the pin or heart button on any track to keep your top tracks ready here.",
                        modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                      )
                    }
                  } else {
                    if (displayedPinnedFavorites.isNotEmpty()) {
                      item(key = "fav_pinned_header") {
                        Text(
                          text = "Pinned tracks · ${displayedPinnedFavorites.size}",
                          style = MaterialTheme.typography.labelMedium,
                          color = colors.accentCyan,
                          modifier = Modifier.padding(top = 4.dp).testTag("favorites_pinned_section"),
                        )
                      }
                      items(displayedPinnedFavorites, key = { "fav_pinned_${it.id}" }) { track ->
                        TrackRowCard(
                          track = track,
                          onClick = { onPlayTrack(track, displayedPinnedFavorites) },
                          onToggleFavorite = { onToggleFavorite(track) },
                          onTogglePin = { onTogglePinFavorite?.invoke(track) },
                          onPlayNext = { onPlayNext(track) },
                          onAddToQueue = { onAddToQueue(track) },
                          onAddToPlaylist = { onAddToPlaylist(track) },
                          onEditMetadata = if (onUpdateTrackMetadata != null) { { editingMetadataTrack = track } } else null,
                          isCurrentlyPlaying = currentTrackId == track.id,
                          modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                        )
                      }
                    }

                    if (displayedUnpinnedFavorites.isNotEmpty()) {
                      item(key = "fav_saved_header") {
                        Text(
                          text =
                            if (displayedPinnedFavorites.isNotEmpty()) {
                              "Saved favorites · ${displayedUnpinnedFavorites.size}"
                            } else {
                              "Favorites · ${displayedUnpinnedFavorites.size}"
                            },
                          style = MaterialTheme.typography.labelMedium,
                          color = colors.secondaryText,
                          modifier = Modifier.padding(top = 4.dp).testTag("favorites_saved_section"),
                        )
                      }
                      items(displayedUnpinnedFavorites, key = { "fav_saved_${it.id}" }) { track ->
                        TrackRowCard(
                          track = track,
                          onClick = { onPlayTrack(track, displayedUnpinnedFavorites) },
                          onToggleFavorite = { onToggleFavorite(track) },
                          onTogglePin = { onTogglePinFavorite?.invoke(track) },
                          onPlayNext = { onPlayNext(track) },
                          onAddToQueue = { onAddToQueue(track) },
                          onAddToPlaylist = { onAddToPlaylist(track) },
                          onEditMetadata = if (onUpdateTrackMetadata != null) { { editingMetadataTrack = track } } else null,
                          isCurrentlyPlaying = currentTrackId == track.id,
                          modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                        )
                      }
                    }

                    if (extraTopRated.isNotEmpty()) {
                      item(key = "fav_top_extra_header") {
                        Text(
                          text = "Top played · ${extraTopRated.size}",
                          style = MaterialTheme.typography.labelMedium,
                          color = colors.secondaryText,
                          modifier = Modifier.padding(top = 4.dp).testTag("favorites_top_rated_section"),
                        )
                      }
                      items(extraTopRated, key = { "fav_top_extra_${it.id}" }) { track ->
                        TrackRowCard(
                          track = track,
                          onClick = { onPlayTrack(track, extraTopRated) },
                          onToggleFavorite = { onToggleFavorite(track) },
                          onTogglePin = { onTogglePinFavorite?.invoke(track) },
                          onPlayNext = { onPlayNext(track) },
                          onAddToQueue = { onAddToQueue(track) },
                          onAddToPlaylist = { onAddToPlaylist(track) },
                          onEditMetadata = if (onUpdateTrackMetadata != null) { { editingMetadataTrack = track } } else null,
                          isCurrentlyPlaying = currentTrackId == track.id,
                          modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                        )
                      }
                    }
                  }
                }

                FavoritesFilter.PINNED -> {
                  if (displayedPinnedFavorites.isEmpty()) {
                    item(key = "fav_pinned_empty") {
                      EmptyLibraryBox(
                        title = "No pinned tracks",
                        subtitle = "Tap the pin icon on any favorite or top-rated track to keep it anchored at the top.",
                        modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                      )
                    }
                  } else {
                    item(key = "fav_pinned_only_header") {
                      Text(
                        text = "Pinned tracks · ${displayedPinnedFavorites.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accentCyan,
                        modifier = Modifier.padding(top = 4.dp).testTag("favorites_pinned_section"),
                      )
                    }
                    items(displayedPinnedFavorites, key = { "fav_pinned_only_${it.id}" }) { track ->
                      TrackRowCard(
                        track = track,
                        onClick = { onPlayTrack(track, displayedPinnedFavorites) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onTogglePin = { onTogglePinFavorite?.invoke(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onEditMetadata = if (onUpdateTrackMetadata != null) { { editingMetadataTrack = track } } else null,
                        isCurrentlyPlaying = currentTrackId == track.id,
                        modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                      )
                    }
                  }
                }

                FavoritesFilter.TOP_RATED -> {
                  if (displayedTopRated.isEmpty()) {
                    item(key = "fav_top_empty") {
                      EmptyLibraryBox(
                        title = "No top-rated tracks yet",
                        subtitle = "Play or favorite songs to populate your ranked list for quick pinning.",
                        modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                      )
                    }
                  } else {
                    item(key = "fav_top_only_header") {
                      Text(
                        text = "Top-rated tracks · ${displayedTopRated.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.secondaryText,
                        modifier = Modifier.padding(top = 4.dp).testTag("favorites_top_rated_section"),
                      )
                    }
                    items(displayedTopRated, key = { "fav_top_only_${it.id}" }) { track ->
                      TrackRowCard(
                        track = track,
                        onClick = { onPlayTrack(track, displayedTopRated) },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onTogglePin = { onTogglePinFavorite?.invoke(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onEditMetadata = if (onUpdateTrackMetadata != null) { { editingMetadataTrack = track } } else null,
                        isCurrentlyPlaying = currentTrackId == track.id,
                        modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  editingMetadataTrack?.let { targetTrack ->
    EditMetadataDialog(
      track = targetTrack,
      onDismiss = { editingMetadataTrack = null },
      onSave = { title, artist, album ->
        onUpdateTrackMetadata?.invoke(targetTrack, title, artist, album)
      },
    )
  }
}

@Composable
private fun LibraryStatsSection(
  tracks: List<MusicTrack>,
  totalSongCount: Int,
  artistCount: Int,
) {
  val colors = LocalMindColors.current
  val totalHours = tracks.sumOf { it.durationMs } / 3_600_000.0
  val hoursFormatted = String.format(Locale.US, "%.1f hrs", totalHours)

  LiquidGlassSurface(
    elevated = false,
    cornerRadius = 14.dp,
    modifier = Modifier.fillMaxWidth().testTag("library_stats_section"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
      LibraryStatColumn(
        value = hoursFormatted,
        label = "Total hours",
        modifier = Modifier.weight(1f).testTag("lib_stat_hours"),
      )
      Box(modifier = Modifier.width(0.8.dp).height(26.dp).background(colors.glassBorder))
      LibraryStatColumn(
        value = "$totalSongCount",
        label = if (totalSongCount == 1) "Song" else "Songs",
        modifier = Modifier.weight(1f).testTag("lib_stat_songs"),
      )
      Box(modifier = Modifier.width(0.8.dp).height(26.dp).background(colors.glassBorder))
      LibraryStatColumn(
        value = "$artistCount",
        label = if (artistCount == 1) "Artist" else "Artists",
        modifier = Modifier.weight(1f).testTag("lib_stat_artists"),
      )
    }
  }
}

@Composable
private fun LibraryStatColumn(
  value: String,
  label: String,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = modifier.padding(horizontal = 4.dp),
  ) {
    Text(
      text = value,
      style = PlaybackTimestampStyle.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize),
      color = colors.primaryText,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Spacer(modifier = Modifier.height(3.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = colors.secondaryText,
      maxLines = 1,
    )
  }
}

@Composable
private fun AlbumLibraryCard(
  album: AlbumGroup,
  isPlayingAlbum: Boolean,
  onOpenAlbum: () -> Unit,
  onPlayAlbum: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  LiquidGlassSurface(
    elevated = isPlayingAlbum,
    cornerRadius = 16.dp,
    onClick = onOpenAlbum,
    modifier = modifier.fillMaxWidth().testTag("album_card_${album.id}"),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
      TrackArtwork(artworkUri = album.artworkUri, contentDescription = album.name, size = 56.dp, cornerRadius = 10.dp)
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = album.name,
          style = MaterialTheme.typography.titleMedium,
          color = if (isPlayingAlbum) colors.accentCyan else colors.primaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${album.artist} · ${album.tracks.size} ${if (album.tracks.size == 1) "song" else "songs"}",
          style = MaterialTheme.typography.bodySmall,
          color = colors.secondaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      LiquidGlassTransportButton(
        onClick = onPlayAlbum,
        icon = Icons.Rounded.PlayArrow,
        contentDescription = "Play album ${album.name}",
        buttonSize = 48.dp,
        iconSize = 22.dp,
        isPrimaryPlay = isPlayingAlbum,
      )
    }
  }
}

@Composable
private fun ArtistLibraryCard(
  artist: ArtistGroup,
  isPlayingArtist: Boolean,
  onOpenArtist: () -> Unit,
  onPlayArtist: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  val avatarShape = RoundedCornerShape(8.dp)
  LiquidGlassSurface(
    elevated = isPlayingArtist,
    cornerRadius = 16.dp,
    onClick = onOpenArtist,
    modifier = modifier.fillMaxWidth().testTag("artist_card_${artist.id}"),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier
            .size(52.dp)
            .clip(avatarShape)
            .background(colors.insetSurface)
            .border(0.8.dp, if (isPlayingArtist) colors.accentCyan else colors.glassBorder, avatarShape),
      ) {
        if (!artist.artworkUri.isNullOrBlank()) {
          TrackArtwork(artworkUri = artist.artworkUri, contentDescription = artist.name, size = 52.dp, cornerRadius = 10.dp)
        } else {
          val initial = artist.name.trim().firstOrNull()?.uppercaseChar()?.toString()
          if (initial != null) {
            Text(
              text = initial,
              style = MaterialTheme.typography.titleLarge,
              color = colors.accentCyan,
            )
          } else {
            Icon(Icons.Rounded.Person, contentDescription = artist.name, tint = colors.accentCyan)
          }
        }
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = artist.name,
          style = MaterialTheme.typography.titleMedium,
          color = if (isPlayingArtist) colors.accentCyan else colors.primaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${artist.albumCount} ${if (artist.albumCount == 1) "album" else "albums"} · ${artist.tracks.size} ${if (artist.tracks.size == 1) "song" else "songs"}",
          style = MaterialTheme.typography.bodySmall,
          color = colors.secondaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      LiquidGlassTransportButton(
        onClick = onPlayArtist,
        icon = Icons.Rounded.PlayArrow,
        contentDescription = "Play artist ${artist.name}",
        buttonSize = 48.dp,
        iconSize = 22.dp,
        isPrimaryPlay = isPlayingArtist,
      )
    }
  }
}

@Composable
private fun AlbumDetailList(
  album: AlbumGroup,
  currentTrackId: String?,
  onBack: () -> Unit,
  onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
  onShufflePlayAll: (List<MusicTrack>) -> Unit,
  onPlayNext: (MusicTrack) -> Unit,
  onAddToQueue: (MusicTrack) -> Unit,
  onToggleFavorite: (MusicTrack) -> Unit,
  onAddToPlaylist: (MusicTrack) -> Unit,
  onEditMetadata: ((MusicTrack) -> Unit)? = null,
) {
  val colors = LocalMindColors.current
  LazyColumn(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("album_detail_screen"),
  ) {
    item(key = "album_header_bar") {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.defaultMinSize(48.dp, 48.dp).testTag("library_detail_back_btn"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to albums", tint = colors.primaryText)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text("Album", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
          Text(
            text = album.name,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    item(key = "album_hero") {
      LiquidGlassSurface(elevated = true, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
          TrackArtwork(artworkUri = album.artworkUri, contentDescription = album.name, size = 72.dp, cornerRadius = 12.dp)
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(album.name, style = MaterialTheme.typography.titleLarge, color = colors.primaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(album.artist, style = MaterialTheme.typography.bodyMedium, color = colors.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(6.dp))
            Text("${album.tracks.size} tracks", style = MaterialTheme.typography.labelSmall, color = colors.accentCyan)
          }
          Icon(Icons.Rounded.Album, contentDescription = null, tint = colors.accentCyan)
        }
      }
    }

    if (album.tracks.isNotEmpty()) {
      item(key = "album_controls") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          SkeuoChipButton(
            label = "Play album",
            selected = true,
            leadingIcon = Icons.Rounded.PlayArrow,
            onClick = { onPlayTrack(album.tracks.first(), album.tracks) },
            modifier = Modifier.weight(1f),
          )
          SkeuoChipButton(
            label = "Shuffle",
            selected = false,
            leadingIcon = Icons.Rounded.Shuffle,
            onClick = { onShufflePlayAll(album.tracks) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    items(album.tracks, key = { "album_song_${it.id}" }) { track ->
      TrackRowCard(
        track = track,
        onClick = { onPlayTrack(track, album.tracks) },
        onToggleFavorite = { onToggleFavorite(track) },
        onPlayNext = { onPlayNext(track) },
        onAddToQueue = { onAddToQueue(track) },
        onAddToPlaylist = { onAddToPlaylist(track) },
        onEditMetadata = if (onEditMetadata != null) { { onEditMetadata(track) } } else null,
        isCurrentlyPlaying = currentTrackId == track.id,
        modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
      )
    }
  }
}

@Composable
private fun ArtistDetailList(
  artist: ArtistGroup,
  albums: List<AlbumGroup>,
  currentTrackId: String?,
  onBack: () -> Unit,
  onSelectAlbum: (AlbumGroup) -> Unit,
  onPlayTrack: (MusicTrack, List<MusicTrack>) -> Unit,
  onShufflePlayAll: (List<MusicTrack>) -> Unit,
  onPlayNext: (MusicTrack) -> Unit,
  onAddToQueue: (MusicTrack) -> Unit,
  onToggleFavorite: (MusicTrack) -> Unit,
  onAddToPlaylist: (MusicTrack) -> Unit,
  onEditMetadata: ((MusicTrack) -> Unit)? = null,
) {
  val colors = LocalMindColors.current
  LazyColumn(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier.widthIn(max = 600.dp).fillMaxSize().testTag("artist_detail_screen"),
  ) {
    item(key = "artist_header_bar") {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.defaultMinSize(48.dp, 48.dp).testTag("library_detail_back_btn"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to artists", tint = colors.primaryText)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text("Artist", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
          Text(
            text = artist.name,
            style = MaterialTheme.typography.headlineSmall,
            color = colors.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    item(key = "artist_hero") {
      LiquidGlassSurface(elevated = true, cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
          TrackArtwork(artworkUri = artist.artworkUri, contentDescription = artist.name, size = 68.dp, cornerRadius = 12.dp)
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(artist.name, style = MaterialTheme.typography.titleLarge, color = colors.primaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(modifier = Modifier.height(6.dp))
            Text("${artist.albumCount} albums · ${artist.tracks.size} songs", style = MaterialTheme.typography.labelSmall, color = colors.accentCyan)
          }
        }
      }
    }

    if (artist.tracks.isNotEmpty()) {
      item(key = "artist_controls") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          SkeuoChipButton(
            label = "Play all",
            selected = true,
            leadingIcon = Icons.Rounded.PlayArrow,
            onClick = { onPlayTrack(artist.tracks.first(), artist.tracks) },
            modifier = Modifier.weight(1f),
          )
          SkeuoChipButton(
            label = "Shuffle",
            selected = false,
            leadingIcon = Icons.Rounded.Shuffle,
            onClick = { onShufflePlayAll(artist.tracks) },
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    if (albums.isNotEmpty()) {
      item(key = "artist_albums_heading") {
        Text("Albums", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
      }
      item(key = "artist_albums_row") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          items(albums, key = { "artist_alb_${it.id}" }) { alb ->
            LiquidGlassSurface(
              elevated = false,
              cornerRadius = 16.dp,
              onClick = { onSelectAlbum(alb) },
              modifier =
                Modifier
                  .width(160.dp)
                  .animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
            ) {
              Column(modifier = Modifier.padding(12.dp)) {
                TrackArtwork(artworkUri = alb.artworkUri, contentDescription = alb.name, size = 136.dp, cornerRadius = 12.dp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(alb.name, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${alb.tracks.size} songs", style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
              }
            }
          }
        }
      }
    }

    item(key = "artist_songs_heading") {
      Text("Songs", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
    }

    items(artist.tracks, key = { "artist_song_${it.id}" }) { track ->
      TrackRowCard(
        track = track,
        onClick = { onPlayTrack(track, artist.tracks) },
        onToggleFavorite = { onToggleFavorite(track) },
        onPlayNext = { onPlayNext(track) },
        onAddToQueue = { onAddToQueue(track) },
        onAddToPlaylist = { onAddToPlaylist(track) },
        onEditMetadata = if (onEditMetadata != null) { { onEditMetadata(track) } } else null,
        isCurrentlyPlaying = currentTrackId == track.id,
        modifier = Modifier.animateItem(itemFadeInSpec, itemPlacementSpec, itemFadeOutSpec),
      )
    }
  }
}

@Composable
private fun LibrarySortDropdown(
  currentSortOrder: LibrarySortOrder,
  expanded: Boolean,
  onExpandedChange: (Boolean) -> Unit,
  onSortOrderChange: (LibrarySortOrder) -> Unit,
) {
  val colors = LocalMindColors.current
  val triggerShape = RoundedCornerShape(8.dp)
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.97f else 1f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      label = "sort_trigger_scale",
    )

  Box {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier
          .defaultMinSize(minHeight = 48.dp)
          .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
          }
          .clip(triggerShape)
          .background(if (expanded) colors.insetSurface else colors.elevatedSurface)
          .border(1.dp, if (expanded) colors.accentCyan else colors.border, triggerShape)
          .clickable(
            interactionSource = interactionSource,
            indication = ripple(color = colors.accentCyan),
            role = Role.DropdownList,
            onClickLabel = "Sort library, current order ${currentSortOrder.label}",
          ) {
            onExpandedChange(!expanded)
          }
          .padding(horizontal = 12.dp, vertical = 8.dp)
          .testTag("library_sort_btn"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.Sort,
        contentDescription = null,
        tint = if (expanded) colors.accentCyan else colors.secondaryText,
        modifier = Modifier.size(16.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = currentSortOrder.label,
        style = MaterialTheme.typography.labelLarge,
        color = colors.primaryText,
      )
      Spacer(modifier = Modifier.width(4.dp))
      Icon(
        imageVector = Icons.Rounded.KeyboardArrowDown,
        contentDescription = "Sort options",
        tint = colors.secondaryText,
        modifier = Modifier.size(16.dp),
      )
    }

    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { onExpandedChange(false) },
      containerColor = colors.elevatedSurface,
      shape = triggerShape,
      tonalElevation = 0.dp,
      shadowElevation = 4.dp,
      border = BorderStroke(1.dp, colors.border),
      modifier = Modifier.testTag("library_sort_menu"),
    ) {
      LibrarySortOrder.primaryMenuOptions.forEach { order ->
        val isSelected = order == currentSortOrder
        DropdownMenuItem(
          text = {
            Text(
              text = order.label,
              style = MaterialTheme.typography.bodyMedium,
              color = if (isSelected) colors.accentCyan else colors.primaryText,
            )
          },
          trailingIcon = {
            if (isSelected) {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = colors.accentCyan,
                modifier = Modifier.size(16.dp),
              )
            }
          },
          onClick = {
            onSortOrderChange(order)
            onExpandedChange(false)
          },
          modifier = Modifier.testTag("sort_option_${order.name}"),
        )
      }
    }
  }
}

private fun sortTracksForOrder(tracks: List<MusicTrack>, order: LibrarySortOrder): List<MusicTrack> =
  when (order) {
    LibrarySortOrder.TITLE_ASC -> tracks.sortedBy { it.title.lowercase() }
    LibrarySortOrder.ARTIST_ASC -> tracks.sortedBy { it.artist.lowercase() }
    LibrarySortOrder.DATE_ADDED_DESC -> tracks.sortedByDescending { it.dateAdded }
    LibrarySortOrder.DURATION_DESC -> tracks.sortedByDescending { it.durationMs }
  }

@Composable
private fun LibraryCollageBackdrop(
  coverUris: List<String>,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  val saturationMatrix = remember { ColorMatrix().apply { setToSaturation(0.28f) } }
  val resolvedTiles =
    remember(coverUris) {
      List(4) { idx ->
        if (coverUris.isEmpty()) null else coverUris[idx % coverUris.size]
      }
    }

  Box(modifier = modifier.testTag("library_collage_background")) {
    Column(
      verticalArrangement = Arrangement.spacedBy(2.dp),
      modifier = Modifier.fillMaxSize(),
    ) {
      for (rowIndex in 0 until 2) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(2.dp),
          modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
          for (colIndex in 0 until 2) {
            val tileIndex = rowIndex * 2 + colIndex
            val tileUri = resolvedTiles[tileIndex]
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .background(colors.insetSurface)
                  .testTag("library_collage_tile_$tileIndex"),
            ) {
              if (tileUri != null) {
                AsyncImage(
                  model = tileUri,
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                  colorFilter = ColorFilter.colorMatrix(saturationMatrix),
                  alpha = if (colors.isDark) 0.16f else 0.10f,
                  modifier = Modifier.fillMaxSize(),
                )
              } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                  val center = Offset(size.width / 2f, size.height / 2f)
                  val maxR = size.minDimension * 0.36f
                  for (ring in 1..4) {
                    drawCircle(
                      color = colors.border.copy(alpha = 0.22f),
                      radius = maxR * (ring / 4f),
                      center = center,
                      style = Stroke(width = 1.dp.toPx()),
                    )
                  }
                  drawCircle(
                    color = colors.border.copy(alpha = 0.35f),
                    radius = 4.dp.toPx(),
                    center = center,
                  )
                }
              }
            }
          }
        }
      }
    }

    // Subtle matte grain & neutral scrim texture overlay for high foreground contrast
    Canvas(modifier = Modifier.fillMaxSize().testTag("library_collage_texture_overlay")) {
      drawRect(
        color = colors.background.copy(alpha = if (colors.isDark) 0.68f else 0.74f),
      )

      val hStep = 4.dp.toPx().coerceAtLeast(4f)
      val vStep = 8.dp.toPx().coerceAtLeast(8f)
      val lineColor = colors.primaryText.copy(alpha = if (colors.isDark) 0.024f else 0.02f)
      val crossColor = colors.primaryText.copy(alpha = 0.014f)

      var y = 0f
      while (y < size.height) {
        drawLine(
          color = lineColor,
          start = Offset(0f, y),
          end = Offset(size.width, y),
          strokeWidth = 1f,
        )
        y += hStep
      }

      var x = 0f
      while (x < size.width) {
        drawLine(
          color = crossColor,
          start = Offset(x, 0f),
          end = Offset(x, size.height),
          strokeWidth = 1f,
        )
        x += vStep
      }

      val grainStep = 24.dp.toPx().coerceAtLeast(24f)
      val grainColor = colors.primaryText.copy(alpha = if (colors.isDark) 0.032f else 0.025f)
      var gy = grainStep * 0.5f
      var rowTick = 0
      while (gy < size.height) {
        var gx = grainStep * 0.5f + if (rowTick % 2 == 0) 0f else grainStep * 0.35f
        while (gx < size.width) {
          drawCircle(
            color = grainColor,
            radius = 1.dp.toPx(),
            center = Offset(gx, gy),
          )
          gx += grainStep
        }
        rowTick++
        gy += grainStep
      }
    }
  }
}

@Composable
private fun EmptyLibraryBox(
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
) {
  val colors = LocalMindColors.current
  LiquidGlassSurface(elevated = false, cornerRadius = 16.dp, modifier = modifier.fillMaxWidth()) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.fillMaxWidth().padding(18.dp),
    ) {
      Text(title, style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
      Spacer(modifier = Modifier.height(8.dp))
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
    }
  }
}
