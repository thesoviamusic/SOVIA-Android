package com.sovia.music.eq.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

/** Equal-power stereo rotation; settings interpolate over 10 ms. */
internal class StereoRotation {
    private var phase = 0.0
    private var blend = 0.0
    private var width = 0.0
    val settledOff: Boolean get() = blend == 0.0

    fun reset(depth: Float = 0f) {
        phase = 0.0; blend = 0.0
        width = depth.takeIf { it.isFinite() }?.coerceIn(0f, 1f)?.toDouble() ?: 0.0
    }
    fun apply(pcm: ShortArray, frames: Int, rate: Int, enabled: Boolean, depth: Float, speed: Float) {
        if (rate <= 0 || frames <= 0) return
        require(frames <= pcm.size / 2)
        val targetBlend = if (enabled) 1.0 else 0.0
        val targetWidth = depth.takeIf { it.isFinite() }?.coerceIn(0f, 1f)?.toDouble() ?: 0.0
        val hz = speed.takeIf { it.isFinite() }?.coerceIn(0.05f, 0.5f)?.toDouble() ?: 0.15
        val step = 1.0 / (rate * 0.01).coerceAtLeast(1.0)
        val phaseStep = 2.0 * PI * hz / rate
        var index = 0
        var remaining = frames
        while (remaining > 0) {
            val chunk = minOf(remaining, 16)
            val theta = (1.0 + sin(phase) * width) * PI / 4.0
            val left = cos(theta)
            val right = sin(theta)
            repeat(chunk) {
                blend += (targetBlend - blend).coerceIn(-step, step)
                width += (targetWidth - width).coerceIn(-step, step)
                if (kotlin.math.abs(targetBlend - blend) < 1e-9) blend = targetBlend
                if (kotlin.math.abs(targetWidth - width) < 1e-9) width = targetWidth
                val l = pcm[index] * (1.0 + (left - 1.0) * blend)
                val r = pcm[index + 1] * (1.0 + (right - 1.0) * blend)
                pcm[index] = l.roundToInt().coerceIn(-32768, 32767).toShort()
                pcm[index + 1] = r.roundToInt().coerceIn(-32768, 32767).toShort()
                index += 2
            }
            phase = (phase + phaseStep * chunk) % (2.0 * PI)
            remaining -= chunk
        }
    }
}
