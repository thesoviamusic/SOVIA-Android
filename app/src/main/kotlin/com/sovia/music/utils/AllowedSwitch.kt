package com.sovia.music.utils

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun rememberAllowedSwitch(key:Preferences.Key<Boolean>,isAllowed:(Context)->Boolean,ask:(Context)->Boolean):Pair<Boolean,(Boolean)->Unit> {
    val context=LocalContext.current
    val (wanted,setWanted)=rememberPreference(key,defaultValue=false)
    var permitted by remember(context,key){mutableStateOf(isAllowed(context))}
    var waiting by remember(context,key){mutableStateOf(false)}
    val check by rememberUpdatedState(isAllowed)
    val persist by rememberUpdatedState(setWanted)
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle,context,key) {
        val observer=LifecycleEventObserver{_,event->
            if(event==Lifecycle.Event.ON_RESUME) {
                permitted=check(context)
                if(waiting&&!permitted) persist(false)
                waiting=false
            }
        }
        lifecycle.addObserver(observer)
        onDispose{lifecycle.removeObserver(observer)}
    }
    val change:(Boolean)->Unit={ on->
        permitted=isAllowed(context)
        if(!on) {waiting=false;setWanted(false)}
        else if(permitted) setWanted(true)
        else {
            waiting=ask(context)
            setWanted(waiting)
        }
    }
    return (wanted&&(permitted||waiting)) to change
}
