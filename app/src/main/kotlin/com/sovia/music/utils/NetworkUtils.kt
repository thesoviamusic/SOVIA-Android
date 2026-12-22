package com.sovia.music.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.getSystemService

fun isInternetAvailable(context:Context):Boolean = try {
    val manager=context.getSystemService<ConnectivityManager>()
    val network=manager?.activeNetwork
    val capabilities=manager?.getNetworkCapabilities(network)
    // Preserve transport-based availability while supporting an active VPN route.
    capabilities!=null && (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)||
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)||
        (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)&&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)))
} catch(_:SecurityException) { false }
