package com.sovia.music.ui.tv

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

internal val TvEase=CubicBezierEasing(0.2f,0f,0f,1f)

@Composable
internal fun Modifier.tvReveal(key:Any,seen:MutableSet<Any>,delayMillis:Int=0):Modifier {
    val first=remember(key,seen){key !in seen}
    val progress=remember(key,seen){Animatable(if(first) 0f else 1f)}
    LaunchedEffect(key,seen) {
        seen.add(key)
        if(progress.value<1f) progress.animateTo(1f,tween(520,delayMillis=delayMillis.coerceAtLeast(0),easing=TvEase))
    }
    return graphicsLayer {
        val p=progress.value.coerceIn(0f,1f)
        alpha=p;translationY=(1f-p)*28.dp.toPx()
    }
}

@Composable
internal fun Modifier.tvPopIn():Modifier {
    val progress=remember{Animatable(0f)}
    LaunchedEffect(Unit){progress.animateTo(1f,tween(260,easing=TvEase))}
    return graphicsLayer {
        val p=progress.value.coerceIn(0f,1f)
        alpha=p;scaleX=0.92f+0.08f*p;scaleY=scaleX
    }
}
@Composable
internal fun Modifier.tvRiseIn(delayMillis:Int=0,distance:Dp=220.dp):Modifier {
    val progress=remember{Animatable(0f)}
    LaunchedEffect(Unit) {
        delay(delayMillis.coerceAtLeast(0).toLong())
        progress.animateTo(1f,spring(dampingRatio=0.72f,stiffness=150f))
    }
    return graphicsLayer {
        val p=progress.value
        alpha=p.coerceIn(0f,1f)
        val pixels=distance.toPx()
        translationY=if(pixels.isFinite()) (1f-p)*pixels else 0f
    }
}
