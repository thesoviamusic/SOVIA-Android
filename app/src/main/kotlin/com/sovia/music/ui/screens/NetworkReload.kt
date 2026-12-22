package com.sovia.music.ui.screens

import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.sovia.music.utils.NetworkConnectivityObserver

@Composable
fun NetworkReload(onReload:()->Unit) {
    val context=LocalContext.current.applicationContext
    val reload by rememberUpdatedState(onReload)
    LaunchedEffect(context) {
        val observer=NetworkConnectivityObserver(context)
        var disconnected:Long?=null
        try {
            observer.networkStatus.collect { connected->
                val now=SystemClock.elapsedRealtime()
                if(!connected) {
                    if(disconnected==null) disconnected=now
                } else {
                    val since=disconnected
                    disconnected=null
                    if(since!=null&&now-since>=3000L) reload()
                }
            }
        } finally { observer.unregister() }
    }
}
