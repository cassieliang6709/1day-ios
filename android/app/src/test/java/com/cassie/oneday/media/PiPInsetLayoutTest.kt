package com.cassie.oneday.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// The same rect places the live box and the composed one, so a box that can leave the frame or
// drift while pinching shows up in the saved clip as a cut-off or jumping inset.
class PiPInsetLayoutTest {
    @Test
    fun dragPastTheEdgeStopsAtTheEdge() {
        val start = PiPInsetLayout.defaultRect()
        val moved = PiPInsetLayout.adjusted(start, scale = 1f, dx = 5000f, dy = -5000f, canvasWidth = 900f, canvasHeight = 1200f)
        assertEquals(1f - moved.share, moved.x, 1e-4f)
        assertEquals(0f, moved.y, 1e-4f)
    }

    @Test
    fun pinchKeepsTheCentreAndStaysWithinSizeLimits() {
        val start = PiPRect(0.3f, 0.3f, 0.3f)
        val grown = PiPInsetLayout.adjusted(start, scale = 1.2f, dx = 0f, dy = 0f, canvasWidth = 900f, canvasHeight = 1200f)
        assertEquals(start.x + start.share / 2, grown.x + grown.share / 2, 1e-4f)
        assertEquals(start.y + start.share / 2, grown.y + grown.share / 2, 1e-4f)
        val huge = PiPInsetLayout.adjusted(start, scale = 10f, dx = 0f, dy = 0f, canvasWidth = 900f, canvasHeight = 1200f)
        assertEquals(PiPInsetLayout.MAX_SHARE, huge.share, 1e-4f)
    }

    @Test
    fun pictureSitsInsideTheWhiteFrame() {
        val rect = PiPInsetLayout.defaultRect()
        val outer = PiPInsetLayout.box(rect, 900f, 1200f)
        val picture = PiPInsetLayout.pictureBox(rect, 900f, 1200f)
        val border = PiPInsetLayout.border(900f)
        assertEquals(outer.left + border, picture.left, 1e-3f)
        assertEquals(outer.width - 2 * border, picture.width, 1e-3f)
        assertTrue(picture.left + picture.width <= 900f)
    }
}
