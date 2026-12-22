package com.sovia.music.car

import android.content.Context
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.car.app.model.CarIcon
import androidx.core.graphics.drawable.IconCompat
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.request.transformations
import coil3.size.Size
import coil3.toBitmap
import coil3.transform.RoundedCornersTransformation
import com.sovia.music.R
import com.sovia.music.ui.utils.resize
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class CarImages(context: Context) {
    private val context=context.applicationContext
    private val cache=LruCache<String,CarIcon>(80)
    private val gate=Semaphore(6)
    val placeholder:CarIcon by lazy { icon(R.drawable.music_note) }

    suspend fun cover(url:String?):CarIcon {
        val key=url?.takeUnless{it.isBlank()} ?: return placeholder
        cache.get(key)?.let{return it}
        return gate.withPermit {
            cache.get(key)?.let{return@withPermit it}
            val loaded=withContext(Dispatchers.IO){load(key)}
            if(loaded!=null) cache.put(key,loaded)
            loaded ?: placeholder
        }
    }

    suspend fun covers(urls:List<String?>):List<CarIcon> = coroutineScope {
        val results=urls.distinct().associateWith{url->async{cover(url)}}
        urls.map{results.getValue(it).await()}
    }

    fun icon(@DrawableRes res:Int):CarIcon=
        CarIcon.Builder(IconCompat.createWithResource(context,res)).build()

    private suspend fun load(url:String):CarIcon? {
        return try {
            val request=ImageRequest.Builder(context).data(url.resize(320,320))
                .size(Size(320,320)).transformations(RoundedCornersTransformation(36f))
                .allowHardware(false).build()
            val bitmap=(context.imageLoader.execute(request) as? SuccessResult)?.image?.toBitmap()
                ?: return null
            CarIcon.Builder(IconCompat.createWithBitmap(bitmap)).build()
        } catch(e:CancellationException){throw e}
        catch(_:Exception){null}
    }
}
