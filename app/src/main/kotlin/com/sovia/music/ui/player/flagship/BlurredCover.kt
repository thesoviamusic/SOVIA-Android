package com.sovia.music.ui.player.flagship

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.request.transformations
import coil3.size.Size as CoilSize
import com.sovia.music.ui.component.DownscaledBlur
import com.sovia.music.ui.component.GlassState
import com.sovia.music.ui.component.drawGlassNode
import com.sovia.music.ui.component.glassNodeHasContent
import com.sovia.music.ui.player.BackdropBlurTransformation
import com.sovia.music.ui.player.ReflectionBlurPx
import com.sovia.music.ui.player.ReflectionPx
import com.sovia.music.ui.utils.resize

@Composable
fun BlurredCoverPicture(url:String?,modifier:Modifier=Modifier) {
    val source=url?.takeUnless{it.isBlank()} ?: return
    val context=LocalContext.current
    val image=remember(context,source) {
        ImageRequest.Builder(context).data(source.resize(ReflectionPx,ReflectionPx))
            .size(CoilSize(ReflectionPx,ReflectionPx)).allowHardware(false)
            .transformations(BackdropBlurTransformation(radiusPx=ReflectionBlurPx))
            .crossfade(false).build()
    }
    AsyncImage(model=image,contentDescription=null,contentScale=ContentScale.Crop,modifier=modifier)
}
@Composable
fun BlurredLiveCover(glass:GlassState,modifier:Modifier=Modifier) {
    if(Build.VERSION.SDK_INT<Build.VERSION_CODES.S) return
    val px=with(LocalDensity.current){28.dp.toPx()}
    if(!px.isFinite()||px<=0f) return
    DownscaledBlur(radius={px},tileMode=android.graphics.Shader.TileMode.CLAMP,mask=null,modifier=modifier){_->
        val node=glass.renderNode ?: return@DownscaledBlur
        if(glassNodeHasContent(node)) drawIntoCanvas{it.nativeCanvas.drawGlassNode(node)}
    }
}
