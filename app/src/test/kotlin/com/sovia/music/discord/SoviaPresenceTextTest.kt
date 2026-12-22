package com.sovia.music.discord

import org.junit.Assert.*
import org.junit.Test

class SoviaPresenceTextTest {
    @Test fun placeholdersDoNotExpandTrackMetadata() {
        val track=NowPlaying.sample(1000).copy(title="{artist}",artist="Actual artist")
        assertEquals("{artist} / Actual artist",PresenceText.fill("{name} / {artist}",track))
    }
    @Test fun boundsAndSurrogates() {
        val track=NowPlaying.sample(1000)
        assertNull(PresenceText.line("text",track,1))
        val line=PresenceText.line("ab😀cd",track,4)!!
        assertEquals("ab…",line)
    }
    @Test fun progressNeverRunsBackwardOrOverDuration() {
        val track=NowPlaying.sample(1000)
        assertEquals(track.positionMs,track.positionAt(0))
        assertEquals(track.durationMs,track.positionAt(Long.MAX_VALUE))
        assertEquals(0L,track.copy(positionMs=-1,isPlaying=false).positionAt(0))
    }
}
