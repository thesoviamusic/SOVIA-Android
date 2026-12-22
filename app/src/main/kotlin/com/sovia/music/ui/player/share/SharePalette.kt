package com.sovia.music.ui.player.share

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal suspend fun coverPalette(context:Context,thumbnailUrl:String?):List<Color> = withContext(Dispatchers.IO) {
    val fallback=listOf(Color(0xFF3A3A3C),Color(0xFF242426))
    if(thumbnailUrl.isNullOrBlank()) return@withContext fallback
    try {
        val request=ImageRequest.Builder(context).data(thumbnailUrl).size(128).allowHardware(false).build()
        val bitmap=context.imageLoader.execute(request).image?.toBitmap() ?: return@withContext fallback
        val palette=Palette.from(bitmap).maximumColorCount(16).generate()
        val preferred=listOfNotNull(palette.vibrantSwatch,palette.dominantSwatch,palette.darkVibrantSwatch,
            palette.mutedSwatch,palette.lightVibrantSwatch,palette.darkMutedSwatch)
        val colors=LinkedHashMap<Int,Color>()
        val hsv=FloatArray(3)
        for(swatch in preferred+palette.swatches.sortedByDescending{it.population}) {
            android.graphics.Color.colorToHSV(swatch.rgb,hsv)
            hsv[1]=hsv[1].coerceIn(0.12f,0.85f)
            hsv[2]=hsv[2].coerceIn(0.22f,0.62f)
            val rgb=android.graphics.Color.HSVToColor(hsv)
            colors.putIfAbsent(rgb,Color(rgb))
            if(colors.size==6) break
        }
        colors.values.toList().ifEmpty{fallback}
    } catch(e:CancellationException) { throw e }
    catch(_:Exception) { fallback }
}
