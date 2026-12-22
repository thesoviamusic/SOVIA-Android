package com.sovia.music.ui.player.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun LineSlider(value:Float,onValueChange:(Float)->Unit,modifier:Modifier=Modifier,trackHeight:Dp=6.dp,
    touchHeight:Dp=28.dp,activeColor:Color=Color.White,inactiveColor:Color=Color.White.copy(alpha=0.22f)) {
    val report by rememberUpdatedState(onValueChange)
    val fraction=if(value.isFinite()) value.coerceIn(0f,1f) else 0f
    val shape=RoundedCornerShape(50)
    Box(modifier.fillMaxWidth().height(touchHeight)
        .pointerInput(Unit){detectTapGestures{if(size.width>0) report((it.x/size.width).coerceIn(0f,1f))}}
        .pointerInput(Unit){
            fun update(x:Float){if(size.width>0&&x.isFinite()) report((x/size.width).coerceIn(0f,1f))}
            detectHorizontalDragGestures(onDragStart={update(it.x)},onHorizontalDrag={change,_->change.consume();update(change.position.x)})
        },contentAlignment=Alignment.CenterStart) {
        Box(Modifier.fillMaxWidth().height(trackHeight).clip(shape).background(inactiveColor))
        Box(Modifier.fillMaxWidth(fraction).height(trackHeight).clip(shape).background(activeColor))
    }
}
