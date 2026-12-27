package com.sovia.music.playback.audio

/** Central volume policy for mute, normal playback, and transient audio-focus ducking. */
internal object SoviaAudioVolumePolicy {
    const val DuckMultiplier = 0.2f

    fun calculate(userVolume: Float, muted: Boolean, ducked: Boolean): Float = when {
        muted -> 0f
        ducked -> userVolume * DuckMultiplier
        else -> userVolume
    }
}
