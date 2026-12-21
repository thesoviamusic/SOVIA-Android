package com.sovia.music.playback.audio

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class SoviaResamplerStreamingTest {
    private fun input(rate: Int) = FloatArray(rate / 20) {
        (0.5 * sin(2 * PI * 3000 * it / rate)).toFloat()
    }

    private fun render(r: SincResampler, data: FloatArray, chunk: Int): FloatArray {
        val result = ArrayList<Float>()
        var offset = 0
        while (offset < data.size) {
            val length = minOf(chunk, data.size - offset)
            val target = arrayOf(FloatArray(r.maxOutputFrames(length)))
            val size = r.process(arrayOf(data.copyOfRange(offset, offset + length)), length, target)
            repeat(size) { result.add(target[0][it]) }
            offset += length
        }
        return result.toFloatArray()
    }

    @Test fun streamBoundariesAndReset() {
        for ((a,b) in listOf(44100 to 48000, 48000 to 44100, 96000 to 48000, 48000 to 192000)) {
            val data = input(a)
            val r = SincResampler.create(a,b,1)!!
            val expected = render(r,data,data.size)
            r.reset()
            assertArrayEquals(expected, render(r,data,333),0f)
            r.reset()
            assertArrayEquals(expected, render(r,data,1),0f)
        }
    }

    @Test fun independentChannels() {
        val r = SincResampler.create(48000,44100,2)!!
        val signal = input(48000)
        val target = Array(2) { FloatArray(r.maxOutputFrames(signal.size)) }
        val count = r.process(arrayOf(signal, FloatArray(signal.size)),signal.size,target)
        assertTrue(count > 0)
        assertTrue(target[0].take(count).any { it != 0f })
        assertTrue(target[1].take(count).all { it == 0f })
    }

    @Test fun rejectsInsufficientOutputWithoutConsumingInput() {
        val r = SincResampler.create(44100,48000,1)!!
        val data = input(44100)
        try {
            r.process(arrayOf(data),data.size,arrayOf(FloatArray(0)))
            fail("Expected insufficient-output error")
        } catch (_: IllegalArgumentException) {}
        val expected = render(SincResampler.create(44100,48000,1)!!,data,data.size)
        assertArrayEquals(expected,render(r,data,data.size),0f)
    }
}
