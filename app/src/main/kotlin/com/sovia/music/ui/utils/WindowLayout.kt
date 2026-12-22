package com.sovia.music.ui.utils

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalConfiguration
import java.util.WeakHashMap

@Composable @ReadOnlyComposable
fun isWideLayout()=LocalConfiguration.current.screenWidthDp>=600

@Composable @ReadOnlyComposable
fun isLandscapeWindow():Boolean {
    val config=LocalConfiguration.current
    return config.screenWidthDp>config.screenHeightDp
}

@Composable @ReadOnlyComposable
fun isTvLayout()=(LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK)==Configuration.UI_MODE_TYPE_TELEVISION

@Composable @ReadOnlyComposable
fun isLandscapeLayout()=isWideLayout()&&isLandscapeWindow()&&!isTvLayout()

object WindowTurning {
    private class Hold(val orientation:Int)
    private class State(var base:Int=ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
        val holds:MutableList<Hold> = ArrayList())
    private val windows=WeakHashMap<Activity,State>()
    private fun state(activity:Activity)=windows.getOrPut(activity){State()}
    fun setUnlocked(activity:Activity,unlocked:Boolean) {
        val current=state(activity)
        current.base=if(unlocked) ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        apply(activity,current)
    }
    internal fun hold(activity:Activity,orientation:Int):Any {
        val current=state(activity)
        val token=Hold(orientation)
        current.holds.add(token)
        apply(activity,current)
        return token
    }
    internal fun release(activity:Activity,token:Any) {
        val current=windows[activity]?:return
        if(current.holds.remove(token)) apply(activity,current)
    }
    private fun apply(activity:Activity,state:State) {
        if(activity.isDestroyed||activity.isFinishing) return
        val desired=state.holds.lastOrNull()?.orientation?:state.base
        if(activity.requestedOrientation!=desired) activity.requestedOrientation=desired
    }
}
@Composable
fun HoldOrientation(orientation:Int,active:Boolean) {
    val activity=LocalActivity.current?:return
    if(isTvLayout()) return
    DisposableEffect(activity,orientation,active) {
        val token=if(active) WindowTurning.hold(activity,orientation) else null
        onDispose{if(token!=null) WindowTurning.release(activity,token)}
    }
}
