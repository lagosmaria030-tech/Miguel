package com.vexelflow.player.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "video_segments",
    indices = [Index(value = ["sessionId"])]
)
data class VideoSegmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val segmentIndex: Int,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val watchedMs: Long,
    val pausedAtVideoPosMs: Long
)
