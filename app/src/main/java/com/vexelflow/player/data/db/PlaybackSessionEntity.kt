package com.vexelflow.player.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "playback_sessions",
    indices = [
        Index(value = ["mediaKey"]),
        Index(value = ["dateKey"])
    ]
)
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
    val dayOfMonth: Int,
    @ColumnInfo(defaultValue = "''") val mediaKey: String = "",
    @ColumnInfo(defaultValue = "'IN_PROGRESS'") val status: String = "IN_PROGRESS",
    @ColumnInfo(defaultValue = "0") val pausedMs: Long = 0L,
    @ColumnInfo(defaultValue = "'FOREGROUND'") val playbackOrigin: String = "FOREGROUND"
)
