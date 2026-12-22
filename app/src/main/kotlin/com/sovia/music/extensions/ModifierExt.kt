package com.sovia.music.extensions

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput

fun Modifier.SwipeGesture(
    enabled: Boolean=true,onSwipeRight: ()->Unit,onSwipeLeft: ()->Unit,swipeThreshold: Float=100f,
): Modifier = if(!enabled) this else composed {
    val right by rememberUpdatedState(onSwipeRight)
    val left by rememberUpdatedState(onSwipeLeft)
    val threshold=if(swipeThreshold.isFinite()) swipeThreshold.coerceAtLeast(0f) else 100f
    Modifier.pointerInput(threshold) {
        var distance=0f
        detectHorizontalDragGestures(
            onDragStart={distance=0f},
            onDragCancel={distance=0f},
            onDragEnd={
                val completed=distance
                distance=0f
                if(completed>threshold) right() else if(completed< -threshold) left()
            },
            onHorizontalDrag={change,delta->
                change.consume()
                if(delta.isFinite()) distance+=delta
            },
        )
    }
}
