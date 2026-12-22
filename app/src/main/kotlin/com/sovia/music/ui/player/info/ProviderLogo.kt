package com.sovia.music.ui.player.info

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.sovia.music.R
import com.sovia.music.importer.account.AccountService
import com.sovia.music.modules.SourceModules
import com.sovia.music.playback.PlayingFrom
import com.sovia.music.ui.screens.setup.onboarding.ProviderSquircle
import com.sovia.music.ui.screens.setup.onboarding.SquircleShape
import java.util.Locale

@Composable internal fun ProviderLogo(providerId:String,name:String,size:Dp) {
    if(!size.value.isFinite()||size.value<=0f) return
    val shape=Modifier.size(size).clip(SquircleShape)
    val service=when(providerId) {
        SourceModules.YouTubeId->AccountService.YOUTUBE_MUSIC
        "applemusic"->AccountService.APPLE_MUSIC
        else->null
    }
    if(service!=null) {ProviderSquircle(service=service,size=size);return}
    when(providerId) {
        "monochrome"->Image(painterResource(R.drawable.provider_monochrome),contentDescription=name,
            contentScale=ContentScale.Crop,modifier=shape)
        PlayingFrom.Device,PlayingFrom.Downloads->Box(shape.background(Color.White.copy(alpha=0.9f)),contentAlignment=Alignment.Center) {
            Icon(if(providerId==PlayingFrom.Device) Icons.Rounded.Smartphone else Icons.Rounded.DownloadDone,
                contentDescription=name,tint=Color.Black.copy(alpha=0.75f),modifier=Modifier.size(size*0.5f))
        }
        else->Box(shape.background(Color.White.copy(alpha=0.16f)),contentAlignment=Alignment.Center) {
            val text=name.trim().ifBlank{providerId}
            val initial=if(text.isEmpty()) "?" else String(Character.toChars(text.codePointAt(0))).uppercase(Locale.ROOT)
            Text(initial,color=Color.White,fontSize=(size.value*0.42f).sp,fontWeight=FontWeight.Bold)
        }
    }
}
