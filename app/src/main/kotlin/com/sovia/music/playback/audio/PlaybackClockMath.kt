package com.sovia.music.playback.audio

internal class BufferTimestampGate {
    private var previous: Long? = null

    fun accept(timestampUs: Long): Boolean {
        if (previous == timestampUs) return false
        previous = timestampUs
        return true
    }

    fun reset() { previous = null }
}

internal object PlaybackGain {
    fun combine(volume: Float, replayGain: Float, trackGain: Float): Float {
        fun bounded(value: Float): Float = if (value.isFinite()) value.coerceIn(0f, 1f) else 0f
        return bounded(volume) * bounded(replayGain) * bounded(trackGain)
    }
}
