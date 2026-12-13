package com.mochyy.mochymusic.sovia.ads

import org.junit.Assert.*
import org.junit.Test

class AdLabStateTest {
    private fun ready() = (1..4).fold(AdLabState()) { state, _ -> state.songCompleted() }
    @Test fun frequencyAndSingleActivePlacement() {
        var state = AdLabState()
        repeat(3) { state = state.songCompleted() }
        assertFalse(state.ready)
        assertEquals(state, state.show(AdPlacement.HOME, AdCategory.MUSIC))
        state = state.songCompleted()
        assertTrue(state.ready)
        state = state.show(AdPlacement.HOME, AdCategory.MUSIC)
        assertEquals(1, state.impressions)
        assertEquals(state, state.show(AdPlacement.SEARCH, AdCategory.MUSIC))
        assertEquals(state, state.songCompleted())
        assertEquals(1, state.dismiss().dismissed)
        assertFalse(state.dismiss().ready)
    }
    @Test fun premiumCancelsAndResets() {
        val active = ready().show(AdPlacement.AUDIO, AdCategory.MUSIC)
        val premium = active.setPremium(true)
        assertNull(premium.active)
        assertEquals(0, premium.completed)
        assertEquals(premium, premium.songCompleted())
        assertFalse(premium.setPremium(false).ready)
    }
    @Test fun categoriesFailClosed() {
        for (category in listOf(AdCategory.ADULT, AdCategory.GAMBLING, AdCategory.UNKNOWN, AdCategory.OTHER)) {
            assertEquals(ready(), ready().show(AdPlacement.HOME, category))
        }
        for (category in listOf(AdCategory.MUSIC, AdCategory.CULTURE, AdCategory.EDUCATION)) {
            assertEquals(1, ready().show(AdPlacement.HOME, category).impressions)
        }
    }
    @Test fun allFormatsAndAudioCompletion() {
        assertEquals(14, AdPlacement.entries.size)
        assertEquals(30, AdLabState.AUDIO_SECONDS)
        for (placement in AdPlacement.entries) {
            val active = ready().show(placement, AdCategory.MUSIC)
            assertEquals(placement, active.active)
            if (placement == AdPlacement.AUDIO) {
                assertEquals(1, active.finishAudio().audioCompleted)
                assertNull(active.finishAudio().active)
                assertEquals(active.finishAudio(), active.finishAudio().finishAudio())
            } else assertEquals(active, active.finishAudio())
        }
    }
}
