package com.sovia.music.viewmodels

import com.sovia.music.constants.PlaylistSongSortType
import java.text.Collator
import java.util.Locale

/** Stable presentation ordering; storage positions remain a separate concern. */
internal object PlaylistOrdering {
    data class Position(val id: Int, val position: Int)

    fun positionCorrections(rows: List<Position>): List<Position> {
        val ordered = rows.sortedWith(compareBy<Position> { it.position }.thenBy { it.id })
        val changes = ArrayList<Position>()
        ordered.forEachIndexed { index, row ->
            if (row.position != index) changes.add(Position(row.id, index))
        }
        return changes
    }

    private data class ArtistKey<T>(val item: T, val name: String, val album: String?)

    fun <T> sort(
        items: List<T>,
        mode: PlaylistSongSortType,
        descending: Boolean,
        hideVideos: Boolean,
        id: (T) -> Int,
        title: (T) -> String,
        artist: (T) -> String,
        album: (T) -> String?,
        playTime: (T) -> Long,
        isVideo: (T) -> Boolean,
        locale: Locale = Locale.getDefault(),
    ): List<T> {
        val visible = if (hideVideos) items.filterNot(isVideo) else items
        if (mode == PlaylistSongSortType.CUSTOM) return visible
        val ordered = when (mode) {
            PlaylistSongSortType.CUSTOM -> visible
            PlaylistSongSortType.CREATE_DATE -> visible.sortedBy(id)
            PlaylistSongSortType.PLAY_TIME -> visible.sortedBy(playTime)
            PlaylistSongSortType.NAME -> {
                val collator = Collator.getInstance(locale).apply { strength = Collator.PRIMARY }
                visible.map { it to title(it) }
                    .sortedWith { left, right -> collator.compare(left.second, right.second) }
                    .map { it.first }
            }
            PlaylistSongSortType.ARTIST -> {
                val collator = Collator.getInstance(locale).apply { strength = Collator.PRIMARY }
                val keys = visible.map { ArtistKey(it, artist(it), album(it)) }
                    .sortedWith { left, right -> collator.compare(left.name, right.name) }
                val groups = LinkedHashMap<String?, MutableList<ArtistKey<T>>>()
                for (key in keys) groups.getOrPut(key.album) { ArrayList() }.add(key)
                groups.values.flatMap { group -> group.sortedBy { it.name }.map { it.item } }
            }
        }
        return if (descending) ordered.asReversed() else ordered
    }
}
