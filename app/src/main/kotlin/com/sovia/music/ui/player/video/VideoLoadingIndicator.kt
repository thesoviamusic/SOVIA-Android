package com.sovia.music.ui.player.video

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun VideoLoadingIndicator(loading:Boolean,modifier:Modifier=Modifier,size:Dp=34.dp) {
    val opacity=remember{Animatable(0f)}
    var drawing by remember{mutableStateOf(false)}
    LaunchedEffect(loading) {
        if(loading) {
            if(!drawing) delay(350L)
            drawing=true
            opacity.animateTo(1f,tween(260,easing=FastOutSlowInEasing))
        } else {
            if(drawing) opacity.animateTo(0f,tween(200,easing=FastOutSlowInEasing))
            drawing=false
        }
    }
    if(!drawing||!size.value.isFinite()||size.value<=0f) return
    var elapsed by remember{mutableLongStateOf(0)}
    LaunchedEffect(Unit) {
        val start=withFrameMillis{it}
        while(true) withFrameMillis{elapsed=(it-start).coerceAtLeast(0L)}
    }
    Canvas(modifier.size(size).graphicsLayer {
        alpha=opacity.value
        scaleX=0.85f+0.15f*opacity.value;scaleY=scaleX
    }) {
        val stroke=minOf(2.6.dp.toPx(),this.size.minDimension/2f)
        if(stroke<=0f) return@Canvas
        val turns=elapsed.toDouble()/1100.0
        val sweep=360f*(0.12f+0.50f*(0.5f+0.5f*sin((turns*2.4)%(2*PI)).toFloat()))
        drawCircle(Color.Black.copy(alpha=0.28f),radius=this.size.minDimension/2+stroke*2.2f)
        val inset=stroke/2
        val arc=Size(this.size.width-stroke,this.size.height-stroke)
        drawCircle(Color.White.copy(alpha=0.18f),radius=arc.minDimension/2,style=Stroke(stroke))
        rotate(((turns%1.0)*360).toFloat()) {
            drawArc(Color.White,-90f,sweep,false,topLeft=Offset(inset,inset),size=arc,style=Stroke(stroke,cap=StrokeCap.Round))
        }
    }
}
