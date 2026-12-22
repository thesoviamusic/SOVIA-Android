package com.sovia.music.utils

import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import racra.compose.smooth_corner_rect_library.AbsoluteSmoothCornerShape

fun reportException(throwable:Throwable) {throwable.printStackTrace()}
fun listItemShape(index:Int,count:Int,radius:Dp=24.dp):Shape {
    if(count<=0||index !in 0 until count||!radius.value.isFinite()||radius.value<=0f) return RectangleShape
    val top=index==0
    val bottom=index==count-1
    if(!top&&!bottom) return RectangleShape
    val topRadius=if(top) radius else 0.dp
    val bottomRadius=if(bottom) radius else 0.dp
    val ts=if(top) 60 else 0
    val bs=if(bottom) 60 else 0
    return AbsoluteSmoothCornerShape(cornerRadiusTL=topRadius,smoothnessAsPercentTL=ts,
        cornerRadiusTR=topRadius,smoothnessAsPercentTR=ts,
        cornerRadiusBL=bottomRadius,smoothnessAsPercentBL=bs,
        cornerRadiusBR=bottomRadius,smoothnessAsPercentBR=bs)
}
