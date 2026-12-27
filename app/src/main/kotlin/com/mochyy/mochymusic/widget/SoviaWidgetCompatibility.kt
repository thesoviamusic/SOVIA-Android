@file:Suppress("unused")

package com.mochyy.mochymusic.widget

import android.app.PendingIntent
import android.content.Context

/** Compatibility aliases for widget components moved to the SOVIA namespace. */
typealias MusicWidgetReceiver = com.sovia.music.widget.MusicWidgetReceiver
typealias NowPlayingWidgetReceiver = com.sovia.music.widget.NowPlayingWidgetReceiver
typealias NowPlaying2x2WidgetReceiver = com.sovia.music.widget.NowPlaying2x2WidgetReceiver
typealias NowPlaying4x1WidgetReceiver = com.sovia.music.widget.NowPlaying4x1WidgetReceiver
typealias NowPlaying4x2WidgetReceiver = com.sovia.music.widget.NowPlaying4x2WidgetReceiver
typealias TurntableWidgetReceiver = com.sovia.music.widget.TurntableWidgetReceiver

/** Object facade because Kotlin typealiases cannot expose singleton object declarations as values. */
object NowPlayingWidgetIntents {
    fun openApp(context: Context): PendingIntent =
        com.sovia.music.widget.NowPlayingWidgetIntents.openApp(context)

    fun broadcast(context: Context, receiver: Class<*>, action: String, slot: Int): PendingIntent =
        com.sovia.music.widget.NowPlayingWidgetIntents.broadcast(context, receiver, action, slot)
}
