package com.sovia.music.ui.player.flagship

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import com.sovia.music.ui.player.CarouselPictures
import com.sovia.music.ui.player.SongCarousel

@Composable
fun CoverVeil(carousel:SongCarousel?,playingUrl:String?,live:AmbientColors,alpha:()->Float,modifier:Modifier=Modifier) {
    CarouselPictures(carousel=carousel,fallbackUrl=playingUrl,modifier=modifier){url,_->
        VeilPage(url,if(url==playingUrl) live else null,alpha)
    }
}
@Composable
private fun VeilPage(url:String?,live:AmbientColors?,alpha:()->Float) {
    val own=rememberAmbientColors()
    FollowPicture(own,url)
    val currentLive by rememberUpdatedState(live)
    val currentAlpha by rememberUpdatedState(alpha)
    Spacer(Modifier.fillMaxSize().drawWithCache {
        val source=currentLive?.takeIf{it.isLive}?:own
        val color=source.seam()
        val brush=Brush.verticalGradient(0f to color.copy(alpha=0f),0.3f to color.copy(alpha=0f),1f to color.copy(alpha=0.7f))
        onDrawBehind {
            val opacity=currentAlpha()
            if(opacity.isFinite()&&opacity>0.004f) drawRect(brush,alpha=opacity.coerceAtMost(1f))
        }
    })
}
