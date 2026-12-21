package com.sovia.music.crossmix

import kotlin.math.abs

/** Beat-clock alignment for two positive tempos. Only the slower deck is accelerated. */
internal object BeatAlignment {
    data class TempoChoice(val factor: Double, val incomingPeriodMs: Double)
    data class Rates(val incomingPeriodMs: Double, val incomingSpeed: Double, val outgoingSpeed: Double)

    private fun positive(v: Double) = v.isFinite() && v > 0.0
    private fun limitValid(v: Double) = v.isFinite() && v >= 0.0

    fun choose(outgoingBpm: Double, incomingBpm: Double, maxSpeedUp: Double): TempoChoice? {
        if (!positive(outgoingBpm) || !positive(incomingBpm) || !limitValid(maxSpeedUp)) return null
        val outgoingPeriod = 60000.0 / outgoingBpm
        for (factor in listOf(1.0, 2.0, 0.5)) {
            val period = 60000.0 / (incomingBpm * factor)
            if (align(outgoingPeriod, period, maxSpeedUp, allowTolerance = false) != null) {
                return TempoChoice(factor, period)
            }
        }
        return null
    }

    fun align(outgoingMs: Double, incomingMs: Double, maxSpeedUp: Double, allowTolerance: Boolean = true): Rates? {
        if (!positive(outgoingMs) || !positive(incomingMs) || !limitValid(maxSpeedUp)) return null
        val ratio = incomingMs / outgoingMs
        if (!positive(ratio)) return null
        if (allowTolerance && abs(ratio - 1.0) < 0.003) return Rates(incomingMs, 1.0, 1.0)
        val outgoingSpeed = if (ratio < 1.0) 1.0 / ratio else 1.0
        val incomingSpeed = if (ratio > 1.0) ratio else 1.0
        if (maxOf(outgoingSpeed, incomingSpeed) > 1.0 + maxSpeedUp + 1e-7) return null
        return Rates(incomingMs, incomingSpeed, outgoingSpeed)
    }
}
