package com.example.data.local

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.example.core.database.TrackEntity
import com.example.domain.model.SourceType
import com.example.domain.model.TrackAvailability
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaStoreScanner(private val context: Context) {

  suspend fun scanDeviceMusic(excludedFolders: Set<String> = emptySet()): List<TrackEntity> =
    withContext(Dispatchers.IO) {
      val results = mutableListOf<TrackEntity>()
      val seenUris = HashSet<String>()
      val resolver: ContentResolver = context.contentResolver

      val collection =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
          MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

      val projectionList =
        mutableListOf(
          MediaStore.Audio.Media._ID,
          MediaStore.Audio.Media.TITLE,
          MediaStore.Audio.Media.ARTIST,
          MediaStore.Audio.Media.ALBUM,
          MediaStore.Audio.Media.ALBUM_ID,
          MediaStore.Audio.Media.DURATION,
          MediaStore.Audio.Media.DATE_ADDED,
          MediaStore.Audio.Media.MIME_TYPE,
          MediaStore.Audio.Media.SIZE,
        )
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        projectionList.add(MediaStore.Audio.Media.RELATIVE_PATH)
      } else {
        @Suppress("DEPRECATION")
        projectionList.add(MediaStore.Audio.Media.DATA)
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        projectionList.add(MediaStore.Audio.Media.BITRATE)
      }

      val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 5000"
      val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

      runCatching {
        resolver.query(collection, projectionList.toTypedArray(), selection, null, sortOrder)?.use { cursor ->
          val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
          val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
          val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
          val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
          val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
          val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
          val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
          val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
          val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
          val pathCol =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
              cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
              @Suppress("DEPRECATION")
              cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            }
          val bitrateCol =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
              cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
            } else {
              -1
            }

          val artworkBaseUri = Uri.parse("content://media/external/audio/albumart")

          while (cursor.moveToNext()) {
            val mediaId = cursor.getLong(idCol)
            val contentUri = ContentUris.withAppendedId(collection, mediaId).toString()
            if (!seenUris.add(contentUri)) continue

            val rawPath = if (pathCol >= 0) cursor.getString(pathCol).orEmpty() else ""
            val folderPath = normalizeFolderPath(rawPath)
            if (excludedFolders.any { excluded -> folderPath.startsWith(excluded, ignoreCase = true) }) {
              continue
            }

            val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown Track"
            val artist =
              cursor.getString(artistCol)
                ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                ?: "Unknown Artist"
            val album =
              cursor.getString(albumCol)
                ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                ?: "Unknown Album"
            val albumId = cursor.getLong(albumIdCol)
            val artworkUri =
              if (albumId > 0L) ContentUris.withAppendedId(artworkBaseUri, albumId).toString() else null
            val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
            val dateAdded = cursor.getLong(dateAddedCol) * 1000L
            val mimeType = cursor.getString(mimeCol).orEmpty()
            val sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L)
            val bitrateKbps =
              if (bitrateCol >= 0) (cursor.getInt(bitrateCol) / 1000).coerceAtLeast(0) else 0

            results.add(
              TrackEntity(
                id = "local:$mediaId",
                providerId = "local",
                providerContentId = mediaId.toString(),
                title = title,
                artist = artist,
                album = album,
                artworkUri = artworkUri,
                durationMs = durationMs,
                sourceType = SourceType.LOCAL.name,
                localUri = contentUri,
                availability = TrackAvailability.AVAILABLE.name,
                dateAdded = dateAdded,
                folderPath = folderPath,
                mimeType = mimeType,
                bitrateKbps = bitrateKbps,
                sizeBytes = sizeBytes,
                contentKind = formatMimeLabel(mimeType),
              )
            )
          }
        }
      }
      results
    }

  /**
   * Scans a user-selected directory via Storage Access Framework (SAF) without requiring
   * broad file-system permissions.
   */
  suspend fun scanSafFolder(treeUri: Uri): List<TrackEntity> =
    withContext(Dispatchers.IO) {
      val tracks = mutableListOf<TrackEntity>()
      val resolver = context.contentResolver
      val treeDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
        ?: return@withContext emptyList()
      val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
      val folderLabel = treeDocId.substringAfterLast(':').ifBlank { "Selected Folder" }

      val projection =
        arrayOf(
          DocumentsContract.Document.COLUMN_DOCUMENT_ID,
          DocumentsContract.Document.COLUMN_DISPLAY_NAME,
          DocumentsContract.Document.COLUMN_MIME_TYPE,
          DocumentsContract.Document.COLUMN_SIZE,
          DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )

      runCatching {
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
          val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
          val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
          val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
          val sizeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
          val modIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

          while (cursor.moveToNext()) {
            val docId = cursor.getString(idIdx)
            val displayName = cursor.getString(nameIdx) ?: "Audio Track"
            val mime = cursor.getString(mimeIdx).orEmpty()
            if (!mime.startsWith("audio/")) continue

            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
            val modified = cursor.getLong(modIdx)

            val meta = extractMetadataSafely(docUri, displayName)
            tracks.add(
              TrackEntity(
                id = "local_saf:${docUri.toString().hashCode()}",
                providerId = "local",
                providerContentId = docUri.toString(),
                title = meta.title,
                artist = meta.artist,
                album = meta.album,
                artworkUri = null,
                durationMs = meta.durationMs,
                sourceType = SourceType.LOCAL.name,
                localUri = docUri.toString(),
                availability = TrackAvailability.AVAILABLE.name,
                dateAdded = modified,
                folderPath = folderLabel,
                mimeType = mime,
                bitrateKbps = meta.bitrateKbps,
                sizeBytes = sizeBytes,
                contentKind = formatMimeLabel(mime),
              )
            )
          }
        }
      }
      tracks
    }

  fun isLocalUriAccessible(uriString: String?): Boolean {
    if (uriString.isNullOrBlank()) return false
    return runCatching {
      val uri = Uri.parse(uriString)
      context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
    }.getOrDefault(false)
  }

  private data class SafAudioMeta(
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val bitrateKbps: Int,
  )

  private fun extractMetadataSafely(uri: Uri, fallbackName: String): SafAudioMeta {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, uri)
      val title =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
          ?.takeIf { it.isNotBlank() }
          ?: fallbackName.substringBeforeLast('.')
      val artist =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
          ?.takeIf { it.isNotBlank() }
          ?: "Unknown Artist"
      val album =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
          ?.takeIf { it.isNotBlank() }
          ?: "SAF Folder"
      val duration =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
          ?.toLongOrNull() ?: 0L
      val bitrate =
        (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
          ?.toIntOrNull() ?: 0) / 1000
      SafAudioMeta(title, artist, album, duration, bitrate)
    } catch (_: Exception) {
      SafAudioMeta(fallbackName.substringBeforeLast('.'), "Unknown Artist", "SAF Folder", 0L, 0)
    } finally {
      runCatching { retriever.release() }
    }
  }

  private fun normalizeFolderPath(raw: String): String {
    if (raw.isBlank()) return "Device Music"
    val trimmed = raw.trimEnd('/')
    return if (trimmed.contains('/') && trimmed.contains('.')) {
      trimmed.substringBeforeLast('/')
    } else {
      trimmed.ifBlank { "Device Music" }
    }
  }

  private fun formatMimeLabel(mime: String): String =
    when {
      mime.contains("flac", ignoreCase = true) -> "FLAC"
      mime.contains("wav", ignoreCase = true) -> "WAV"
      mime.contains("aac", ignoreCase = true) || mime.contains("mp4", ignoreCase = true) -> "AAC/M4A"
      mime.contains("ogg", ignoreCase = true) || mime.contains("opus", ignoreCase = true) -> "OGG/OPUS"
      mime.contains("mpeg", ignoreCase = true) || mime.contains("mp3", ignoreCase = true) -> "MP3"
      else -> "AUDIO"
    }
}
