package com.vexelflow.player.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [PlaybackSessionEntity::class],
    version = 1,
    exportSchema = false
)
abstract class VexelDatabase : RoomDatabase() {
    abstract fun playbackSessionDao(): PlaybackSessionDao

    companion object {
        @Volatile
        private var INSTANCE: VexelDatabase? = null

        fun getInstance(context: Context): VexelDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VexelDatabase::class.java,
                    "vexel_flow_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
