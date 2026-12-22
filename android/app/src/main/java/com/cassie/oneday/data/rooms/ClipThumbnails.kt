package com.cassie.oneday.data.rooms

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import java.io.File
import java.io.FileOutputStream

// Compose has no built-in video-frame image loader (Coil's video decoder isn't a dependency
// here), so room cards and clip tiles get a still frame grabbed once with MediaMetadataRetriever
// and cached next to the video; Coil then just loads that jpg like any other image.
object ClipThumbnails {
    fun thumbnailFile(video: File): File = File(video.parentFile, "${video.nameWithoutExtension}_thumb.jpg")

    fun ensure(video: File): File? {
        if (!video.exists()) return null
        val out = thumbnailFile(video)
        if (out.exists() && out.lastModified() >= video.lastModified()) return out
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(video.absolutePath)
            val frame = retriever.frameAtTime ?: return null
            FileOutputStream(out).use { frame.compress(Bitmap.CompressFormat.JPEG, 82, it) }
            out
        } catch (e: Exception) {
            null
        } finally {
            retriever.release()
        }
    }
}
