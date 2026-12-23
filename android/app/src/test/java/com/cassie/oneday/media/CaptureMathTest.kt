package com.cassie.oneday.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CaptureMathTest {
    // Fails if the baker measures the crop on CameraX's raw landscape frame instead of the upright
    // one: a portrait take (1920x1080 tagged 90°) would be cut to a 0.42-wide strip.
    @Test
    fun portraitTakeCropsToThreeByFourOfTheUprightFrame() {
        val (w, h) = CameraStyleBaker.uprightSize(1920, 1080, 90)
        val crop = CameraStyleBaker.cropFractions(w, h, 3f / 4f)
        requireNotNull(crop)
        assertEquals(1f, crop.first, 0.001f)
        assertEquals(1440f / 1920f, crop.second, 0.001f)
    }

    @Test
    fun sidewaysTakeKeepsItsLandscapeShape() {
        val (w, h) = CameraStyleBaker.uprightSize(1920, 1080, 0)
        assertEquals(1920 to 1080, w to h)
        val crop = requireNotNull(CameraStyleBaker.cropFractions(w, h, 4f / 3f))
        assertEquals(1440f / 1920f, crop.first, 0.001f)
        assertEquals(1f, crop.second, 0.001f)
    }

    @Test
    fun frameAlreadyAtTheAspectIsNotCropped() {
        assertNull(CameraStyleBaker.cropFractions(1080, 1440, 3f / 4f))
    }

    // Fails if a phone without an ultra-wide offers a 0.5x chip it can't reach.
    @Test
    fun zoomPresetsOnlyOfferReachableLenses() {
        assertEquals(listOf(1f, 2f), CameraZoom.presets(1f, 8f))
        assertEquals(listOf(0.5f, 1f, 2f), CameraZoom.presets(0.5f, 10f))
        assertEquals(listOf(1f), CameraZoom.presets(1f, 1f))
    }

    @Test
    fun zoomLabelsDropTheDecimalOnWholeSteps() {
        assertEquals("2x", CameraZoom.label(2.02f))
        assertEquals("0.5x", CameraZoom.label(0.5f))
        assertEquals("1.4x", CameraZoom.label(1.37f))
    }
}
