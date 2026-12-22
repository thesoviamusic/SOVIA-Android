package com.sovia.music.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.graphics.createBitmap
import androidx.media3.common.util.BitmapLoader
import coil3.imageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.guava.future
import timber.log.Timber

class CoilBitmapLoader(private val context:Context,private val scope:CoroutineScope):BitmapLoader {
    override fun supportsMimeType(mimeType:String)=mimeType.startsWith("image/",ignoreCase=true)
    private fun fallback()=createBitmap(64,64)
    private fun copy(bitmap:Bitmap):Bitmap {
        if(bitmap.isRecycled||bitmap.width<=0||bitmap.height<=0) return fallback()
        val longest=maxOf(bitmap.width,bitmap.height)
        if(longest<=MaxArtworkPx) return bitmap.copy(Bitmap.Config.ARGB_8888,false)?:fallback()
        val ratio=MaxArtworkPx.toDouble()/longest
        val resized=Bitmap.createScaledBitmap(bitmap,(bitmap.width*ratio).toInt().coerceAtLeast(1),
            (bitmap.height*ratio).toInt().coerceAtLeast(1),true)
        if(resized!==bitmap) return resized
        return bitmap.copy(Bitmap.Config.ARGB_8888,false)?:fallback()
    }
    override fun decodeBitmap(data:ByteArray):ListenableFuture<Bitmap> = scope.future(Dispatchers.IO) {
        try {
            val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
            BitmapFactory.decodeByteArray(data,0,data.size,bounds)
            if(bounds.outWidth<=0||bounds.outHeight<=0) return@future fallback()
            val longest=maxOf(bounds.outWidth,bounds.outHeight)
            var sample=1
            while(longest.toLong()/sample>MaxArtworkPx*2L) sample*=2
            val bitmap=BitmapFactory.decodeByteArray(data,0,data.size,BitmapFactory.Options().apply{inSampleSize=sample})
                ?:return@future fallback()
            try{copy(bitmap)}finally{bitmap.recycle()}
        }catch(e:CancellationException){throw e}catch(e:Exception){Timber.tag("CoilBitmapLoader").w(e,"Artwork decode failed");fallback()}
    }
    override fun loadBitmap(uri:Uri):ListenableFuture<Bitmap> = scope.future(Dispatchers.IO) {
        try {
            val request=ImageRequest.Builder(context).data(uri).size(MaxArtworkPx,MaxArtworkPx)
                .allowHardware(false).memoryCachePolicy(CachePolicy.DISABLED).build()
            val result=context.imageLoader.execute(request)
            if(result is SuccessResult) copy(result.image.toBitmap()) else fallback()
        }catch(e:CancellationException){throw e}catch(e:Exception){Timber.tag("CoilBitmapLoader").w(e,"Artwork load failed");fallback()}
    }
    private companion object {const val MaxArtworkPx=512}
}
