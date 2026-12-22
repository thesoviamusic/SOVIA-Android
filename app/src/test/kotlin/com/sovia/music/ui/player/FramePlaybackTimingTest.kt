package com.sovia.music.ui.player

import org.junit.Assert.*
import org.junit.Test

class FramePlaybackTimingTest {
    @Test fun oneEstimatePerFrameAndContinuousMotion() {
        val clock = FramePlaybackTiming()
        assertEquals(1000L, clock.sample(100L, 1000L, true, 1f))
        assertEquals(1016L, clock.sample(116L, 1000L, true, 1f))
        assertEquals(1016L, clock.sample(116L, 8000L, false, 1f))
        assertEquals(1032L, clock.sample(132L, 1000L, true, 1f))
    }

    @Test fun seeksAndIdlePeriodsResetPrediction() {
        val clock = FramePlaybackTiming()
        clock.sample(100L, 1000L, true, 1f)
        val seek = clock.sample(116L, 5000L, true, 1f)
        assertEquals(5008L, seek)
        assertEquals(8000L, clock.sample(1000L, 8000L, false, 1f))
        assertEquals(8000L, clock.sample(1016L, 8000L, false, 1f))
        clock.reset()
        assertEquals(0L, clock.positionMs)
    }

    @Test fun playbackRateAndInvalidInputAreHandled() {
        val clock = FramePlaybackTiming()
        clock.sample(100L, -40L, true, 2f)
        assertEquals(32L, clock.sample(116L, 0L, true, 2f))
        clock.reset()
        assertEquals(500L, clock.sample(200L,500L,true,Float.NaN))
        assertEquals(516L, clock.sample(216L,500L,true,Float.NaN))
        assertEquals(Long.MAX_VALUE, FramePlaybackTiming.saturatedAdd(Long.MAX_VALUE,1L))
        assertEquals(Long.MIN_VALUE, FramePlaybackTiming.saturatedAdd(Long.MIN_VALUE,-1L))
    }
}
