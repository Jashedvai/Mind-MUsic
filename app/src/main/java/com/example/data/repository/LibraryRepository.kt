package com.example.data.repository

import android.net.Uri
import com.example.core.database.Album
import com.example.core.database.AlbumDao
import com.example.core.database.AlbumWithSongs
import com.example.core.database.Artist
import com.example.core.database.ArtistDao
import com.example.core.database.ArtistWithAlbumsAndSongs
import com.example.core.database.EqualizerPresetDao
import com.example.core.database.EqualizerPresetEntity
import com.example.core.database.ExcludedFolderDao
import com.example.core.database.ExcludedFolderEntity
import com.example.core.database.FavoriteDao
import com.example.core.database.PlaybackHistoryDao
import com.example.core.database.PlaylistDao
import com.example.core.database.PlaylistEntity
import com.example.core.database.SearchHistoryDao
import com.example.core.database.SearchHistoryEntity
import com.example.core.database.Song
import com.example.core.database.SongDao
import com.example.core.database.TrackDao
import com.example.core.database.TrackEntity
import com.example.core.database.TrackPlayStats
import com.example.data.local.MediaStoreScanner
import com.example.domain.model.AlbumGroup
import com.example.domain.model.ArtistGroup
import com.example.domain.model.EqualizerPreset
import com.example.domain.model.MusicTrack
import com.example.domain.model.PlaybackHistoryItem
import com.example.domain.model.Playlist
import com.example.domain.model.SearchHistoryItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class LibraryRepository(
  private val trackDao: TrackDao,
  private val playlistDao: PlaylistDao,
  private val favoriteDao: FavoriteDao,
  private val searchHistoryDao: SearchHistoryDao,
  private val playbackHistoryDao: PlaybackHistoryDao,
  private val equalizerPresetDao: EqualizerPresetDao,
  private val excludedFolderDao: ExcludedFolderDao,
  private val artistDao: ArtistDao,
  private val albumDao: AlbumDao,
  private val songDao: SongDao,
  private val mediaStoreScanner: MediaStoreScanner,
) {

  val favoriteIdsFlow: Flow<Set<String>> =
    favoriteDao.observeFavoriteIds().map { it.toHashSet() }

  val pinnedFavoriteIdsFlow: Flow<Set<String>> =
    favoriteDao.observePinnedFavoriteIds().map { it.toHashSet() }

  val trackPlayStatsFlow: Flow<Map<String, TrackPlayStats>> =
    playbackHistoryDao.observeTrackPlayStats().map { list -> list.associateBy { it.trackId } }

  private data class TrackEnrichment(
    val favIds: Set<String>,
    val pinnedIds: Set<String>,
    val playStats: Map<String, TrackPlayStats>,
  )

  private val trackEnrichmentFlow: Flow<TrackEnrichment> =
    combine(favoriteIdsFlow, pinnedFavoriteIdsFlow, trackPlayStatsFlow) { favs, pins, stats ->
      TrackEnrichment(favs, pins, stats)
    }

  val songsFlow: Flow<List<Song>> = songDao.observeAllSongs()

  val localSongsFlow: Flow<List<MusicTrack>> =
    combine(songDao.observeAllSongs(), trackEnrichmentFlow) { songs, meta ->
      songs.map {
        it.toDomain(
          isFavorite = meta.favIds.contains(it.id),
          isPinnedFavorite = meta.pinnedIds.contains(it.id),
          playCount = meta.playStats[it.id]?.playCount ?: 0,
        )
      }
    }

  fun searchSongsFlow(query: String): Flow<List<MusicTrack>> {
    val clean = query.trim()
    val source = if (clean.isBlank()) songDao.observeAllSongs() else songDao.searchSongs(clean)
    return combine(source, trackEnrichmentFlow) { songs, meta ->
      songs.map {
        it.toDomain(
          isFavorite = meta.favIds.contains(it.id),
          isPinnedFavorite = meta.pinnedIds.contains(it.id),
          playCount = meta.playStats[it.id]?.playCount ?: 0,
        )
      }
    }
  }

  val albumsWithSongsFlow: Flow<List<AlbumGroup>> = searchAlbumsWithSongsFlow("")

  fun searchAlbumsWithSongsFlow(query: String): Flow<List<AlbumGroup>> {
    val clean = query.trim()
    val source =
      if (clean.isBlank()) albumDao.observeAlbumsWithSongs()
      else albumDao.searchAlbumsWithSongs(clean)
    return combine(source, trackEnrichmentFlow) { list, meta ->
      list.map { item ->
        AlbumGroup(
          id = item.album.id,
          name = item.album.title,
          artist = item.album.artistName,
          artworkUri = item.album.artworkUri ?: item.songs.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri,
          tracks =
            item.songs.map {
              it.toDomain(
                isFavorite = meta.favIds.contains(it.id),
                isPinnedFavorite = meta.pinnedIds.contains(it.id),
                playCount = meta.playStats[it.id]?.playCount ?: 0,
              )
            },
        )
      }
    }
  }

  val artistsWithSongsFlow: Flow<List<ArtistGroup>> = searchArtistsWithSongsFlow("")

  fun searchArtistsWithSongsFlow(query: String): Flow<List<ArtistGroup>> {
    val clean = query.trim()
    val source =
      if (clean.isBlank()) artistDao.observeArtistsWithAlbumsAndSongs()
      else artistDao.searchArtistsWithAlbumsAndSongs(clean)
    return combine(source, trackEnrichmentFlow) { list, meta ->
      list.map { item ->
        ArtistGroup(
          id = item.artist.id,
          name = item.artist.name,
          tracks =
            item.songs.map {
              it.toDomain(
                isFavorite = meta.favIds.contains(it.id),
                isPinnedFavorite = meta.pinnedIds.contains(it.id),
                playCount = meta.playStats[it.id]?.playCount ?: 0,
              )
            },
          albumCount = item.albums.size.coerceAtLeast(item.artist.albumCount),
          artworkUri = item.artist.artworkUri ?: item.songs.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri,
        )
      }
    }
  }

  val localTracksFlow: Flow<List<MusicTrack>> =
    combine(trackDao.observeLocalTracks(), trackEnrichmentFlow) { tracks, meta ->
      tracks.map {
        it.toDomain(
          isFavorite = meta.favIds.contains(it.id),
          isPinnedFavorite = meta.pinnedIds.contains(it.id),
          playCount = meta.playStats[it.id]?.playCount ?: 0,
        )
      }
    }

  val favoriteTracksFlow: Flow<List<MusicTrack>> =
    combine(
      favoriteDao.observeFavoriteTracks(),
      pinnedFavoriteIdsFlow,
      trackPlayStatsFlow,
    ) { list, pinnedIds, playStats ->
      list.map {
        it.toDomain(
          isFavorite = true,
          isPinnedFavorite = pinnedIds.contains(it.id),
          playCount = playStats[it.id]?.playCount ?: 0,
        )
      }
    }

  @OptIn(ExperimentalCoroutinesApi::class)
  val playlistsFlow: Flow<List<Playlist>> =
    combine(playlistDao.observePlaylists(), trackEnrichmentFlow) { playlists, meta ->
      playlists to meta
    }.flatMapLatest { (playlists, meta) ->
      if (playlists.isEmpty()) {
        flowOf(emptyList())
      } else {
        combine(
          playlists.map { pl ->
            playlistDao.observePlaylistTracks(pl.id).map { joined ->
              Playlist(
                id = pl.id,
                name = pl.name,
                description = pl.description,
                tracks =
                  joined.map {
                    it.track.toDomain(
                      isFavorite = meta.favIds.contains(it.track.id),
                      isPinnedFavorite = meta.pinnedIds.contains(it.track.id),
                      playCount = meta.playStats[it.track.id]?.playCount ?: 0,
                    )
                  },
                createdAt = pl.createdAt,
                updatedAt = pl.updatedAt,
              )
            }
          }
        ) { array -> array.toList() }
      }
    }

  val recentHistoryFlow: Flow<List<PlaybackHistoryItem>> =
    combine(playbackHistoryDao.observeRecentHistory(30), trackEnrichmentFlow) { list, meta ->
      list.map { joined ->
        PlaybackHistoryItem(
          id = joined.history.id,
          track =
            joined.track.toDomain(
              isFavorite = meta.favIds.contains(joined.track.id),
              isPinnedFavorite = meta.pinnedIds.contains(joined.track.id),
              playCount = meta.playStats[joined.track.id]?.playCount ?: 0,
            ),
          playedAt = joined.history.playedAt,
          playbackPositionMs = joined.history.playbackPositionMs,
        )
      }
    }

  val searchHistoryFlow: Flow<List<SearchHistoryItem>> =
    searchHistoryDao.observeSearchHistory(20).map { list ->
      list.map { SearchHistoryItem(it.id, it.query, it.provider, it.searchedAt) }
    }

  val customPresetsFlow: Flow<List<EqualizerPreset>> =
    equalizerPresetDao.observeCustomPresets().map { list ->
      list.map { entity ->
        EqualizerPreset(
          id = entity.id,
          name = entity.name,
          bandLevelsMb = entity.bandLevelsCsv.split(",").mapNotNull { it.trim().toIntOrNull() },
          bassBoostStrength = entity.bassBoostStrength,
          trebleBoostMb = entity.trebleBoostMb,
          balance = entity.balance,
          isCustom = true,
        )
      }
    }

  val excludedFoldersFlow: Flow<List<String>> =
    excludedFolderDao.observeExcludedFolders().map { list -> list.map { it.path } }

  suspend fun scanLocalLibrary(): Int {
    val excluded = excludedFolderDao.getExcludedPaths().toSet()
    val scannedRaw = mediaStoreScanner.scanDeviceMusic(excluded)
    val existingById =
      trackDao.getTracksByIds(scannedRaw.map { it.id }).associateBy { it.id }
    val scanned =
      scannedRaw.map { track ->
        val existingLyrics = existingById[track.id]?.lyrics.orEmpty()
        if (existingLyrics.isNotBlank() && track.lyrics.isBlank()) track.copy(lyrics = existingLyrics)
        else track
      }
    trackDao.syncLocalTracks(scanned)
    val songs = scanned.map { Song.fromTrackEntity(it) }
    songDao.upsertNormalizedSongs(
      songs = songs,
      artistDao = artistDao,
      albumDao = albumDao,
      pruneMissing = true,
    )
    return scanned.size
  }

  suspend fun scanSafDirectory(treeUri: Uri): Int {
    val scannedRaw = mediaStoreScanner.scanSafFolder(treeUri)
    if (scannedRaw.isNotEmpty()) {
      val existingById =
        trackDao.getTracksByIds(scannedRaw.map { it.id }).associateBy { it.id }
      val scanned =
        scannedRaw.map { track ->
          val existingLyrics = existingById[track.id]?.lyrics.orEmpty()
          if (existingLyrics.isNotBlank() && track.lyrics.isBlank()) track.copy(lyrics = existingLyrics)
          else track
        }
      trackDao.upsertTracks(scanned)
      val songs = scanned.map { Song.fromTrackEntity(it) }
      songDao.upsertNormalizedSongs(
        songs = songs,
        artistDao = artistDao,
        albumDao = albumDao,
        pruneMissing = false,
      )
    }
    return scannedRaw.size
  }

  suspend fun updateTrackMetadata(
    trackId: String,
    title: String,
    artist: String,
    album: String,
  ) {
    songDao.updateSongMetadata(
      songId = trackId,
      newTitle = title,
      newArtist = artist,
      newAlbum = album,
      artistDao = artistDao,
      albumDao = albumDao,
      trackDao = trackDao,
    )
  }

  suspend fun updateTrackLyrics(trackId: String, lyrics: String) {
    trackDao.updateTrackLyrics(trackId, lyrics)
    songDao.updateSongLyrics(trackId, lyrics)
  }

  suspend fun getTrackPlayStats(): Map<String, TrackPlayStats> =
    playbackHistoryDao.getTrackPlayStats().associateBy { it.trackId }

  suspend fun getTracksByIds(ids: List<String>): List<MusicTrack> {
    if (ids.isEmpty()) return emptyList()
    val map = trackDao.getTracksByIds(ids).associateBy { it.id }
    return ids.mapNotNull { map[it]?.toDomain() }
  }

  suspend fun toggleFavorite(track: MusicTrack): Boolean =
    favoriteDao.toggleFavorite(TrackEntity.fromDomain(track), trackDao)

  suspend fun togglePinFavorite(track: MusicTrack): Boolean =
    favoriteDao.togglePinFavorite(TrackEntity.fromDomain(track), trackDao)

  suspend fun createPlaylist(name: String, description: String = ""): Long =
    playlistDao.insertPlaylist(PlaylistEntity(name = name.trim(), description = description.trim()))

  suspend fun renamePlaylist(playlistId: Long, newName: String) {
    if (newName.isNotBlank()) playlistDao.renamePlaylist(playlistId, newName.trim())
  }

  suspend fun deletePlaylist(playlistId: Long) {
    playlistDao.deletePlaylist(playlistId)
  }

  suspend fun addTrackToPlaylist(playlistId: Long, track: MusicTrack) {
    playlistDao.addTrackToPlaylistSafe(playlistId, TrackEntity.fromDomain(track), trackDao)
  }

  suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
    playlistDao.removeTrackFromPlaylist(playlistId, trackId)
  }

  suspend fun reorderPlaylist(playlistId: Long, orderedTrackIds: List<String>) {
    playlistDao.reorderPlaylistTracks(playlistId, orderedTrackIds)
  }

  suspend fun recordSearch(query: String, provider: String) {
    val clean = query.trim()
    if (clean.isNotEmpty()) {
      searchHistoryDao.upsertQuery(SearchHistoryEntity(query = clean, provider = provider))
    }
  }

  suspend fun deleteSearchHistoryItem(query: String, provider: String) {
    searchHistoryDao.deleteQuery(query, provider)
  }

  suspend fun clearSearchHistory() {
    searchHistoryDao.clearAll()
  }

  suspend fun recordPlayback(track: MusicTrack, positionMs: Long = 0L) {
    playbackHistoryDao.recordPlayback(TrackEntity.fromDomain(track), positionMs, trackDao)
  }

  suspend fun clearPlaybackHistory() {
    playbackHistoryDao.clearAll()
  }

  suspend fun saveCustomPreset(preset: EqualizerPreset) {
    equalizerPresetDao.upsertPreset(
      EqualizerPresetEntity(
        id = preset.id,
        name = preset.name.trim(),
        bandLevelsCsv = preset.bandLevelsMb.joinToString(","),
        bassBoostStrength = preset.bassBoostStrength,
        trebleBoostMb = preset.trebleBoostMb,
        balance = preset.balance,
      )
    )
  }

  suspend fun deleteCustomPreset(id: Long) {
    equalizerPresetDao.deletePreset(id)
  }

  suspend fun addExcludedFolder(path: String) {
    if (path.isNotBlank()) {
      excludedFolderDao.addExcludedFolder(ExcludedFolderEntity(path = path.trim()))
      scanLocalLibrary()
    }
  }

  suspend fun removeExcludedFolder(path: String) {
    excludedFolderDao.removeExcludedFolder(path)
    scanLocalLibrary()
  }

  suspend fun buildExportPlaylistsJson(playlists: List<Playlist>): String {
    val sb = StringBuilder()
    sb.append("{\n  \"app\": \"MIND MUSIC\",\n  \"exportedAt\": ${System.currentTimeMillis()},\n  \"playlists\": [\n")
    playlists.forEachIndexed { pIdx, pl ->
      sb.append("    {\n")
      sb.append("      \"name\": ${escapeJson(pl.name)},\n")
      sb.append("      \"description\": ${escapeJson(pl.description)},\n")
      sb.append("      \"tracks\": [\n")
      pl.tracks.forEachIndexed { tIdx, tr ->
        sb.append("        {\"providerId\": ${escapeJson(tr.providerId)}, \"providerContentId\": ${escapeJson(tr.providerContentId)}, \"title\": ${escapeJson(tr.title)}, \"artist\": ${escapeJson(tr.artist)}}")
        if (tIdx < pl.tracks.lastIndex) sb.append(",")
        sb.append("\n")
      }
      sb.append("      ]\n    }")
      if (pIdx < playlists.lastIndex) sb.append(",")
      sb.append("\n")
    }
    sb.append("  ]\n}")
    return sb.toString()
  }

  private fun escapeJson(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""
}
