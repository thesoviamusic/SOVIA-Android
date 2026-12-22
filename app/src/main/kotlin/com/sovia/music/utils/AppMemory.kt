package com.sovia.music.utils

import android.content.ComponentCallbacks2
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import coil3.SingletonImageLoader
import com.sovia.music.lyrics.LyricsUtils
import com.sovia.music.ui.component.BlurEffectCache
import com.sovia.music.ui.player.video.YouTubeVideoSessions
import com.sovia.music.utils.cipher.CipherDeobfuscator
import com.sovia.music.utils.sabr.EjsNTransformSolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

object AppMemory {
    private val listeners=CopyOnWriteArrayList<(Int)->Unit>()
    fun register(listener:(Int)->Unit):()->Unit {
        listeners.add(listener)
        val closed=AtomicBoolean(false)
        return {if(closed.compareAndSet(false,true)) listeners.remove(listener)}
    }
    @Suppress("DEPRECATION")
    fun onTrimMemory(context:Context,level:Int,scope:CoroutineScope) {
        when {
            level>=ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                safely{SingletonImageLoader.get(context).memoryCache?.clear()}
                releaseHiddenUi(scope)
            }
            level>=ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                safely{SingletonImageLoader.get(context).memoryCache?.let{it.trimToSize(it.size/2)}}
                safely{LyricsUtils.releaseKuromoji()}
                scope.launch(Dispatchers.IO){safely{SQLiteDatabase.releaseMemory()}}
            }
        }
        notify(level)
    }
    @Suppress("DEPRECATION")
    fun onWindowHidden(context:Context,scope:CoroutineScope) {
        safely{SingletonImageLoader.get(context).memoryCache?.let{it.trimToSize(it.size/4)}}
        releaseHiddenUi(scope)
        notify(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
    }
    private fun notify(level:Int) {for(listener in listeners) safely{listener(level)}}
    private inline fun safely(action:()->Unit){try{action()}catch(e:Exception){reportException(e)}}
    private fun releaseHiddenUi(scope:CoroutineScope) {
        safely{BlurEffectCache.clear()}
        safely{YouTubeVideoSessions.releaseIdle()}
        safely{LyricsUtils.releaseKuromoji()}
        safely{ArtistPageCache.clear()}
        safely{SongVersions.trimMemory()}
        safely{com.sovia.music.ui.player.info.SongAboutLoader.trimMemory()}
        safely{com.sovia.music.canvas.SpotifyCanvasProvider.trimMemory()}
        safely{com.sovia.music.ui.player.CanvasLookupStore.trimMemory()}
        safely{PlaybackLogManager.trimMemory()}
        scope.launch(Dispatchers.Main) {
            safely{YTPlayerUtils.releaseWebViews()}
            safely{CipherDeobfuscator.releaseWebView()}
            safely{EjsNTransformSolver.close()}
        }
        scope.launch(Dispatchers.IO) {
            safely{YTPlayerUtils.trimMemory()}
            safely{AppProxy.connectionPool.evictAll()}
            safely{SQLiteDatabase.releaseMemory()}
        }
    }
}
