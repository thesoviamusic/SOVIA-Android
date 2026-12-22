package com.sovia.music.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.sovia.music.R
import com.sovia.music.constants.AudioQuality
import com.sovia.music.db.entities.FormatEntity
import com.sovia.music.playback.StreamFacts

@Composable
fun AudioFormatBadge(format:FormatEntity?,tint:Color,height:Dp,modifier:Modifier=Modifier,
    audioQuality:AudioQuality=AudioQuality.AUTO,fallbackId:String?=null) {
    if(!height.value.isFinite()||height.value<=0f) return
    val known=StreamFacts.codecOf(format?.mimeType,format?.codecs)
    val ext=fallbackId?.substringAfterLast('.')?.lowercase()
    val codec=known?:when(ext) {
        "flac"->"FLAC";"alac"->"ALAC";"m4a","aac"->"AAC";"opus","webm"->"OPUS";else->null
    }
    val image=when(codec) {
        "FLAC","ALAC"->if((format?.sampleRate?:0)>=48000) R.drawable.hi_res_flac else R.drawable.flac
        "AAC","HE-AAC"->R.drawable.aac
        "DOLBY ATMOS","E-AC-3","AC-3","AC-4"->R.drawable.dolby
        else->R.drawable.low_res_mp3
    }
    val width=height*when(image){R.drawable.low_res_mp3->107f/34f;R.drawable.aac->71f/34f;else->2.1f}
    Box(modifier.requiredSize(width,height),contentAlignment=Alignment.Center) {
        Image(painter=painterResource(image),contentDescription=codec?:stringResource(R.string.pc_audio_format_cd),
            colorFilter=if(tint==Color.Unspecified) null else ColorFilter.tint(tint),
            modifier=Modifier.requiredSize(width,height))
    }
}
