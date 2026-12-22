package com.sovia.music.ui.player.video

import android.graphics.Bitmap
import android.os.Handler
import android.os.HandlerThread
import android.view.PixelCopy
import android.view.Surface
import android.view.TextureView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

internal object VideoFrameReader {
    private val handler by lazy {Handler(HandlerThread("VideoFrames").apply{start()}.looper)}
    suspend fun read(surface:Surface,into:Bitmap):Boolean=suspendCancellableCoroutine { done->
        if(!surface.isValid||into.isRecycled) {done.resume(false);return@suspendCancellableCoroutine}
        val task=Runnable {
            if(!done.isActive) return@Runnable
            try {
                PixelCopy.request(surface,into,{result->if(done.isActive) done.resume(result==PixelCopy.SUCCESS)},handler)
            }catch(_:Exception){if(done.isActive) done.resume(false)}
        }
        done.invokeOnCancellation{handler.removeCallbacks(task)}
        if(!handler.post(task)&&done.isActive) done.resume(false)
    }
}
internal class VideoFrameSampler(size:Int) {
    val bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888)
    private val gate=Mutex()
    private var misses=0
    private var lastSurface:Surface?=null
    suspend fun read(surface:Surface?,view:TextureView?):Boolean=gate.withLock {
        if(surface!==lastSurface){lastSurface=surface;misses=0}
        if(misses<4) {
            if(surface==null) return@withLock false
            if(VideoFrameReader.read(surface,bitmap)){misses=0;return@withLock true}
            if(++misses<4) return@withLock false
        }
        withContext(Dispatchers.Main.immediate) {
            view!=null&&view.isAvailable&&runCatching{view.getBitmap(bitmap)!=null}.getOrDefault(false)
        }
    }
}
