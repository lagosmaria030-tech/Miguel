package com.vexelflow.player.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "media_items")
data class MediaRegistryEntity(
    @PrimaryKey val mediaKey: String,
    val mediaId: Long,
    val mediaType: String,
    val title: String,
    val folderName: String,
    val contentUri: String,
    val fileDurationMs: Long,
    val totalEffectiveMs: Long,
    val sessionCount: Int,
    val lastPositionMs: Long,
    val isCompleted: Boolean,
    val lastPlayedAtMs: Long
)
