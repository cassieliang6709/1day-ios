package com.cassie.oneday.film

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.GaussianBlurWithFrameOverlaid
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.cassie.oneday.OneDayApp
import com.cassie.oneday.data.LocalClip
import com.cassie.oneday.media.CameraStyleBaker
import com.cassie.oneday.model.Caption
import com.cassie.oneday.ui.mine.MoodHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// Stitches the selected "我的" clips into one vlog with Media3 Transformer's Composition API.
// Port of VideoStitcher.swift's sequential layout: the canvas takes the clips' own shape, odd-shaped
// clips sit whole on a blurred bed (FilmLayout), captions and the 1Day watermark ride on top.
// Cuts between clips are still hard: iOS's 0.35 s crossfade needs two overlapping video sequences
// blended by a VideoCompositor, which hasn't been checked on a device yet.
object FilmMaker {
    class StitchFailed(message: String, cause: Throwable? = null) : Exception(message, cause)

    suspend fun build(
        clips: List<LocalClip>, includeCaptions: Boolean = true, includeMusic: Boolean = false,
    ): File = withContext(Dispatchers.Default) {
        if (clips.isEmpty()) throw StitchFailed("no clips")
        val context = OneDayApp.instance
        val library = context.library
        val sizes = withContext(Dispatchers.IO) { clips.map { uprightSize(library.file(it)) } }
        val canvas = FilmLayout.canvas(sizes)
        val watermark = FilmBranding.watermark(context, canvas.width, canvas.height)

        suspend fun export(beds: Boolean): File {
            val videoItems = clips.mapIndexed { i, clip ->
                val framing = if (beds) FilmLayout.framing(sizes[i], canvas) else FilmLayout.Framing.Fill
                buildVideoItem(library.file(clip), clip, canvas, framing, watermark, removeAudio = includeMusic, includeCaptions = includeCaptions)
            }
            val sequences = mutableListOf(EditedMediaItemSequence.Builder(videoItems).build())
            if (includeMusic) runCatching { musicSequence(context) }.getOrNull()?.let { sequences += it }
            val composition = Composition.Builder(sequences).build()
            val outputFile = File(context.cacheDir, "oneday_film_${System.currentTimeMillis()}.mp4")
            runTransformer(context, composition, outputFile.path)
            return outputFile
        }

        val needsBeds = sizes.any { FilmLayout.framing(it, canvas) is FilmLayout.Framing.Bed }
        // The bed is a GPU blur; if a device's GL stack rejects it, a cropped film beats no film.
        if (!needsBeds) export(beds = false) else runCatching { export(beds = true) }.getOrElse { export(beds = false) }
    }

    private fun uprightSize(file: File): FilmLayout.Size {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val r = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val (uw, uh) = CameraStyleBaker.uprightSize(w, h, r)
            FilmLayout.Size(uw, uh)
        } catch (e: RuntimeException) {
            FilmLayout.Size(0, 0)
        } finally {
            retriever.release()
        }
    }

    private fun buildVideoItem(
        file: File,
        clip: LocalClip,
        canvas: FilmLayout.Size,
        framing: FilmLayout.Framing,
        watermark: Bitmap,
        removeAudio: Boolean,
        includeCaptions: Boolean,
    ): EditedMediaItem {
        val (canvasW, canvasH) = canvas.width to canvas.height
        val captions = if (includeCaptions) Caption.fromCloud(clip.captionsJson, clip.overlayText) else emptyList()
        val overlayBitmap = if (includeCaptions) FilmCaptions.overlay(canvasW, canvasH, clip, captions) else null
        val videoEffects: List<Effect> = buildList {
            when (framing) {
                FilmLayout.Framing.Fill ->
                    add(Presentation.createForWidthAndHeight(canvasW, canvasH, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP))
                is FilmLayout.Framing.Bed -> {
                    add(Presentation.createForWidthAndHeight(canvasW, canvasH, Presentation.LAYOUT_STRETCH_TO_FIT))
                    add(GaussianBlurWithFrameOverlaid(FilmLayout.bedSigma(canvas), framing.scaleX, framing.scaleY))
                }
            }
            val overlays = listOfNotNull(overlayBitmap, watermark).map { BitmapOverlay.createStaticBitmapOverlay(it) }
            add(OverlayEffect(overlays.map { it as TextureOverlay }))
        }
        return EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(file)))
            .setRemoveAudio(removeAudio)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()
    }

    private fun musicSequence(context: Context): EditedMediaItemSequence {
        val mood = MoodHolder.store.today()?.mood
        val track = FilmSoundtrack.pick(mood)
        val file = FilmSoundtrack.assetFile(context, track)
        val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(file))).setRemoveVideo(true).build()
        return EditedMediaItemSequence.Builder(listOf(item)).setIsLooping(true).build()
    }

    private suspend fun runTransformer(context: Context, composition: Composition, outputPath: String) =
        withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine<Unit> { cont ->
                val transformer = Transformer.Builder(context)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, result: ExportResult) {
                            if (cont.isActive) cont.resume(Unit)
                        }

                        override fun onError(composition: Composition, result: ExportResult, exception: ExportException) {
                            if (cont.isActive) cont.resumeWithException(StitchFailed(exception.message ?: "export failed", exception))
                        }
                    })
                    .build()
                transformer.start(composition, outputPath)
                cont.invokeOnCancellation { transformer.cancel() }
            }
        }
}
