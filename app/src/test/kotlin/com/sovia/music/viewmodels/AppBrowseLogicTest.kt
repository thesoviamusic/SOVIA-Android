package com.sovia.music.viewmodels

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class AppBrowseLogicTest {
    @Test fun recentPlaysOutweighOldPlays() {
        assertEquals(1.0, RecommendationRanking.recencyWeight(-1.0), 0.0)
        assertTrue(RecommendationRanking.recencyWeight(14.0) < 0.4)
        assertEquals(0.0, RecommendationRanking.recencyWeight(91.0), 0.0)
    }
    @Test fun weightedSamplingDoesNotRepeat() {
        val result = RecommendationRanking.sample(listOf(1 to 1.0, 2 to 2.0, 3 to 0.0), 5, Random(2))
        assertEquals(setOf(1,2),result.toSet())
        assertEquals(2,result.size)
    }
    @Test fun artistLimitStillFillsFromOtherArtists() {
        val items = listOf("a1","a2","a3","b1","c1","d1")
        val selected = RecommendationRanking.diverseSelection(items, 4, 1, { false }, { it.take(1) }, Random(3))
        assertEquals(4,selected.size)
        assertEquals(4,selected.map { it.take(1) }.toSet().size)
    }
    @Test fun interleaveAndMerge() {
        assertEquals(listOf(1,3,4,2,5),BrowseCollections.interleave(listOf(listOf(1,2),listOf(3),listOf(4,5))))
        assertEquals(listOf(1,2,3),BrowseCollections.mergeUnique(listOf(1,2),listOf(2,3)) { it })
    }
    @Test fun dailyHistoryRetainsFirstOccurrence() {
        val day = LocalDate.of(2026,1,1)
        val rows = listOf("a1","a2","b1")
        val grouped = BrowseCollections.historyByDay(rows,{day},{it.take(1)},{true})
        assertEquals(listOf("a1","b1"),grouped[day])
    }
}
