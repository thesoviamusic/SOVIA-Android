package com.sovia.music.ui.screens.library

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

@Composable
fun indexLandingUnderBar(): Dp=WindowInsets.statusBars.asPaddingValues().calculateTopPadding()+64.dp

class IndexGlide internal constructor(
    private val listState: LazyListState,
    private val scope: CoroutineScope,
    private val landingPx: Float,
    private val leadPx: Float,
) {
    private val motion=spring<Float>(dampingRatio=Spring.DampingRatioNoBouncy,stiffness=Spring.StiffnessMediumLow)
    private var task: Job?=null
    private var velocity=0f
    private var generation=0L

    fun glideTo(index: Int) {
        if(index<0||index>=listState.layoutInfo.totalItemsCount) return
        val carried=if(task?.isActive==true) velocity else 0f
        val ticket=++generation
        task?.cancel()
        task=scope.launch {
            try {
                val landing=(landingPx+listState.layoutInfo.viewportStartOffset).coerceAtLeast(0f)
                if(offset(index)==null) {
                    val direction=if(index>listState.firstVisibleItemIndex) 1f else -1f
                    listState.scrollToItem(index)
                    val current=offset(index) ?: return@launch
                    listState.scrollBy(current-landing-direction*leadPx)
                }
                val distance=(offset(index) ?: return@launch)-landing
                if(abs(distance)<1f) return@launch
                val speedLimit=abs(distance)*sqrt(Spring.StiffnessMediumLow)
                val initial=if(carried*distance>0f) carried.coerceIn(-speedLimit,speedLimit) else 0f
                listState.scroll {
                    var previous=0f
                    animate(0f,distance,initial,motion) { value,speed ->
                        scrollBy(value-previous)
                        previous=value
                        velocity=speed
                    }
                }
            } finally {
                if(ticket==generation) velocity=0f
            }
        }
    }
    private fun offset(index: Int)=listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index==index }?.offset?.toFloat()
}

@Composable
fun rememberIndexGlide(listState: LazyListState,landing: Dp=0.dp): IndexGlide {
    val scope=rememberCoroutineScope()
    val density=LocalDensity.current
    val target=with(density){landing.toPx()}
    val lead=with(density){220.dp.toPx()}
    return remember(listState,scope,target,lead){IndexGlide(listState,scope,target,lead)}
}
