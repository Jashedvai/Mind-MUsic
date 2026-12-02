package com.example.core.database

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.domain.model.MusicTrack
import com.example.domain.model.PlaybackCapabilities
import com.example.domain.model.SourceType
import com.example.domain.model.TrackAvailability

@Entity(
  tableName = "tracks",
  indices = [
    Index(value = ["sourceType"]),
    Index(value = ["title"]),
    Index(value = ["dateAdded"]),
  ],
)
data class TrackEntity(
  @PrimaryKey val id: String,
  val providerId: String,
  val providerContentId: String,
  val title: String,
  val artist: String,
  val album: String,
  val artworkUri: String?,
  val durationMs: Long,
  val sourceType: String,
  val localUri: String?,
  val availability: String,
  val dateAdded: Long,
  val folderPath: String = "",
  val mimeType: String = "",
  val bitrateKbps: Int = 0,
  val sizeBytes: Long = 0L,
  val contentKind: String = "Audio",
  val lyrics: String = "",
) {
  fun toDomain(
    isFavorite: Boolean = false,
    isPinnedFavorite: Boolean = false,
    playCount: Int = 0,
  ): MusicTrack {
    val parsedSource =
      runCatching { SourceType.valueOf(sourceType) }.getOrDefault(SourceType.LOCAL)
    val parsedAvailability =
      runCatching { TrackAvailability.valueOf(availability) }
        .getOrDefault(TrackAvailability.AVAILABLE)
    val capabilities =
      when (parsedSource) {
        SourceType.LOCAL -> PlaybackCapabilities.Local
        SourceType.YOUTUBE_EMBEDDED -> PlaybackCapabilities.YouTubeEmbedded
        SourceType.LICENSED_STREAMING -> PlaybackCapabilities.LicensedStreaming
      }
    return MusicTrack(
      id = id,
      providerId = providerId,
      providerContentId = providerContentId,
      title = title,
      artist = artist,
      album = album,
      artworkUri = artworkUri,
      durationMs = durationMs,
      sourceType = parsedSource,
      localUri = localUri,
      availability = parsedAvailability,
      capabilities = capabilities,
      isFavorite = isFavorite,
      isPinnedFavorite = isPinnedFavorite,
      playCount = playCount,
      dateAdded = dateAdded,
      folderPath = folderPath,
      mimeType = mimeType,
      bitrateKbps = bitrateKbps,
      sizeBytes = sizeBytes,
      contentKind = contentKind,
      lyrics = lyrics,
    )
  }

  companion object {
    fun fromDomain(track: MusicTrack): TrackEntity =
      TrackEntity(
        id = track.id,
        providerId = track.providerId,
        providerContentId = track.providerContentId,
        title = track.title,
        artist = track.artist,
        album = track.album,
        artworkUri = track.artworkUri,
        durationMs = track.durationMs,
        sourceType = track.sourceType.name,
        localUri = track.localUri,
        availability = track.availability.name,
        dateAdded = track.dateAdded,
        folderPath = track.folderPath,
        mimeType = track.mimeType,
        bitrateKbps = track.bitrateKbps,
        sizeBytes = track.sizeBytes,
        contentKind = track.contentKind,
        lyrics = track.lyrics,
      )
  }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val description: String = "",
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "playlist_tracks",
  primaryKeys = ["playlistId", "trackId"],
  foreignKeys = [
    ForeignKey(
      entity = PlaylistEntity::class,
      parentColumns = ["id"],
      childColumns = ["playlistId"],
      onDelete = ForeignKey.CASCADE,
    ),
    ForeignKey(
      entity = TrackEntity::class,
      parentColumns = ["id"],
      childColumns = ["trackId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["playlistId"]), Index(value = ["trackId"])],
)
data class PlaylistTrackEntity(
  val playlistId: Long,
  val trackId: String,
  val position: Int,
)

@Entity(
  tableName = "favorites",
  foreignKeys = [
    ForeignKey(
      entity = TrackEntity::class,
      parentColumns = ["id"],
      childColumns = ["trackId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index(value = ["trackId"], unique = true)],
)
data class FavoriteEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val trackId: String,
  val createdAt: Long = System.currentTimeMillis(),
  val isPinned: Boolean = false,
  val pinnedAt: Long = 0L,
)

@Entity(
  tableName = "search_history",
  indices = [Index(value = ["query", "provider"], unique = true)],
)
data class SearchHistoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val query: String,
  val provider: String,
  val searchedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "playback_history",
  foreignKeys = [
    ForeignKey(
      entity = TrackEntity::class,
      parentColumns = ["id"],
      childColumns = ["trackId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index(value = ["trackId"]), Index(value = ["playedAt"])],
)
data class PlaybackHistoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val trackId: String,
  val playedAt: Long = System.currentTimeMillis(),
  val playbackPositionMs: Long = 0L,
)

@Entity(
  tableName = "equalizer_presets",
  indices = [Index(value = ["name"], unique = true)],
)
data class EqualizerPresetEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val bandLevelsCsv: String,
  val bassBoostStrength: Int,
  val trebleBoostMb: Int,
  val balance: Float,
)

@Entity(tableName = "excluded_folders")
data class ExcludedFolderEntity(
  @PrimaryKey val path: String,
  val addedAt: Long = System.currentTimeMillis(),
)

data class PlaylistTrackJoined(
  @Embedded val ref: PlaylistTrackEntity,
  @Relation(parentColumn = "trackId", entityColumn = "id")
  val track: TrackEntity,
)

data class PlaybackHistoryJoined(
  @Embedded val history: PlaybackHistoryEntity,
  @Relation(parentColumn = "trackId", entityColumn = "id")
  val track: TrackEntity,
)

@Entity(
  tableName = "artists",
  indices = [Index(value = ["name"], unique = true)],
)
data class Artist(
  @PrimaryKey val id: String,
  val name: String,
  val artworkUri: String? = null,
  val albumCount: Int = 0,
  val songCount: Int = 0,
  val updatedAt: Long = System.currentTimeMillis(),
) {
  companion object {
    fun stableId(name: String): String =
      "artist:${name.trim().lowercase().ifBlank { "unknown artist" }}"
  }
}

@Entity(
  tableName = "albums",
  foreignKeys = [
    ForeignKey(
      entity = Artist::class,
      parentColumns = ["id"],
      childColumns = ["artistId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [
    Index(value = ["artistId"]),
    Index(value = ["title", "artistName"], unique = true),
  ],
)
data class Album(
  @PrimaryKey val id: String,
  val title: String,
  val artistId: String,
  val artistName: String,
  val artworkUri: String? = null,
  val year: Int = 0,
  val songCount: Int = 0,
  val updatedAt: Long = System.currentTimeMillis(),
) {
  companion object {
    fun stableId(title: String, artistName: String): String =
      "album:${artistName.trim().lowercase().ifBlank { "unknown artist" }}|${title.trim().lowercase().ifBlank { "unknown album" }}"
  }
}

@Entity(
  tableName = "songs",
  foreignKeys = [
    ForeignKey(
      entity = Album::class,
      parentColumns = ["id"],
      childColumns = ["albumId"],
      onDelete = ForeignKey.CASCADE,
    ),
    ForeignKey(
      entity = Artist::class,
      parentColumns = ["id"],
      childColumns = ["artistId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [
    Index(value = ["albumId"]),
    Index(value = ["artistId"]),
    Index(value = ["title"]),
    Index(value = ["dateAdded"]),
  ],
)
data class Song(
  @PrimaryKey val id: String,
  val title: String,
  val albumId: String,
  val artistId: String,
  val albumTitle: String,
  val artistName: String,
  val trackNumber: Int = 0,
  val durationMs: Long,
  val localUri: String,
  val artworkUri: String? = null,
  val folderPath: String = "",
  val mimeType: String = "",
  val bitrateKbps: Int = 0,
  val sizeBytes: Long = 0L,
  val dateAdded: Long = 0L,
  val contentKind: String = "AUDIO",
  val lyrics: String = "",
) {
  fun toDomain(
    isFavorite: Boolean = false,
    isPinnedFavorite: Boolean = false,
    playCount: Int = 0,
  ): MusicTrack =
    MusicTrack(
      id = id,
      providerId = "local",
      providerContentId = id.removePrefix("local:").removePrefix("local_saf:"),
      title = title,
      artist = artistName,
      album = albumTitle,
      artworkUri = artworkUri,
      durationMs = durationMs,
      sourceType = SourceType.LOCAL,
      localUri = localUri,
      availability = TrackAvailability.AVAILABLE,
      capabilities = PlaybackCapabilities.Local,
      isFavorite = isFavorite,
      isPinnedFavorite = isPinnedFavorite,
      playCount = playCount,
      dateAdded = dateAdded,
      folderPath = folderPath,
      mimeType = mimeType,
      bitrateKbps = bitrateKbps,
      sizeBytes = sizeBytes,
      contentKind = contentKind,
      lyrics = lyrics,
    )

  companion object {
    fun fromTrackEntity(track: TrackEntity): Song {
      val cleanArtist = track.artist.ifBlank { "Unknown Artist" }
      val cleanAlbum = track.album.ifBlank { "Unknown Album" }
      val artistId = Artist.stableId(cleanArtist)
      val albumId = Album.stableId(cleanAlbum, cleanArtist)
      return Song(
        id = track.id,
        title = track.title.ifBlank { "Unknown Track" },
        albumId = albumId,
        artistId = artistId,
        albumTitle = cleanAlbum,
        artistName = cleanArtist,
        durationMs = track.durationMs,
        localUri = track.localUri.orEmpty(),
        artworkUri = track.artworkUri,
        folderPath = track.folderPath,
        mimeType = track.mimeType,
        bitrateKbps = track.bitrateKbps,
        sizeBytes = track.sizeBytes,
        dateAdded = track.dateAdded,
        contentKind = track.contentKind,
        lyrics = track.lyrics,
      )
    }
  }
}

data class AlbumWithSongs(
  @Embedded val album: Album,
  @Relation(parentColumn = "id", entityColumn = "albumId")
  val songs: List<Song>,
)

data class ArtistWithAlbumsAndSongs(
  @Embedded val artist: Artist,
  @Relation(parentColumn = "id", entityColumn = "artistId")
  val albums: List<Album>,
  @Relation(parentColumn = "id", entityColumn = "artistId")
  val songs: List<Song>,
)

data class SongWithDetails(
  @Embedded val song: Song,
  @Relation(parentColumn = "albumId", entityColumn = "id")
  val album: Album,
  @Relation(parentColumn = "artistId", entityColumn = "id")
  val artist: Artist,
)
