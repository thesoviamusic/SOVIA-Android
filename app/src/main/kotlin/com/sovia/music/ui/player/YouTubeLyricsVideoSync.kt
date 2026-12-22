package com.sovia.music.ui.player

import com.sovia.music.lyrics.CaptionAligner
import com.sovia.music.lyrics.LyricsUtils
import com.sovia.music.lyrics.VideoCaptionSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LyricVideoTimeline internal constructor(private val alignment:CaptionAligner.Alignment) {
    fun videoMsAt(songLyricMs:Long):Long=alignment.map.videoMsAt(songLyricMs)
}

suspend fun buildLyricVideoTimeline(videoId:String,songLyricsRaw:String):LyricVideoTimeline? {
    if(videoId.isBlank()||songLyricsRaw.isBlank()) return null
    val lines=withContext(Dispatchers.Default) {
        LyricsUtils.parseLyrics(songLyricsRaw).takeUnless{it.size<4||LyricsUtils.isUnsynced(it)}
    } ?: return null
    val captions=VideoCaptionSource.captions(videoId) ?: return null
    val result=VideoCaptionSource.align(captions,lines) ?: return null
    return LyricVideoTimeline(result.alignment)
}

object LyricVideoTimelineCache {
    private val entries=object:LinkedHashMap<String,LyricVideoTimeline?>(32,0.75f,true) {
        override fun removeEldestEntry(eldest:MutableMap.MutableEntry<String,LyricVideoTimeline?>?)=size>32
    }
    @Synchronized fun contains(key:String)=entries.containsKey(key)
    @Synchronized fun get(key:String):LyricVideoTimeline?=entries[key]
    @Synchronized fun put(key:String,timeline:LyricVideoTimeline?) {
        if(key.isNotBlank()) entries[key]=timeline
    }
}
