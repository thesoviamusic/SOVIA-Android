package com.sovia.music.crossmix

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.AtomicFile
import android.util.LruCache
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import com.sovia.music.playback.audio.StreamPcmDecoder
import kotlinx.coroutines.*
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/** Service-owned analysis jobs and version-compatible, atomic disk cache. */
@UnstableApi
class CrossmixAnalysisRepository(
    context: Context,
    private val dataSourceFactory: () -> DataSource.Factory,
) {
    private val memory = LruCache<String, TrackAnalysis>(16)
    private val bpmCache = LruCache<String, Int>(2048)
    private val failures = LruCache<String, String>(128)
    private val cacheDir = File(context.cacheDir, "crossmix-analysis-v2").apply { mkdirs() }
    private val lock = Any()
    private data class Request(val id: String, val full: Boolean)
    private val jobs = HashMap<Request, Deferred<TrackAnalysis?>>()
    private val dispatcher = Executors.newSingleThreadExecutor { task ->
        Thread({
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            task.run()
        }, "sovia-crossmix-analysis").apply { isDaemon = true }
    }.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    @Volatile private var closed = false

    fun release() {
        synchronized(lock) {
            if (closed) return
            closed = true
            jobs.clear()
            memory.evictAll()
            bpmCache.evictAll()
            failures.evictAll()
        }
        scope.cancel()
        dispatcher.close()
    }

    fun trimMemory() {
        memory.trimToSize(4)
        bpmCache.trimToSize(256)
        failures.evictAll()
    }

    suspend fun analyze(item: MediaItem, wholeTrack: Boolean): TrackAnalysis? {
        val config = item.localConfiguration ?: return null
        val id = item.mediaId.ifBlank { config.uri.toString() }
        val cacheKey = config.customCacheKey?.takeIf { it.isNotBlank() } ?: id
        val request = Request(id, wholeTrack)
        val task = synchronized(lock) {
            if (closed) return null
            usable(memory.get(id), wholeTrack)?.let { return it }
            // A full analysis can also answer a head-only request.
            jobs[Request(id,true)]?.let { return@synchronized it }
            jobs[request]?.let { return@synchronized it }
            val created = scope.async(start = CoroutineStart.LAZY) {
                load(request, config.uri, cacheKey)
            }
            jobs[request] = created
            created.invokeOnCompletion {
                synchronized(lock) {
                    if (jobs[request] === created) jobs.remove(request)
                }
            }
            created
        }
        task.start()
        return task.await()
    }

    private suspend fun load(request: Request, uri: Uri, cacheKey: String): TrackAnalysis? {
        val id = request.id
        val progress = Progress()
        return try {
            usable(memory.get(id), request.full)?.let { return it }
            usable(read(id), request.full)?.let { saved ->
                remember(id, saved)
                failures.remove(id)
                return saved
            }
            val timeout = if (request.full) 60_000L else 40_000L
            val result = withTimeoutOrNull(timeout) {
                decode(uri, cacheKey, request.full, progress)
            }
            if (result == null) {
                if (!closed) failures.put(id,
                    "timed out after ${timeout/1000} s with ${progress.decodedUs/1_000_000} s of audio decoded")
                return null
            }
            currentCoroutineContext().ensureActive()
            if (remember(id, result)) write(id, result)
            failures.remove(id)
            android.util.Log.i("Crossmix", "Analyzed ${result.analyzedMs/1000} s in " +
                "${(SystemClock.elapsedRealtime()-progress.started)/1000} s; complete=${result.complete}")
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!closed) failures.put(id, e.message ?: e.javaClass.simpleName)
            null
        }
    }

    fun cached(mediaId: String): TrackAnalysis? = memory.get(mediaId)

    fun cachedFromDisk(mediaId: String): TrackAnalysis? {
        if (closed) return null
        memory.get(mediaId)?.let { return it }
        val value = read(mediaId) ?: return null
        remember(mediaId,value)
        return memory.get(mediaId)
    }

    fun cachedReliableBpm(mediaId: String): Int? {
        if (closed) return null
        memory.get(mediaId)?.let {
            return reliableBpm(it).also { bpm -> bpmCache.put(mediaId,bpm ?: NO_BPM) }
        }
        bpmCache.get(mediaId)?.let { return it.takeIf { bpm -> bpm>0 } }
        val bpm = synchronized(diskLock) {
            try {
                AtomicFile(cacheFile(mediaId)).openRead().use { stream ->
                    DataInputStream(BufferedInputStream(stream,64)).use(AnalysisCacheCodec::readBpm)
                }
            } catch (_: Exception) { null }
        }
        bpmCache.put(mediaId,bpm ?: NO_BPM)
        return bpm
    }

    fun lastFailure(mediaId: String): String? = failures.get(mediaId)

    private fun reliableBpm(value: TrackAnalysis): Int? =
        value.bpm?.takeIf { value.isBeatReliable && it.isFinite() && it>0 }?.roundToInt()

    private fun usable(value: TrackAnalysis?, full: Boolean): TrackAnalysis? =
        value?.takeIf { !full || it.complete }

    private fun remember(id: String, value: TrackAnalysis): Boolean = synchronized(lock) {
        if (closed) return@synchronized false
        val previous = memory.get(id)
        if (previous?.complete == true && !value.complete) return@synchronized false
        memory.put(id,value)
        bpmCache.put(id,reliableBpm(value) ?: NO_BPM)
        true
    }

    private class Progress {
        val started = SystemClock.elapsedRealtime()
        var decodedUs = 0L
    }

    private suspend fun decode(uri: Uri, cacheKey: String, full: Boolean, progress: Progress): TrackAnalysis {
        val analyzer = StreamingTrackAnalyzer()
        val mono = AnalysisMonoInput(StreamingTrackAnalyzer.SampleRate)
        val limit = (if(full) MAX_TRACK_MS else HEAD_MS)*1000L
        val result = StreamPcmDecoder.decode(dataSourceFactory(),uri,cacheKey,limit) { pcm,channels,rate,time ->
            mono.push(pcm,channels,rate,analyzer::feed)
            progress.decodedUs = time
        }
        val end = result.lastPresentationUs
        val complete = (result.reachedEnd &&
            (result.durationUs<=0L || end>=result.durationUs-3_000_000L)) || end>=MAX_TRACK_MS*1000L
        if(full && !complete) error("stream ended at ${end/1_000_000} s of ${result.durationUs/1_000_000} s")
        return analyzer.finish(complete=full && complete)
            ?: error("only ${end/1_000_000} s of audio came through")
    }

    // AtomicFile's recovery is serialized with writes and all other readers.
    private val diskLock = Any()
    private fun read(id: String): TrackAnalysis? = synchronized(diskLock) {
        try {
            AtomicFile(cacheFile(id)).openRead().use { raw ->
                if(raw.channel.size() > AnalysisCacheCodec.MAX_BYTES) return@synchronized null
                DataInputStream(BufferedInputStream(raw)).use(AnalysisCacheCodec::decode)
            }
        } catch (_: Exception) { null }
    }

    private fun write(id: String,value: TrackAnalysis) = synchronized(diskLock) {
        if (closed) return@synchronized
        val file = AtomicFile(cacheFile(id))
        val stream = try { file.startWrite() } catch (_: Exception) { return@synchronized }
        try {
            val output = DataOutputStream(BufferedOutputStream(stream))
            AnalysisCacheCodec.encode(output,value)
            output.flush()
            file.finishWrite(stream)
        } catch (_: Exception) {
            file.failWrite(stream)
        }
    }

    private fun cacheFile(id: String): File {
        val hash = MessageDigest.getInstance("SHA-256").digest(id.toByteArray(Charsets.UTF_8))
        val name = buildString(hash.size*2) {
            for(b in hash) {
                val n = b.toInt() and 255
                append(HEX[n ushr 4]);append(HEX[n and 15])
            }
        }
        return File(cacheDir,name)
    }

    private companion object {
        const val NO_BPM = -1
        const val HEX = "0123456789abcdef"
        const val HEAD_MS = 150_000L
        const val MAX_TRACK_MS = 15*60_000L
    }
}
