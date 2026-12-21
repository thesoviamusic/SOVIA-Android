package com.sovia.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerResourceLifecycleTest {
    @Test fun releaseOrder() {
        val calls = mutableListOf<String>()
        PlayerResourceLifecycle.dispose(
            { calls.add("detach") }, { calls.add("stop") }, { calls.add("clear") },
            { calls.add("release") }, { calls.add("forget") }, { _, _ -> error("Unexpected") },
        )
        assertEquals(listOf("detach", "stop", "clear", "release", "forget"), calls)
    }

    @Test fun earlyFailureDoesNotLeakResources() {
        val calls = mutableListOf<String>()
        val failures = mutableListOf<String>()
        PlayerResourceLifecycle.dispose(
            { error("detach") }, { error("stop") }, { calls.add("clear") },
            { calls.add("release") }, { calls.add("forget") }, { stage, _ -> failures.add(stage) },
        )
        assertEquals(listOf("detach", "stop"), failures)
        assertEquals(listOf("clear", "release", "forget"), calls)
    }

    @Test fun releaseFailureStillForgetsResources() {
        var forgotten = false
        PlayerResourceLifecycle.dispose({}, {}, {}, { error("release") }, { forgotten = true }, { _, _ -> error("logger") })
        assertTrue(forgotten)
    }

    @Test fun bufferProfilePreservesExistingValues() {
        val profile = PlaybackBufferProfile.Music
        assertEquals(15000, profile.minimumMs)
        assertEquals(25000, profile.maximumMs)
        assertEquals(1500, profile.startMs)
        assertEquals(3000, profile.rebufferMs)
        assertEquals(6291456, profile.targetBytes)
        assertTrue(profile.prioritizeTime)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidBufferProfileRejected() {
        PlaybackBufferProfile(100, 50, 10, 20, 1000, true)
    }
}
