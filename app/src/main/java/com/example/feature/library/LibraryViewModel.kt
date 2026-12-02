package com.example.feature.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.preferences.UserPreferencesRepository
import com.example.data.repository.LibraryRepository
import com.example.domain.model.AlbumGroup
import com.example.domain.model.AppSettings
import com.example.domain.model.ArtistGroup
import com.example.domain.model.FolderGroup
import com.example.domain.model.LibrarySortOrder
import com.example.domain.model.MusicTrack
import com.example.domain.model.PlaybackHistoryItem
import com.example.domain.model.Playlist
import com.example.domain.model.SearchHistoryItem
import com.example.domain.model.ThemeMode
import com.example.playback.PlaybackCoordinator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
  val tracks: List<MusicTrack> = emptyList(),
  val albums: List<AlbumGroup> = emptyList(),
  val artists: List<ArtistGroup> = emptyList(),
  val folders: List<FolderGroup> = emptyList(),
  val favorites: List<MusicTrack> = emptyList(),
  val pinnedFavorites: List<MusicTrack> = emptyList(),
  val topRatedTracks: List<MusicTrack> = emptyList(),
  val playlists: List<Playlist> = emptyList(),
  val recentHistory: List<PlaybackHistoryItem> = emptyList(),
  val searchHistory: List<SearchHistoryItem> = emptyList(),
  val excludedFolders: List<String> = emptyList(),
  val searchQuery: String = "",
  val totalLocalSongCount: Int = 0,
  val isScanning: Boolean = false,
  val hasAudioPermission: Boolean = false,
  val statusMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(
  private val libraryRepository: LibraryRepository,
  private val preferencesRepository: UserPreferencesRepository,
  private val playbackCoordinator: PlaybackCoordinator,
) : ViewModel() {

  val settings: StateFlow<AppSettings> =
    preferencesRepository.settingsFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = AppSettings(),
    )

  private val _isScanning = MutableStateFlow(false)
  private val _hasAudioPermission = MutableStateFlow(false)
  private val _statusMessage = MutableStateFlow<String?>(null)

  private val _localSearchQuery = MutableStateFlow("")
  val localSearchQuery: StateFlow<String> = _localSearchQuery.asStateFlow()

  private val allSongsCountFlow =
    combine(
      libraryRepository.localSongsFlow,
      libraryRepository.localTracksFlow,
    ) { songs, legacyTracks ->
      songs.ifEmpty { legacyTracks }.size
    }

  private val filteredSongsFlow =
    _localSearchQuery.flatMapLatest { query ->
      combine(
        libraryRepository.searchSongsFlow(query),
        libraryRepository.localTracksFlow,
      ) { roomSongs, legacyTracks ->
        if (roomSongs.isNotEmpty() || query.isNotBlank()) {
          roomSongs
        } else {
          legacyTracks
        }
      }
    }

  private val filteredAlbumsFlow =
    _localSearchQuery.flatMapLatest { query ->
      libraryRepository.searchAlbumsWithSongsFlow(query)
    }

  private val filteredArtistsFlow =
    _localSearchQuery.flatMapLatest { query ->
      libraryRepository.searchArtistsWithSongsFlow(query)
    }

  private val baseLibraryFlow =
    combine(
      filteredSongsFlow,
      libraryRepository.favoriteTracksFlow,
      libraryRepository.playlistsFlow,
      libraryRepository.recentHistoryFlow,
      settings,
    ) { tracks, favorites, playlists, history, appSettings ->
      val sorted = sortTracks(tracks, appSettings.librarySortOrder)
      val sortedFavorites = sortTracks(favorites, appSettings.librarySortOrder)
      LibraryDataBundle(sorted, sortedFavorites, playlists, history, appSettings.librarySortOrder)
    }

  private data class LibraryDataBundle(
    val tracks: List<MusicTrack>,
    val favorites: List<MusicTrack>,
    val playlists: List<Playlist>,
    val history: List<PlaybackHistoryItem>,
    val sortOrder: LibrarySortOrder,
  )

  private val dbCollectionsFlow =
    combine(
      filteredAlbumsFlow,
      filteredArtistsFlow,
      _localSearchQuery,
      allSongsCountFlow,
    ) { albums, artists, query, totalCount ->
      DbSearchBundle(albums, artists, query, totalCount)
    }

  private data class DbSearchBundle(
    val albums: List<AlbumGroup>,
    val artists: List<ArtistGroup>,
    val query: String,
    val totalCount: Int,
  )

  val uiState: StateFlow<LibraryUiState> =
    combine(
      baseLibraryFlow,
      dbCollectionsFlow,
      libraryRepository.searchHistoryFlow,
      libraryRepository.excludedFoldersFlow,
      _isScanning,
      _hasAudioPermission,
      _statusMessage,
    ) { values ->
      val bundle = values[0] as LibraryDataBundle
      val dbBundle = values[1] as DbSearchBundle
      @Suppress("UNCHECKED_CAST")
      val searchHistory = values[2] as List<SearchHistoryItem>
      @Suppress("UNCHECKED_CAST")
      val excluded = values[3] as List<String>
      val scanning = values[4] as Boolean
      val permitted = values[5] as Boolean
      val status = values[6] as String?

      val cleanQuery = dbBundle.query.trim().lowercase()
      val rawAlbums =
        if (dbBundle.albums.isNotEmpty() || cleanQuery.isNotEmpty()) {
          dbBundle.albums
        } else {
          bundle.tracks.groupBy { it.album }
            .map { (albumName, list) ->
              AlbumGroup(
                name = albumName,
                artist = list.firstOrNull()?.artist ?: "Unknown Artist",
                artworkUri = list.firstOrNull { it.artworkUri != null }?.artworkUri,
                tracks = list,
              )
            }
        }
      val albums =
        when (bundle.sortOrder) {
          LibrarySortOrder.TITLE_ASC -> rawAlbums.sortedBy { it.name.lowercase() }
          LibrarySortOrder.ARTIST_ASC -> rawAlbums.sortedBy { it.artist.lowercase() }
          LibrarySortOrder.DATE_ADDED_DESC ->
            rawAlbums.sortedByDescending { alb -> alb.tracks.maxOfOrNull { it.dateAdded } ?: 0L }
          LibrarySortOrder.DURATION_DESC ->
            rawAlbums.sortedByDescending { alb -> alb.tracks.sumOf { it.durationMs } }
        }

      val rawArtists =
        if (dbBundle.artists.isNotEmpty() || cleanQuery.isNotEmpty()) {
          dbBundle.artists
        } else {
          bundle.tracks.groupBy { it.artist }
            .map { (artistName, list) ->
              ArtistGroup(
                name = artistName,
                tracks = list,
                albumCount = list.map { it.album }.distinct().size,
              )
            }
        }
      val artists =
        when (bundle.sortOrder) {
          LibrarySortOrder.TITLE_ASC, LibrarySortOrder.ARTIST_ASC ->
            rawArtists.sortedBy { it.name.lowercase() }
          LibrarySortOrder.DATE_ADDED_DESC ->
            rawArtists.sortedByDescending { art -> art.tracks.maxOfOrNull { it.dateAdded } ?: 0L }
          LibrarySortOrder.DURATION_DESC ->
            rawArtists.sortedByDescending { art -> art.tracks.sumOf { it.durationMs } }
        }

      val folders =
        bundle.tracks.groupBy { it.folderPath.ifBlank { "Device Music" } }
          .map { (folderPath, list) ->
            val shortName = folderPath.trimEnd('/').substringAfterLast('/').ifBlank { folderPath }
            FolderGroup(name = shortName, path = folderPath, tracks = list)
          }
          .sortedBy { it.name }

      val filteredFavorites =
        if (cleanQuery.isBlank()) bundle.favorites
        else {
          bundle.favorites.filter {
            it.title.lowercase().contains(cleanQuery) ||
              it.artist.lowercase().contains(cleanQuery) ||
              it.album.lowercase().contains(cleanQuery)
          }
        }
      val pinnedFavorites = filteredFavorites.filter { it.isPinnedFavorite }
      val topRatedTracks =
        (filteredFavorites + bundle.tracks)
          .distinctBy { it.id }
          .filter { it.isPinnedFavorite || it.isFavorite || it.playCount > 0 }
          .sortedWith(
            compareByDescending<MusicTrack> { it.isPinnedFavorite }
              .thenByDescending { it.playCount }
              .thenByDescending { it.isFavorite }
              .thenByDescending { it.dateAdded }
          )
          .take(20)

      LibraryUiState(
        tracks = bundle.tracks,
        albums = albums,
        artists = artists,
        folders = folders,
        favorites = filteredFavorites,
        pinnedFavorites = pinnedFavorites,
        topRatedTracks = topRatedTracks,
        playlists = bundle.playlists,
        recentHistory = bundle.history,
        searchHistory = searchHistory,
        excludedFolders = excluded,
        searchQuery = dbBundle.query,
        totalLocalSongCount = dbBundle.totalCount.coerceAtLeast(bundle.tracks.size),
        isScanning = scanning,
        hasAudioPermission = permitted,
        statusMessage = status,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = LibraryUiState(),
    )

  fun setAudioPermissionGranted(granted: Boolean) {
    val previous = _hasAudioPermission.value
    _hasAudioPermission.value = granted
    if (granted && !previous) {
      scanDeviceMusic()
    }
  }

  fun scanDeviceMusic() {
    if (_isScanning.value) return
    viewModelScope.launch {
      _isScanning.value = true
      _statusMessage.value = null
      runCatching {
        val count = libraryRepository.scanLocalLibrary()
        _statusMessage.value =
          if (count == 0) "No local audio files found in MediaStore. Use Add Folder (SAF) to import."
          else "Library synced: $count local tracks"
      }.onFailure { err ->
        _statusMessage.value = "Scan error: ${err.localizedMessage ?: "Permission denied"}"
      }
      _isScanning.value = false
    }
  }

  fun importSafFolder(treeUri: Uri) {
    viewModelScope.launch {
      _isScanning.value = true
      runCatching {
        val added = libraryRepository.scanSafDirectory(treeUri)
        _statusMessage.value =
          if (added > 0) "Added $added tracks from selected folder"
          else "No supported audio files found in selected folder"
      }.onFailure { err ->
        _statusMessage.value = "Folder import failed: ${err.localizedMessage}"
      }
      _isScanning.value = false
    }
  }

  fun clearStatusMessage() {
    _statusMessage.value = null
  }

  fun updateLocalSearchQuery(query: String) {
    _localSearchQuery.value = query
  }

  fun toggleFavorite(track: MusicTrack) {
    viewModelScope.launch {
      val nowFav = libraryRepository.toggleFavorite(track)
      playbackCoordinator.updateFavoriteInState(track.id, nowFav)
    }
  }

  fun togglePinFavorite(track: MusicTrack) {
    viewModelScope.launch {
      val nowPinned = libraryRepository.togglePinFavorite(track)
      playbackCoordinator.updatePinInState(track.id, nowPinned)
    }
  }

  fun updateTrackMetadata(
    track: MusicTrack,
    title: String,
    artist: String,
    album: String,
  ) {
    val cleanTitle = title.trim().ifBlank { track.title }
    val cleanArtist = artist.trim().ifBlank { track.artist }
    val cleanAlbum = album.trim().ifBlank { track.album }
    viewModelScope.launch {
      libraryRepository.updateTrackMetadata(
        trackId = track.id,
        title = cleanTitle,
        artist = cleanArtist,
        album = cleanAlbum,
      )
      playbackCoordinator.updateTrackMetadataInState(
        trackId = track.id,
        title = cleanTitle,
        artist = cleanArtist,
        album = cleanAlbum,
      )
      _statusMessage.value = "Updated tags for \"$cleanTitle\""
    }
  }

  fun createPlaylist(name: String, description: String = "") {
    if (name.isBlank()) return
    viewModelScope.launch {
      libraryRepository.createPlaylist(name, description)
    }
  }

  fun saveQueueAsPlaylist(name: String, tracks: List<MusicTrack>) {
    val cleanName = name.trim()
    if (cleanName.isBlank() || tracks.isEmpty()) return
    viewModelScope.launch {
      val id = libraryRepository.createPlaylist(cleanName, "Saved from queue")
      tracks.forEach { track ->
        libraryRepository.addTrackToPlaylist(id, track)
      }
      _statusMessage.value = "Saved \"$cleanName\" (${tracks.size} tracks)"
    }
  }

  fun renamePlaylist(playlistId: Long, newName: String) {
    viewModelScope.launch {
      libraryRepository.renamePlaylist(playlistId, newName)
    }
  }

  fun deletePlaylist(playlistId: Long) {
    viewModelScope.launch {
      libraryRepository.deletePlaylist(playlistId)
    }
  }

  fun addTrackToPlaylist(playlistId: Long, track: MusicTrack) {
    viewModelScope.launch {
      libraryRepository.addTrackToPlaylist(playlistId, track)
      _statusMessage.value = "Added \"${track.title}\" to playlist"
    }
  }

  fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
    viewModelScope.launch {
      libraryRepository.removeTrackFromPlaylist(playlistId, trackId)
    }
  }

  fun movePlaylistTrack(playlist: Playlist, fromIndex: Int, toIndex: Int) {
    if (fromIndex !in playlist.tracks.indices || toIndex !in playlist.tracks.indices) return
    val mutable = playlist.tracks.map { it.id }.toMutableList()
    val moved = mutable.removeAt(fromIndex)
    mutable.add(toIndex, moved)
    viewModelScope.launch {
      libraryRepository.reorderPlaylist(playlist.id, mutable)
    }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
  }

  fun setSortOrder(order: LibrarySortOrder) {
    viewModelScope.launch { preferencesRepository.setLibrarySortOrder(order) }
  }

  fun addExcludedFolder(path: String) {
    viewModelScope.launch { libraryRepository.addExcludedFolder(path) }
  }

  fun removeExcludedFolder(path: String) {
    viewModelScope.launch { libraryRepository.removeExcludedFolder(path) }
  }

  fun clearSearchHistory() {
    viewModelScope.launch { libraryRepository.clearSearchHistory() }
  }

  fun clearPlaybackHistory() {
    viewModelScope.launch { libraryRepository.clearPlaybackHistory() }
  }

  suspend fun buildExportJson(): String =
    libraryRepository.buildExportPlaylistsJson(uiState.value.playlists)

  private fun sortTracks(tracks: List<MusicTrack>, order: LibrarySortOrder): List<MusicTrack> =
    when (order) {
      LibrarySortOrder.TITLE_ASC -> tracks.sortedBy { it.title.lowercase() }
      LibrarySortOrder.ARTIST_ASC -> tracks.sortedBy { it.artist.lowercase() }
      LibrarySortOrder.DATE_ADDED_DESC -> tracks.sortedByDescending { it.dateAdded }
      LibrarySortOrder.DURATION_DESC -> tracks.sortedByDescending { it.durationMs }
    }

  class Factory(
    private val libraryRepository: LibraryRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val playbackCoordinator: PlaybackCoordinator,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      LibraryViewModel(libraryRepository, preferencesRepository, playbackCoordinator) as T
  }
}
