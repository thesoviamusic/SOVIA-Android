package com.sovia.music.ui.theme

import com.sovia.music.ui.utils.rubberBand
import java.io.ByteArrayOutputStream
import java.io.InputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class R42InputBoundsTest {
    @Test
    fun rubberBandStaysFiniteAndBounded() {
        assertEquals(0f, rubberBand(100f, 0f), 0f)
        assertEquals(0f, rubberBand(Float.NaN, 20f), 0f)
        assertEquals(0f, rubberBand(100f, Float.POSITIVE_INFINITY), 0f)
        assertTrue(rubberBand(Float.MAX_VALUE, 20f) in 0f..20f)
        assertEquals(-rubberBand(10f, 20f), rubberBand(-10f, 20f), 0.0001f)
    }

    @Test
    fun fontCopyMakesProgressAfterZeroLengthRead() {
        val source = object : InputStream() {
            private var index = 0
            override fun read(b: ByteArray, off: Int, len: Int): Int =
                if (index < 2) 0 else -1
            override fun read(): Int = if (index < 2) ++index else -1
        }
        val output = ByteArrayOutputStream()
        source.copyFontTo(output, maxBytes = 2)
        assertArrayEquals(byteArrayOf(1, 2), output.toByteArray())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeFontLimit() {
        byteArrayOf().inputStream().copyFontTo(ByteArrayOutputStream(), maxBytes = -1)
    }
}
