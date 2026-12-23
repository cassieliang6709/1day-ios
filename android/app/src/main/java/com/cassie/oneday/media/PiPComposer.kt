package com.cassie.oneday.media

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.OverlaySettings
import androidx.media3.common.VideoCompositorSettings
import androidx.media3.common.util.Size
import androidx.media3.effect.CanvasOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

// Ports ios/AISetlog/Services/Media/PiPComposer.swift: one camera fills the frame, the other sits
// in a white rounded box at the spot the user dragged it to, and the sound comes from the back
// camera whichever one is in the box.
//
// The white frame is drawn in two parts because Media3 composites plain rectangles: the ring goes
// onto the main picture, and the inset paints its own corners white so they read as rounded.
object PiPComposer {
    private const val BOX_INPUT = 0 // DefaultVideoCompositor draws input 0 last, i.e. on top

    suspend fun compose(
        context: Context,
        back: File,
        front: File,
        frontIsMain: Boolean,
        inset: PiPRect,
        aspect: Float,
    ): File? {
        val main = if (frontIsMain) front else back
        val boxed = if (frontIsMain) back else front
        val size = CameraStyleBaker.videoSize(main) ?: return null
        val (uprightW, uprightH) = CameraStyleBaker.uprightSize(size.first, size.second, size.third)
        val crop = CamcorderOverlay.centeredCrop(uprightW, uprightH, aspect)
        val canvasW = crop?.get(2) ?: even(uprightW)
        val canvasH = crop?.get(3) ?: even(uprightH)
        val picture = PiPInsetLayout.pictureBox(inset, canvasW.toFloat(), canvasH.toFloat())
        val boxW = max(2, even(picture.width.roundToInt()))
        val boxH = max(2, even(picture.height.roundToInt()))
        val output = File(back.parentFile, "pip-${back.nameWithoutExtension}.mp4")

        val mainItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(main)))
            .setRemoveAudio(main != back)
            .setEffects(
                Effects(
                    emptyList(),
                    listOf(
                        Presentation.createForWidthAndHeight(canvasW, canvasH, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP),
                        OverlayEffect(listOf(ringOverlay(inset))),
                    ),
                ),
            )
            .build()
        val boxItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(boxed)))
            .setRemoveAudio(boxed != back)
            .setEffects(
                Effects(
                    emptyList(),
                    listOf(
                        Presentation.createForWidthAndHeight(boxW, boxH, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP),
                        OverlayEffect(listOf(cornerOverlay(PiPInsetLayout.cornerRadius(canvasW.toFloat()) - PiPInsetLayout.border(canvasW.toFloat())))),
                    ),
                ),
            )
            .build()

        val placement = StaticOverlaySettings.Builder()
            .setOverlayFrameAnchor(-1f, 1f)
            .setBackgroundFrameAnchor(2f * picture.left / canvasW - 1f, 1f - 2f * picture.top / canvasH)
            .build()
        val fullFrame = StaticOverlaySettings.Builder().build()
        val composition = Composition.Builder(
            EditedMediaItemSequence.Builder(boxItem).build(),
            EditedMediaItemSequence.Builder(mainItem).build(),
        )
            .setVideoCompositorSettings(
                object : VideoCompositorSettings {
                    override fun getOutputSize(inputSizes: List<Size>): Size = Size(canvasW, canvasH)

                    override fun getOverlaySettings(inputId: Int, presentationTimeUs: Long): OverlaySettings =
                        if (inputId == BOX_INPUT) placement else fullFrame
                },
            )
            .build()

        val ok = export(context, composition, output)
        if (!ok) {
            output.delete()
            return null
        }
        back.delete()
        front.delete()
        return output
    }

    private suspend fun export(context: Context, composition: Composition, output: File): Boolean =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                val transformer = Transformer.Builder(context)
                    .addListener(
                        object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                if (cont.isActive) cont.resume(true)
                            }

                            override fun onError(composition: Composition, exportResult: ExportResult, exception: ExportException) {
                                if (cont.isActive) cont.resume(false)
                            }
                        },
                    )
                    .build()
                transformer.start(composition, output.absolutePath)
                cont.invokeOnCancellation { transformer.cancel() }
            }
        }

    private fun ringOverlay(inset: PiPRect) = object : CanvasOverlay(true) {
        override fun onDraw(canvas: Canvas, presentationTimeUs: Long) {
            val w = canvas.width.toFloat()
            val outer = PiPInsetLayout.box(inset, w, canvas.height.toFloat())
            val border = PiPInsetLayout.border(w)
            val radius = PiPInsetLayout.cornerRadius(w)
            val outerRect = RectF(outer.left, outer.top, outer.left + outer.width, outer.top + outer.height)
            val innerRect = RectF(outerRect).apply { inset(border, border) }
            val innerRadius = max(radius - border, 0f)
            val path = Path().apply {
                fillType = Path.FillType.EVEN_ODD
                addRoundRect(outerRect, radius, radius, Path.Direction.CW)
                addRoundRect(innerRect, innerRadius, innerRadius, Path.Direction.CW)
            }
            // No drop shadow, unlike iOS: Media3's overlay pass flattened the soft shadow into a
            // solid black band around the box on the Xiaomi 15.
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
            canvas.drawPath(path, paint)
        }
    }

    private fun cornerOverlay(radius: Float) = object : CanvasOverlay(true) {
        override fun onDraw(canvas: Canvas, presentationTimeUs: Long) {
            val rect = RectF(0f, 0f, canvas.width.toFloat(), canvas.height.toFloat())
            val r = max(radius, 0f)
            val path = Path().apply {
                fillType = Path.FillType.EVEN_ODD
                addRect(rect, Path.Direction.CW)
                addRoundRect(rect, r, r, Path.Direction.CW)
            }
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
        }
    }

    private fun even(value: Int): Int = value / 2 * 2
}
