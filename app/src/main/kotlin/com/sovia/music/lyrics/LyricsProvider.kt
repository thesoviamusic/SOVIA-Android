// LyricsProvider.kt

package com.sovia.music.lyrics

import android.content.Context

interface LyricsProvider {
    val name: String

    fun isEnabled(context: Context): Boolean

    suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String? = null,
    ): Result<String>

    suspend fun getAllLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String? = null,
        callback: (String) -> Unit,
    ) {
        getLyrics(id, title, artist, duration, album).checkedLyrics().onSuccess(callback)
    }
}

/** Empty provider responses are misses, and a cancelled request must not trigger fallback work. */
internal fun Result<String>.checkedLyrics(): Result<String> {
    val error = exceptionOrNull()
    if (error is kotlinx.coroutines.CancellationException) throw error
    return fold(
        onSuccess = { if (it.isBlank()) Result.failure(IllegalStateException("No lyrics returned")) else Result.success(it) },
        onFailure = { Result.failure(it) },
    )
}
