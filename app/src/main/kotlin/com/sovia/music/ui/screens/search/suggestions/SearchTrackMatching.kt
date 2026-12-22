package com.sovia.music.ui.screens.search.suggestions

/** Stable priority selection, retaining the earliest candidate for equal scores. */
internal object SearchTrackMatching {
    fun <T> best(items: List<T>, requestedTitle: String, requestedArtist: String,
        title: (T) -> String, artists: (T) -> List<String>): T? {
        var best: T? = null
        var priority = -1
        for (item in items) {
            val artistMatch = artists(item).any { it.isNotBlank() && requestedArtist.contains(it,ignoreCase=true) }
            val score = when {
                artistMatch && title(item).equals(requestedTitle,ignoreCase=true) -> 3
                artistMatch && title(item).contains(requestedTitle,ignoreCase=true) -> 2
                artistMatch -> 1
                else -> 0
            }
            if (score > priority) { best = item; priority = score }
            if (priority == 3) break
        }
        return best
    }
}
