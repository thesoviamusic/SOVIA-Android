package com.sovia.music

import com.sovia.music.ui.player.styles.formatSetting
import org.junit.Assert.assertEquals
import org.junit.Test

class R50ModuleValueBoundsTest {
    @Test
    fun nonFiniteSettingValuesDoNotCrashFormatting() {
        assertEquals("0", formatSetting(Float.NaN))
        assertEquals("0", formatSetting(Float.POSITIVE_INFINITY))
        assertEquals("0", formatSetting(Float.NEGATIVE_INFINITY))
    }

    @Test
    fun normalSettingFormattingRetainsPrecision() {
        assertEquals("1.25", formatSetting(1.25f))
        assertEquals("2", formatSetting(2f))
        assertEquals("-1.25", formatSetting(-1.25f))
    }

    @Test
    fun largeFiniteSettingDoesNotSaturateToIntegerLimit() {
        assertEquals(1e20f.toString(), formatSetting(1e20f))
    }
}
