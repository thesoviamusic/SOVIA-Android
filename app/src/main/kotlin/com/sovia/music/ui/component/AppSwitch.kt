package com.sovia.music.ui.component

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

private val TrackWidth=52.dp
private val TrackHeight=32.dp
private val ThumbSize=24.dp
private val ThumbInset=(TrackHeight-ThumbSize)/2
private val Grey=Color(0xFF8E8E93)
private val TrackShape=RoundedCornerShape(50)
private data class SwitchState(val checked:Boolean,val enabled:Boolean) {
    val opacity get()=if(enabled) 1f else 0.38f
}

@Composable
fun AppSwitch(checked:Boolean,onCheckedChange:((Boolean)->Unit)?,modifier:Modifier=Modifier,
    enabled:Boolean=true,thumbContent:(@Composable ()->Unit)?=null) {
    val transition=updateTransition(SwitchState(checked,enabled),label="AppSwitch")
    val track by transition.animateColor(transitionSpec={tween(150)},label="trackColor"){
        if(it.checked) Grey.copy(alpha=it.opacity) else Color.Transparent
    }
    val border by transition.animateColor(transitionSpec={tween(150)},label="borderColor"){
        if(it.checked) Color.Transparent else Grey.copy(alpha=0.45f*it.opacity)
    }
    val thumb by transition.animateColor(transitionSpec={tween(150)},label="thumbColor"){
        (if(it.checked) Color.White else Grey).copy(alpha=it.opacity)
    }
    val offset by transition.animateDp(transitionSpec={tween(150)},label="thumbOffset"){
        if(it.checked) TrackWidth-ThumbSize-ThumbInset else ThumbInset
    }
    Box(modifier.size(TrackWidth,TrackHeight)
        .toggleable(value=checked,enabled=enabled&&onCheckedChange!=null,role=Role.Switch,
            onValueChange={onCheckedChange?.invoke(it)})
        .clip(TrackShape).background(track).border(1.dp,border,TrackShape)) {
        Box(Modifier.align(Alignment.CenterStart).offset(x=offset).size(ThumbSize)
            .clip(CircleShape).background(thumb),contentAlignment=Alignment.Center) {
            thumbContent?.invoke()
        }
    }
}
