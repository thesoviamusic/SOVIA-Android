package com.sovia.music.link

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration

enum class DeviceKind(val wire:String) {
    Phone("phone"),Tablet("tablet"),Tv("tv"),Car("car"),Desktop("desktop");
    val isTv:Boolean get()=this==Tv
    companion object {
        private val names=entries.associateBy{it.wire}
        fun fromWire(value:String?,fallback:DeviceKind):DeviceKind=names[value]?:fallback
        fun of(context:Context):DeviceKind {
            if(context.isTelevision()) return Tv
            val car=runCatching {
                val mode=(context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager)?.currentModeType
                mode==Configuration.UI_MODE_TYPE_CAR||context.packageManager.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE)
            }.getOrDefault(false)
            if(car) return Car
            return if(context.resources.configuration.smallestScreenWidthDp>=600) Tablet else Phone
        }
    }
}
