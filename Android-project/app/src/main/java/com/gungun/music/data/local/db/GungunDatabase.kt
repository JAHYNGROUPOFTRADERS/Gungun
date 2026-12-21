package com.gungun.music.data.local.db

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
        ListeningHistoryEntity::class,
        QueueEntryEntity::class,
        ExtensionEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class GungunDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun historyDao(): HistoryDao
    abstract fun queueDao(): QueueDao
    abstract fun extensionDao(): ExtensionDao

    companion object {
        @Volatile
        private var INSTANCE: GungunDatabase? = null

        /**
         * Version 2: adds the `extensions` table and removes legacy online catalog data
         * (old AUDIUS rows) from tracks, favorites, playlists, history and queue.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `extensions` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `version` TEXT NOT NULL,
                        `entryClass` TEXT NOT NULL,
                        `fileName` TEXT NOT NULL,
                        `description` TEXT,
                        `enabled` INTEGER NOT NULL,
                        `installedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("DELETE FROM tracks WHERE sourceType = 'AUDIUS'")
                db.execSQL("DELETE FROM playlist_tracks WHERE trackId NOT IN (SELECT id FROM tracks)")
                db.execSQL("DELETE FROM favorites WHERE trackId NOT IN (SELECT id FROM tracks)")
                db.execSQL("DELETE FROM listening_history WHERE trackId NOT IN (SELECT id FROM tracks)")
                db.execSQL("DELETE FROM queue_entries WHERE trackId NOT IN (SELECT id FROM tracks)")
            }
        }

        fun getInstance(context: Context): GungunDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GungunDatabase::class.java,
                    "gungun_music.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
    }
}
