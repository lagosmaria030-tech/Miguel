package com.vexelflow.player.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [PlaybackSessionEntity::class, VideoSegmentEntity::class],
    version = 2,
    exportSchema = false
)
abstract class VexelDatabase : RoomDatabase() {
    abstract fun playbackSessionDao(): PlaybackSessionDao

    companion object {
        @Volatile
        private var INSTANCE: VexelDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `video_segments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sessionId` INTEGER NOT NULL, `segmentIndex` INTEGER NOT NULL, `startedAtMs` INTEGER NOT NULL, `endedAtMs` INTEGER NOT NULL, `watchedMs` INTEGER NOT NULL, `pausedAtVideoPosMs` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_video_segments_sessionId` ON `video_segments` (`sessionId`)"
                )
            }
        }

        fun getInstance(context: Context): VexelDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VexelDatabase::class.java,
                    "vexel_flow_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
