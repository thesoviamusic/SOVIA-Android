package com.sovia.music.ui.player.flagship

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt

private const val ShadeTop=0.538f
private const val GlareTop=0.48f
private const val GlareFull=0.545f
private val ShadeStops=arrayOf(0f to Color.Transparent,0.46f to Color.Black.copy(alpha=0.24f),1f to Color.Black.copy(alpha=0.24f))
private fun fraction(value:Float)=if(value.isFinite()) value.coerceIn(0f,1f) else 0f

@Composable
fun ControlsShade(progressProvider:()->Float,maxHeight:Dp,fadeProvider:()->Float={1f},
    offsetProvider:()->Float={0f},glareProvider:()->Float={0f}) {
    val progress by rememberUpdatedState(progressProvider)
    val fade by rememberUpdatedState(fadeProvider)
    val glare by rememberUpdatedState(glareProvider)
    val offset by rememberUpdatedState(offsetProvider)
    val visible by remember{derivedStateOf{progress()>0.5f&&fraction(fade())>0f}}
    if(!visible||!maxHeight.value.isFinite()||maxHeight.value<=0f) return
    Spacer(Modifier.fillMaxWidth().height(maxHeight*(1f-GlareTop))
        .offset {
            val shift=offset().takeIf{it.isFinite()}?:0f
            IntOffset(0,(maxHeight.toPx()*GlareTop+shift).roundToInt())
        }.drawWithCache {
            val screen=size.height/(1f-GlareTop)
            val shade=Brush.verticalGradient(*ShadeStops,startY=screen*(ShadeTop-GlareTop),endY=size.height.coerceAtLeast(1f))
            val shine=Brush.verticalGradient(0f to Color.Transparent,1f to Color.Black.copy(alpha=0.3f),
                startY=0f,endY=(screen*(GlareFull-GlareTop)).coerceAtLeast(1f))
            onDrawBehind {
                val opacity=fraction((progress()-0.5f)/0.45f)*fraction(fade())
                if(opacity>0f) {
                    drawRect(shade,alpha=opacity)
                    val extra=fraction(glare())
                    if(extra>0.004f) drawRect(shine,alpha=opacity*extra)
                }
            }
        })
}
