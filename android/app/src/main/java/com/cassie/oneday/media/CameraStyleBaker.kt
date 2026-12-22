package com.cassie.oneday.media

import android.content.Context
import android.graphics.Canvas
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.effect.CanvasOverlay
import androidx.media3.effect.Crop
import androidx.media3.effect.OverlayEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date
import kotlin.coroutines.resume

// Bakes the DV camcorder frame (corner brackets, REC dot, date/time burn-in) into the clip, the
// Android equivalent of iOS CameraStyleBaker.bake. Upright-crops to the style's aspect ratio first,
// then draws the overlay with a Media3 CanvasOverlay so it survives re-encoding and sharing.
//
// NOTE on the mdta tag: iOS stamps an AVMetadataItem (`com.cassie.oneday.camera-style` = "camcorder")
// into the exported .mov so it can later tell a camcorder-style clip apart from a standard one.
// Media3's Transformer/Muxer.Factory pipeline (checked against media3-transformer 1.7.1's public API)
// has no equivalent entry point for a free-form top-level mdta key — Muxer only takes track/sample
// data and Format metadata, not arbitrary file-level tags. Writing it would need a custom
// Muxer.Factory/Muxer that reopens the finished mp4 with MediaMuxer's addTrack-based API, which
// doesn't expose custom atoms either. Left undone; LocalClip.cameraStyle on Android instead just
// carries "camcorder" in the local JSON manifest (ClipLibrary), which already round-trips the style.
object CameraStyleBaker {
    suspend fun bake(context: Context, input: File, style: CameraStyle, portrait: Boolean): File {
        if (style == CameraStyle.STANDARD) return input
        val aspect = style.aspectRatio(portrait) ?: return input
        val size = videoSize(input) ?: return input
        val crop = CamcorderOverlay.centeredCrop(size.first, size.second, aspect)
        val recordedAt = Date(input.lastModified())
        val output = File(input.parentFile, "styled-${input.nameWithoutExtension}.mp4")

        val effects = buildList<Effect> {
            if (crop != null) {
                val (_, _, cw, ch) = crop
                val halfW = cw.toFloat() / size.first
                val halfH = ch.toFloat() / size.second
                add(Crop(-halfW, halfW, -halfH, halfH))
            }
            add(
                OverlayEffect(
                    listOf(
                        object : CanvasOverlay(true) {
                            override fun onDraw(canvas: Canvas, presentationTimeUs: Long) {
                                CamcorderOverlay.draw(canvas, canvas.width.toFloat(), canvas.height.toFloat(), recordedAt)
                            }
                        },
                    ),
                ),
            )
        }

        val editedItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(input)))
            .setEffects(Effects(emptyList(), effects))
            .build()

        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                lateinit var transformer: Transformer
                transformer = Transformer.Builder(context)
                    .addListener(
                        object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                if (cont.isActive) cont.resume(output)
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exception: ExportException,
                            ) {
                                output.delete()
                                if (cont.isActive) cont.resume(input)
                            }
                        },
                    )
                    .build()
                transformer.start(editedItem, output.absolutePath)
                cont.invokeOnCancellation { transformer.cancel() }
            }
        }
    }

    private fun videoSize(file: File): Pair<Int, Int>? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
            if (w != null && h != null) w to h else null
        } catch (e: Exception) {
            null
        } finally {
            retriever.release()
        }
    }
}
