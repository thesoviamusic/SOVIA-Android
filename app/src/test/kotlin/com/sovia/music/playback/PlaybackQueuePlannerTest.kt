package com.sovia.music.playback

import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class PlaybackQueuePlannerTest {
    private val n = PlaybackQueueKind.NORMAL
    private val m = PlaybackQueueKind.MANUAL
    private val a = PlaybackQueueKind.AUTOPLAY

    @Test fun emptyQueueCannotStart() {
        assertNull(PlaybackQueuePlanner.start(emptyList<String>(), 0, 0, listOf("manual")))
    }

    @Test fun manualItemsFollowSelectedTrack() {
        val plan = PlaybackQueuePlanner.start(listOf("a", "b", "c"), 1, 500L, listOf("m1", "m2"))!!
        assertEquals(listOf("a", "b", "m1", "m2", "c"), plan.items)
        assertEquals(1, plan.index)
        assertEquals(500L, plan.positionMs)
    }

    @Test fun staleIndexDoesNotSeekIntoReplacementTrack() {
        val plan = PlaybackQueuePlanner.start(listOf("a", "b"), 99, 3000L, emptyList())!!
        assertEquals(1, plan.index)
        assertEquals(0L, plan.positionMs)
    }

    @Test fun preloadedTrackIsNotInsertedTwice() {
        val plan = PlaybackQueuePlanner.completePreload(listOf("a", "current", "b", "current"), "current") { it }
        assertTrue(plan.matched)
        assertEquals(listOf("a"), plan.before)
        assertEquals(listOf("b", "current"), plan.after)
    }

    @Test fun missingPreloadDoesNotDiscardResults() {
        val plan = PlaybackQueuePlanner.completePreload(listOf("a", "b"), "current") { it }
        assertFalse(plan.matched)
        assertTrue(plan.before.isEmpty())
        assertEquals(listOf("a", "b"), plan.after)
    }

    @Test fun manualAndAutoplayStayInOrder() {
        val order = PlaybackQueuePlanner.shuffle(listOf(n,m,a,n,m,a,n), 0, 0, false, false, Random(8))
        assertEquals(listOf(0,1,4), order.take(3))
        assertEquals(listOf(2,5), order.takeLast(2))
        assertEquals((0..6).toList(), order.sorted())
    }

    @Test fun historyIsNotShuffledBackIntoQueue() {
        val order = PlaybackQueuePlanner.shuffle(listOf(n,a,n,m,n,a), 2, 4, true, true, Random(1))
        assertEquals(listOf(0,1,2,3,4,5), order.toList())
    }

    @Test fun originalPlaylistPrecedesLaterNormalTracks() {
        val order = PlaybackQueuePlanner.shuffle(List(8) { n }, 6, 4, true, false, Random(2))
        assertEquals(6, order.first())
        assertEquals((0..3).toSet(), order.drop(1).take(4).toSet())
        assertEquals((0..7).toList(), order.sorted())
    }

    @Test fun invalidIndicesStillReturnValidPermutation() {
        for (count in 0..30) for (index in -2..count+2) {
            val order = PlaybackQueuePlanner.shuffle(List(count) { n }, index, 100, true, true, Random(3))
            assertEquals((0 until count).toList(), order.sorted())
        }
    }
}
