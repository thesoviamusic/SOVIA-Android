package com.sovia.music.ui.utils

import androidx.compose.animation.core.*
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun appBarScrollBehavior(state:TopAppBarState=rememberTopAppBarState(),canScroll:()->Boolean={true},
    snapAnimationSpec:AnimationSpec<Float>?=spring(stiffness=Spring.StiffnessMediumLow),
    flingAnimationSpec:DecayAnimationSpec<Float>?=rememberSplineBasedDecay()):TopAppBarScrollBehavior {
    val current by rememberUpdatedState(canScroll)
    return remember(state,snapAnimationSpec,flingAnimationSpec) {
        AppBarScrollBehavior(state,snapAnimationSpec,flingAnimationSpec){current()}
    }
}
@ExperimentalMaterial3Api
class AppBarScrollBehavior(override val state:TopAppBarState,override val snapAnimationSpec:AnimationSpec<Float>?,
    override val flingAnimationSpec:DecayAnimationSpec<Float>?,val canScroll:()->Boolean={true}):TopAppBarScrollBehavior {
    override val isPinned=true
    override var nestedScrollConnection:NestedScrollConnection=object:NestedScrollConnection {
        override fun onPostScroll(consumed:Offset,available:Offset,source:NestedScrollSource):Offset {
            if(!canScroll()||!consumed.y.isFinite()) return Offset.Zero
            val height=state.heightOffset
            val content=(state.contentOffset+consumed.y).takeIf{it.isFinite()}?:0f
            state.contentOffset=if((height==0f||height==state.heightOffsetLimit)&&consumed.y==0f&&available.y>0f) 0f else content
            state.heightOffset=height+consumed.y
            return Offset.Zero
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
suspend fun TopAppBarState.resetHeightOffset() {
    val initial=heightOffset
    if(!initial.isFinite()) {heightOffset=0f;return}
    if(initial!=0f) animate(initialValue=initial,targetValue=0f){value,_->heightOffset=value}
}
