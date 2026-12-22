package com.sovia.music.ui.player

import org.junit.Assert.*
import org.junit.Test

class SoviaPlayerGeometryTest {
    @Test fun rejectsMalformedDimensionsWithoutOverflow() {
        val unknown = FrameReading(AxisReading.Unknown, AxisReading.Unknown)
        assertEquals(unknown, VideoLetterbox.analyze(IntArray(64), Int.MAX_VALUE, Int.MAX_VALUE))
        assertEquals(unknown, VideoLetterbox.analyze(IntArray(64), -8, 8))
        assertEquals(unknown, VideoLetterbox.analyze(IntArray(64), 100, 100))
    }

    @Test fun rectangularFramesUseCorrectAxis() {
        val width = 80
        val height = 120
        val pixels = IntArray(width * height) { i ->
            if (i / width in 18 until height - 18) 0xff808080.toInt() else 0xff000000.toInt()
        }
        val frame = VideoLetterbox.analyze(pixels, width, height)
        assertEquals(19f / height, (frame.vertical as AxisReading.Inset).inset, 0.00001f)
        assertEquals(0f, (frame.horizontal as AxisReading.Inset).inset, 0.00001f)
    }

    @Test fun invalidSamplesDoNotPoisonZoom() {
        val z = LetterboxStabilizer()
        assertFalse(z.offer(AxisReading.Inset(Float.NaN), 0L))
        assertFalse(z.offer(AxisReading.Inset(0.9f), 100L))
        assertFalse(z.offer(AxisReading.Inset(0.12f), 200L))
        assertFalse(z.offer(AxisReading.Inset(0.12f), 300L))
        assertTrue(z.offer(AxisReading.Inset(0.12f), 400L))
        assertEquals(0.12f, z.inset, 0.00001f)
    }

    @Test fun cardAndControlMovementRespectSharedSpace() {
        val b = PlayerLayoutBounds.calculate(42f,12f,1000f,0.4f,0.3f,0.5f,72f)
        assertEquals(60f,b.freeTravel,0.0001f)
        assertEquals(72f,b.growthLimit(),0.0001f)
        assertEquals(-12f,b.controlLimit(72f),0.0001f)
        assertEquals(-12f,b.controlOffset(80f,72f,true),0.0001f)
        assertEquals(0f,b.cardGrowth(80f,false),0.0001f)
        assertEquals(0f,b.controlOffset(80f,0f,false),0.0001f)
    }

    @Test fun layoutBoundsStayFiniteOnInvalidMeasurement() {
        val b = PlayerLayoutBounds.calculate(Float.NaN,12f,-40f,0.4f,0.3f,0.5f,Float.NaN)
        assertEquals(0f,b.cardGrowth(Float.NaN,true),0.0001f)
        assertEquals(0f,b.controlOffset(Float.POSITIVE_INFINITY,0f,true),0.0001f)
    }
}
