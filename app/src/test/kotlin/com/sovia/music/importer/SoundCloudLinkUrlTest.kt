package com.sovia.music.importer

import org.junit.Assert.assertEquals
import org.junit.Test

class SoundCloudLinkUrlTest {

    @Test
    fun canonicalizesHttpAndWwwLinksAndDropsTrackingParameters() {
        assertEquals(
            "https://soundcloud.com/artist/sets/album",
            SoundCloudLink.canonicalPlaylistUrl("http://www.soundcloud.com/artist/sets/album?si=tracking#track"),
        )
    }

    @Test
    fun rejectsLookalikeHosts() {
        assertRejected("https://soundcloud.com.evil.example/artist/sets/album")
        assertRejected("https://evil-soundcloud.com/artist/sets/album")
    }

    @Test
    fun rejectsCredentialsAndNonPlaylistPaths() {
        assertRejected("https://user@soundcloud.com/artist/sets/album")
        assertRejected("https://soundcloud.com/artist/track")
    }

    @Test
    fun rejectsEncodedPathSeparators() {
        assertRejected("https://soundcloud.com/artist%2Fother/sets/album")
    }

    private fun assertRejected(url: String) {
        try {
            SoundCloudLink.canonicalPlaylistUrl(url)
            throw AssertionError("Expected invalid SoundCloud URL to be rejected: $url")
        } catch (_: LinkImportException) {
            // Expected.
        }
    }
}
