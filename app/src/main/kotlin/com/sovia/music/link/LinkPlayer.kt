// LinkPlayer.kt

package com.sovia.music.link

import com.sovia.music.playback.PlayerConnection
import java.util.concurrent.atomic.AtomicReference

// the open app's player, for a paired device that plays, skips or changes something here; null while no screen is up
object LinkPlayer {
    private val foregroundRef = AtomicReference<PlayerConnection?>(null)
    var connection: PlayerConnection?
        get() = foregroundRef.get()
        set(value) { foregroundRef.set(value) }

    // a quiet stand-in from android auto, for a phone in the car whose own mochy screen was never opened
    private val backgroundRef = AtomicReference<PlayerConnection?>(null)
    var background: PlayerConnection?
        get() = backgroundRef.get()
        set(value) { backgroundRef.set(value) }

    // the screen's player when there is one, otherwise the car's
    fun current(): PlayerConnection? = connection ?: background

    // only the screen that set it may clear it, so a recreated activity doesn't wipe the new one's player
    fun release(connection: PlayerConnection?) {
        if (connection != null) foregroundRef.compareAndSet(connection, null)
    }

    fun releaseBackground(connection: PlayerConnection?) {
        if (connection != null) backgroundRef.compareAndSet(connection, null)
    }
}
