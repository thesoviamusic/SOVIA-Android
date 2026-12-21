package com.sovia.music.viewmodels

import com.sovia.music.db.entities.ImportedSong
import com.sovia.music.importer.ImportSource

/** Assign each liked song to its first recorded import, retaining displayed song order. */
internal object ImportSourceGrouping {
    private data class Origin(val row: ImportedSong, val source: ImportSource?, val priority: Int)

    fun <T> sections(
        songs: List<T>, imported: List<ImportedSong>, id: (T) -> String,
    ): List<Pair<ImportSource?, List<T>>> {
        val earliest = HashMap<String, Origin>()
        for (row in imported) {
            val source = ImportSource.fromKey(row.source)
            val candidate = Origin(row, source, source?.ordinal ?: Int.MAX_VALUE)
            val old = earliest[row.songId]
            if (old == null || row.importedAt < old.row.importedAt ||
                (row.importedAt == old.row.importedAt && candidate.priority < old.priority)) {
                earliest[row.songId] = candidate
            }
        }

        val groups = LinkedHashMap<ImportSource?, MutableList<T>>()
        for (song in songs) {
            val origin = earliest[id(song)]
            val source = if (origin == null) null else origin.source ?: ImportSource.OTHER
            groups.getOrPut(source) { ArrayList() }.add(song)
        }
        if (groups.keys.none { it != null }) return emptyList()
        val order = listOf<ImportSource?>(null) + ImportSource.entries
        return order.mapNotNull { source -> groups[source]?.let { source to it.toList() } }
    }
}
