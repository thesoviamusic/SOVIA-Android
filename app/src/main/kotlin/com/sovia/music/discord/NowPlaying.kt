// NowPlaying.kt

package com.sovia.music.discord

/** What the player is on, as the Discord status needs it. MusicService fills it in. */
data class NowPlaying(
    val mediaId: String,
    val title: String,
    val artist: String,
    val album: String?,
    val artworkUrl: String?,
    val artistArtworkUrl: String?,
    val durationMs: Long,
    /** where the song was at [readAtMs] */
    val positionMs: Long,
    val readAtMs: Long,
    val speed: Float,
    val isPlaying: Boolean,
    /** "OPUS · 160 kbps", or null until the decoder says */
    val quality: String?,
    /** a YouTube video id, so links can open this exact song */
    val isYouTube: Boolean,
) {
    fun positionAt(nowMs:Long):Long {
        val end=durationMs.coerceAtLeast(0)
        val start=positionMs.coerceIn(0,end)
        if(!isPlaying||!speed.isFinite()||speed<=0f||nowMs<=readAtMs) return start
        val elapsed=nowMs.toDouble()-readAtMs.toDouble()
        val moved=elapsed*speed
        return (start.toDouble()+moved).coerceIn(0.0,end.toDouble()).toLong().coerceIn(0,end)
    }
    fun progressAt(nowMs:Long):Float=
        if(durationMs<=0) 0f else (positionAt(nowMs).toDouble()/durationMs).toFloat().coerceIn(0f,1f)

    companion object {
        /** for the preview when nothing is playing: a song that started 96 seconds ago */
        fun sample(nowMs: Long) = NowPlaying(
            mediaId = "",
            title = "Fake Plastic Trees",
            artist = "Radiohead",
            album = "The Bends",
            artworkUrl = null,
            artistArtworkUrl = null,
            durationMs = 290_000,
            positionMs = 96_000,
            readAtMs = nowMs,
            speed = 1f,
            isPlaying = true,
            quality = "OPUS · 160 kbps",
            isYouTube = false,
        )
    }
}
