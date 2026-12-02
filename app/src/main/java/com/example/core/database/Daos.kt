package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
  @Query("SELECT * FROM tracks WHERE sourceType = 'LOCAL' ORDER BY dateAdded DESC")
  fun observeLocalTracks(): Flow<List<TrackEntity>>

  @Query("SELECT * FROM tracks ORDER BY dateAdded DESC")
  fun observeAllTracks(): Flow<List<TrackEntity>>

  @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
  suspend fun getTrackById(id: String): TrackEntity?

  @Query("SELECT * FROM tracks WHERE id IN (:ids)")
  suspend fun getTracksByIds(ids: List<String>): List<TrackEntity>

  @Query(
    "SELECT * FROM tracks WHERE sourceType = 'LOCAL' AND " +
      "(title LIKE '%' || :query || '%' OR artist LIKE '%' || :query || '%' OR album LIKE '%' || :query || '%')"
  )
  suspend fun searchLocalTracks(query: String): List<TrackEntity>

  @Upsert
  suspend fun upsertTracks(tracks: List<TrackEntity>)

  @Upsert
  suspend fun upsertTrack(track: TrackEntity)

  @Query("SELECT id FROM tracks WHERE sourceType = 'LOCAL'")
  suspend fun getAllLocalTrackIds(): List<String>

  @Query("SELECT id FROM tracks WHERE sourceType = 'LOCAL' AND id LIKE 'local:%'")
  suspend fun getMediaStoreTrackIds(): List<String>

  @Query("DELETE FROM tracks WHERE id IN (:ids)")
  suspend fun deleteTracksByIds(ids: List<String>)

  @Query("UPDATE tracks SET title = :title, artist = :artist, album = :album WHERE id = :trackId")
  suspend fun updateTrackMetadata(trackId: String, title: String, artist: String, album: String)

  @Query("UPDATE tracks SET lyrics = :lyrics WHERE id = :trackId")
  suspend fun updateTrackLyrics(trackId: String, lyrics: String)

  @Transaction
  suspend fun syncLocalTracks(scannedTracks: List<TrackEntity>) {
    val existingIds = getMediaStoreTrackIds().toSet()
    val scannedIds = scannedTracks.map { it.id }.toSet()
    val deletedIds = (existingIds - scannedIds).toList()
    if (deletedIds.isNotEmpty()) {
      deletedIds.chunked(500).forEach { chunk -> deleteTracksByIds(chunk) }
    }
    if (scannedTracks.isNotEmpty()) {
      upsertTracks(scannedTracks)
    }
  }
}

@Dao
interface PlaylistDao {
  @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
  fun observePlaylists(): Flow<List<PlaylistEntity>>

  @Transaction
  @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
  fun observePlaylistTracks(playlistId: Long): Flow<List<PlaylistTrackJoined>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPlaylist(playlist: PlaylistEntity): Long

  @Update
  suspend fun updatePlaylist(playlist: PlaylistEntity)

  @Query("UPDATE playlists SET name = :newName, updatedAt = :updatedAt WHERE id = :playlistId")
  suspend fun renamePlaylist(playlistId: Long, newName: String, updatedAt: Long = System.currentTimeMillis())

  @Query("DELETE FROM playlists WHERE id = :playlistId")
  suspend fun deletePlaylist(playlistId: Long)

  @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_tracks WHERE playlistId = :playlistId")
  suspend fun getMaxPosition(playlistId: Long): Int

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertPlaylistTrack(ref: PlaylistTrackEntity)

  @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
  suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)

  @Query("UPDATE playlist_tracks SET position = :position WHERE playlistId = :playlistId AND trackId = :trackId")
  suspend fun updateTrackPosition(playlistId: Long, trackId: String, position: Int)

  @Query("UPDATE playlists SET updatedAt = :updatedAt WHERE id = :playlistId")
  suspend fun touchPlaylist(playlistId: Long, updatedAt: Long = System.currentTimeMillis())

  @Transaction
  suspend fun addTrackToPlaylistSafe(playlistId: Long, track: TrackEntity, trackDao: TrackDao) {
    trackDao.upsertTrack(track)
    val nextPos = getMaxPosition(playlistId) + 1
    insertPlaylistTrack(PlaylistTrackEntity(playlistId = playlistId, trackId = track.id, position = nextPos))
    touchPlaylist(playlistId)
  }

  @Transaction
  suspend fun reorderPlaylistTracks(playlistId: Long, orderedTrackIds: List<String>) {
    orderedTrackIds.forEachIndexed { index, trackId ->
      updateTrackPosition(playlistId, trackId, index)
    }
    touchPlaylist(playlistId)
  }
}

@Dao
interface FavoriteDao {
  @Query(
    "SELECT t.* FROM tracks t INNER JOIN favorites f ON t.id = f.trackId ORDER BY f.isPinned DESC, f.pinnedAt DESC, f.createdAt DESC"
  )
  fun observeFavoriteTracks(): Flow<List<TrackEntity>>

  @Query("SELECT trackId FROM favorites")
  fun observeFavoriteIds(): Flow<List<String>>

  @Query("SELECT trackId FROM favorites WHERE isPinned = 1 ORDER BY pinnedAt DESC")
  fun observePinnedFavoriteIds(): Flow<List<String>>

  @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE trackId = :trackId)")
  suspend fun isFavorite(trackId: String): Boolean

  @Query("SELECT COALESCE((SELECT isPinned FROM favorites WHERE trackId = :trackId), 0)")
  suspend fun isPinned(trackId: String): Boolean

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun addFavorite(entity: FavoriteEntity)

  @Query("UPDATE favorites SET isPinned = :pinned, pinnedAt = :pinnedAt WHERE trackId = :trackId")
  suspend fun setPinned(trackId: String, pinned: Boolean, pinnedAt: Long)

  @Query("DELETE FROM favorites WHERE trackId = :trackId")
  suspend fun removeFavorite(trackId: String)

  @Transaction
  suspend fun toggleFavorite(track: TrackEntity, trackDao: TrackDao): Boolean {
    trackDao.upsertTrack(track)
    return if (isFavorite(track.id)) {
      removeFavorite(track.id)
      false
    } else {
      addFavorite(FavoriteEntity(trackId = track.id))
      true
    }
  }

  @Transaction
  suspend fun togglePinFavorite(track: TrackEntity, trackDao: TrackDao): Boolean {
    trackDao.upsertTrack(track)
    val now = System.currentTimeMillis()
    return if (!isFavorite(track.id)) {
      addFavorite(FavoriteEntity(trackId = track.id, createdAt = now, isPinned = true, pinnedAt = now))
      true
    } else {
      val nextPinned = !isPinned(track.id)
      setPinned(track.id, nextPinned, if (nextPinned) now else 0L)
      nextPinned
    }
  }
}

@Dao
interface SearchHistoryDao {
  @Query("SELECT * FROM search_history ORDER BY searchedAt DESC LIMIT :limit")
  fun observeSearchHistory(limit: Int = 20): Flow<List<SearchHistoryEntity>>

  @Query("SELECT * FROM search_history WHERE provider = :provider ORDER BY searchedAt DESC LIMIT :limit")
  fun observeSearchHistoryByProvider(provider: String, limit: Int = 15): Flow<List<SearchHistoryEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertQuery(entity: SearchHistoryEntity)

  @Query("DELETE FROM search_history WHERE query = :query AND provider = :provider")
  suspend fun deleteQuery(query: String, provider: String)

  @Query("DELETE FROM search_history")
  suspend fun clearAll()
}

data class TrackPlayStats(
  val trackId: String,
  val playCount: Int,
  val lastPlayedAt: Long,
)

@Dao
interface PlaybackHistoryDao {
  @Transaction
  @Query("SELECT * FROM playback_history ORDER BY playedAt DESC LIMIT :limit")
  fun observeRecentHistory(limit: Int = 30): Flow<List<PlaybackHistoryJoined>>

  @Query("SELECT trackId, COUNT(*) AS playCount, MAX(playedAt) AS lastPlayedAt FROM playback_history GROUP BY trackId")
  suspend fun getTrackPlayStats(): List<TrackPlayStats>

  @Query("SELECT trackId, COUNT(*) AS playCount, MAX(playedAt) AS lastPlayedAt FROM playback_history GROUP BY trackId ORDER BY playCount DESC, lastPlayedAt DESC")
  fun observeTrackPlayStats(): Flow<List<TrackPlayStats>>

  @Insert
  suspend fun insertHistory(entry: PlaybackHistoryEntity)

  @Query("DELETE FROM playback_history WHERE id NOT IN (SELECT id FROM playback_history ORDER BY playedAt DESC LIMIT 200)")
  suspend fun trimHistory()

  @Query("DELETE FROM playback_history")
  suspend fun clearAll()

  @Transaction
  suspend fun recordPlayback(track: TrackEntity, positionMs: Long, trackDao: TrackDao) {
    trackDao.upsertTrack(track)
    insertHistory(PlaybackHistoryEntity(trackId = track.id, playbackPositionMs = positionMs))
    trimHistory()
  }
}

@Dao
interface EqualizerPresetDao {
  @Query("SELECT * FROM equalizer_presets ORDER BY name ASC")
  fun observeCustomPresets(): Flow<List<EqualizerPresetEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPreset(preset: EqualizerPresetEntity)

  @Query("DELETE FROM equalizer_presets WHERE id = :id")
  suspend fun deletePreset(id: Long)
}

@Dao
interface ExcludedFolderDao {
  @Query("SELECT * FROM excluded_folders ORDER BY path ASC")
  fun observeExcludedFolders(): Flow<List<ExcludedFolderEntity>>

  @Query("SELECT path FROM excluded_folders")
  suspend fun getExcludedPaths(): List<String>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun addExcludedFolder(folder: ExcludedFolderEntity)

  @Query("DELETE FROM excluded_folders WHERE path = :path")
  suspend fun removeExcludedFolder(path: String)
}

@Dao
interface ArtistDao {
  @Query("SELECT * FROM artists ORDER BY name COLLATE NOCASE ASC")
  fun observeAllArtists(): Flow<List<Artist>>

  @Transaction
  @Query("SELECT * FROM artists ORDER BY name COLLATE NOCASE ASC")
  fun observeArtistsWithAlbumsAndSongs(): Flow<List<ArtistWithAlbumsAndSongs>>

  @Query("SELECT * FROM artists WHERE id = :artistId LIMIT 1")
  suspend fun getArtistById(artistId: String): Artist?

  @Query("SELECT * FROM artists WHERE name LIKE '%' || :query || '%' ORDER BY name COLLATE NOCASE ASC")
  fun searchArtists(query: String): Flow<List<Artist>>

  @Transaction
  @Query("SELECT * FROM artists WHERE name LIKE '%' || :query || '%' ORDER BY name COLLATE NOCASE ASC")
  fun searchArtistsWithAlbumsAndSongs(query: String): Flow<List<ArtistWithAlbumsAndSongs>>

  @Upsert
  suspend fun upsertArtist(artist: Artist)

  @Upsert
  suspend fun upsertArtists(artists: List<Artist>)

  @Query("DELETE FROM artists WHERE id NOT IN (SELECT DISTINCT artistId FROM songs)")
  suspend fun deleteOrphanedArtists()
}

@Dao
interface AlbumDao {
  @Query("SELECT * FROM albums ORDER BY title COLLATE NOCASE ASC")
  fun observeAllAlbums(): Flow<List<Album>>

  @Transaction
  @Query("SELECT * FROM albums ORDER BY title COLLATE NOCASE ASC")
  fun observeAlbumsWithSongs(): Flow<List<AlbumWithSongs>>

  @Query("SELECT * FROM albums WHERE artistId = :artistId ORDER BY title COLLATE NOCASE ASC")
  fun observeAlbumsByArtist(artistId: String): Flow<List<Album>>

  @Query("SELECT * FROM albums WHERE id = :albumId LIMIT 1")
  suspend fun getAlbumById(albumId: String): Album?

  @Query(
    "SELECT * FROM albums WHERE title LIKE '%' || :query || '%' OR artistName LIKE '%' || :query || '%' ORDER BY title COLLATE NOCASE ASC"
  )
  fun searchAlbums(query: String): Flow<List<Album>>

  @Transaction
  @Query(
    "SELECT * FROM albums WHERE title LIKE '%' || :query || '%' OR artistName LIKE '%' || :query || '%' ORDER BY title COLLATE NOCASE ASC"
  )
  fun searchAlbumsWithSongs(query: String): Flow<List<AlbumWithSongs>>

  @Upsert
  suspend fun upsertAlbum(album: Album)

  @Upsert
  suspend fun upsertAlbums(albums: List<Album>)

  @Query("DELETE FROM albums WHERE id NOT IN (SELECT DISTINCT albumId FROM songs)")
  suspend fun deleteOrphanedAlbums()
}

@Dao
interface SongDao {
  @Query("SELECT * FROM songs ORDER BY dateAdded DESC")
  fun observeAllSongs(): Flow<List<Song>>

  @Transaction
  @Query("SELECT * FROM songs ORDER BY dateAdded DESC")
  fun observeSongsWithDetails(): Flow<List<SongWithDetails>>

  @Query("SELECT * FROM songs WHERE albumId = :albumId ORDER BY trackNumber ASC, title COLLATE NOCASE ASC")
  fun observeSongsByAlbum(albumId: String): Flow<List<Song>>

  @Query("SELECT * FROM songs WHERE artistId = :artistId ORDER BY albumTitle COLLATE NOCASE ASC, title COLLATE NOCASE ASC")
  fun observeSongsByArtist(artistId: String): Flow<List<Song>>

  @Query(
    "SELECT * FROM songs WHERE title LIKE '%' || :query || '%' OR artistName LIKE '%' || :query || '%' OR albumTitle LIKE '%' || :query || '%' ORDER BY title COLLATE NOCASE ASC"
  )
  fun searchSongs(query: String): Flow<List<Song>>

  @Query("SELECT * FROM songs WHERE id = :id LIMIT 1")
  suspend fun getSongById(id: String): Song?

  @Query("SELECT id FROM songs")
  suspend fun getAllSongIds(): List<String>

  @Query("SELECT id FROM songs WHERE id LIKE 'local:%'")
  suspend fun getMediaStoreSongIds(): List<String>

  @Upsert
  suspend fun upsertSong(song: Song)

  @Upsert
  suspend fun upsertSongs(songs: List<Song>)

  @Query("DELETE FROM songs WHERE id IN (:ids)")
  suspend fun deleteSongsByIds(ids: List<String>)

  @Query("UPDATE songs SET lyrics = :lyrics WHERE id = :songId")
  suspend fun updateSongLyrics(songId: String, lyrics: String)

  @Transaction
  suspend fun updateSongMetadata(
    songId: String,
    newTitle: String,
    newArtist: String,
    newAlbum: String,
    artistDao: ArtistDao,
    albumDao: AlbumDao,
    trackDao: TrackDao,
  ) {
    val cleanTitle = newTitle.trim().ifBlank { "Unknown Track" }
    val cleanArtist = newArtist.trim().ifBlank { "Unknown Artist" }
    val cleanAlbum = newAlbum.trim().ifBlank { "Unknown Album" }

    trackDao.updateTrackMetadata(songId, cleanTitle, cleanArtist, cleanAlbum)

    val existingSong = getSongById(songId) ?: return
    val targetArtistId = Artist.stableId(cleanArtist)
    val targetAlbumId = Album.stableId(cleanAlbum, cleanArtist)
    val now = System.currentTimeMillis()

    val existingArtist = artistDao.getArtistById(targetArtistId)
    artistDao.upsertArtist(
      existingArtist?.copy(name = cleanArtist, updatedAt = now)
        ?: Artist(
          id = targetArtistId,
          name = cleanArtist,
          artworkUri = existingSong.artworkUri,
          albumCount = 1,
          songCount = 1,
          updatedAt = now,
        )
    )

    val existingAlbum = albumDao.getAlbumById(targetAlbumId)
    albumDao.upsertAlbum(
      existingAlbum?.copy(title = cleanAlbum, artistId = targetArtistId, artistName = cleanArtist, updatedAt = now)
        ?: Album(
          id = targetAlbumId,
          title = cleanAlbum,
          artistId = targetArtistId,
          artistName = cleanArtist,
          artworkUri = existingSong.artworkUri,
          songCount = 1,
          updatedAt = now,
        )
    )

    upsertSong(
      existingSong.copy(
        title = cleanTitle,
        artistName = cleanArtist,
        albumTitle = cleanAlbum,
        artistId = targetArtistId,
        albumId = targetAlbumId,
      )
    )

    albumDao.deleteOrphanedAlbums()
    artistDao.deleteOrphanedArtists()
  }

  @Transaction
  suspend fun upsertNormalizedSongs(
    songs: List<Song>,
    artistDao: ArtistDao,
    albumDao: AlbumDao,
    pruneMissing: Boolean = false,
  ) {
    if (pruneMissing) {
      val existingIds = getMediaStoreSongIds().toSet()
      val scannedIds = songs.map { it.id }.toSet()
      val deletedIds = (existingIds - scannedIds).toList()
      if (deletedIds.isNotEmpty()) {
        deletedIds.chunked(500).forEach { deleteSongsByIds(it) }
      }
    }

    if (songs.isNotEmpty()) {
      val now = System.currentTimeMillis()
      val artists =
        songs.groupBy { it.artistId }.map { (artistId, artistSongs) ->
          Artist(
            id = artistId,
            name = artistSongs.first().artistName,
            artworkUri = artistSongs.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri,
            albumCount = artistSongs.map { it.albumId }.distinct().size,
            songCount = artistSongs.size,
            updatedAt = now,
          )
        }
      val albums =
        songs.groupBy { it.albumId }.map { (albumId, albumSongs) ->
          val first = albumSongs.first()
          Album(
            id = albumId,
            title = first.albumTitle,
            artistId = first.artistId,
            artistName = first.artistName,
            artworkUri = albumSongs.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri,
            songCount = albumSongs.size,
            updatedAt = now,
          )
        }

      artistDao.upsertArtists(artists)
      albumDao.upsertAlbums(albums)
      upsertSongs(songs)
    }

    if (pruneMissing) {
      albumDao.deleteOrphanedAlbums()
      artistDao.deleteOrphanedArtists()
    }
  }
}
