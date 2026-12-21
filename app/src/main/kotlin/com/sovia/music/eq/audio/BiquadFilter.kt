package com.sovia.music.eq.audio

import com.sovia.music.eq.data.FilterType
import com.sovia.music.eq.data.ParametricEQBand
import kotlin.math.*

/** Bilinear-transform second-order filters. Packed coefficients use a0 = 1. */
object Biquad {
    const val Stride = 5
    const val MaxGainDb = 12.0

    fun coefficients(band: ParametricEQBand, sampleRate: Int, out: DoubleArray, offset: Int = 0) =
        coefficients(band.filterType, band.frequency, band.gain, band.q, sampleRate, out, offset)

    fun coefficients(type: FilterType, frequency: Double, gainDb: Double, quality: Double,
        sampleRate: Int, out: DoubleArray, offset: Int = 0) {
        require(offset >= 0 && offset <= out.size - Stride)
        if (sampleRate <= 0 || !frequency.isFinite() || !gainDb.isFinite() || !quality.isFinite()) {
            out[offset] = 1.0
            out.fill(0.0, offset + 1, offset + Stride)
            return
        }
        val high = sampleRate * 0.49
        val f = frequency.coerceIn(minOf(10.0, high), high)
        val k = tan(PI * f / sampleRate)
        val k2 = k * k
        val damp = k / quality.coerceIn(0.05, 30.0)
        val a = 10.0.pow(gainDb.coerceIn(-120.0, 120.0) / 40.0)
        val base = 1.0 + k2
        val mid = 2.0 * (k2 - 1.0)
        val rootDamp = sqrt(a) * damp
        val v = when (type) {
            FilterType.PK -> doubleArrayOf(base + a*damp, mid, base - a*damp,
                base + damp/a, mid, base - damp/a)
            FilterType.LPQ -> doubleArrayOf(k2, 2*k2, k2, base+damp, mid, base-damp)
            FilterType.HPQ -> doubleArrayOf(1.0, -2.0, 1.0, base+damp, mid, base-damp)
            FilterType.LSC -> doubleArrayOf(a*(1+a*k2+rootDamp), 2*a*(a*k2-1), a*(1+a*k2-rootDamp),
                a+k2+rootDamp, 2*(k2-a), a+k2-rootDamp)
            FilterType.HSC -> doubleArrayOf(a*(a+k2+rootDamp), 2*a*(k2-a), a*(a+k2-rootDamp),
                1+a*k2+rootDamp, 2*(a*k2-1), 1+a*k2-rootDamp)
        }
        val inv = 1.0 / v[3]
        for (i in 0..2) out[offset+i] = v[i]*inv
        out[offset+3] = v[4]*inv
        out[offset+4] = v[5]*inv
    }

    fun magnitudeDb(c: DoubleArray, offset: Int, frequency: Double, sampleRate: Int): Double {
        val angle = 2.0 * PI * frequency / sampleRate
        return magnitudeDb(c, offset, cos(angle), cos(2*angle))
    }

    fun magnitudeDb(c: DoubleArray, offset: Int, cos1: Double, cos2: Double): Double {
        val s2 = ((1.0-cos2)*0.5).coerceIn(0.0, 1.0)
        val b0 = c[offset]; val b1 = c[offset+1]; val b2 = c[offset+2]
        val a1 = c[offset+3]; val a2 = c[offset+4]
        val nr = b1 + (b0+b2)*cos1
        val ni = b0-b2
        val dr = a1 + (1.0+a2)*cos1
        val di = 1.0-a2
        val numerator = (nr*nr+ni*ni*s2).coerceAtLeast(1e-20)
        val denominator = (dr*dr+di*di*s2).coerceAtLeast(1e-20)
        return 10.0*log10(numerator/denominator)
    }

    fun isAudible(band: ParametricEQBand): Boolean = band.enabled &&
        (band.filterType == FilterType.LPQ || band.filterType == FilterType.HPQ || abs(band.gain) >= 0.05)
}

class ResponseCurve(val frequencies: DoubleArray, private val sampleRate: Int = 48_000) {
    private val cosine = DoubleArray(frequencies.size) { cos(2*PI*frequencies[it]/sampleRate) }
    private val doubleCosine = DoubleArray(frequencies.size) { cos(4*PI*frequencies[it]/sampleRate) }
    private val filter = DoubleArray(Biquad.Stride)

    fun accumulate(band: ParametricEQBand, into: DoubleArray) {
        require(into.size >= frequencies.size)
        if (!Biquad.isAudible(band)) return
        Biquad.coefficients(band, sampleRate, filter)
        for (i in frequencies.indices) into[i] += Biquad.magnitudeDb(filter, 0, cosine[i], doubleCosine[i])
    }

    fun response(bands: List<ParametricEQBand>, into: DoubleArray = DoubleArray(frequencies.size)): DoubleArray {
        require(into.size >= frequencies.size)
        into.fill(0.0)
        for (band in bands) accumulate(band, into)
        return into
    }

    companion object {
        fun logSpaced(count: Int, from: Double = 20.0, to: Double = 20_000.0): DoubleArray {
            require(count >= 0 && from.isFinite() && to.isFinite() && from > 0 && to > 0)
            if (count == 1) return doubleArrayOf(from)
            val start = ln(from)
            val span = ln(to) - start
            return DoubleArray(count) { exp(start + span*it/(count-1)) }
        }
    }
}
