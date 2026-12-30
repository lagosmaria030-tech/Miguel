package com.vexelflow.player.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "video_markers",
    indices = [Index(value = ["mediaId"])]
)
data class VideoMarkerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaId: Long,
    val label: String,
    val startMs: Long,
    val endMs: Long,
    val colorHex: Long
)
