package com.sovia.music.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.sovia.music.constants.ThumbnailCornerRadius

private val DiceDots=listOf(-1 to -1,1 to -1,0 to 0,-1 to 1,1 to 1)
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RandomizeGridItem(isLoading:Boolean,onClick:()->Unit,modifier:Modifier=Modifier) {
    val spread by animateFloatAsState(if(isLoading) 0f else 1f,tween(600),label="dotOffset")
    val loading by animateFloatAsState(if(isLoading) 1f else 0f,tween(400),label="loadingAlpha")
    val palette=MaterialTheme.colorScheme
    Box(modifier.aspectRatio(1f).clip(RoundedCornerShape(ThumbnailCornerRadius)).background(palette.secondaryContainer)
        .clickable(enabled=!isLoading,onClick=onClick),contentAlignment=Alignment.Center) {
        for((x,y) in DiceDots) {
            Box(Modifier.align(Alignment.Center).offset(24.dp*(x*spread),24.dp*(y*spread))
                .size(14.dp).clip(CircleShape).background(palette.onSecondaryContainer))
        }
        if(loading>0f) Box(Modifier.alpha(loading)) {
            LoadingIndicator(modifier=Modifier.size(48.dp),color=palette.onSecondaryContainer)
        }
    }
}
