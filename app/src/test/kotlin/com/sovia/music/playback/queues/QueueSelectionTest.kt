package com.sovia.music.playback.queues

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueSelectionTest {
    @Test fun unchangedQueuePreservesIdentityAndPosition() {
        val source = listOf("a", "b")
        val result = selectQueueItems(source, 1, 300L) { true }
        assertSame(source, result.items)
        assertEquals(1, result.selectedIndex)
        assertEquals(300L, result.positionMs)
        assertFalse(result.changed)
    }

    @Test fun filteringBeforeSelectionRemapsIndex() {
        val result = selectQueueItems(listOf("hide", "a", "b"), 2, 900L) { it != "hide" }
        assertEquals(listOf("a", "b"), result.items)
        assertEquals(1, result.selectedIndex)
        assertEquals(900L, result.positionMs)
        assertTrue(result.changed)
    }

    @Test fun hiddenSelectionMovesToNextWithoutSeekOffset() {
        val result = selectQueueItems(listOf("a", "hide", "b"), 1, 900L) { it != "hide" }
        assertEquals(1, result.selectedIndex)
        assertEquals(0L, result.positionMs)
    }

    @Test fun hiddenLastSelectionMovesToPrevious() {
        val result = selectQueueItems(listOf("a", "hide"), 1, 900L) { it != "hide" }
        assertEquals(0, result.selectedIndex)
        assertEquals(0L, result.positionMs)
    }

    @Test fun duplicateIdsRemainDistinctByIndex() {
        val result = selectQueueItems(listOf("same", "hide", "same"), 2, 700L) { it != "hide" }
        assertEquals(1, result.selectedIndex)
        assertEquals(700L, result.positionMs)
    }

    @Test fun noRemainingTracksClearSelection() {
        val result = selectQueueItems(listOf("a"), 0, 100L) { false }
        assertTrue(result.items.isEmpty())
        assertEquals(-1, result.selectedIndex)
        assertEquals(0L, result.positionMs)
    }

    @Test fun unsetSelectionRemainsUnset() {
        val result = selectQueueItems(listOf("hide", "a"), -1, 0L) { it != "hide" }
        assertEquals(-1, result.selectedIndex)
    }

    @Test fun successiveFiltersKeepCorrectTrack() {
        val first = selectQueueItems(listOf("a", "b", "c", "d"), 2, 40L) { it != "a" }
        val second = selectQueueItems(first.items, first.selectedIndex, first.positionMs) { it != "b" }
        assertEquals(listOf("c", "d"), second.items)
        assertEquals(0, second.selectedIndex)
        assertEquals(40L, second.positionMs)
    }
}
