package com.sovia.music.db

import com.sovia.music.constants.SongSortType
import com.sovia.music.db.entities.AlbumEntity
import com.sovia.music.db.entities.ArtistEntity
import com.sovia.music.db.entities.Song
import com.sovia.music.db.entities.SongEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class SongListOrderingTest {
    private fun song(
        id: String,
        title: String,
        artist: String,
        album: String? = null,
    ): Song = Song(
        song = SongEntity(id = id, title = title),
        artists = listOf(ArtistEntity(id = "artist-$id", name = artist)),
        album = album?.let {
            AlbumEntity(
                id = "album-$it",
                title = it,
                songCount = 1,
                duration = 180,
            )
        },
    )

    @Test
    fun nameOrderUsesLocaleAwareCaseInsensitiveComparison() {
        val input = listOf(
            song("b", "beta", "Artist"),
            song("a", "Alpha", "Artist"),
        )
        val ordered = SongListOrdering.order(input, SongSortType.NAME, descending = false)
        assertEquals(listOf("a", "b"), ordered.map { it.id })
    }

    @Test
    fun artistOrderKeepsAlbumGroupsAndSortsWithinEachGroup() {
        val input = listOf(
            song("z", "Z track", "Zed", "Album A"),
            song("a", "A track", "Ada", "Album B"),
            song("m", "M track", "Amy", "Album A"),
        )
        val ordered = SongListOrdering.order(input, SongSortType.ARTIST, descending = false)
        assertEquals(listOf("a", "m", "z"), ordered.map { it.id })
    }

    @Test
    fun descendingReversesTheCompletedAscendingOrder() {
        val input = listOf(
            song("a", "Alpha", "Artist"),
            song("b", "Beta", "Artist"),
            song("c", "Gamma", "Artist"),
        )
        val ascending = SongListOrdering.order(input, SongSortType.NAME, descending = false)
        val descending = SongListOrdering.order(input, SongSortType.NAME, descending = true)
        assertEquals(ascending.asReversed().map { it.id }, descending.map { it.id })
    }

    @Test
    fun queryOrderedModesKeepTheirInputOrderBeforeDirectionIsApplied() {
        val input = listOf(
            song("new", "New", "Artist"),
            song("old", "Old", "Artist"),
        )
        assertEquals(
            listOf("new", "old"),
            SongListOrdering.order(input, SongSortType.CREATE_DATE, descending = false).map { it.id },
        )
        assertEquals(
            listOf("old", "new"),
            SongListOrdering.order(input, SongSortType.PLAY_TIME, descending = true).map { it.id },
        )
    }
}
