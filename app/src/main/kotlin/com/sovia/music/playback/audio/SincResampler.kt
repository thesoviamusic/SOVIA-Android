package com.sovia.music.playback.audio

import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.sin
import kotlin.math.sqrt

class SincResampler private constructor(
    val inRate: Int,
    val outRate: Int,
    val channels: Int,
    private val kernel: Kernel,
) {
    val taps: Int get() = kernel.width
    val passbandHz: Double get() = kernel.passband
    val stopbandHz: Double get() = minOf(inRate, outRate) / 2.0

    // Mirrored ring: the newest sample and its entire FIR history are contiguous.
    private val delay = Array(channels) { FloatArray(taps * 2) }
    private var cursor = taps - 1
    private var received = 0L
    private var outputAt = 0L
    private var fraction = 0L

    fun reset() {
        delay.forEach { it.fill(0f) }
        cursor = taps - 1
        received = 0L
        outputAt = 0L
        fraction = 0L
    }

    fun maxOutputFrames(frames: Int): Int {
        require(frames >= 0)
        return ((frames.toLong() + 2) * kernel.up / kernel.down + 2)
            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    fun process(input: Array<FloatArray>, frames: Int, output: Array<FloatArray>): Int {
        require(frames >= 0 && input.size >= channels && output.size >= channels)
        require((0 until channels).all { input[it].size >= frames })
        val numerator = (received + frames - outputAt) * kernel.up - fraction
        val count = if (numerator <= 0) 0L else (numerator - 1) / kernel.down + 1
        require(count <= Int.MAX_VALUE && (0 until channels).all { output[it].size.toLong() >= count })
        val source = if ((0 until channels).any { i -> (0 until channels).any { j -> input[i] === output[j] } })
            Array(channels) { input[it].copyOf(frames) } else input
        var written = 0
        repeat(frames) { frame ->
            cursor = if (cursor == 0) taps - 1 else cursor - 1
            for (ch in 0 until channels) {
                val sample = source[ch][frame]
                delay[ch][cursor] = sample
                delay[ch][cursor + taps] = sample
            }
            while (outputAt == received) {
                val coefficients = kernel.phase[fraction.toInt()]
                for (ch in 0 until channels) {
                    val samples = delay[ch]
                    var sum = 0.0
                    for (j in 0 until taps) sum += coefficients[j].toDouble() * samples[cursor + j]
                    output[ch][written] = sum.toFloat()
                }
                written++
                val next = fraction + kernel.down
                outputAt += next / kernel.up
                fraction = next % kernel.up
            }
            received++
        }
        return written
    }

    private class Kernel(val up: Int, val down: Int, val width: Int, val passband: Double, val phase: Array<FloatArray>)

    companion object {
        const val StopbandDb = 120.0
        private const val MaxCoefficients = 200_000L
        private val cache = object : LinkedHashMap<Pair<Int, Int>, Kernel>(8, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<Int, Int>, Kernel>?): Boolean = size > 8
        }

        fun create(inRate: Int, outRate: Int, channels: Int): SincResampler? {
            if (inRate <= 0 || outRate <= 0 || inRate == outRate || channels <= 0) return null
            val key = inRate to outRate
            val kernel = synchronized(cache) { cache[key] ?: build(inRate, outRate)?.also { cache[key] = it } } ?: return null
            return SincResampler(inRate, outRate, channels, kernel)
        }

        private fun build(input: Int, output: Int): Kernel? {
            var a = input
            var b = output
            while (b != 0) { val r = a % b; a = b; b = r }
            val up = output / a
            val down = input / a
            val width = ceil(192.0 * maxOf(1.0, input.toDouble() / output)).toLong()
            if (width * up > MaxCoefficients) return null
            val n = width.toInt()
            val nyquist = minOf(input, output) * 0.5
            val transition = (StopbandDb - 7.95) * input / (2.285 * 2.0 * PI * n)
            val cutoff = (nyquist - transition * 0.5) / input
            val beta = 0.1102 * (StopbandDb - 8.7)
            val normalizer = i0(beta)
            val radius = (n.toDouble() * up - 1.0) / (2.0 * up)
            val bank = Array(up) { phase ->
                FloatArray(n) { tap ->
                    val x = tap + phase.toDouble() / up - radius
                    val ratio = x / radius
                    val window = i0(beta * sqrt((1.0 - ratio * ratio).coerceAtLeast(0.0))) / normalizer
                    val ideal = if (x == 0.0) 2.0 * cutoff else sin(2.0 * PI * cutoff * x) / (PI * x)
                    (ideal * window).toFloat()
                }
            }
            return Kernel(up, down, n, nyquist - transition, bank)
        }

        private fun i0(x: Double): Double {
            val z = x * x / 4.0
            var term = 1.0
            var sum = term
            for (k in 1..63) {
                term *= z / (k.toDouble() * k)
                sum += term
                if (term <= sum * 1e-14) break
            }
            return sum
        }
    }
}
