package com.sovia.music.ui.component

import android.content.Context
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.CachePolicy
import coil3.toBitmap
import com.sovia.music.ui.theme.PlayerColorExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class GradientKey(val url:String,val fallback:Int)
private val readGradients=LruCache<GradientKey,List<Color>>(96)

@Composable
fun AlbumGradient(thumbnailUrl:String?,modifier:Modifier=Modifier) {
    val context=LocalContext.current.applicationContext
    val surface=MaterialTheme.colorScheme.surface
    val fallback=MaterialTheme.colorScheme.primaryContainer.toArgb()
    val key=thumbnailUrl?.takeUnless{it.isBlank()}?.let{GradientKey(it,fallback)}
    val cached=remember(key){key?.let(readGradients::get)}
    var colors by remember(key){mutableStateOf(cached.orEmpty())}
    val progress=remember(key){Animatable(if(cached==null) 0f else 1f)}
    LaunchedEffect(key) {
        if(key==null||colors.isNotEmpty()) return@LaunchedEffect
        val found=readGradients.get(key)?:withContext(Dispatchers.IO){extract(context,key)}
        if(found.isEmpty()) return@LaunchedEffect
        readGradients.put(key,found)
        colors=found
        progress.animateTo(1f,tween(800))
    }
    Box(modifier.drawBehind {
        val t=progress.value
        val first=colors.getOrNull(0)?.copy(alpha=0.5f)?:surface
        val second=colors.getOrNull(1)?.copy(alpha=0.3f)?:surface
        drawRect(Brush.verticalGradient(0f to lerp(surface,first,t),0.5f to lerp(surface,second,t),1f to surface))
    })
}
private suspend fun extract(context:Context,key:GradientKey):List<Color> {
    return try {
        val request=ImageRequest.Builder(context).data(key.url).size(100,100).allowHardware(false)
            .memoryCachePolicy(CachePolicy.DISABLED).build()
        val bitmap=context.imageLoader.execute(request).image?.toBitmap()?:return emptyList()
        withContext(Dispatchers.Default) {
            val palette=Palette.from(bitmap).maximumColorCount(8).resizeBitmapArea(10000).generate()
            PlayerColorExtractor.extractGradientColors(palette=palette,fallbackColor=key.fallback)
        }
    }catch(e:CancellationException){throw e}catch(_:Exception){emptyList()}
}
