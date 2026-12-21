package com.sovia.music.eq.audio

import kotlin.math.abs
import kotlin.math.pow

class TrackLevel {
    private data class Gain(val attenuation: Float = 1f, val boost: Float = 0f)
    @Volatile private var current = Gain()
    val linear: Float get() = current.attenuation
    val boostDb: Float get() = current.boost

    fun set(gainDb: Float) {
        current = when {
            !gainDb.isFinite() || abs(gainDb) < 0.05f -> Gain()
            gainDb < 0f -> Gain(10.0.pow(gainDb.coerceAtLeast(-15f) / 20.0).toFloat())
            else -> Gain(boost = gainDb.coerceAtMost(3f))
        }
    }
}
