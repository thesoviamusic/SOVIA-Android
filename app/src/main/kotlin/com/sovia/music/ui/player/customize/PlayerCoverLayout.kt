package com.sovia.music.ui.player.customize

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sovia.music.constants.PlayerCoverStyle

const val CoverRegionFraction=0.63f
const val MinCoverRegionFraction=0.42f
const val MaxCoverRegionFraction=0.74f
@Immutable data class CoverArtBox(val x:Dp,val y:Dp,val width:Dp,val height:Dp)
class CoverBoxF(val x:Float,val y:Float,val width:Float,val height:Float)

fun coverArtBoxF(boxed:Boolean,width:Float,height:Float,statusTop:Float,unit:Float,offset:Float=0f):CoverBoxF {
    if(!width.isFinite()||!height.isFinite()||width<=0f||height<=0f) return CoverBoxF(0f,0f,0f,0f)
    val density=unit.takeIf{it.isFinite()&&it>0f} ?: 1f
    val movement=offset.takeIf{it.isFinite()} ?: 0f
    val normal=height*CoverRegionFraction
    val bottom=(normal+movement).coerceIn(height*MinCoverRegionFraction,height*MaxCoverRegionFraction)
    if(!boxed) return CoverBoxF(0f,0f,width,bottom)
    val top=((statusTop.takeIf{it.isFinite()}?:0f).coerceAtLeast(0f)+16f*density).coerceAtMost(bottom)
    val available=(bottom-top-8f*density).coerceAtLeast(0f)
    val reference=(width-48f*density).coerceIn(0f,available)
    val scaled=reference*(bottom/normal)
    val limit=if(movement>0f) minOf(available,maxOf(reference,width-24f*density)) else available
    val side=scaled.coerceIn(0f,minOf(width,limit))
    return CoverBoxF((width-side)/2f, maxOf(top,(bottom-side)/2f),side,side)
}
fun coverArtBox(style:PlayerCoverStyle,maxWidth:Dp,maxHeight:Dp,statusBarTop:Dp,offset:Dp=0.dp):CoverArtBox {
    val box=coverArtBoxF(style.usesBoxedStage,maxWidth.value,maxHeight.value,statusBarTop.value,1f,offset.value)
    return CoverArtBox(box.x.dp,box.y.dp,box.width.dp,box.height.dp)
}
