package com.sovia.music.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class SleepDeadlineTest {
    @Test fun elapsedTimeControlsExpiry() {
        val deadline = SleepDeadline(10_000L, 60_000L)
        assertEquals(60_000L, deadline.remaining(10_000L))
        assertEquals(20_000L, deadline.remaining(50_000L))
        assertEquals(0L, deadline.remaining(71_000L))
    }
    @Test fun earlierClockSampleDoesNotIncreaseDuration() {
        assertEquals(1000L, SleepDeadline(1000L, 1000L).remaining(500L))
    }
    @Test fun pausedDurationCanBeAdjusted() {
        assertEquals(90_000L, adjustedSleepMillis(30_000L, 60L))
        assertEquals(0L, adjustedSleepMillis(30_000L, -60L))
    }
    @Test fun extremeInputsDoNotOverflow() {
        assertEquals(MAX_SLEEP_MILLIS, sleepMillis(Long.MAX_VALUE))
        assertEquals(-MAX_SLEEP_MILLIS, sleepMillis(Long.MIN_VALUE))
        assertEquals(MAX_SLEEP_MILLIS, adjustedSleepMillis(MAX_SLEEP_MILLIS, Long.MAX_VALUE))
        assertEquals(0L, adjustedSleepMillis(MAX_SLEEP_MILLIS, Long.MIN_VALUE))
    }
}
