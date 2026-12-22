package com.cassie.oneday.film

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import java.io.File
import java.io.FileOutputStream

// Simplified stand-in for VideoStitcher+Branding.swift's title card + "1Day" watermark: rather than an
// animated overlay drawn over every frame, this renders one still "1Day" end card appended after the clips.
object FilmBranding {
    fun endCard(context: Context, width: Int, height: Int): File {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.BLACK)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = height * 0.07f
        }
        val metrics = paint.fontMetrics
        canvas.drawText("1Day", width / 2f, height / 2f - (metrics.ascent + metrics.descent) / 2, paint)
        val file = File(context.cacheDir, "oneday_film_brand_end.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file
    }
}
