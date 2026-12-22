package com.sovia.music.ui.player.customize

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage

@Composable
fun ZoomedCover(model:Any?,zoom:()->Float,modifier:Modifier=Modifier) {
    var picture by remember(model){mutableStateOf(Size.Unspecified)}
    Box(modifier.clipToBounds()) {
        AsyncImage(model=model,contentDescription=null,contentScale=ContentScale.Fit,
            onSuccess={picture=it.painter.intrinsicSize},
            modifier=Modifier.fillMaxSize().graphicsLayer {
                val value=zoom()
                val t=if(value.isFinite()) value.coerceIn(0f,1f) else 0f
                val scale=1f+(fillScale(picture,size)-1f)*t
                scaleX=scale;scaleY=scale
            })
    }
}

internal fun fillScale(picture:Size,box:Size):Float {
    if(!picture.isSpecified||!box.isSpecified) return 1f
    val values=listOf(picture.width,picture.height,box.width,box.height)
    if(values.any{!it.isFinite()||it<=0f}) return 1f
    val aspect=(box.width.toDouble()*picture.height)/(box.height.toDouble()*picture.width)
    val factor=if(aspect>=1) aspect else 1/aspect
    return factor.toFloat().takeIf{it.isFinite()} ?: 1f
}
