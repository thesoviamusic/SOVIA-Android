package com.sovia.music.ui.screens.search

import org.junit.Assert.*
import org.junit.Test

class SoviaSearchResultRankingTest {
    data class Entry(val title:String,val credit:String="",val artist:Boolean=false,val video:Boolean=false)
    private fun pick(entries: List<Entry>,query:String)=SearchResultRanking.best(entries,query,
        {it.title},{listOf(it.credit)},{it.artist},{it.video})
    @Test fun exactArtistTakesPrecedence() {
        val song=Entry("Nova")
        val artist=Entry("Nova",artist=true)
        assertEquals(artist,pick(listOf(song,artist),"nova"))
    }
    @Test fun accentsAndVideoPenaltyArePreserved() {
        val video=Entry("Étoile","Nova",video=true)
        val song=video.copy(video=false)
        assertEquals(song,pick(listOf(video,song),"etoile nova"))
    }
    @Test fun emptyAndUnmatchedQueriesKeepProviderOrder() {
        val first=Entry("First")
        assertEquals(first,pick(listOf(first,Entry("Second")),"missing"))
        assertNull(pick(emptyList(),"query"))
    }
}
