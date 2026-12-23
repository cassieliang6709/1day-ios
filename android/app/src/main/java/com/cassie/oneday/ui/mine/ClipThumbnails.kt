package com.cassie.oneday.ui.mine

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.blur
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.cassie.oneday.ui.theme.OneDay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

// One decode per (path, mtime): clips never change on disk once recorded, so the key never goes stale.
object ClipThumbnailCache {
    private val cache = object : LruCache<String, Bitmap>(40) {}

    suspend fun get(file: File, targetWidth: Int = 360, targetHeight: Int = 480): Bitmap? {
        val key = "${file.path}:${file.lastModified()}:$targetWidth"
        cache.get(key)?.let { return it }
        val bitmap = withContext(Dispatchers.IO) { decode(file, targetWidth, targetHeight) } ?: return null
        cache.put(key, bitmap)
        return bitmap
    }

    private fun decode(file: File, width: Int, height: Int): Bitmap? {
        if (!file.exists()) return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.path)
            retriever.getScaledFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, width, height)
                ?: retriever.frameAtTime
        } catch (e: Exception) {
            null
        } finally {
            retriever.release()
        }
    }
}

// Synchronous on purpose: callers already run on Dispatchers.IO (pickForMe, FilmMaker's clip load loop).
object ClipDurationCache {
    private val cache = object : LruCache<String, Int>(200) {}

    fun seconds(file: File): Int {
        val key = "${file.path}:${file.lastModified()}"
        cache.get(key)?.let { return it }
        val value = probe(file)
        cache.put(key, value)
        return value
    }

    private fun probe(file: File): Int {
        if (!file.exists()) return 0
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.path)
            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0
            (ms / 1000).toInt()
        } catch (e: Exception) {
            0
        } finally {
            retriever.release()
        }
    }
}

// beds = iOS ClipThumbnail(bedsInsteadOfCrops:): the whole frame fitted over a blurred, dimmed
// copy of itself, so a landscape take in a portrait tile isn't cropped to its middle.
@Composable
fun ClipThumbnail(file: File, modifier: Modifier = Modifier, beds: Boolean = false) {
    val bitmap by produceState<Bitmap?>(null, file.path, file.lastModified()) {
        value = ClipThumbnailCache.get(file)
    }
    val current = bitmap
    if (current != null && beds) {
        androidx.compose.foundation.layout.Box(modifier.fillMaxSize()) {
            val image = current.asImageBitmap()
            Image(image, null, Modifier.fillMaxSize().blur(14.dp), contentScale = ContentScale.Crop)
            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.18f)))
            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
    } else if (current != null) {
        Image(current.asImageBitmap(), null, modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    } else {
        androidx.compose.foundation.layout.Box(modifier.fillMaxSize().background(OneDay.colors.surfaceSoft))
    }
}
