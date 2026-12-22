package com.sovia.music.ui.component.shimmer

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.valentinilk.shimmer.defaultShimmerTheme
import com.valentinilk.shimmer.shimmer

@Composable
fun ShimmerHost(
    modifier:Modifier=Modifier,horizontalAlignment:Alignment.Horizontal=Alignment.Start,
    verticalArrangement:Arrangement.Vertical=Arrangement.Top,content:@Composable ColumnScope.()->Unit,
) {
    val mask=Modifier.shimmer().graphicsLayer(alpha=0.99f).drawWithCache {
        val fade=Brush.verticalGradient(listOf(Color.Black,Color.Transparent),endY=size.height.coerceAtLeast(1f))
        onDrawWithContent{drawContent();drawRect(fade,blendMode=BlendMode.DstIn)}
    }
    Column(modifier.then(mask),verticalArrangement=verticalArrangement,horizontalAlignment=horizontalAlignment,content=content)
}
val ShimmerTheme=defaultShimmerTheme.copy(
    animationSpec=infiniteRepeatable(tween(800,delayMillis=250,easing=LinearEasing),RepeatMode.Restart),
    shaderColors=listOf(0.25f,0.50f,0.25f).map{Color.Unspecified.copy(alpha=it)},
)
