package com.vexelflow.player.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "playback_sessions")
data class PlaybackSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaTitle: String,
    val folderName: String,
    val mediaType: String,
    val fileDurationMs: Long,
    val activeWatchedMs: Long,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val dateKey: String,
    val year: Int,
    val month: Int,
    val dayOfMonth: Int
)
