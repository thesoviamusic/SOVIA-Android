package com.sovia.music.ui.component

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.*
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

object SettingsHighlight {
    var pending:String? by mutableStateOf(null)
    var active:String? by mutableStateOf(null)
}
class SettingsScroll(val state:ScrollState,val clearTop:Dp)
val LocalSettingsScroll=staticCompositionLocalOf<SettingsScroll?>{null}
class SettingsPlacement { var coords:LayoutCoordinates?=null }

suspend fun SettingsScroll.reveal(target:LayoutCoordinates,density:Density) {
    if(!target.isAttached) return
    val top=target.positionInRoot().y
    val inset=with(density){clearTop.toPx()}
    if(!top.isFinite()||!inset.isFinite()) return
    val limit=state.maxValue.coerceAtLeast(0)
    val destination=(state.value.toDouble()+top-inset).coerceIn(0.0,limit.toDouble()).roundToInt()
    if(destination!=state.value) state.animateScrollTo(destination)
}
