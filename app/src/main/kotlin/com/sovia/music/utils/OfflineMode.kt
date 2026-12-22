package com.sovia.music.utils

import com.music.innertube.YouTube

object OfflineMode {
    @Volatile var isOn:Boolean=false
        private set
    @Synchronized fun set(on:Boolean) {
        // Publish restrictive state first when going offline; clear it only after the provider is enabled.
        if(on) {
            isOn=true
            YouTube.offline=true
        } else {
            YouTube.offline=false
            isOn=false
        }
    }
}
