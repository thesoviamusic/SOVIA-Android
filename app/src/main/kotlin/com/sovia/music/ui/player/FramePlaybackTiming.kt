package com.sovia.music.ui.player

import kotlin.math.abs
import kotlin.math.expm1

/** One frame-clock estimate, with deterministic inputs and no Android dependencies. */
internal class FramePlaybackTiming {
    private var lastFrame: Long? = null
    private var reportPosition: Long? = null
    private var reportTime = 0L
    private var estimate = 0.0

    val positionMs: Long get() = estimate.toLong()
    fun isCurrentFrame(nowMs: Long): Boolean = lastFrame == nowMs

    fun reset() {
        lastFrame = null
        reportPosition = null
        reportTime = 0L
        estimate = 0.0
    }

    fun sample(nowMs: Long, reportedMs: Long, playing: Boolean, speed: Float): Long {
        if (isCurrentFrame(nowMs)) return positionMs
        val rate = if (speed.isFinite() && speed > 0f) speed.toDouble() else 1.0
        val report = reportedMs.coerceAtLeast(0L)
        val previous = lastFrame
        val delta = if (previous != null && nowMs >= previous) nowMs - previous else 0L
        val fresh = previous == null || delta !in 1L..200L
        lastFrame = nowMs
        if (fresh || report != reportPosition) {
            reportPosition = report
            reportTime = if (fresh) nowMs else nowMs - delta / 2L
        }
        val observed = if (playing) {
            report.toDouble() + (nowMs - reportTime).coerceIn(0L, 2000L) * rate
        } else {
            reportTime = nowMs
            report.toDouble()
        }
        if (fresh) {
            estimate = observed
        } else {
            val prediction = estimate + if (playing) delta * rate else 0.0
            val residual = observed - prediction
            estimate = if (abs(residual) > 250.0) observed
                else prediction + residual * -expm1(-delta / 60.0)
        }
        return positionMs
    }

    companion object {
        fun saturatedAdd(a: Long, b: Long): Long = when {
            b > 0L && a > Long.MAX_VALUE - b -> Long.MAX_VALUE
            b < 0L && a < Long.MIN_VALUE - b -> Long.MIN_VALUE
            else -> a + b
        }
    }
}
