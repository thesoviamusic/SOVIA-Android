package com.mochyy.mochymusic.sovia.ads

import org.junit.Assert.*
import org.junit.Test

class PlaybackAdPolicyTest {
    @Test fun countsOnlyQualifyingCompletionsAndCaps() {
        val initial = PlaybackAdPolicy()
        assertEquals(initial, initial.playbackFinished(0, 90_000, 0))
        assertEquals(initial, initial.playbackFinished(1, 29_999, 0))
        assertEquals(initial, initial.playbackFinished(1, 90_000, 1))
        val ready = (1..10).fold(initial) { state, _ -> state.playbackFinished(1, 90_000, 0) }
        assertEquals(4, ready.completed)
        assertFalse(ready.eligible(100))
    }
    @Test fun explicitFreeTokenRequiredAndExpiryBlocks() {
        val state = PlaybackAdPolicy(completed = 4)
        assertFalse(state.withToken(null, 200, 100).eligible(100))
        assertFalse(state.withToken("false", 200, 100).eligible(100))
        assertFalse(state.withToken(true, 200, 100).eligible(100))
        assertTrue(state.withToken(false, 200, 100).eligible(100))
        assertFalse(state.withToken(false, 200, 100).eligible(200))
        assertFalse(state.withToken(false, 99, 100).eligible(100))
    }
}
