package com.sovia.music.db

import com.sovia.music.constants.SongSortType
import com.sovia.music.db.entities.Song
import java.text.Collator
import java.util.Locale

/** Deterministic in-memory ordering shared by library and local-song lists. */
internal object SongListOrdering {
    fun order(
        songs: List<Song>,
        sortType: SongSortType,
        descending: Boolean,
    ): List<Song> {
        val ascending = when (sortType) {
            SongSortType.CREATE_DATE, SongSortType.PLAY_TIME -> songs
            SongSortType.NAME -> {
                val collator = primaryCollator()
                songs.sortedWith(compareBy(collator) { it.song.title })
            }
            SongSortType.ARTIST -> {
                val collator = primaryCollator()
                songs
                    .sortedWith(compareBy(collator) { row -> row.artists.joinToString("") { it.name } })
                    .groupBy { it.album?.title }
                    .values
                    .flatMap { albumSongs ->
                        albumSongs.sortedBy { row -> row.artists.joinToString("") { it.name } }
                    }
            }
        }
        return if (descending) ascending.asReversed() else ascending
    }

    private fun primaryCollator(): Collator =
        Collator.getInstance(Locale.getDefault()).apply {
            strength = Collator.PRIMARY
        }
}
