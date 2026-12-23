package com.cassie.oneday.media

import kotlin.math.max
import kotlin.math.min

// Normalized to the camera frame: x/y/width are shares of the frame's width and height, and the
// inset takes the same share of both sides, so it keeps the frame's own aspect ratio.
data class PiPRect(val x: Float, val y: Float, val share: Float)

data class PixelBox(val left: Float, val top: Float, val width: Float, val height: Float)

// Ports ios/AISetlog/Services/Media/PiPInsetLayout.swift so the live inset and the composed clip
// land on the same spot on both platforms.
object PiPInsetLayout {
    const val DEFAULT_SHARE = 0.3f
    const val MIN_SHARE = 0.22f
    const val MAX_SHARE = 0.45f
    private const val MARGIN_SHARE = 0.04f
    private const val BORDER_SHARE = 0.012f
    private const val CORNER_SHARE = 0.035f

    fun defaultRect(aspect: Float = 9f / 16f): PiPRect =
        PiPRect(1 - MARGIN_SHARE - DEFAULT_SHARE, MARGIN_SHARE * aspect, DEFAULT_SHARE)

    fun clamped(rect: PiPRect): PiPRect {
        if (!rect.x.isFinite() || !rect.y.isFinite() || !rect.share.isFinite() || rect.share <= 0f) {
            return defaultRect()
        }
        val share = rect.share.coerceIn(MIN_SHARE, MAX_SHARE)
        return PiPRect(rect.x.coerceIn(0f, 1 - share), rect.y.coerceIn(0f, 1 - share), share)
    }

    // Scales around the inset's centre, then moves it by a drag measured in canvas pixels.
    fun adjusted(start: PiPRect, scale: Float, dx: Float, dy: Float, canvasWidth: Float, canvasHeight: Float): PiPRect {
        val share = if (scale.isFinite() && scale > 0f) min(max(start.share * scale, MIN_SHARE), MAX_SHARE) else start.share
        val centerX = start.x + start.share / 2
        val centerY = start.y + start.share / 2
        val resized = clamped(PiPRect(centerX - share / 2, centerY - share / 2, share))
        if (canvasWidth <= 0f || canvasHeight <= 0f) return clamped(resized)
        return clamped(resized.copy(x = resized.x + dx / canvasWidth, y = resized.y + dy / canvasHeight))
    }

    fun box(rect: PiPRect, width: Float, height: Float): PixelBox {
        val r = clamped(rect)
        return PixelBox(r.x * width, r.y * height, r.share * width, r.share * height)
    }

    fun border(width: Float): Float = width * BORDER_SHARE

    fun cornerRadius(width: Float): Float = width * CORNER_SHARE

    // The video area inside the white frame.
    fun pictureBox(rect: PiPRect, width: Float, height: Float): PixelBox {
        val outer = box(rect, width, height)
        val inset = border(width)
        return PixelBox(outer.left + inset, outer.top + inset, outer.width - 2 * inset, outer.height - 2 * inset)
    }
}
