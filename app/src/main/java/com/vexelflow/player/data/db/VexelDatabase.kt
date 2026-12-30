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
        VideoMarkerEntity::class,
        MediaRegistryEntity::class,
        PlaybackEventEntity::class
    ],
    version = 6,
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

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `media_items` (`mediaKey` TEXT NOT NULL, `mediaId` INTEGER NOT NULL, `mediaType` TEXT NOT NULL, `title` TEXT NOT NULL, `folderName` TEXT NOT NULL, `contentUri` TEXT NOT NULL, `fileDurationMs` INTEGER NOT NULL, `totalEffectiveMs` INTEGER NOT NULL, `sessionCount` INTEGER NOT NULL, `lastPositionMs` INTEGER NOT NULL, `isCompleted` INTEGER NOT NULL, `lastPlayedAtMs` INTEGER NOT NULL, PRIMARY KEY(`mediaKey`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `playback_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `sessionId` INTEGER NOT NULL, `mediaKey` TEXT NOT NULL, `eventType` TEXT NOT NULL, `timestampMs` INTEGER NOT NULL, `videoPosMs` INTEGER NOT NULL, `detail` TEXT NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playback_events_sessionId` ON `playback_events` (`sessionId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playback_events_mediaKey` ON `playback_events` (`mediaKey`)")
                db.execSQL("ALTER TABLE `playback_sessions` ADD COLUMN `mediaKey` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `playback_sessions` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'IN_PROGRESS'")
                db.execSQL("ALTER TABLE `playback_sessions` ADD COLUMN `pausedMs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `playback_sessions` ADD COLUMN `playbackOrigin` TEXT NOT NULL DEFAULT 'FOREGROUND'")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playback_sessions_mediaKey` ON `playback_sessions` (`mediaKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playback_sessions_dateKey` ON `playback_sessions` (`dateKey`)")
                db.execSQL("UPDATE `playback_sessions` SET `mediaKey` = `mediaType` || ':' || `mediaTitle` WHERE `mediaKey` = ''")
                db.execSQL("UPDATE `playback_sessions` SET `status` = CASE WHEN `fileDurationMs` > 0 AND `activeWatchedMs` >= (`fileDurationMs` * 80 / 100) THEN 'COMPLETED' ELSE 'IN_PROGRESS' END")
                db.execSQL("UPDATE `playback_sessions` SET `pausedMs` = MAX(0, (`endedAtMs` - `startedAtMs`) - `activeWatchedMs`)")
                db.execSQL("INSERT OR IGNORE INTO `media_items` (`mediaKey`, `mediaId`, `mediaType`, `title`, `folderName`, `contentUri`, `fileDurationMs`, `totalEffectiveMs`, `sessionCount`, `lastPositionMs`, `isCompleted`, `lastPlayedAtMs`) SELECT `mediaKey`, 0, `mediaType`, MAX(`mediaTitle`), MAX(`folderName`), '', MAX(`fileDurationMs`), SUM(`activeWatchedMs`), COUNT(*), 0, MAX(CASE WHEN `status` = 'COMPLETED' THEN 1 ELSE 0 END), MAX(`endedAtMs`) FROM `playback_sessions` GROUP BY `mediaKey`")
            }
        }

        fun getInstance(context: Context): VexelDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VexelDatabase::class.java,
                    "vexel_flow_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
