package com.vexelflow.player.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "playback_positions")
data class PlaybackPositionEntity(
    @PrimaryKey val mediaKey: String,
    val mediaId: Long,
    val mediaType: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAtMs: Long
)
