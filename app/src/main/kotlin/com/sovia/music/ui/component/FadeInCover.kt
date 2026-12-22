package com.sovia.music.ui.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter

@Composable
fun FadeInCover(url:String,modifier:Modifier=Modifier) {
    // Key the animation itself, not only the loaded flag, to avoid flashing a previous cover.
    key(url) {
        var ready by remember{mutableStateOf(false)}
        val opacity=animateFloatAsState(if(ready) 1f else 0f,
            animationSpec=tween(450,easing=FastOutSlowInEasing),label="cover_fade")
        AsyncImage(model=url,contentDescription=null,contentScale=ContentScale.Crop,
            onState={if(it is AsyncImagePainter.State.Success) ready=true},
            modifier=modifier.graphicsLayer{alpha=opacity.value})
    }
}
