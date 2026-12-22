package com.sovia.music

import com.sovia.music.discord.GifEncoder
import com.sovia.music.link.remote.RemoteNow
import com.sovia.music.ui.player.studio.PlayerMenuAction
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class R43RobustnessTest {
    @Test
    fun remoteClockClampsInvalidAndOverflowingPositions() {
        val state = RemoteNow(null, true, -10L, 100L, false, emptyList(), 50L)
        assertEquals(0L, state.positionAt(40L))
        assertEquals(100L, state.positionAt(200L))
        assertEquals(Long.MAX_VALUE, state.copy(position = Long.MAX_VALUE - 10L, duration = 0L).positionAt(200L))
        assertEquals(100L, state.copy(playing = false, position = 500L).positionAt(50L))
    }

    @Test
    fun gifFinishIsIdempotent() {
        val encoder = GifEncoder(1, 1, intArrayOf(0x123456))
        encoder.addFrame(byteArrayOf(0), 10)
        val first = encoder.finish()
        assertEquals(0x3B.toByte(), first.last())
        assertArrayEquals(first, encoder.finish())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroSizedGif() {
        GifEncoder(0, 1, intArrayOf(0))
    }

    @Test
    fun duplicateMenuSlotsFallBackToDefaults() {
        assertEquals(PlayerMenuAction.DefaultSlots, PlayerMenuAction.parseSlots("LIKE,LIKE,LIKE,LIKE"))
        assertEquals(PlayerMenuAction.LIKE, PlayerMenuAction.parseSide(" LIKE "))
    }
}
