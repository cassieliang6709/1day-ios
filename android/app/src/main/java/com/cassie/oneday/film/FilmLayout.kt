package com.cassie.oneday.film

import kotlin.math.max
import kotlin.math.min

// Ports VideoStitcher's sequential framing for the personal vlog (Options.aspect = nil):
// the canvas takes the shape of the majority orientation's first clip, and a clip that would
// lose more than 12.5 % to cropping is fitted whole over a blurred copy of itself instead.
object FilmLayout {
    data class Size(val width: Int, val height: Int) {
        val isLandscape get() = width > height
    }

    sealed interface Framing {
        data object Fill : Framing

        // The whole frame shown at (scaleX, scaleY) of the canvas, centred, over the blurred bed.
        data class Bed(val scaleX: Float, val scaleY: Float) : Framing
    }

    private const val CROP_ALLOWANCE = 0.125f

    fun canvas(upright: List<Size>): Size {
        val usable = upright.filter { it.width > 0 && it.height > 0 }
        if (usable.isEmpty()) return Size(1080, 1440)
        val majorityLandscape = usable.count { it.isLandscape } * 2 > usable.size
        val first = usable.firstOrNull { it.isLandscape == majorityLandscape } ?: usable[0]
        return Size(even(first.width), even(first.height))
    }

    fun framing(clip: Size, canvas: Size): Framing {
        if (clip.width <= 0 || clip.height <= 0) return Framing.Fill
        val sx = canvas.width.toFloat() / clip.width
        val sy = canvas.height.toFloat() / clip.height
        val fill = max(sx, sy)
        val fit = min(sx, sy)
        if (1 - fit / fill <= CROP_ALLOWANCE) return Framing.Fill
        return Framing.Bed(clip.width * fit / canvas.width, clip.height * fit / canvas.height)
    }

    // VideoStitcher's FriendsTogetherCompositor.blurFraction: sigma is 5 % of the canvas's short edge.
    fun bedSigma(canvas: Size): Float = min(canvas.width, canvas.height) * 0.05f

    private fun even(value: Int) = max(value / 2 * 2, 2)
}
