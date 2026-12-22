package com.sovia.music.ui.screens.search

import com.sovia.music.ui.screens.search.suggestions.SearchTrackMatching
import org.junit.Assert.*
import org.junit.Test

class SoviaSearchPolicyTest {
    @Test fun collapseKeepsItsStateWithinDeadBand() {
        assertFalse(SearchCollapsePolicy.next(false,15f,24f,6f,false))
        assertTrue(SearchCollapsePolicy.next(true,15f,24f,6f,false))
        assertTrue(SearchCollapsePolicy.next(false,25f,24f,6f,false))
        assertFalse(SearchCollapsePolicy.next(true,5f,24f,6f,false))
        assertTrue(SearchCollapsePolicy.next(false,0f,24f,6f,true))
    }
    @Test fun matchingPrefersExactTitleWithArtist() {
        data class Track(val title:String,val artist:String)
        val tracks=listOf(Track("Other","Artist"),Track("Track live","Artist"),Track("Track","Artist"))
        assertEquals(tracks.last(),SearchTrackMatching.best(tracks,"Track","Artist",{it.title},{listOf(it.artist)}))
        assertNull(SearchTrackMatching.best(emptyList<Track>(),"Track","Artist",{it.title},{listOf(it.artist)}))
    }
}
