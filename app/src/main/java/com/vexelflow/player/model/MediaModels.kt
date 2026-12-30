package com.vexelflow.player.model

import android.net.Uri

enum class MediaType {
    VIDEO,
    AUDIO
}

enum class StorageLocation(val label: String) {
    INTERNAL("Interno"),
    SD_CARD("Tarjeta SD")
}

enum class SortOrder(val label: String) {
    NAME("Nombre (A–Z)"),
    DATE("Fecha (Reciente)"),
    SIZE("Peso (Mayor)"),
    DURATION("Duración (Mayor)")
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
    val storageLocation: StorageLocation = StorageLocation.INTERNAL,
    val dateModifiedSec: Long = 0L,
    val artist: String? = null
) {
    fun favoriteKey(type: MediaType): String = "${type.name}:$id"
}

data class MediaFolder(
    val key: String,
    val name: String,
    val storageLocation: StorageLocation = StorageLocation.INTERNAL,
    val items: List<MediaItemLocal>
) {
    val totalSizeBytes: Long get() = items.sumOf { it.sizeBytes }
    val totalDurationMs: Long get() = items.sumOf { it.durationMs }
    val latestModifiedSec: Long get() = items.maxOfOrNull { it.dateModifiedSec } ?: 0L
}
