package com.sovia.music.ui.utils

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private class ChangeTask<T>(var target:T,var job:Job?=null)

@Composable
fun animateFloatOnChange(target:Float,spec:AnimationSpec<Float>):State<Float> {
    val motion=remember{Animatable(if(target.isFinite()) target else 0f)}
    val scope=rememberCoroutineScope()
    val task=remember{ChangeTask(motion.value)}
    SideEffect {
        if(target.isFinite()&&task.target!=target) {
            task.target=target
            task.job?.cancel()
            task.job=scope.launch{motion.animateTo(target,spec)}
        }
    }
    return motion.asState()
}
@Composable
fun animateColorOnChange(target:Color,spec:AnimationSpec<Color>):State<Color> {
    val motion=remember{androidx.compose.animation.Animatable(target)}
    val scope=rememberCoroutineScope()
    val task=remember{ChangeTask(target)}
    SideEffect {
        if(task.target!=target) {
            task.target=target
            task.job?.cancel()
            task.job=scope.launch{motion.animateTo(target,spec)}
        }
    }
    return motion.asState()
}
