package com.sovia.music.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSliderTrack(sliderState:SliderState,modifier:Modifier=Modifier,colors:SliderColors=SliderDefaults.colors(),
    trackHeight:Dp=10.dp) {
    Canvas(modifier.fillMaxWidth().height(trackHeight)) {
        val bounds=sliderState.valueRange
        val range=bounds.endInclusive-bounds.start
        val fraction=if(range.isFinite()&&range>0f&&sliderState.value.isFinite())
            ((sliderState.value-bounds.start)/range).coerceIn(0f,1f) else 0f
        val rtl=layoutDirection==LayoutDirection.Rtl
        fun point(t:Float)=Offset(size.width*(if(rtl) 1f-t else t),center.y)
        val stroke=trackHeight.toPx()
        drawLine(colors.inactiveTrackColor,point(0f),point(1f),stroke,StrokeCap.Round)
        drawLine(colors.activeTrackColor,point(0f),point(fraction),stroke,StrokeCap.Round)
        val steps=sliderState.steps
        if(steps>0) {
            val intervals=steps.toLong()+1
            val stride=(intervals/4096).coerceAtLeast(1)
            var i=0L
            while(i<=intervals) {
                val tick=i.toFloat()/intervals.toFloat()
                drawCircle(if(tick>fraction) colors.inactiveTickColor else colors.activeTickColor,1.dp.toPx(),point(tick))
                if(i==intervals) break
                i=(i+stride).coerceAtMost(intervals)
            }
        }
    }
}
