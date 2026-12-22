package com.cassie.oneday.film

import android.content.Context
import android.net.Uri
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.effect.BitmapOverlay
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
import com.cassie.oneday.model.Caption
import com.cassie.oneday.ui.mine.MoodHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// Stitches the selected "我的" clips into one vlog with Media3 Transformer's Composition API.
// Port of VideoStitcher.swift, scoped down for this slice: hard cuts only (no crossfade — see report),
// letterbox instead of iOS's blurred-fill for the minority orientation (custom GL effect out of scope here).
object FilmMaker {
    private const val CANVAS_LONG_EDGE = 1920
    private const val CANVAS_SHORT_EDGE = 1080

    class StitchFailed(message: String, cause: Throwable? = null) : Exception(message, cause)

    suspend fun build(
        clips: List<LocalClip>, includeCaptions: Boolean = true, includeMusic: Boolean = true,
    ): File = withContext(Dispatchers.Default) {
        if (clips.isEmpty()) throw StitchFailed("no clips")
        val context = OneDayApp.instance
        val library = context.library

        val (canvasW, canvasH) = canvasSize(clips)
        val videoItems = clips.map { clip ->
            buildVideoItem(library.file(clip), clip, canvasW, canvasH, removeAudio = includeMusic, includeCaptions = includeCaptions)
        }
        val endCardFile = FilmBranding.endCard(context, canvasW, canvasH)
        val endCardItem = EditedMediaItem.Builder(
            MediaItem.Builder().setUri(Uri.fromFile(endCardFile)).setImageDurationMs(1500).build(),
        ).setDurationUs(1_500_000L).setFrameRate(30)
            .setEffects(Effects(emptyList(), listOf<Effect>(Presentation.createForWidthAndHeight(canvasW, canvasH, Presentation.LAYOUT_SCALE_TO_FIT))))
            .build()

        val sequences = mutableListOf(EditedMediaItemSequence.Builder(videoItems + endCardItem).build())
        if (includeMusic) runCatching { musicSequence(context) }.getOrNull()?.let { sequences += it }

        val composition = Composition.Builder(sequences).build()
        val outputFile = File(context.cacheDir, "oneday_film_${System.currentTimeMillis()}.mp4")
        runTransformer(context, composition, outputFile.path)
        outputFile
    }

    private fun canvasSize(clips: List<LocalClip>): Pair<Int, Int> {
        val landscapeCount = clips.count { it.orientation == "landscape" }
        val majorityLandscape = landscapeCount * 2 > clips.size
        return if (majorityLandscape) CANVAS_LONG_EDGE to CANVAS_SHORT_EDGE else CANVAS_SHORT_EDGE to CANVAS_LONG_EDGE
    }

    private fun buildVideoItem(
        file: File, clip: LocalClip, canvasW: Int, canvasH: Int, removeAudio: Boolean, includeCaptions: Boolean,
    ): EditedMediaItem {
        val captions = if (includeCaptions) Caption.fromCloud(clip.captionsJson, clip.overlayText) else emptyList()
        val overlayBitmap = if (includeCaptions) FilmCaptions.overlay(canvasW, canvasH, clip, captions) else null
        val videoEffects: List<Effect> = buildList {
            add(Presentation.createForWidthAndHeight(canvasW, canvasH, Presentation.LAYOUT_SCALE_TO_FIT))
            if (overlayBitmap != null) {
                add(OverlayEffect(listOf<TextureOverlay>(BitmapOverlay.createStaticBitmapOverlay(overlayBitmap))))
            }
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
