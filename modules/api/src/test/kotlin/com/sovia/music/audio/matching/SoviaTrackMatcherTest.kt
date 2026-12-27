package com.sovia.music.audio.matching

import com.sovia.music.module.api.TrackQuery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoviaTrackMatcherTest {
    private fun query(
        title: String = "Midnight City",
        artists: List<String> = listOf("M83"),
        durationMs: Long? = 244_000L,
        isrc: String? = null,
    ) = TrackQuery(title, artists, durationMs = durationMs, isrc = isrc)

    private fun track(
        title: String = "Midnight City",
        artist: String = "M83",
        durationMs: Long? = 244_000L,
        isrc: String? = null,
    ) = CatalogTrack("catalog-1", title, artist, durationMs = durationMs, isrc = isrc)

    @Test
    fun exactRecordingRanksAsMatch() {
        val result = SoviaTrackMatcher.best(query(), listOf(track()))
        assertNotNull(result)
        assertEquals(1f, result!!.score, 0.0001f)
    }

    @Test
    fun promotionalDecorationsDoNotChangeSongIdentity() {
        assertEquals(
            "midnight city",
            SoviaTrackMatcher.core("Midnight City (feat. Someone) - Official Music Video"),
        )
        assertEquals(
            "midnight city",
            SoviaTrackMatcher.core("Midnight City feat. Someone"),
        )
        assertEquals(
            "midnight city",
            SoviaTrackMatcher.core("Midnight City Official Music Video"),
        )
        assertEquals(
            1f,
            SoviaTrackMatcher.score(query(), track("Midnight City (Remastered)")),
            0.0001f,
        )
    }

    @Test
    fun recordingVersionMismatchIsNotAcceptedAsOriginal() {
        val remix = track(title = "Midnight City Remix")
        assertFalse(SoviaTrackMatcher.ranked(query(), listOf(remix)).any())
    }

    @Test
    fun everyRequestedPerformerContributesToArtistConfidence() {
        val wanted = query(artists = listOf("Benny Blanco", "Halsey", "Khalid"))
        val fullCredits = track(artist = "Benny Blanco & Halsey & Khalid")
        val partialCredits = track(artist = "Benny Blanco")
        assertTrue(SoviaTrackMatcher.score(wanted, fullCredits) > SoviaTrackMatcher.score(wanted, partialCredits))
    }

    @Test
    fun durationMismatchReducesConfidence() {
        val farLonger = track(durationMs = 300_000L)
        assertTrue(SoviaTrackMatcher.score(query(), farLonger) < SoviaTrackMatcher.score(query(), track()))
    }

    @Test
    fun matchingIsrcOverridesMetadataDifferences() {
        val wanted = query(title = "Midnight City", isrc = "USQX91200001")
        val alternate = track(
            title = "Different provider title",
            artist = "Different artist formatting",
            durationMs = 190_000L,
            isrc = "usqx91200001",
        )
        val result = SoviaTrackMatcher.best(wanted, listOf(alternate))
        assertNotNull(result)
        assertEquals(1f, result!!.score, 0.0001f)
    }

    @Test
    fun diacriticsAreNormalizedForComparison() {
        val wanted = query(title = "Cafe del Mar", artists = listOf("Cafe Band"))
        val catalog = track(title = "Café del Mar", artist = "Café Band")
        assertTrue(SoviaTrackMatcher.score(wanted, catalog) >= 0.99f)
    }

    @Test
    fun emptyTitlesNeverBecomeMatches() {
        assertEquals(0f, SoviaTrackMatcher.score(query(title = ""), track(title = "")), 0f)
        assertTrue(SoviaTrackMatcher.ranked(query(title = ""), listOf(track())).isEmpty())
    }
}
