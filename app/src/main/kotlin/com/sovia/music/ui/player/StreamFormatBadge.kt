package com.sovia.music.ui.player

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sovia.music.playback.StreamFacts
import com.sovia.music.ui.theme.InterFontFamily

@Composable
fun StreamFormatBadge(text:String,modifier:Modifier=Modifier,height:Dp=20.dp,color:Color=Color.White.copy(alpha=0.55f)) {
    if(text.isBlank()||!height.value.isFinite()||height.value<=0f) return
    val label=TextStyle(color=color,fontFamily=InterFontFamily,fontWeight=FontWeight.Medium,
        fontSize=with(LocalDensity.current){(height*0.5f).toSp()},letterSpacing=0.sp,
        platformStyle=PlatformTextStyle(includeFontPadding=false))
    Box(modifier.height(height).border(height*0.0625f,color,RoundedCornerShape(height*0.31f))
        .padding(horizontal=height*0.29f),contentAlignment=Alignment.Center) {
        Text(text=text,maxLines=1,softWrap=false,style=label)
    }
}
fun streamBadgeText(facts:StreamFacts?,showSampleRate:Boolean):String? {
    val codec=facts?.codec?.takeUnless{it.isBlank()} ?: return null
    val sample=facts.sampleRate?.takeIf{showSampleRate&&it>0} ?: return codec
    val tenths=(sample.toLong()+50)/100
    return "$codec · ${tenths/10},${tenths%10} KHz"
}
