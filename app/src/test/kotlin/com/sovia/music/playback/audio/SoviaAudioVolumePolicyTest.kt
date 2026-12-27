package com.sovia.music.playback.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class SoviaAudioVolumePolicyTest {
    @Test
    fun muteAlwaysOverridesDucking() {
        assertEquals(0f, SoviaAudioVolumePolicy.calculate(0.8f, muted = true, ducked = true), 0f)
    }

    @Test
    fun transientDuckingUsesTwentyPercentVolume() {
        assertEquals(0.16f, SoviaAudioVolumePolicy.calculate(0.8f, muted = false, ducked = true), 0.0001f)
    }

    @Test
    fun normalPlaybackPreservesTheSelectedVolume() {
        assertEquals(0.73f, SoviaAudioVolumePolicy.calculate(0.73f, muted = false, ducked = false), 0f)
    }
}
