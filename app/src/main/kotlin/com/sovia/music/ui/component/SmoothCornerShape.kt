package com.sovia.music.ui.component

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.*

@Immutable
data class SmoothCornerShape(val radius:Dp,val exponent:Float=4f):Shape {
    override fun createOutline(size:Size,layoutDirection:LayoutDirection,density:Density):Outline {
        val w=size.width.coerceAtLeast(0f)
        val h=size.height.coerceAtLeast(0f)
        val r=with(density){radius.toPx()}.takeIf{it.isFinite()}?.coerceIn(0f,minOf(w,h)/2f)?:0f
        if(r<=0f) return Outline.Rectangle(Rect(0f,0f,w,h))
        val power=2.0/(exponent.takeIf{it.isFinite()&&it>0f}?:4f)
        val a=FloatArray(13)
        val b=FloatArray(13)
        for(i in 0..12) {
            val angle=PI*i/24.0
            a[i]=(r*abs(cos(angle)).pow(power)).toFloat()
            b[i]=(r*abs(sin(angle)).pow(power)).toFloat()
        }
        return Outline.Generic(Path().apply {
            moveTo(r,0f)
            lineTo(w-r,0f)
            for(i in 1..12) lineTo(w-r+b[i],r-a[i])
            lineTo(w,h-r)
            for(i in 1..12) lineTo(w-r+a[i],h-r+b[i])
            lineTo(r,h)
            for(i in 1..12) lineTo(r-b[i],h-r+a[i])
            lineTo(0f,r)
            for(i in 1..12) lineTo(r-a[i],r-b[i])
            close()
        })
    }
}
