package com.mochyy.mochymusic.sovia.cloud

import java.net.URI
import java.util.Locale

/** Only public artwork CDNs. Local-only public artwork URL validation. No credentials, file/content URI or arbitrary host. */
internal object SoviaArtworkUrls {
    private val hosts = setOf("lh3.googleusercontent.com", "lh4.googleusercontent.com", "lh5.googleusercontent.com", "lh6.googleusercontent.com", "i.ytimg.com", "i9.ytimg.com", "yt3.ggpht.com", "yt3.googleusercontent.com", "c.saavncdn.com", "c1.saavncdn.com", "c2.saavncdn.com", "c3.saavncdn.com")
    fun safe(value: String?): String? {
        if (value.isNullOrBlank() || value.length > 2048 || value.any { Character.isISOControl(it) }) return null
        val uri = try { URI(value) } catch (_: Exception) { return null }
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        val path = uri.rawPath ?: return null
        if (!uri.scheme.equals("https", ignoreCase=true) || host !in hosts || uri.rawUserInfo != null || uri.port !in listOf(-1,443) || path.length < 2 || !path.startsWith('/') || path.startsWith("//")) return null
        if (uri.rawFragment != null) return null
        // Strip query parameters rather than retaining possible tracking or authorization tokens.
        return "https://$host$path"
    }
}
