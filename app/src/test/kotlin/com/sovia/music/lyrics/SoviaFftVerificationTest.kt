package com.sovia.music.lyrics

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class SoviaFftVerificationTest {
    @Test
    fun complexTransformAgreesWithDirectDft() {
        val random = Random(42)
        for (n in listOf(1, 2, 4, 8, 16, 32, 64, 128, 256, 512, 1024)) {
            repeat(3) {
                val x = FloatArray(n) { random.nextFloat() * 2 - 1 }
                val y = FloatArray(n) { random.nextFloat() * 2 - 1 }
                val real = x.copyOf()
                val imaginary = y.copyOf()
                Fft(n).transform(real, imaginary)
                for (k in 0 until n) {
                    var expectedReal = 0.0
                    var expectedImaginary = 0.0
                    for (j in 0 until n) {
                        val angle = -2 * PI * k * j / n
                        expectedReal += x[j] * cos(angle) - y[j] * sin(angle)
                        expectedImaginary += x[j] * sin(angle) + y[j] * cos(angle)
                    }
                    assertEquals("real n=$n bin=$k", expectedReal, real[k].toDouble(), 0.001)
                    assertEquals("imaginary n=$n bin=$k", expectedImaginary, imaginary[k].toDouble(), 0.001)
                }
            }
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonPowerOfTwo() {
        Fft(3)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUndersizedBuffer() {
        Fft(4).transform(FloatArray(3), FloatArray(4))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsAliasedBuffer() {
        val buffer = FloatArray(4)
        Fft(4).transform(buffer, buffer)
    }
}
