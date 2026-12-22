package com.sovia.music.utils

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Locale

object ArtistGenres {
    private const val CacheFileName="recap_artist_genres.json"
    private const val MaxLookupsPerCall=12
    private const val MaxBytes=8L*1024*1024
    private val mutex=Mutex()
    private val cache=MutableStateFlow<Map<String,String>?>(null)
    val known:StateFlow<Map<String,String>?> = cache.asStateFlow()

    fun keyOf(name:String)=name.trim().lowercase(Locale.ROOT)

    suspend fun load(context:Context):Map<String,String> = withContext(Dispatchers.IO) {
        mutex.withLock { loaded(context) }
    }

    suspend fun lookUp(context:Context,artistNames:List<String>):Map<String,String> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val current=loaded(context)
            val next=LinkedHashMap(current)
            val attempted=HashSet<String>()
            var asked=0
            for(name in artistNames) {
                val key=keyOf(name)
                if(key.isEmpty()||key in next||!attempted.add(key)) continue
                if(asked>=MaxLookupsPerCall) break
                if(asked>0) delay(220)
                asked++
                val genre=ListeningGenres.itunesGenre(name)?.trim()?.takeIf{it.isNotEmpty()} ?: continue
                next[key]=genre
            }
            if(next!=current) {
                val snapshot=next.toMap()
                writeFile(context,snapshot)
                cache.value=snapshot
            }
            cache.value ?: current
        }
    }
    private fun loaded(context:Context):Map<String,String> = cache.value ?: readFile(context).also{cache.value=it}

    private fun readFile(context:Context):Map<String,String> {
        return try {
            val file=AtomicFile(File(context.filesDir,CacheFileName))
            val raw=file.openRead().use { stream->
                if(stream.channel.size()>MaxBytes) return emptyMap()
                stream.bufferedReader(Charsets.UTF_8).readText()
            }
            val json=JSONObject(raw)
            buildMap {
                val keys=json.keys()
                while(keys.hasNext()) {
                    val key=keys.next()
                    val name=keyOf(key)
                    val genre=json.optString(key).trim()
                    if(name.isNotEmpty()&&genre.isNotEmpty()) put(name,genre)
                }
            }
        } catch(_:Exception){emptyMap()}
    }

    private fun writeFile(context:Context,map:Map<String,String>) {
        try {
            val json=JSONObject()
            for((key,value) in map) json.put(key,value)
            val data=json.toString().toByteArray(Charsets.UTF_8)
            if(data.size>MaxBytes) return
            val file=AtomicFile(File(context.filesDir,CacheFileName))
            val output=file.startWrite()
            try { output.write(data);file.finishWrite(output) }
            catch(e:Exception){file.failWrite(output);throw e}
        } catch(_:Exception){}
    }
}
