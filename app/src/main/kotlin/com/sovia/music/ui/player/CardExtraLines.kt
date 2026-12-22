package com.sovia.music.ui.player

import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val ExtraLinesTuck=10.dp
private val ExtraLineFade=14.dp
@Composable
internal fun CardExtraLines(growthProvider:()->Float,modifier:Modifier=Modifier,startProvider:()->Float={0f},
    content:@Composable ()->Unit) {
    Layout(content=content,modifier=modifier.offset(y=-ExtraLinesTuck)){measurables,constraints->
        val fade=ExtraLineFade.toPx().coerceAtLeast(1f)
        val children=measurables.map{it.measure(constraints.copy(minWidth=0,minHeight=0,maxHeight=Constraints.Infinity))}
        val height=children.sumOf{it.height.toLong()}.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val width=if(constraints.hasBoundedWidth) constraints.maxWidth else children.maxOfOrNull{it.width}?:0
        layout(width.coerceIn(constraints.minWidth,constraints.maxWidth),height.coerceIn(constraints.minHeight,constraints.maxHeight)) {
            var y=0
            for(child in children) {
                val bottom=(y.toLong()+child.height).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                child.placeWithLayer(0,y) {
                    val progress=(growthProvider()-startProvider()-bottom)/fade+1f
                    alpha=if(progress.isFinite()) progress.coerceIn(0f,1f) else 0f
                }
                y=bottom
            }
        }
    }
}
@Composable
internal fun CardExtraLine(text:String,alpha:Float,bold:Boolean=false,italic:Boolean=false,modifier:Modifier=Modifier) {
    Text(text=text,style=MaterialTheme.typography.bodyMedium.copy(fontSize=13.sp,lineHeight=17.sp),
        fontWeight=if(bold) FontWeight.SemiBold else FontWeight.Medium,
        fontStyle=if(italic) FontStyle.Italic else FontStyle.Normal,
        color=Color.White.copy(alpha=if(alpha.isFinite()) alpha.coerceIn(0f,1f) else 0f),
        maxLines=1,softWrap=false,overflow=TextOverflow.Ellipsis,modifier=modifier)
}
