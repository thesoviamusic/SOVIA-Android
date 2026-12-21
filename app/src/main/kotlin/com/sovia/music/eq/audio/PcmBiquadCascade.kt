package com.sovia.music.eq.audio

/** Transposed direct-form II cascade with independent state per band and channel.
 * Input/output history is retained to reconstruct filter state when a profile changes.
 */
internal class PcmBiquadCascade(private val coeff: DoubleArray, private val channels: Int, private val gain: Double) {
    private val bands = coeff.size / 5
    private val history = DoubleArray(bands * channels * 4)
    private val delay = DoubleArray(bands * channels * 2)
    init {
        require(channels in 1..8 && coeff.size % 5 == 0)
    }
    fun reset() { history.fill(0.0); delay.fill(0.0) }

    fun adoptHistory(previous: PcmBiquadCascade) {
        if (channels != previous.channels) return
        val shared = minOf(bands, previous.bands) * channels
        previous.history.copyInto(history, endIndex = shared * 4)
        for (cell in 0 until shared) {
            val p = (cell / channels) * 5
            val h = cell * 4
            val d = cell * 2
            val x1 = history[h]; val x2 = history[h + 1]
            val y1 = history[h + 2]; val y2 = history[h + 3]
            delay[d] = coeff[p + 1] * x1 + coeff[p + 2] * x2 - coeff[p + 3] * y1 - coeff[p + 4] * y2
            delay[d + 1] = coeff[p + 2] * x1 - coeff[p + 4] * y1
        }
    }

    fun process(samples: DoubleArray, frames: Int) {
        require(frames >= 0 && frames <= samples.size / channels)
        val count = frames * channels
        for (band in 0 until bands) {
            val p = band * 5
            val b0 = coeff[p]; val b1 = coeff[p + 1]; val b2 = coeff[p + 2]
            val a1 = coeff[p + 3]; val a2 = coeff[p + 4]
            for (channel in 0 until channels) {
                val cell = band * channels + channel
                val d = cell * 2; val h = cell * 4
                var z1 = delay[d]; var z2 = delay[d + 1]
                var x1 = history[h]; var x2 = history[h + 1]
                var y1 = history[h + 2]; var y2 = history[h + 3]
                var i = channel
                while (i < count) {
                    val x = samples[i]
                    val y = b0 * x + z1
                    z1 = b1 * x - a1 * y + z2
                    z2 = b2 * x - a2 * y
                    x2 = x1; x1 = x; y2 = y1; y1 = y
                    samples[i] = y
                    i += channels
                }
                delay[d] = z1; delay[d + 1] = z2
                history[h] = x1; history[h + 1] = x2; history[h + 2] = y1; history[h + 3] = y2
            }
        }
        if (gain != 1.0) for (i in 0 until count) samples[i] *= gain
    }
}
