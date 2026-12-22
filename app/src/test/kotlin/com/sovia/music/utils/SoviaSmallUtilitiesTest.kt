package com.sovia.music.utils

import com.sovia.music.extensions.move
import com.sovia.music.extensions.mergeNearbyElements
import com.sovia.music.models.*
import com.sovia.music.ui.utils.formatFileSize
import com.sovia.music.ui.utils.resize
import com.sovia.music.importer.dateMs
import org.junit.Assert.*
import org.junit.Test

class SoviaSmallUtilitiesTest {
    @Test fun invalidMoveDoesNotRemoveItem() {
        val list=mutableListOf(1,2,3)
        try { list.move(0,9);fail("Invalid move accepted") } catch(_:IndexOutOfBoundsException) {}
        assertEquals(listOf(1,2,3),list)
        assertEquals(listOf(2,3,1),list.move(0,2))
    }
    @Test fun adjacentGroupsStayOrdered() {
        assertEquals(listOf("aa","bb","a"),listOf("a","a","b","b","a").mergeNearbyElements(key={it.first()},merge={a,b->a+b}))
    }
    @Test fun formattingHandlesBounds() {
        assertEquals("1:01:01:01",makeTimeString(90_061_000))
        assertEquals("0:00",makeTimeString(0))
        assertEquals("-8192 PB",formatFileSize(Long.MIN_VALUE))
        assertEquals("900150983cd24fb0d6963f7d28e17f72",md5("abc"))
    }
    @Test fun transferNaNIsNotPublished() {
        val batch=TransferBatch(listOf(TransferItem("a","a",null,null,TransferState.Running,Float.NaN),
            TransferItem("b","b",null,null,TransferState.Done,songId="song")))
        assertEquals(0.5f,batch.fraction,0f)
        assertEquals(listOf("song"),batch.finishedSongIds)
    }
    @Test fun onlyKnownArtworkHostsAreResized() {
        assertEquals("https://i.ytimg.com/vi/id/maxresdefault.jpg","https://i.ytimg.com/vi/id/hqdefault.jpg".resize(1200))
        val unrelated="https://example.com/i.ytimg.com/hqdefault.jpg"
        assertEquals(unrelated,unrelated.resize(1200))
    }
    @Test fun compactOffsetsAndFractionsParse() {
        assertEquals(dateMs("2025-01-01T00:00:00.123Z"),dateMs("2025-01-01T00:00:00.123+0000"))
        assertNull(dateMs("invalid"))
    }
}
