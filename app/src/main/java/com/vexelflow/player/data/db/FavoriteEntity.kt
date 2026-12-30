package com.vexelflow.player.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val favKey: String,
    val mediaId: Long,
    val mediaType: String,
    val mediaTitle: String,
    val addedAtMs: Long
)
