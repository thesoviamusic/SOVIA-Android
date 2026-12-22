package com.sovia.music.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

private fun safeFraction(value:Float)=if(value.isFinite()) value.coerceIn(0f,1f) else 0f
@Composable
fun BigSeekBar(
    progressProvider:()->Float,onProgressChange:(Float)->Unit,modifier:Modifier=Modifier,
    background:Color=MaterialTheme.colorScheme.surfaceTint.copy(alpha=0.13f),
    color:Color=MaterialTheme.colorScheme.primary,
) {
    val progress by rememberUpdatedState(progressProvider)
    val change by rememberUpdatedState(onProgressChange)
    Canvas(modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(16.dp)).pointerInput(Unit) {
        var target=0f
        detectHorizontalDragGestures(
            onDragStart={target=safeFraction(progress())},
            onHorizontalDrag={event,delta->
                if(size.width>0&&delta.isFinite()) {
                    event.consume()
                    target=safeFraction(target+delta*1.2f/size.width)
                    change(target)
                }
            },
        )
    }) {
        drawRect(background)
        drawRect(color,size=size.copy(width=size.width*safeFraction(progress())))
    }
}
