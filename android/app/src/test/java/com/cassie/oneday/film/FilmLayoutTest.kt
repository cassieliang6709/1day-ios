package com.cassie.oneday.film

import com.cassie.oneday.film.FilmLayout.Framing
import com.cassie.oneday.film.FilmLayout.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FilmLayoutTest {
    // Fails if the film goes back to a fixed 9:16 canvas: 3:4 camcorder takes would get black bars.
    @Test
    fun canvasTakesTheShapeOfTheClips() {
        assertEquals(Size(1080, 1440), FilmLayout.canvas(listOf(Size(1080, 1440), Size(1080, 1440))))
    }

    @Test
    fun canvasFollowsTheMajorityOrientation() {
        val canvas = FilmLayout.canvas(listOf(Size(1080, 1440), Size(1440, 1080), Size(1440, 1080)))
        assertEquals(Size(1440, 1080), canvas)
    }

    @Test
    fun sameShapeClipFillsTheCanvas() {
        assertEquals(Framing.Fill, FilmLayout.framing(Size(1080, 1440), Size(1080, 1440)))
    }

    // Fails if a sideways take in a portrait film is centre-cropped (losing 58 %) or letterboxed.
    @Test
    fun sidewaysTakeInAPortraitFilmSitsWholeOnABed() {
        val framing = FilmLayout.framing(Size(1440, 1080), Size(1080, 1440))
        assertTrue(framing is Framing.Bed)
        framing as Framing.Bed
        assertEquals(1f, framing.scaleX, 0.001f)
        assertEquals(810f / 1440f, framing.scaleY, 0.001f)
    }

    @Test
    fun smallMismatchIsCroppedNotBedded() {
        assertEquals(Framing.Fill, FilmLayout.framing(Size(1000, 1440), Size(1080, 1440)))
    }
}
