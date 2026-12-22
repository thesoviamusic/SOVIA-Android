package com.sovia.music.ui.player.styles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.pointer.util.VelocityTrackerAddPointsFix

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TurnedFlingFix(active:Boolean=true) {
    if(active) DisposableEffect(Unit) {
        TurnedFrames.acquire()
        onDispose{TurnedFrames.release()}
    }
}

@OptIn(ExperimentalComposeUiApi::class)
private object TurnedFrames {
    private var users=0
    private var prior=true
    @Synchronized fun acquire() {
        if(users==0) {
            prior=VelocityTrackerAddPointsFix
            VelocityTrackerAddPointsFix=false
        }
        users++
    }
    @Synchronized fun release() {
        if(users==0) return
        users--
        if(users==0) VelocityTrackerAddPointsFix=prior
    }
}
