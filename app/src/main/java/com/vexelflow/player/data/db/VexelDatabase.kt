package com.vexelflow.player.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PlaybackSessionEntity::class,
        VideoSegmentEntity::class,
        FavoriteEntity::class,
        PlaybackPositionEntity::class,
        VideoMarkerEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class VexelDatabase : RoomDatabase() {
    abstract fun playbackSessionDao(): PlaybackSessionDao

    companion object {
        @Volatile
        private var INSTANCE: VexelDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `video_segments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sessionId` INTEGER NOT NULL, `segmentIndex` INTEGER NOT NULL, `startedAtMs` INTEGER NOT NULL, `endedAtMs` INTEGER NOT NULL, `watchedMs` INTEGER NOT NULL, `pausedAtVideoPosMs` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_video_segments_sessionId` ON `video_segments` (`sessionId`)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `favorites` (`favKey` TEXT NOT NULL, `mediaId` INTEGER NOT NULL, `mediaType` TEXT NOT NULL, `mediaTitle` TEXT NOT NULL, `addedAtMs` INTEGER NOT NULL, PRIMARY KEY(`favKey`))")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `playback_positions` (`mediaKey` TEXT NOT NULL, `mediaId` INTEGER NOT NULL, `mediaType` TEXT NOT NULL, `positionMs` INTEGER NOT NULL, `durationMs` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`mediaKey`))")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `video_markers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `mediaId` INTEGER NOT NULL, `label` TEXT NOT NULL, `startMs` INTEGER NOT NULL, `endMs` INTEGER NOT NULL, `colorHex` INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_video_markers_mediaId` ON `video_markers` (`mediaId`)")
            }
        }

        fun getInstance(context: Context): VexelDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VexelDatabase::class.java,
                    "vexel_flow_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
