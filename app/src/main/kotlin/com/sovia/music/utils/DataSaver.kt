package com.sovia.music.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.getSystemService
import com.sovia.music.constants.DataSaverKey
import com.sovia.music.constants.DataSaverMobileOnlyKey

private fun ConnectivityManager?.metered():Boolean=try{this?.isActiveNetworkMetered==true}catch(_:SecurityException){false}
object DataSaver {
    @Volatile private var app:Context?=null
    fun attach(context:Context){app=context.applicationContext}
    fun isActive(context:Context)=enabled(context,context.getSystemService<ConnectivityManager>().metered())
    fun isActive(metered:Boolean)=app?.let{enabled(it,metered)}?:false
    private fun enabled(context:Context,metered:Boolean):Boolean {
        val prefs=context.dataStore
        return prefs.get(DataSaverKey,false)&&(!prefs.get(DataSaverMobileOnlyKey,true)||metered)
    }
}
@Composable
fun rememberDataSaverActive():Boolean {
    val context=LocalContext.current
    val (enabled)=rememberPreference(DataSaverKey,defaultValue=false)
    val (mobileOnly)=rememberPreference(DataSaverMobileOnlyKey,defaultValue=true)
    val manager=remember(context){context.getSystemService<ConnectivityManager>()}
    var metered by remember(manager){mutableStateOf(manager.metered())}
    DisposableEffect(manager,enabled,mobileOnly) {
        if(!enabled||!mobileOnly||manager==null) return@DisposableEffect onDispose{}
        val callback=object:ConnectivityManager.NetworkCallback() {
            private fun refresh(){metered=manager.metered()}
            override fun onAvailable(network:Network)=refresh()
            override fun onCapabilitiesChanged(network:Network,capabilities:NetworkCapabilities)=refresh()
            override fun onLost(network:Network)=refresh()
        }
        val registered=runCatching{manager.registerDefaultNetworkCallback(callback)}.isSuccess
        metered=manager.metered()
        onDispose{if(registered) runCatching{manager.unregisterNetworkCallback(callback)}}
    }
    return enabled&&(!mobileOnly||metered)
}
