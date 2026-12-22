package com.sovia.music.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun PinnedBottomScaffold(modifier:Modifier=Modifier,scrimColor:Color=Color(0xFF161616),scrimExtraHeight:Dp=32.dp,
    bottomBar:@Composable ()->Unit,content:@Composable ColumnScope.()->Unit) {
    val scroll=rememberScrollState()
    var barPixels by remember{mutableIntStateOf(0)}
    val barHeight=with(LocalDensity.current){barPixels.toDp()}
    val overflowing by remember(scroll){derivedStateOf{scroll.maxValue>0&&scroll.maxValue!=Int.MAX_VALUE}}
    val gradient=remember(scrimColor){Brush.verticalGradient(0f to Color.Transparent,0.35f to scrimColor.copy(alpha=0.85f),1f to scrimColor)}
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            content()
            Spacer(Modifier.height(barHeight))
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged{barPixels=it.height}) {
            if(overflowing) Spacer(Modifier.matchParentSize().background(gradient))
            bottomBar()
        }
    }
}
