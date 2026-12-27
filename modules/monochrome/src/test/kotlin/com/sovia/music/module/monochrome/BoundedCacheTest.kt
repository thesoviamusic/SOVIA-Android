package com.sovia.music.module.monochrome

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BoundedCacheTest {
    @Test
    fun evictsTheLeastRecentlyUsedEntry() {
        val cache = BoundedCache<String, Int>(2)
        cache["first"] = 1
        cache["second"] = 2

        assertEquals(1, cache["first"])

        cache["third"] = 3

        assertEquals(1, cache["first"])
        assertNull(cache["second"])
        assertEquals(3, cache["third"])
        assertEquals(2, cache.size())
    }

    @Test
    fun removeIfAndClearReleaseMatchingEntries() {
        val cache = BoundedCache<String, Int>(4)
        cache["server-a|track-1"] = 1
        cache["server-a|track-2"] = 2
        cache["server-b|track-1"] = 3

        cache.removeIf { it.startsWith("server-a|") }

        assertNull(cache["server-a|track-1"])
        assertNull(cache["server-a|track-2"])
        assertEquals(3, cache["server-b|track-1"])

        cache.clear()
        assertEquals(0, cache.size())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroCapacity() {
        BoundedCache<String, Int>(0)
    }
}
