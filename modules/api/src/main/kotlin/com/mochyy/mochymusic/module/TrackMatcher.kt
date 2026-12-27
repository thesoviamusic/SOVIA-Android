package com.mochyy.mochymusic.module

import com.sovia.music.audio.matching.CatalogTrack
import com.sovia.music.audio.matching.SoviaTrackMatcher

/**
 * Source compatibility for modules built against the previous API package.
 * New SOVIA code should depend on SoviaTrackMatcher directly.
 */
typealias CatalogTrack = com.sovia.music.audio.matching.CatalogTrack

object TrackMatcher {
    class Scored(val track: CatalogTrack, val score: Float)

    fun best(query: TrackQuery, candidates: List<CatalogTrack>): Scored? =
        SoviaTrackMatcher.best(query, candidates)?.let { Scored(it.track, it.score) }

    fun ranked(query: TrackQuery, candidates: List<CatalogTrack>): List<Scored> =
        SoviaTrackMatcher.ranked(query, candidates).map { Scored(it.track, it.score) }

    fun score(query: TrackQuery, song: CatalogTrack): Float =
        SoviaTrackMatcher.score(query, song)

    fun core(title: String): String = SoviaTrackMatcher.core(title)
}
