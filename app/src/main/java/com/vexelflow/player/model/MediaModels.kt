package com.vexelflow.player.model

import android.net.Uri

enum class MediaType {
    VIDEO,
    AUDIO
}

data class MediaItemLocal(
    val id: Long,
    val name: String,
    val uri: Uri,
    val durationMs: Long,
    val sizeBytes: Long,
    val folderKey: String,
    val folderName: String,
    val extension: String,
    val artist: String? = null
)

data class MediaFolder(
    val key: String,
    val name: String,
    val items: List<MediaItemLocal>
) {
    val totalSizeBytes: Long get() = items.sumOf { it.sizeBytes }
    val totalDurationMs: Long get() = items.sumOf { it.durationMs }
}
