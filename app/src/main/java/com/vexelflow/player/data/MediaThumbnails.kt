package com.vexelflow.player.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.vexelflow.player.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections

object MediaThumbnails {
    private val cache = object : LruCache<String, Bitmap>(10 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.byteCount / 1024).coerceAtLeast(1)
    }
    private val missingKeys: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    suspend fun load(context: Context, uri: Uri, type: MediaType, id: Long): Bitmap? {
        val key = "${type.name}:$id"
        cache.get(key)?.let { return it }
        if (key in missingKeys) return null

        return withContext(Dispatchers.IO) {
            cache.get(key)?.let { return@withContext it }
            val bmp = when (type) {
                MediaType.VIDEO -> loadVideoThumb(context, uri)
                MediaType.AUDIO -> loadAudioArt(context, uri)
            }
            if (bmp != null) {
                cache.put(key, bmp)
            } else {
                missingKeys.add(key)
            }
            bmp
        }
    }

    private fun loadVideoThumb(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val loaded = runCatching {
                context.contentResolver.loadThumbnail(uri, Size(320, 180), null)
            }.getOrNull()
            if (loaded != null) return loaded
        }
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(context, uri)
            val raw = mmr.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: mmr.getFrameAtTime(0L)
            raw?.let { downscale(it, 320) }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun loadAudioArt(context: Context, uri: Uri): Bitmap? {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(context, uri)
            val bytes = mmr.embeddedPicture ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 256 || bounds.outHeight / sample > 256) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun downscale(src: Bitmap, maxWidth: Int): Bitmap {
        if (src.width <= maxWidth) return src
        val ratio = maxWidth.toFloat() / src.width.toFloat()
        val newH = (src.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(src, maxWidth, newH, true)
        if (scaled != src) src.recycle()
        return scaled
    }
}

@Composable
fun rememberMediaThumbnail(uri: Uri?, type: MediaType, id: Long): ImageBitmap? {
    val context = LocalContext.current
    var image by remember(type, id) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(uri, type, id) {
        if (uri != null) {
            val bmp = MediaThumbnails.load(context, uri, type, id)
            image = bmp?.asImageBitmap()
        }
    }
    return image
}
