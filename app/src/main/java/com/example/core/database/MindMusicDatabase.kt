package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    TrackEntity::class,
    PlaylistEntity::class,
    PlaylistTrackEntity::class,
    FavoriteEntity::class,
    SearchHistoryEntity::class,
    PlaybackHistoryEntity::class,
    EqualizerPresetEntity::class,
    ExcludedFolderEntity::class,
    Artist::class,
    Album::class,
    Song::class,
  ],
  version = 4,
  exportSchema = false,
)
abstract class MindMusicDatabase : RoomDatabase() {
  abstract fun trackDao(): TrackDao
  abstract fun playlistDao(): PlaylistDao
  abstract fun favoriteDao(): FavoriteDao
  abstract fun searchHistoryDao(): SearchHistoryDao
  abstract fun playbackHistoryDao(): PlaybackHistoryDao
  abstract fun equalizerPresetDao(): EqualizerPresetDao
  abstract fun excludedFolderDao(): ExcludedFolderDao
  abstract fun artistDao(): ArtistDao
  abstract fun albumDao(): AlbumDao
  abstract fun songDao(): SongDao

  companion object {
    const val DB_NAME = "mind_music.db"

    /**
     * Non-destructive schema migration adding normalized Artist, Album, and Song tables
     * for offline-first library management while preserving existing playlists & history.
     */
    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `artists` (
              `id` TEXT NOT NULL,
              `name` TEXT NOT NULL,
              `artworkUri` TEXT,
              `albumCount` INTEGER NOT NULL,
              `songCount` INTEGER NOT NULL,
              `updatedAt` INTEGER NOT NULL,
              PRIMARY KEY(`id`)
            )
            """.trimIndent()
          )
          db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_artists_name` ON `artists` (`name`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `albums` (
              `id` TEXT NOT NULL,
              `title` TEXT NOT NULL,
              `artistId` TEXT NOT NULL,
              `artistName` TEXT NOT NULL,
              `artworkUri` TEXT,
              `year` INTEGER NOT NULL,
              `songCount` INTEGER NOT NULL,
              `updatedAt` INTEGER NOT NULL,
              PRIMARY KEY(`id`),
              FOREIGN KEY(`artistId`) REFERENCES `artists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_albums_artistId` ON `albums` (`artistId`)")
          db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_albums_title_artistName` ON `albums` (`title`, `artistName`)")

          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `songs` (
              `id` TEXT NOT NULL,
              `title` TEXT NOT NULL,
              `albumId` TEXT NOT NULL,
              `artistId` TEXT NOT NULL,
              `albumTitle` TEXT NOT NULL,
              `artistName` TEXT NOT NULL,
              `trackNumber` INTEGER NOT NULL,
              `durationMs` INTEGER NOT NULL,
              `localUri` TEXT NOT NULL,
              `artworkUri` TEXT,
              `folderPath` TEXT NOT NULL,
              `mimeType` TEXT NOT NULL,
              `bitrateKbps` INTEGER NOT NULL,
              `sizeBytes` INTEGER NOT NULL,
              `dateAdded` INTEGER NOT NULL,
              `contentKind` TEXT NOT NULL,
              PRIMARY KEY(`id`),
              FOREIGN KEY(`albumId`) REFERENCES `albums`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
              FOREIGN KEY(`artistId`) REFERENCES `artists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
          )
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_albumId` ON `songs` (`albumId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_artistId` ON `songs` (`artistId`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_title` ON `songs` (`title`)")
          db.execSQL("CREATE INDEX IF NOT EXISTS `index_songs_dateAdded` ON `songs` (`dateAdded`)")
        }
      }

    val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE `tracks` ADD COLUMN `lyrics` TEXT NOT NULL DEFAULT ''")
          db.execSQL("ALTER TABLE `songs` ADD COLUMN `lyrics` TEXT NOT NULL DEFAULT ''")
        }
      }

    val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE `favorites` ADD COLUMN `isPinned` INTEGER NOT NULL DEFAULT 0")
          db.execSQL("ALTER TABLE `favorites` ADD COLUMN `pinnedAt` INTEGER NOT NULL DEFAULT 0")
        }
      }

    fun build(context: Context): MindMusicDatabase =
      Room.databaseBuilder(context.applicationContext, MindMusicDatabase::class.java, DB_NAME)
        .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
        .build()
  }
}
