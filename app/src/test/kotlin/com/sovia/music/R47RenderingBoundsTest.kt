package com.sovia.music

import com.sovia.music.modules.security.ModuleSanitizer
import com.sovia.music.ui.component.smoothstep
import com.sovia.music.ui.screens.equalizer.Plot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class R47RenderingBoundsTest {
    @Test
    fun smoothstepHandlesCollapsedRangeAndNonFiniteInput() {
        assertEquals(0f, smoothstep(2f, 2f, 1f), 0f)
        assertEquals(1f, smoothstep(2f, 2f, 2f), 0f)
        assertEquals(0f, smoothstep(0f, 1f, Float.NaN), 0f)
        assertEquals(0.5f, smoothstep(0f, 1f, 0.5f), 0f)
    }

    @Test
    fun collapsedEqualizerPlotHasFiniteCoordinates() {
        val plot = Plot(10f, 10f, 10f, 10f)
        assertTrue(plot.frequencyAt(10f).isFinite())
        assertTrue(plot.gainAt(Float.NaN).isFinite())
    }

    @Test
    fun moduleSegmentDoesNotEndInDotAfterTruncation() {
        val name = ModuleSanitizer.safeSegment("a".repeat(79) + ".b")
        assertTrue(name.length <= 80)
        assertFalse(name.endsWith("."))
    }
}
