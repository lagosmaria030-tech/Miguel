package com.vexelflow.player.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "playback_events",
    indices = [
        Index(value = ["sessionId"]),
        Index(value = ["mediaKey"])
    ]
)
data class PlaybackEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val mediaKey: String,
    val eventType: String,
    val timestampMs: Long,
    val videoPosMs: Long,
    val detail: String = ""
)
