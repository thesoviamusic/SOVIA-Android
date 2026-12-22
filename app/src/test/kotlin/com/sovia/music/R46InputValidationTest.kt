package com.sovia.music

import com.sovia.music.eq.data.ParametricEQ
import com.sovia.music.eq.data.ParametricEQBand
import com.sovia.music.eq.data.ParametricEQParser
import com.sovia.music.eq.mixer.FxKnob
import com.sovia.music.eq.mixer.KnobScale
import com.sovia.music.lyrics.checkedLyrics
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class R46InputValidationTest {
    @Test
    fun rejectsNonFiniteEqParameters() {
        val eq = ParametricEQ(Double.NaN, listOf(ParametricEQBand(Double.POSITIVE_INFINITY, Double.NaN, Double.NaN)))
        assertEquals(4, ParametricEQParser.validate(eq).size)
    }

    @Test
    fun blankLyricsAreNotSuccessfulResults() {
        assertTrue(Result.success("  ").checkedLyrics().isFailure)
        assertEquals("example", Result.success("example").checkedLyrics().getOrThrow())
    }

    @Test(expected = CancellationException::class)
    fun cancellationDoesNotBecomeLyricsMiss() {
        Result.failure<String>(CancellationException("cancelled")).checkedLyrics()
    }

    @Test
    fun invalidKnobValuesStayWithinBounds() {
        val knob = FxKnob("gain", "Gain", "dB", 0f, 10f, 5f, KnobScale.Linear)
        assertEquals(5f, knob.clamp(Float.NaN), 0f)
        assertEquals(0f, knob.fromFraction(Float.NaN), 0f)
        assertEquals(1f, knob.toFraction(100f), 0f)
    }
}
