package com.sovia.music.lyrics

import org.junit.Assert.*
import org.junit.Test

class SongVideoMapTimingTest {
    private fun point(t: Long, shift: Long) = SongVideoMap.Point(t, shift)
    private fun run(from: Long, to: Long, shift: Long, vararg points: SongVideoMap.Point) =
        SongVideoMap.Run(from, to, shift, points.toList())

    @Test fun interpolationAndBoundedExtrapolation() {
        val r = run(0L, 10000L, 1000L, point(0L, 1000L), point(10000L, 1100L))
        assertEquals(1050L, r.deltaAt(5000L))
        assertEquals(900L, r.deltaAt(-10000L))
        assertEquals(700L, r.deltaAt(-90000L))
        assertEquals(1400L, r.deltaAt(90000L))
    }

    @Test fun continuousDriftBridgesGapButEditsRemainDiscrete() {
        val left = run(0L, 10000L, 1000L, point(0L,1000L), point(10000L,1100L))
        val right = run(20000L, 30000L, 1200L, point(20000L,1200L), point(30000L,1300L))
        assertEquals(1150L, SongVideoMap(listOf(left,right)).deltaAt(15000L))
        val cut = SongVideoMap(listOf(run(0L,10000L,1000L),run(20000L,30000L,9000L)))
        assertEquals(1000L,cut.deltaAt(14999L))
        assertEquals(9000L,cut.deltaAt(15000L))
        assertEquals(24000L,cut.videoMsAt(15000L))
    }

    @Test fun lookupDoesNotDependOnCallerMutationAndEmptyMapIsIdentity() {
        val input = mutableListOf(point(10000L,2000L),point(0L,1000L))
        val segment = SongVideoMap.Run(0L,10000L,1500L,input)
        input.clear()
        assertEquals(1500L,segment.deltaAt(5000L))
        val runs = mutableListOf(segment)
        val map = SongVideoMap(runs)
        runs.clear()
        assertEquals(6500L,map.videoMsAt(5000L))
        val empty = SongVideoMap(emptyList())
        assertFalse(empty.isShifted)
        assertEquals(1234L,empty.videoMsAt(1234L))
    }

    @Test fun extremeOffsetsNeverWrapAround() {
        val huge = SongVideoMap(listOf(run(0L,Long.MAX_VALUE,Long.MAX_VALUE)))
        assertEquals(Long.MAX_VALUE,huge.videoMsAt(1L))
        val negative = SongVideoMap(listOf(run(Long.MIN_VALUE,0L,Long.MIN_VALUE)))
        assertTrue(negative.isShifted)
        assertEquals(Long.MIN_VALUE,negative.videoMsAt(-1L))
    }
}
