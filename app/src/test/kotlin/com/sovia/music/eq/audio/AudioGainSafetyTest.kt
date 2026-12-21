package com.sovia.music.eq.audio

import org.junit.Assert.*
import org.junit.Test

class AudioGainSafetyTest {
    @Test fun normalizationNeverAmplifiesAndHonorsPeak() {
        val tags = ReplayGainTags()
        tags.update(listOf("REPLAYGAIN_TRACK_GAIN" to "+10 dB", "REPLAYGAIN_TRACK_PEAK" to "2.0"))
        assertEquals(0.5f, tags.linear(ReplayGainParams(), true), 0.001f)
        assertEquals(1f, tags.linear(ReplayGainParams(), false), 0f)
        tags.update(emptyList())
        assertFalse(tags.present)
        assertEquals(1f, tags.linear(ReplayGainParams(), true), 0f)
    }
    @Test fun invalidVolumeCannotProduceNan() {
        assertEquals(0f, VolumeCurve().gain(Float.NaN), 0f)
        assertEquals(0.25f, VolumeCurve(true, 2f, 1f).gain(0.5f), 0.001f)
        assertTrue(VolumeCurve(true, Float.NaN, Float.NaN).gain(0.5f).isFinite())
    }
    @Test fun trackLevelResetsOnInvalidInput() {
        val level = TrackLevel()
        level.set(-6f)
        assertEquals(0.501f, level.linear, 0.002f)
        level.set(10f)
        assertEquals(3f, level.boostDb, 0f)
        assertEquals(1f, level.linear, 0f)
        level.set(Float.NaN)
        assertEquals(0f, level.boostDb, 0f)
    }
}
