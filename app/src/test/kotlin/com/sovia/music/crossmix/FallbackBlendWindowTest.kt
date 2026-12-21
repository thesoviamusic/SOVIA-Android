package com.sovia.music.crossmix

import com.sovia.music.constants.CrossmixLength
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FallbackBlendWindowTest {
    @Test fun unlockedDefaultsCannotExceedEightAndHalfSeconds() {
        for (alwaysMix in listOf(false, true)) {
            for (desired in listOf(3500.0, 6000.0, 7500.0, 9600.0, 10000.0, 13715.0, Double.NaN)) {
                val duration = FallbackBlendWindow.durationMs(desired, 1.0, alwaysMix, 200000L)
                assertTrue(duration <= 8500L)
                assertTrue(duration >= if (alwaysMix) 6000L else 3500L)
            }
        }
    }

    @Test fun settingsAndAvailableMediaAreRespected() {
        assertEquals(5100L, FallbackBlendWindow.durationMs(10000.0, 0.6, false, 200000L))
        assertEquals(8100L, FallbackBlendWindow.durationMs(10000.0, 0.6, true, 200000L))
        assertEquals(10000L, FallbackBlendWindow.durationMs(10000.0, 1.5, true, 200000L))
        assertEquals(1200L, FallbackBlendWindow.durationMs(10000.0, 1.0, true, 1200L))
        assertEquals(8500L, FallbackBlendWindow.durationMs(10000.0, 1.0, true, 0L))
    }

    @Test fun actualPlannerFallbackHonorsLengthAndTrackEnd() {
        for (setting in CrossmixLength.entries) {
            for (alwaysMix in listOf(false, true)) {
                for (duration in listOf(1200L, 200000L)) {
                    val plan = CrossmixPlanner.plan(
                        CrossmixTrackInput("out", duration, null, null),
                        CrossmixTrackInput("in", 0L, null, null),
                        CrossmixSettings(length = setting, alwaysMix = alwaysMix),
                    )
                    val limit = maxOf((if (alwaysMix) 6000.0 else 3500.0) * 1.35, 8500.0 * setting.scale)
                    assertTrue(plan.lengthBeats * plan.outBeatMs <= limit + 1e-6)
                    assertTrue(plan.outStartMs >= 0L)
                    assertTrue(plan.outMediaAt(plan.lengthBeats.toFloat()) <= duration + 1e-6)
                }
            }
        }
    }
}
