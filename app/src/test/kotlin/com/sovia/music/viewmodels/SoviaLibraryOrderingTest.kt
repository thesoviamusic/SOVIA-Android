package com.sovia.music.viewmodels

import com.sovia.music.constants.PlaylistSongSortType
import com.sovia.music.db.entities.ImportedSong
import com.sovia.music.importer.ImportSource
import java.time.LocalDateTime
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test

class SoviaLibraryOrderingTest {
    private data class Row(val id: Int, val name: String, val artist: String, val album: String?,
        val played: Long = 0L, val video: Boolean = false)

    private fun order(rows: List<Row>, mode: PlaylistSongSortType,
        descending: Boolean = false, hide: Boolean = false): List<Int> =
        PlaylistOrdering.sort(rows, mode, descending, hide, { it.id }, { it.name },
            { it.artist }, { it.album }, { it.played }, { it.video }, Locale.ENGLISH).map { it.id }

    @Test fun displayOrderingPreservesCustomRowsAndAlbumGrouping() {
        val rows = listOf(Row(3,"Zulu","Charlie","shared",5),
            Row(1,"alpha","Alpha","shared",9),
            Row(4,"Beta","Bravo","other",3,true),
            Row(2,"alpha","Delta",null,3))
        assertEquals(listOf(3,1,4,2),order(rows,PlaylistSongSortType.CUSTOM,true))
        assertEquals(listOf(3,1,2),order(rows,PlaylistSongSortType.CUSTOM,true,true))
        assertEquals(listOf(1,2,3,4),order(rows,PlaylistSongSortType.CREATE_DATE))
        assertEquals(listOf(1,2,4,3),order(rows,PlaylistSongSortType.NAME))
        assertEquals(listOf(1,3,4,2),order(rows,PlaylistSongSortType.ARTIST))
        assertEquals(listOf(1,3,2,4),order(rows,PlaylistSongSortType.PLAY_TIME,true))
    }

    @Test fun positionRepairUsesMapIdsAndIsIdempotent() {
        val rows = listOf(PlaylistOrdering.Position(9,5),PlaylistOrdering.Position(2,5),
            PlaylistOrdering.Position(1,0),PlaylistOrdering.Position(4,8))
        val changes = PlaylistOrdering.positionCorrections(rows)
        assertEquals(listOf(PlaylistOrdering.Position(2,1),PlaylistOrdering.Position(9,2),
            PlaylistOrdering.Position(4,3)),changes)
        val replacements = changes.associateBy { it.id }
        assertTrue(PlaylistOrdering.positionCorrections(rows.map { replacements[it.id] ?: it }).isEmpty())
    }

    @Test fun firstImportWinsAndUnimportedSongsRemainFirst() {
        val at = LocalDateTime.of(2026,12,1,0,0)
        val imported = listOf(ImportedSong("a","tidal",at.plusDays(1)),
            ImportedSong("a","spotify",at),ImportedSong("b","tidal",at),
            ImportedSong("b","apple_music",at),ImportedSong("c","unrecognized",at))
        val grouped = ImportSourceGrouping.sections(listOf("c","a","local","b","a"), imported) { it }
        assertEquals(listOf(null,ImportSource.SPOTIFY,ImportSource.APPLE_MUSIC,ImportSource.OTHER),
            grouped.map { it.first })
        assertEquals(listOf("local","a","a","b","c"),grouped.flatMap { it.second })
        assertTrue(ImportSourceGrouping.sections(listOf("local"),imported){it}.isEmpty())
    }
}
