package com.sovia.music.playback

import java.io.IOException

/** An address and its request metadata are published as one immutable entry. */
internal class DownloadStreamSessions {
    data class Entry(val url: String, val headers: Map<String, String>, val expiryMs: Long)
    private val addresses = HashMap<String, Entry>()
    private val formats = HashMap<String, Int>()

    @Synchronized fun current(id: String, now: Long): Entry? {
        val value = addresses[id] ?: return null
        if (value.expiryMs <= now) {
            addresses.remove(id)
            return null
        }
        return value
    }

    @Synchronized fun pinFormat(id: String, itag: Int, position: Long) {
        val previous = formats[id]
        if (position > 0 && previous != null && previous != itag) {
            throw IOException("Download format changed during a partial transfer")
        }
        formats[id] = itag
    }

    @Synchronized fun store(id: String, url: String, headers: Map<String, String>, now: Long, ttlSeconds: Long) {
        val ttl = ttlSeconds.coerceIn(0L, Long.MAX_VALUE / 1000L) * 1000L
        val expiry = if (now > Long.MAX_VALUE - ttl) Long.MAX_VALUE else now + ttl
        addresses[id] = Entry(url, headers.toMap(), expiry)
    }

    @Synchronized fun pruneExpired(now: Long) {
        addresses.entries.removeAll { it.value.expiryMs <= now }
        // Do not discard a partial transfer's format when its URL expires.
    }

    @Synchronized fun remove(id: String) {
        addresses.remove(id)
        formats.remove(id)
    }
}
