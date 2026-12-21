package com.sovia.music.playback.audio

import org.junit.Assert.*
import org.junit.Test

class PlaybackClockMathTest {
    @Test fun duplicateTimestampDoesNotRewindClock() {
        val gate = BufferTimestampGate()
        assertTrue(gate.accept(Long.MIN_VALUE))
        assertFalse(gate.accept(Long.MIN_VALUE))
        assertTrue(gate.accept(1000L))
        gate.reset()
        assertTrue(gate.accept(1000L))
    }
    @Test fun gainCombinationIsBounded() {
        assertEquals(0.25f, PlaybackGain.combine(0.5f, 0.5f, 1f), 0f)
        assertEquals(0f, PlaybackGain.combine(Float.NaN, 1f, 1f), 0f)
        assertEquals(1f, PlaybackGain.combine(2f, 2f, 1f), 0f)
        assertEquals(0f, PlaybackGain.combine(1f, -1f, 1f), 0f)
    }
}
