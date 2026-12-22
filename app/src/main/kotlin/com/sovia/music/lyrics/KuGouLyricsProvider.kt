// KuGouLyricsProvider.kt

package com.sovia.music.lyrics

import android.content.Context
import com.music.kugou.KuGou
import com.sovia.music.constants.EnableKugouKey
import com.sovia.music.utils.dataStore
import com.sovia.music.utils.get

object KuGouLyricsProvider : LyricsProvider {
    override val name = "Kugou"
    override fun isEnabled(context: Context): Boolean =
        context.dataStore[EnableKugouKey] ?: true

    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String?,
    ): Result<String> =
        KuGou.getLyrics(title, artist, duration, album).checkedLyrics()

    override suspend fun getAllLyrics(
        id: String,
        title: String,
        artist: String,
        duration: Int,
        album: String?,
        callback: (String) -> Unit,
    ) {
        KuGou.getAllPossibleLyricsOptions(title, artist, duration, album) { if (it.isNotBlank()) callback(it) }
    }
}
