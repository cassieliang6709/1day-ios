package com.cassie.oneday.film

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.cassie.oneday.data.LocalClip
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.model.Caption
import com.cassie.oneday.model.CaptionSticker
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Port of VideoStitcher+Captions.swift's plate/tint tables (Resources/Theme.swift) and Models/DayCard.swift's
// Style.plate. One static bitmap per clip (no per-frame fade-in/out animation — see report simplification).
private data class Plate(val white: Boolean, val opacity: Float, val radius: Float, val padH: Float, val padV: Float)

private fun plateFor(style: String): Plate? = when (style) {
    "band" -> Plate(white = false, opacity = 0.45f, radius = 0.34f, padH = 0.8f, padV = 0.42f)
    "solid" -> Plate(white = false, opacity = 1f, radius = 0.14f, padH = 0.62f, padV = 0.3f)
    "light" -> Plate(white = true, opacity = 0.94f, radius = 0.14f, padH = 0.62f, padV = 0.3f)
    else -> null
}

private fun tintColor(tint: String?): Int = when (tint) {
    "black" -> Color.rgb(0x11, 0x11, 0x11)
    "blue" -> Color.rgb(0x16, 0x77, 0xFF)
    "cyan" -> Color.rgb(0x38, 0xB6, 0xFF)
    "mint" -> Color.rgb(0x4F, 0xD1, 0xA5)
    "butter" -> Color.rgb(0xFF, 0xCE, 0x73)
    "coral" -> Color.rgb(0xFF, 0x6B, 0x4A)
    "rose" -> Color.rgb(0xE8, 0x40, 0x7A)
    "lavender" -> Color.rgb(0xB3, 0xA4, 0xFF)
    "violet" -> Color.rgb(0x7B, 0x5C, 0xFF)
    "blush" -> Color.rgb(0xFF, 0x9D, 0xB3)
    "ink" -> Color.rgb(0x0F, 0x2E, 0x6B)
    else -> Color.WHITE
}

object FilmCaptions {
    fun overlay(canvasW: Int, canvasH: Int, clip: LocalClip, captions: List<Caption>): Bitmap? {
        val showDatePill = clip.cameraStyle != "camcorder"
        if (!showDatePill && captions.isEmpty()) return null

        val bitmap = Bitmap.createBitmap(canvasW, canvasH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (showDatePill) drawDatePill(canvas, canvasW, canvasH, clip.recordedAt)
        for (caption in captions) {
            val text = caption.text.trim()
            if (text.isNotEmpty()) drawCaption(canvas, canvasW, canvasH, text, caption.sticker ?: CaptionSticker())
        }
        return bitmap
    }

    private fun drawDatePill(canvas: Canvas, w: Int, h: Int, recordedAt: Long) {
        val zone = ZoneId.systemDefault()
        val date = Instant.ofEpochMilli(recordedAt).atZone(zone)
        val label = if (Strings.isChinese) {
            date.format(DateTimeFormatter.ofPattern("M月d日", Locale.SIMPLIFIED_CHINESE))
        } else {
            date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US)).uppercase(Locale.US)
        }

        var fontSize = h * 0.036f
        val maxWidth = w * 0.82f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        paint.textSize = fontSize
        val padH = fontSize * 0.95f
        while (paint.measureText(label) + padH * 2 > maxWidth && fontSize > 9f) {
            fontSize *= 0.92f
            paint.textSize = fontSize
        }
        val padV = fontSize * 0.45f
        val metrics = paint.fontMetrics
        val textHeight = metrics.descent - metrics.ascent
        val pillW = paint.measureText(label) + padH * 2
        val pillH = textHeight + padV * 2
        val left = (w - pillW) / 2
        val top = h * 0.075f

        val plate = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((255 * 0.45f).toInt(), 0, 0, 0) }
        canvas.drawRoundRect(RectF(left, top, left + pillW, top + pillH), pillH / 2, pillH / 2, plate)
        canvas.drawText(label, left + padH, top + padV - metrics.ascent, paint)
    }

    private fun drawCaption(canvas: Canvas, w: Int, h: Int, text: String, sticker: CaptionSticker) {
        val plate = plateFor(sticker.style)
        var fontSize = minOf(w, h) * (if (sticker.style == "headline") 0.092f else 0.062f) * sticker.scale.toFloat()
        val maxWidth = w * 0.76f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tintColor(sticker.tint)
            typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
        }
        paint.textSize = fontSize
        val plateWidth = (plate?.padH ?: 0f) * 2 * fontSize
        while (paint.measureText(text) + plateWidth > maxWidth && fontSize > 10f) {
            fontSize *= 0.92f
            paint.textSize = fontSize
        }
        val padH = (plate?.padH ?: 0f) * fontSize
        val padV = (plate?.padV ?: 0f) * fontSize
        val metrics = paint.fontMetrics
        val textHeight = metrics.descent - metrics.ascent
        val textWidth = minOf(paint.measureText(text), maxWidth)
        val boxW = textWidth + padH * 2
        val boxH = textHeight + padV * 2

        val inset = w * 0.03f
        val lower = inset
        val upper = maxOf(lower, w - inset - boxW)
        val x = (w * sticker.x.toFloat() - boxW / 2).coerceIn(lower, upper)
        val yFromTop = h * sticker.y.toFloat()
        val top = h - yFromTop - boxH / 2

        canvas.save()
        if (sticker.angle != 0.0) canvas.rotate(-sticker.angle.toFloat(), x + boxW / 2, top + boxH / 2)
        if (plate != null) {
            val base = if (plate.white) Color.WHITE else Color.rgb(0x11, 0x11, 0x11)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = base; alpha = (255 * plate.opacity).toInt() }
            canvas.drawRoundRect(RectF(x, top, x + boxW, top + boxH), boxH * plate.radius, boxH * plate.radius, fill)
        } else {
            paint.setShadowLayer(maxOf(fontSize * 0.08f, 3f), 0f, fontSize * 0.06f, Color.argb((255 * 0.32f).toInt(), 0, 0, 0))
        }
        canvas.drawText(text, x + padH, top + padV - metrics.ascent, paint)
        canvas.restore()
    }
}
