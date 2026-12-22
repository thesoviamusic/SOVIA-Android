package com.sovia.music.extensions

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.music.innertube.utils.parseCookieString
import com.sovia.music.constants.InnerTubeCookieKey
import com.sovia.music.constants.YtmSyncKey
import com.sovia.music.utils.dataStore
import com.sovia.music.utils.get

fun Context.isSyncEnabled():Boolean =
    dataStore.get(YtmSyncKey,true)&&isUserLoggedIn()

fun Context.isUserLoggedIn():Boolean {
    val cookie=dataStore[InnerTubeCookieKey].orEmpty()
    if(cookie.isBlank()) return false
    val authenticated=try {"SAPISID" in parseCookieString(cookie)} catch(_:Exception) {false}
    return authenticated&&isInternetConnected()
}

fun Context.isInternetConnected():Boolean = try {
    val manager=getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val network=manager?.activeNetwork
    manager?.getNetworkCapabilities(network)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)==true
} catch(_:Exception) { false }
