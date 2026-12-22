package com.cassie.oneday.media

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// Mirrors iOS CameraStyle: only "camcorder" is selectable on Android for now (task scope).
enum class CameraStyle(val wire: String) {
    STANDARD("standard"),
    CAMCORDER("camcorder");

    companion object {
        val selectable = listOf(CAMCORDER)
        val default = CAMCORDER
    }
}

// Upright aspect ratio (width / height) for the camcorder frame; null = fill the device's native preview.
fun CameraStyle.aspectRatio(portrait: Boolean): Float? = when (this) {
    CameraStyle.STANDARD -> null
    CameraStyle.CAMCORDER -> if (portrait) 3f / 4f else 4f / 3f
}

// Ports ios/AISetlog/Services/Media/CameraStyle.swift's drawCamcorder: white corner brackets, a REC
// dot top-right, and a stacked date/time burn-in bottom-left.
object CamcorderOverlay {
    private val dayFormat = SimpleDateFormat("MMM d yyyy", Locale.US)
    private val timeFormat = SimpleDateFormat("h:mm a", Locale.US)

    fun draw(canvas: Canvas, width: Float, height: Float, date: Date) {
        if (width < 2f || height < 2f) return
        val minEdge = minOf(width, height)
        val inset = minEdge * 0.06f
        val arm = minEdge * 0.09f
        val lineWidth = maxOf(minEdge * 0.008f, 2f)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 255, 255, 255)
            strokeWidth = lineWidth
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.SQUARE
        }
        val l = inset
        val r = width - inset
        val t = inset
        val b = height - inset
        val corners = listOf(
            Triple(l, t, 1f to 1f),
            Triple(r, t, -1f to 1f),
            Triple(l, b, 1f to -1f),
            Triple(r, b, -1f to -1f),
        )
        for ((x, y, dir) in corners) {
            val (dx, dy) = dir
            canvas.drawLine(x + dx * arm, y, x, y, linePaint)
            canvas.drawLine(x, y, x, y + dy * arm, linePaint)
        }

        val fontSize = minEdge * 0.045f
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = fontSize
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            setShadowLayer(minEdge * 0.006f, 0f, minEdge * 0.003f, Color.argb(153, 0, 0, 0))
        }
        val fm = textPaint.fontMetrics
        val lineHeight = fm.descent - fm.ascent
        val pad = inset + minEdge * 0.035f
        val dot = fontSize * 0.62f

        val rec = "REC"
        val recX = width - pad - textPaint.measureText(rec)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 51, 51) }
        val dotTop = pad + (lineHeight - dot) / 2f
        canvas.drawOval(recX - dot * 1.6f, dotTop, recX - dot * 0.6f, dotTop + dot, dotPaint)
        canvas.drawText(rec, recX, pad - fm.ascent, textPaint)

        val day = dayFormat.format(date).uppercase(Locale.US)
        val time = timeFormat.format(date)
        val bottomTop = height - pad - lineHeight
        canvas.drawText(time, pad, bottomTop - fm.ascent, textPaint)
        canvas.drawText(day, pad, bottomTop - lineHeight * 1.05f - fm.ascent, textPaint)
    }

    // Centred, even-pixel crop matching iOS CameraStyleBaker.centredCrop. Returns null when the
    // frame is already close enough to the target aspect that cropping wouldn't change anything.
    fun centeredCrop(width: Int, height: Int, aspect: Float): IntArray? {
        if (width <= 0 || height <= 0 || aspect <= 0f) return null
        var w = width.toFloat()
        var h = height.toFloat()
        if (w / h > aspect) w = h * aspect else h = w / aspect
        val cw = (w / 2).toInt() * 2
        val ch = (h / 2).toInt() * 2
        if (cw < 2 || ch < 2) return null
        if (abs(cw - width) < 2 && abs(ch - height) < 2) return null
        return intArrayOf((width - cw) / 2, (height - ch) / 2, cw, ch)
    }
}
