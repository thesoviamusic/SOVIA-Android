package com.sovia.music.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.launch

private const val DefaultMaxTilt=7f
private const val DefaultPressedScale=0.97f
private val TiltSpring=spring<Float>(dampingRatio=Spring.DampingRatioNoBouncy,stiffness=420f)

fun Modifier.press3D(maxTilt:Float=DefaultMaxTilt,pressedScale:Float=DefaultPressedScale,enabled:Boolean=true,
    origin:TransformOrigin=TransformOrigin.Center):Modifier=composed {
    if(!enabled) return@composed this
    val scope=rememberCoroutineScope()
    val press=remember{Animatable(0f)}
    var position by remember{mutableStateOf(Offset.Zero)}
    var dimensions by remember{mutableStateOf(IntSize.Zero)}
    this.pointerInput(Unit) {
        var job:kotlinx.coroutines.Job?=null
        try {
            awaitPointerEventScope {
                while(true) {
                    val start=awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull{it.pressed}?:continue
                    dimensions=size
                    position=if(size.width>0&&size.height>0) Offset(
                        (2f*start.position.x/size.width-1).coerceIn(-1f,1f),
                        (2f*start.position.y/size.height-1).coerceIn(-1f,1f)) else Offset.Zero
                    job?.cancel();job=scope.launch{press.animateTo(1f,TiltSpring)}
                    do {val event=awaitPointerEvent(PointerEventPass.Initial)} while(event.changes.any{it.pressed})
                    job?.cancel();job=scope.launch{press.animateTo(0f,TiltSpring)}
                }
            }
        } finally {job?.cancel();scope.launch{press.snapTo(0f)}}
    }.graphicsLayer {
        val t=press.value.coerceIn(0f,1f)
        val tilt=maxTilt.takeIf{it.isFinite()}?:DefaultMaxTilt
        val target=pressedScale.takeIf{it.isFinite()}?:DefaultPressedScale
        val scale=1f+(target-1f)*t
        scaleX=scale;scaleY=scale
        rotationX=-position.y*tilt*t;rotationY=position.x*tilt*t
        cameraDistance=(dimensions.width.takeIf{it>0}?.toFloat()?:1000f)*3f
        transformOrigin=origin
    }
}
