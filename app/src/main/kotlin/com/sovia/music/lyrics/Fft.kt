package com.sovia.music.lyrics

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal class Fft(private val size: Int) {
    init {
        require(size > 0 && (size and (size - 1)) == 0) { "FFT size must be a positive power of two" }
    }
    private val rootsR = FloatArray(size / 2) { cos(-2.0 * PI * it / size).toFloat() }
    private val rootsI = FloatArray(size / 2) { sin(-2.0 * PI * it / size).toFloat() }
    private val bits = Integer.numberOfTrailingZeros(size)
    private val permutation = IntArray(size) { if (bits == 0) 0 else Integer.reverse(it) ushr (32 - bits) }

    fun transform(re: FloatArray, im: FloatArray) {
        require(re.size >= size && im.size >= size && re !== im) { "Distinct FFT buffers of sufficient length required" }
        var span = size
        while (span >= 2) {
            val half = span / 2
            val stride = size / span
            var offset = 0
            while (offset < size) {
                for (k in 0 until half) {
                    val a = offset + k
                    val b = a + half
                    val dr = re[a] - re[b]
                    val di = im[a] - im[b]
                    re[a] += re[b]
                    im[a] += im[b]
                    val root = k * stride
                    re[b] = dr * rootsR[root] - di * rootsI[root]
                    im[b] = dr * rootsI[root] + di * rootsR[root]
                }
                offset += span
            }
            span /= 2
        }
        for (index in 0 until size) {
            val other = permutation[index]
            if (other <= index) continue
            val real = re[index]
            val imaginary = im[index]
            re[index] = re[other]
            im[index] = im[other]
            re[other] = real
            im[other] = imaginary
        }
    }
}
