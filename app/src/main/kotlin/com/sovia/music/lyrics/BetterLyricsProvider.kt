// BetterLyricsProvider.kt

package com.sovia.music.lyrics

import android.content.Context
import com.sovia.music.betterlyrics.BetterLyrics
import com.sovia.music.constants.EnableBetterLyricsKey
import com.sovia.music.utils.dataStore
import com.sovia.music.utils.get

object BetterLyricsProvider : LyricsProvider {
    override val name = "BetterLyrics"

    override fun isEnabled(context: Context): Boolean = context.dataStore[EnableBetterLyricsKey] ?: true

    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String?,
    ): Result<String> = BetterLyrics.getLyrics(title, artist, duration, album).checkedLyrics()

    override suspend fun getAllLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String?,
        callback: (String) -> Unit,
    ) {
        BetterLyrics.getAllLyrics(title, artist, duration, album) { if (it.isNotBlank()) callback(it) }
    }
}
