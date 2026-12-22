package com.sovia.music

import com.music.innertube.utils.parseTime
import com.sovia.music.eq.autoeq.AutoEqFitter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class R48InputBoundsTest {
    @Test
    fun durationParsingRejectsOverflowAndInvalidSeconds() {
        assertEquals(3723, "1:02:03".parseTime())
        assertEquals(5400, "90:00".parseTime())
        assertEquals(225, "3.45".parseTime())
        assertNull("3:60".parseTime())
        assertNull("99999999999999999999:00".parseTime())
        assertNull("999999999:00:00".parseTime())
    }

    @Test
    fun autoEqRejectsMismatchedAndInvalidMeasurementArrays() {
        val frequencies = DoubleArray(8) { 100.0 * (it + 1) }
        val raw = DoubleArray(8)
        val target = DoubleArray(8)
        assertTrue(AutoEqFitter.fit(frequencies, raw.copyOf(7), target, 5, 10000.0).bands.isEmpty())
        frequencies[2] = Double.NaN
        assertTrue(AutoEqFitter.fit(frequencies, raw, target, 5, 10000.0).bands.isEmpty())
    }
}
