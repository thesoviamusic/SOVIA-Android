package com.sovia.music.playback.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class PcmSilenceTrackerTest {
    private fun pcm(vararg values: Int): ByteBuffer =
        ByteBuffer.allocate(values.size * 2).order(ByteOrder.nativeOrder()).apply {
            values.forEach { putShort(it.toShort()) }
            flip()
        }

    @Test fun silenceAccumulatesAcrossBuffersAndNotifiesOnce() {
        val tracker = PcmSilenceTracker(3000L, 256)
        var calls = 0
        tracker.scan(pcm(0, 0), 1000, 1) { calls++ }
        assertFalse(tracker.isSilent)
        tracker.scan(pcm(0, 0, 0), 1000, 1) { calls++ }
        assertTrue(tracker.isSilent)
        assertEquals(1, calls)
        tracker.scan(pcm(300, 0, 0, 0), 1000, 1) { calls++ }
        assertEquals(2, calls)
    }

    @Test fun preservesInputPositionAndOrder() {
        val input = pcm(300, 0, 0, 0)
        input.position(2)
        val order = input.order()
        val tracker = PcmSilenceTracker(1000L, 256)
        tracker.scan(input, 1000, 1) {}
        assertEquals(2, input.position())
        assertEquals(order, input.order())
    }

    @Test fun stereoRequiresEveryChannelQuiet() {
        val tracker = PcmSilenceTracker(1000L, 256)
        tracker.scan(pcm(0, -32768), 1000, 2) {}
        assertFalse(tracker.isSilent)
        tracker.scan(pcm(0), 1000, 2) {}
        assertFalse(tracker.isSilent)
        tracker.scan(pcm(0), 1000, 2) {}
        assertTrue(tracker.isSilent)
    }

    @Test fun resetStartsNewSilenceInterval() {
        val tracker = PcmSilenceTracker(2000L, 256)
        tracker.scan(pcm(0, 0), 1000, 1) {}
        tracker.reset()
        tracker.scan(pcm(0), 1000, 1) {}
        assertFalse(tracker.isSilent)
    }
}
