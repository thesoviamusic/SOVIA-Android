package com.sovia.music.eq.audio

import kotlin.math.pow

data class VolumeCurve(
    val enabled: Boolean = false,
    val exponent: Float = 2f,
    val limit: Float = 1f,
) {
    fun gain(volume: Float): Float {
        val input = volume.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        if (!enabled) return input
        val power = exponent.takeIf { it.isFinite() }?.coerceIn(1f, 5f) ?: 2f
        val cap = limit.takeIf { it.isFinite() }?.coerceIn(0.05f, 1f) ?: 1f
        return (cap.toDouble() * input.toDouble().pow(power.toDouble())).toFloat()
    }
}
