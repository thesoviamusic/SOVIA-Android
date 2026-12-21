package com.sovia.music.playback

import org.junit.Assert.*
import org.junit.Test
import java.io.IOException

class DownloadStreamSessionsTest {
    @Test fun addressAndHeadersExpireTogether() {
        val cache = DownloadStreamSessions()
        val headers = mutableMapOf("Accept" to "audio/flac")
        cache.store("song","https://example.invalid/audio",headers,1000,5)
        headers["Accept"] = "audio/mpeg"
        assertEquals("audio/flac",cache.current("song",5999)?.headers?.get("Accept"))
        assertNull(cache.current("song",6000))
    }
    @Test(expected = IOException::class) fun expiredAddressDoesNotLoseFormatPin() {
        val cache = DownloadStreamSessions()
        cache.pinFormat("song",140,0)
        cache.store("song","https://example.invalid/audio",emptyMap(),1000,1)
        cache.pruneExpired(2000)
        cache.pinFormat("song",251,1024)
    }
    @Test fun freshTransferCanChangeFormat() {
        val cache = DownloadStreamSessions()
        cache.pinFormat("song",140,0)
        cache.remove("song")
        cache.pinFormat("song",251,0)
        cache.pinFormat("song",251,100)
    }
}
