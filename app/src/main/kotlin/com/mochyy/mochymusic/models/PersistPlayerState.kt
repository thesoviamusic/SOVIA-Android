// PersistPlayerState.kt

package com.mochyy.mochymusic.models

import java.io.Serializable

/** Serialized player state: retain this package and class name for upgrade compatibility. */
data class PersistPlayerState(
    val playWhenReady: Boolean,
    val repeatMode: Int,
    val shuffleModeEnabled: Boolean,
    val volume: Float,
    val currentPosition: Long,
    val currentMediaItemIndex: Int,
    val playbackState: Int,
    val timestamp: Long = System.currentTimeMillis()
) : Serializable
