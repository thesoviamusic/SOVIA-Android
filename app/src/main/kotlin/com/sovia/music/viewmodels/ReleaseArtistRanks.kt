package com.sovia.music.viewmodels

/** Indexed rank lookup preserves the first recognized credited artist's precedence. */
internal class ReleaseArtistRanks(artists: List<Pair<String, Boolean>>) {
    private val regular = HashMap<String, Int>()
    private val favorites = HashMap<String, Int>()
    init {
        var favoriteRank = 0
        artists.forEachIndexed { index, (id, favorite) ->
            regular.putIfAbsent(id, index)
            if (favorite) favorites.putIfAbsent(id, favoriteRank++)
        }
    }

    fun rank(credits: Iterable<String>): Int {
        for (id in credits) {
            val position = favorites[id] ?: regular[id]
            if (position != null) return position
        }
        return Int.MAX_VALUE
    }
}
