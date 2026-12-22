package com.sovia.music.ui.player.styles

import android.content.Context
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import androidx.annotation.RequiresApi
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.fetch.SourceFetchResult
import coil3.request.ImageRequest
import coil3.request.Options
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.util.Locale

private const val MaxSide=1080
private const val MaxEncodedBytes=32L*1024L*1024L
internal fun isMovingPicture(model:Any?):Boolean {
    val name=when(model){is File->model.name;is String->model.substringBefore('?').substringBefore('#');else->return false}
    return name.substringAfterLast('.', "").lowercase(Locale.ROOT) in setOf("gif","webp")
}
internal fun movingPictureRequest(context:Context,model:Any?):Any? {
    if(Build.VERSION.SDK_INT<Build.VERSION_CODES.P||!isMovingPicture(model)) return model
    return ImageRequest.Builder(context).data(model).decoderFactory(movingDecoder()).memoryCacheKey("moving:$model").build()
}
@RequiresApi(Build.VERSION_CODES.P)
private fun movingDecoder():Decoder.Factory=MovingPictureDecoder.Factory

@RequiresApi(Build.VERSION_CODES.P)
private class MovingPictureDecoder(private val result:SourceFetchResult):Decoder {
    override suspend fun decode():DecodeResult {
        val source=result.source.source()
        if(source.request(MaxEncodedBytes+1)) throw IOException("Animated cover exceeds decode limit")
        val bytes=source.readByteArray()
        var sampled=false
        val drawable=ImageDecoder.decodeDrawable(ImageDecoder.createSource(ByteBuffer.wrap(bytes))){decoder,info,_->
            val w=info.size.width
            val h=info.size.height
            if(w<=0||h<=0) throw IOException("Invalid animated cover dimensions")
            val scale=MaxSide.toDouble()/maxOf(w,h)
            if(scale<1.0) {
                sampled=true
                decoder.setTargetSize((w*scale).toInt().coerceAtLeast(1),(h*scale).toInt().coerceAtLeast(1))
            }
        }
        if(drawable is AnimatedImageDrawable) drawable.repeatCount=AnimatedImageDrawable.REPEAT_INFINITE
        return DecodeResult(image=drawable.asImage(),isSampled=sampled)
    }
    object Factory:Decoder.Factory {
        override fun create(result:SourceFetchResult,options:Options,imageLoader:ImageLoader):Decoder=MovingPictureDecoder(result)
    }
}
