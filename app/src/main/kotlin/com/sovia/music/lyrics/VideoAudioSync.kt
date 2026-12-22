package com.sovia.music.lyrics

import android.net.Uri
import android.os.SystemClock
import android.util.LruCache
import android.util.Log
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import com.sovia.music.playback.audio.StreamPcmDecoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executors

/** Serializes fingerprint decoding, caches successful alignments, and owns its worker lifecycle. */
@UnstableApi
class VideoAudioSync(
    private val dataSourceFactory: ()->DataSource.Factory,
    private val listeningOnly: MutableSet<String>,
) {
    class Source(val uri: Uri,val key: String,val listeningOnly: Boolean)
    private data class PairKey(val song: String,val video: String)
    private data class Cached(val map: SongVideoMap?,val at: Long)
    private val worker=Executors.newSingleThreadExecutor { task ->
        Thread(task,"sovia-video-sync").apply {
            priority=Thread.NORM_PRIORITY-2
            isDaemon=true
        }
    }.asCoroutineDispatcher()
    private val gate=Mutex()
    private val lifecycle=Any()
    private val active=HashSet<Job>()
    private val fingerprints=LruCache<String,AudioPrints>(6)
    private val matches=LruCache<PairKey,Cached>(24)
    @Volatile private var closed=false

    fun release() {
        val jobs=synchronized(lifecycle) {
            if(closed) return
            closed=true
            val snapshot=active.toList()
            active.clear()
            fingerprints.evictAll()
            matches.evictAll()
            snapshot
        }
        jobs.forEach { it.cancel() }
        worker.close()
    }

    suspend fun match(song: Source,video: Source): SongVideoMap? {
        if(closed) return null
        val key=PairKey(song.key,video.key)
        cached(key)?.let { return it.map }
        return withContext(worker) {
            val job=currentCoroutineContext().job
            synchronized(lifecycle) {
                if(closed) return@withContext null
                active.add(job)
            }
            try {
                gate.withLock {
                    if(closed) return@withLock null
                    cached(key)?.let { return@withLock it.map }
                    val a=decode(song) ?: return@withLock null
                    val b=decode(video) ?: return@withLock null
                    val result=AudioMatcher.match(a,b)
                    synchronized(lifecycle) {
                        if(!closed) matches.put(key,Cached(result,SystemClock.elapsedRealtime()))
                    }
                    if(closed) null else result
                }
            } finally {
                synchronized(lifecycle) { active.remove(job) }
            }
        }
    }

    private fun cached(key: PairKey): Cached? =
        matches.get(key)?.takeIf { it.map!=null || SystemClock.elapsedRealtime()-it.at<MISS_TTL }

    private suspend fun decode(source: Source): AudioPrints? {
        fingerprints.get(source.key)?.let { return it }
        if(closed) return null
        if(source.listeningOnly) listeningOnly.add(source.key)
        return try {
            val printer=AudioPrinter()
            withTimeoutOrNull(TIMEOUT) {
                StreamPcmDecoder.decode(dataSourceFactory(),source.uri,source.key,MAX_US) { pcm,channels,rate,time ->
                    printer.feed(pcm,channels,rate,time)
                }
            } ?: return null
            val result=printer.finish() ?: return null
            synchronized(lifecycle) {
                if(!closed) fingerprints.put(source.key,result)
            }
            if(closed) null else result
        } catch(e: CancellationException) {
            throw e
        } catch(e: Exception) {
            Log.w("SoviaVideoSync","Fingerprint decoding failed",e)
            null
        } finally {
            if(source.listeningOnly) listeningOnly.remove(source.key)
        }
    }

    private companion object {
        const val MAX_US=90_000_000L
        const val TIMEOUT=60_000L
        const val MISS_TTL=600_000L
    }
}
