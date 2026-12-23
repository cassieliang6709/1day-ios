package com.cassie.oneday.media

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

// Ports ios/AISetlog/Services/Media/CameraZoom.swift. CameraX already reports zoom as the ratio the
// user sees (1x = main wide lens), so the iOS "base" factor is always 1 here.
object CameraZoom {
    private val defaultPresets = listOf(0.5f, 1f, 2f)
    private const val INTERACTIVE_CEILING = 10f
    private const val MATCH_TOLERANCE = 0.01f
    private const val POINTS_PER_DOUBLING = 130f

    fun maxDisplay(max: Float): Float = minOf(max, INTERACTIVE_CEILING)

    fun presets(min: Float, max: Float): List<Float> {
        val top = maxDisplay(max)
        val kept = defaultPresets.filter { it >= min - MATCH_TOLERANCE && it <= top + MATCH_TOLERANCE }
        return kept.ifEmpty { listOf(1f.coerceIn(min, maxOf(min, top))) }
    }

    fun isSame(a: Float, b: Float): Boolean = abs(a - b) < MATCH_TOLERANCE

    fun zoom(draggedBy: Float, from: Float): Float = from * 2f.pow(draggedBy / POINTS_PER_DOUBLING)

    fun label(display: Float): String {
        val rounded = (display * 10).roundToInt() / 10f
        if (abs(rounded - rounded.roundToInt()) < 0.05f) return "${rounded.roundToInt()}x"
        return "%.1fx".format(java.util.Locale.US, rounded)
    }
}
