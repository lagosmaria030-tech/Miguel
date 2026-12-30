package com.vexelflow.player.data

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.vexelflow.player.model.MediaFolder
import com.vexelflow.player.model.MediaItemLocal
import com.vexelflow.player.model.MediaType
import com.vexelflow.player.model.StorageLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object MediaScanner {

    suspend fun scanFolders(context: Context, type: MediaType): List<MediaFolder> =
        withContext(Dispatchers.IO) {
            val items = when (type) {
                MediaType.VIDEO -> queryVideos(context)
                MediaType.AUDIO -> queryAudios(context)
            }
            items.groupBy { it.folderKey }
                .map { (key, list) ->
                    val first = list.firstOrNull()
                    MediaFolder(
                        key = key,
                        name = first?.folderName ?: "Carpeta",
                        storageLocation = first?.storageLocation ?: StorageLocation.INTERNAL,
                        items = list.sortedBy { it.name.lowercase() }
                    )
                }
                .sortedBy { it.name.lowercase() }
        }

    private fun queryVideos(context: Context): List<MediaItemLocal> {
        val result = mutableListOf<MediaItemLocal>()
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.DATE_MODIFIED)
            @Suppress("DEPRECATION")
            add(MediaStore.Video.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.BUCKET_ID)
                add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                add(MediaStore.MediaColumns.VOLUME_NAME)
            }
        }.toTypedArray()

        val sortOrder = "${MediaStore.Video.Media.DATE_MODIFIED} DESC"

        context.contentResolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = cursor.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
            val durCol = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
            val sizeCol = cursor.getColumnIndex(MediaStore.Video.Media.SIZE)
            val dateCol = cursor.getColumnIndex(MediaStore.Video.Media.DATE_MODIFIED)
            @Suppress("DEPRECATION")
            val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
            val bucketIdCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_ID)
            } else -1
            val bucketNameCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            } else -1
            val volumeCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.MediaColumns.VOLUME_NAME)
            } else -1

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "Video" else "Video"
                val duration = if (durCol >= 0) cursor.getLong(durCol).coerceAtLeast(0L) else 0L
                val size = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                val dateMod = if (dateCol >= 0) cursor.getLong(dateCol).coerceAtLeast(0L) else 0L
                val dataPath = if (dataCol >= 0) cursor.getString(dataCol) else null
                val volumeName = if (volumeCol >= 0) cursor.getString(volumeCol) else null
                val storage = detectStorageLocation(volumeName, dataPath)
                val parentFile = dataPath?.let { File(it).parentFile }

                val folderName = when {
                    bucketNameCol >= 0 -> cursor.getString(bucketNameCol)
                        ?: parentFile?.name ?: "Almacenamiento"
                    else -> parentFile?.name ?: "Almacenamiento"
                }
                val folderKey = when {
                    parentFile != null -> parentFile.absolutePath
                    bucketIdCol >= 0 -> "${storage.name}:${cursor.getString(bucketIdCol) ?: folderName}"
                    else -> "${storage.name}:$folderName"
                }

                val ext = name.substringAfterLast('.', "").uppercase()
                val uri = ContentUris.withAppendedId(collection, id)

                result.add(
                    MediaItemLocal(
                        id = id,
                        name = name,
                        uri = uri,
                        durationMs = duration,
                        sizeBytes = size,
                        folderKey = folderKey,
                        folderName = folderName,
                        extension = ext,
                        storageLocation = storage,
                        dateModifiedSec = dateMod
                    )
                )
            }
        }
        return result
    }

    private fun queryAudios(context: Context): List<MediaItemLocal> {
        val result = mutableListOf<MediaItemLocal>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            add(MediaStore.Audio.Media.ARTIST)
            @Suppress("DEPRECATION")
            add(MediaStore.Audio.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.BUCKET_ID)
                add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                add(MediaStore.MediaColumns.VOLUME_NAME)
            }
        }.toTypedArray()

        val sortOrder = "${MediaStore.Audio.Media.DATE_MODIFIED} DESC"

        context.contentResolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val durCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
            val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val dateCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
            val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
            @Suppress("DEPRECATION")
            val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val bucketIdCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_ID)
            } else -1
            val bucketNameCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            } else -1
            val volumeCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.MediaColumns.VOLUME_NAME)
            } else -1

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "Audio" else "Audio"
                val duration = if (durCol >= 0) cursor.getLong(durCol).coerceAtLeast(0L) else 0L
                val size = if (sizeCol >= 0) cursor.getLong(sizeCol).coerceAtLeast(0L) else 0L
                val dateMod = if (dateCol >= 0) cursor.getLong(dateCol).coerceAtLeast(0L) else 0L
                val rawArtist = if (artistCol >= 0) cursor.getString(artistCol) else null
                val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") null else rawArtist
                val dataPath = if (dataCol >= 0) cursor.getString(dataCol) else null
                val volumeName = if (volumeCol >= 0) cursor.getString(volumeCol) else null
                val storage = detectStorageLocation(volumeName, dataPath)
                val parentFile = dataPath?.let { File(it).parentFile }

                val folderName = when {
                    bucketNameCol >= 0 -> cursor.getString(bucketNameCol)
                        ?: parentFile?.name ?: "Almacenamiento"
                    else -> parentFile?.name ?: "Almacenamiento"
                }
                val folderKey = when {
                    parentFile != null -> parentFile.absolutePath
                    bucketIdCol >= 0 -> "${storage.name}:${cursor.getString(bucketIdCol) ?: folderName}"
                    else -> "${storage.name}:$folderName"
                }

                val ext = name.substringAfterLast('.', "").uppercase()
                val uri = ContentUris.withAppendedId(collection, id)

                result.add(
                    MediaItemLocal(
                        id = id,
                        name = name,
                        uri = uri,
                        durationMs = duration,
                        sizeBytes = size,
                        folderKey = folderKey,
                        folderName = folderName,
                        extension = ext,
                        storageLocation = storage,
                        dateModifiedSec = dateMod,
                        artist = artist
                    )
                )
            }
        }
        return result
    }

    private fun detectStorageLocation(volumeName: String?, dataPath: String?): StorageLocation {
        if (!volumeName.isNullOrBlank()) {
            return if (volumeName.equals("external_primary", ignoreCase = true)) {
                StorageLocation.INTERNAL
            } else {
                StorageLocation.SD_CARD
            }
        }
        if (!dataPath.isNullOrBlank()) {
            if (dataPath.startsWith("/storage/emulated/", ignoreCase = true) ||
                dataPath.startsWith("/sdcard/", ignoreCase = true)
            ) {
                return StorageLocation.INTERNAL
            }
            if (dataPath.startsWith("/storage/", ignoreCase = true)) {
                return StorageLocation.SD_CARD
            }
        }
        return StorageLocation.INTERNAL
    }
}
