package com.example.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class SourceType {
  LOCAL,
  YOUTUBE_EMBEDDED,
  LICENSED_STREAMING,
}

@Serializable
enum class TrackAvailability {
  AVAILABLE,
  REQUIRES_NETWORK,
  EMBED_RESTRICTED,
  REQUIRES_SUBSCRIPTION,
  UNAVAILABLE,
}

@Serializable
data class PlaybackCapabilities(
  val supportsBackgroundAudio: Boolean,
  val supportsOffline: Boolean,
  val supportsEqualizer: Boolean,
  val supportsLiveAudioVisualizer: Boolean,
  val supportsSeek: Boolean = true,
) {
  companion object {
    val Local =
      PlaybackCapabilities(
        supportsBackgroundAudio = true,
        supportsOffline = true,
        supportsEqualizer = true,
        supportsLiveAudioVisualizer = true,
        supportsSeek = true,
      )
    val YouTubeEmbedded =
      PlaybackCapabilities(
        supportsBackgroundAudio = false,
        supportsOffline = false,
        supportsEqualizer = false,
        supportsLiveAudioVisualizer = false,
        supportsSeek = true,
      )
    val LicensedStreaming =
      PlaybackCapabilities(
        supportsBackgroundAudio = true,
        supportsOffline = false,
        supportsEqualizer = false,
        supportsLiveAudioVisualizer = false,
        supportsSeek = true,
      )
  }
}

@Serializable
data class MusicTrack(
  val id: String,
  val providerId: String,
  val providerContentId: String,
  val title: String,
  val artist: String,
  val album: String,
  val artworkUri: String?,
  val durationMs: Long,
  val sourceType: SourceType,
  val localUri: String? = null,
  val availability: TrackAvailability = TrackAvailability.AVAILABLE,
  val capabilities: PlaybackCapabilities =
    when (sourceType) {
      SourceType.LOCAL -> PlaybackCapabilities.Local
      SourceType.YOUTUBE_EMBEDDED -> PlaybackCapabilities.YouTubeEmbedded
      SourceType.LICENSED_STREAMING -> PlaybackCapabilities.LicensedStreaming
    },
  val isFavorite: Boolean = false,
  val isPinnedFavorite: Boolean = false,
  val playCount: Int = 0,
  val dateAdded: Long = 0L,
  val folderPath: String = "",
  val mimeType: String = "",
  val bitrateKbps: Int = 0,
  val sizeBytes: Long = 0L,
  val contentKind: String = "Audio",
  val lyrics: String = "",
) {
  val formattedDuration: String
    get() = formatDurationMs(durationMs)
}

data class LyricLine(
  val timestampMs: Long?,
  val text: String,
)

fun parseLrcLyrics(raw: String): List<LyricLine> {
  if (raw.isBlank()) return emptyList()
  val regex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
  val parsed = mutableListOf<LyricLine>()
  raw.lineSequence().forEach { line ->
    val matches = regex.findAll(line).toList()
    if (matches.isEmpty()) {
      val clean = line.trim()
      if (clean.isNotEmpty() && !clean.startsWith("[")) {
        parsed.add(LyricLine(timestampMs = null, text = clean))
      }
    } else {
      val text = line.replace(regex, "").trim()
      if (text.isNotEmpty()) {
        matches.forEach { m ->
          val min = m.groupValues[1].toLongOrNull() ?: 0L
          val sec = m.groupValues[2].toLongOrNull() ?: 0L
          val fracRaw = m.groupValues[3]
          val millis =
            when (fracRaw.length) {
              0 -> 0L
              1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
              2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
              else -> fracRaw.take(3).toLongOrNull() ?: 0L
            }
          parsed.add(LyricLine(timestampMs = min * 60_000L + sec * 1_000L + millis, text = text))
        }
      }
    }
  }
  return if (parsed.any { it.timestampMs != null }) {
    parsed.sortedBy { it.timestampMs ?: Long.MAX_VALUE }
  } else {
    parsed
  }
}

@Serializable
data class Playlist(
  val id: Long = 0L,
  val name: String,
  val description: String = "",
  val tracks: List<MusicTrack> = emptyList(),
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

data class AlbumGroup(
  val name: String,
  val artist: String,
  val artworkUri: String?,
  val tracks: List<MusicTrack>,
  val id: String = "album:${artist.lowercase()}|${name.lowercase()}",
)

data class ArtistGroup(
  val name: String,
  val tracks: List<MusicTrack>,
  val albumCount: Int,
  val id: String = "artist:${name.lowercase()}",
  val artworkUri: String? = null,
)

data class FolderGroup(
  val name: String,
  val path: String,
  val tracks: List<MusicTrack>,
)

data class PlaybackHistoryItem(
  val id: Long,
  val track: MusicTrack,
  val playedAt: Long,
  val playbackPositionMs: Long,
)

data class SearchHistoryItem(
  val id: Long,
  val query: String,
  val provider: String,
  val searchedAt: Long,
)

fun formatDurationMs(durationMs: Long): String {
  if (durationMs <= 0L) return "--:--"
  val totalSeconds = durationMs / 1000L
  val hours = totalSeconds / 3600L
  val minutes = (totalSeconds % 3600L) / 60L
  val seconds = totalSeconds % 60L
  return if (hours > 0L) {
    "%d:%02d:%02d".format(hours, minutes, seconds)
  } else {
    "%02d:%02d".format(minutes, seconds)
  }
}
