package com.sovia.music.ui.component

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

@Composable
fun AutoResizeText(text:String,fontSizeRange:FontSizeRange,modifier:Modifier=Modifier,
    color:Color=Color.Unspecified,fontStyle:FontStyle?=null,fontWeight:FontWeight?=null,
    fontFamily:FontFamily?=null,letterSpacing:TextUnit=TextUnit.Unspecified,
    textDecoration:TextDecoration?=null,textAlign:TextAlign?=null,lineHeight:TextUnit=TextUnit.Unspecified,
    overflow:TextOverflow=TextOverflow.Clip,softWrap:Boolean=true,maxLines:Int=Int.MAX_VALUE,
    style:TextStyle=LocalTextStyle.current) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier) {
        val maximum=fontSizeRange.max.value
        val minimum=fontSizeRange.min.value
        val step=fontSizeRange.step.value
        var font by remember(text,fontSizeRange,constraints,style,fontWeight,fontFamily,maxLines,softWrap,letterSpacing,lineHeight){
            mutableFloatStateOf(maximum)
        }
        var ready by remember(text,fontSizeRange,constraints,style,fontWeight,fontFamily,maxLines,softWrap,letterSpacing,lineHeight){
            mutableStateOf(false)
        }
        Text(text=text,color=color,maxLines=maxLines,fontStyle=fontStyle,fontWeight=fontWeight,fontFamily=fontFamily,
            letterSpacing=letterSpacing,textDecoration=textDecoration,textAlign=textAlign,lineHeight=lineHeight,
            overflow=overflow,softWrap=softWrap,style=style,fontSize=font.sp,
            onTextLayout={ layout->
                if((layout.didOverflowHeight||(!softWrap&&layout.didOverflowWidth)) && font>minimum) {
                    val next=(font-step).coerceAtLeast(minimum)
                    if(next<font){font=next;ready=false}else ready=true
                }else ready=true
            },modifier=Modifier.drawWithContent{if(ready) drawContent()})
    }
}
data class FontSizeRange(val min:TextUnit,val max:TextUnit,val step:TextUnit=1.sp) {
    init {
        require(min.value.isFinite()&&max.value.isFinite()&&min.value>0&&min<max)
        require(step.value.isFinite()&&step.value>0)
    }
}
