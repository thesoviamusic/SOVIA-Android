package com.sovia.music.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.transformations
import com.sovia.music.ui.player.BackdropBlurTransformation
import com.sovia.music.ui.utils.fadingEdge
import com.sovia.music.ui.utils.resize

@Composable
fun OnlineBlur(thumbnailUrl:String?,modifier:Modifier=Modifier) {
    val context=LocalContext.current
    val image=remember(context,thumbnailUrl) {
        thumbnailUrl?.takeUnless{it.isBlank()}?.let { url->
            ImageRequest.Builder(context).data(url.resize(48,48)).size(48,48)
                .allowHardware(false).transformations(BackdropBlurTransformation(radiusPx=4)).build()
        }
    }
    val tint=MaterialTheme.colorScheme.surface.copy(alpha=0.6f)
    val gradient=remember(tint){Brush.verticalGradient(listOf(Color.Transparent,tint))}
    Box(modifier) {
        if(image!=null) AsyncImage(model=image,contentDescription=null,contentScale=ContentScale.Crop,
            modifier=Modifier.fillMaxSize().fadingEdge(bottom=200.dp))
        Box(Modifier.fillMaxSize().background(gradient))
    }
}
