package com.sovia.music.lyrics

import org.junit.Assert.*
import org.junit.Test

class LyricsTimelineTest {
    @Test fun timelineHandlesLeadAndEnd() {
        val times = listOf(1000L,2000L,2000L,4000L)
        fun index(p: Long) = LyricsTimeline.activeIndex(times.size,p,9000L,300L){times[it]}
        assertEquals(-1,index(700))
        assertEquals(0,index(701))
        assertEquals(2,index(1701))
        assertEquals(4,index(9000))
    }
    @Test fun emptyTimeline() {
        assertEquals(-1,LyricsTimeline.activeIndex(0,0,0,300){ error("not called") })
    }
}
