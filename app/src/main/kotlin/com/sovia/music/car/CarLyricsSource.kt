package com.sovia.music.car

import com.mochyy.mochymusic.db.MusicDatabase
import com.sovia.music.db.entities.LyricsEntity
import com.sovia.music.lyrics.LyricsEntry
import com.sovia.music.lyrics.LyricsHelper
import com.sovia.music.lyrics.LyricsUtils
import com.mochyy.mochymusic.models.MediaMetadata
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class CarLyricLines(val mediaId:String,val lines:List<LyricsEntry>,val offsetMs:Int,val synced:Boolean) {
    private fun adjusted(time:Long):Long {
        val shift=offsetMs.toLong()
        return when {
            shift>0&&time>Long.MAX_VALUE-shift->Long.MAX_VALUE
            shift<0&&time<Long.MIN_VALUE-shift->Long.MIN_VALUE
            else->time+shift
        }
    }
    fun lineAt(positionMs:Long):Int {
        if(!synced||lines.isEmpty()) return -1
        return LyricsUtils.findCurrentLineIndex(lines,adjusted(positionMs)).takeIf{it in lines.indices} ?: -1
    }
    fun nextSungAfter(index:Int):LyricsEntry? {
        if(index>=lines.lastIndex) return null
        for(i in (index.coerceAtLeast(-1)+1) until lines.size)
            if(lines[i].text.isNotBlank()) return lines[i]
        return null
    }
    fun isBreak(index:Int,positionMs:Long):Boolean {
        if(!synced||index !in lines.indices) return false
        val now=adjusted(positionMs).toDouble()
        val end=LyricsUtils.lineEndMs(lines,index).toDouble()
        val next=nextSungAfter(index)
        return now-end>1500 && (next==null||next.time.toDouble()-now>2500)
    }
}

class CarLyricsSource(private val database:MusicDatabase,private val lyricsHelper:LyricsHelper) {
    private val request=Mutex()
    suspend fun load(metadata:MediaMetadata):CarLyricLines? {
        val raw=withContext(Dispatchers.IO){database.lyrics(metadata.id).first()?.lyrics}
            ?: fetch(metadata) ?: return null
        if(raw.isBlank()||raw==LyricsEntity.LYRICS_NOT_FOUND) return null
        val offset=withContext(Dispatchers.IO){database.song(metadata.id).first()?.song?.lyricsOffset ?: 0}
        return withContext(Dispatchers.Default) {
            val timed=LyricsUtils.parseLyricsCached(raw).filterNot{it.isBackground}
            if(timed.any{it.text.isNotBlank()}&&!LyricsUtils.isUnsynced(timed))
                CarLyricLines(metadata.id,timed,offset,true)
            else LyricsUtils.parsePlainLyrics(raw).takeIf{it.isNotEmpty()}?.let{CarLyricLines(metadata.id,it,offset,false)}
        }
    }
    suspend fun fetch(metadata:MediaMetadata):String? = request.withLock {
        if(metadata.id.isBlank()) return@withLock null
        try {
            val found=lyricsHelper.getLyrics(metadata)
            if(found.provider==LyricsHelper.NoConnectionProvider) return@withLock null
            database.query{upsert(LyricsEntity(id=metadata.id,lyrics=found.lyrics,provider=found.provider))}
            found.lyrics
        } catch(e:CancellationException){throw e}
        catch(_:Exception){null}
    }
}
