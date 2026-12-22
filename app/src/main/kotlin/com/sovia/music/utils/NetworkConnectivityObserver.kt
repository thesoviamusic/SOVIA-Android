package com.sovia.music.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

class NetworkConnectivityObserver(context:Context) {
    private val manager=context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val registered=AtomicBoolean(false)
    private val status=MutableStateFlow(isCurrentlyConnected())
    val networkStatus=status.asStateFlow()
    private fun refresh() { if(registered.get()) status.value=isCurrentlyConnected() }
    private val callback=object:ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network:Network)=refresh()
        override fun onLost(network:Network)=refresh()
        override fun onCapabilitiesChanged(network:Network,networkCapabilities:NetworkCapabilities)=refresh()
    }
    init {
        try {
            if(manager!=null) {
                registered.set(true)
                manager.registerDefaultNetworkCallback(callback)
            }
        } catch(_:Exception) { registered.set(false) }
        status.value=isCurrentlyConnected()
    }
    fun unregister() {
        if(registered.getAndSet(false)) {
            try { manager?.unregisterNetworkCallback(callback) } catch(_:IllegalArgumentException) {}
        }
    }
    fun isCurrentlyConnected():Boolean = try {
        val network=manager?.activeNetwork
        val capabilities=manager?.getNetworkCapabilities(network)
        capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)==true &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch(_:Exception) { false }
}
