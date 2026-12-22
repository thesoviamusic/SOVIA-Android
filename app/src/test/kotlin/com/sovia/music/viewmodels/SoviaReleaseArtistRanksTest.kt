package com.sovia.music.viewmodels

import org.junit.Assert.assertEquals
import org.junit.Test

class SoviaReleaseArtistRanksTest {
    @Test fun favoritesAndFirstKnownCreditRetainRanking() {
        val ranks = ReleaseArtistRanks(listOf("a" to false,"b" to false,"c" to true,"d" to true))
        assertEquals(0,ranks.rank(listOf("c")))
        assertEquals(1,ranks.rank(listOf("d")))
        assertEquals(1,ranks.rank(listOf("missing","b","c")))
        assertEquals(Int.MAX_VALUE,ranks.rank(emptyList()))
    }
}
