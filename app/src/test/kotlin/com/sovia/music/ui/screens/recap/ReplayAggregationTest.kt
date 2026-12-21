package com.sovia.music.ui.screens.recap

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ReplayAggregationTest {
    @Test fun dailyStreakDeduplicates() {
        val a = LocalDate.of(2026,1,1)
        assertEquals(3,ReplayAggregation.longestDailyStreak(listOf(a.plusDays(2),a,a,a.plusDays(1),a.plusDays(9))))
    }
    @Test fun latestEqualRunWins() {
        val run = ReplayAggregation.longestRun(listOf("a","a",null,"b","b"))
        assertEquals("b",run?.key)
        assertEquals(3,run?.start)
        assertEquals(2,run?.length)
    }
    @Test fun isolatedMonthsDoNotMakeStreak() {
        assertNull(ReplayAggregation.longestRun(listOf("a",null,"a")))
    }
}
