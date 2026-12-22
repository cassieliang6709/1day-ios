package com.cassie.oneday.film

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import com.cassie.oneday.R
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface

// Ports VideoStitcher+Branding.swift's addWatermark: the mascot and a faint "1Day" in the bottom-left
// corner of every frame. iOS has no end card, so the film ends on the last clip.
object FilmBranding {
    fun watermark(context: Context, width: Int, height: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val fontSize = maxOf(height * 0.016f, 11f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((0.62f * 255).toInt(), 255, 255, 255)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = fontSize
            letterSpacing = 0.04f
        }
        val left = width * 0.045f
        val bottom = height * 0.028f
        val metrics = paint.fontMetrics
        val textHeight = metrics.descent - metrics.ascent
        val textTop = height - bottom - textHeight
        BitmapFactory.decodeResource(context.resources, R.drawable.mascot_cream)?.let { mascot ->
            val glyph = fontSize * 1.7f
            val top = textTop - (glyph - textHeight) / 2
            val mascotPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = (0.82f * 255).toInt() }
            canvas.drawBitmap(mascot, null, RectF(left, top, left + glyph, top + glyph), mascotPaint)
        }
        canvas.drawText("1Day", left + fontSize * 2.1f, textTop - metrics.ascent, paint)
        return bitmap
    }
}
