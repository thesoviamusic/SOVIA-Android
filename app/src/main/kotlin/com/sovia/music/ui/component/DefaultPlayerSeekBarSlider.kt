package com.sovia.music.ui.component

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun DefaultPlayerSeekBarSlider(
    value:Float,onValueChange:(Float)->Unit,modifier:Modifier=Modifier,
    valueRange:ClosedFloatingPointRange<Float>,steps:Int=0,enabled:Boolean=true,
) {
    val interaction=remember{MutableInteractionSource()}
    val dragging by interaction.collectIsDraggedAsState()
    val pressing by interaction.collectIsPressedAsState()
    val base=MaterialTheme.colorScheme.onSurface
    val low=valueRange.start
    val high=valueRange.endInclusive
    val valid=low.isFinite()&&high.isFinite()&&high>low
    val range=if(valid) valueRange else 0f..1f
    val current=if(value.isFinite()&&valid) value.coerceIn(range) else range.start
    Slider(value=current,onValueChange={if(valid) onValueChange(it)},valueRange=range,
        steps=steps.coerceAtLeast(0),enabled=enabled&&valid,interactionSource=interaction,
        thumb={Spacer(Modifier.size(0.dp))},
        track={state->
            val span=range.endInclusive-range.start
            SeekBarTrack(style=SeekBarStyle.DEFAULT,fraction=((state.value-range.start)/span).coerceIn(0f,1f),
                activeColor=if(enabled&&valid) base else base.copy(alpha=0.38f),
                inactiveColor=base.copy(alpha=if(enabled&&valid) 0.20f else 0.12f),
                animateWave=false,active=dragging||pressing)
        },modifier=modifier.fillMaxWidth().height(28.dp))
}
