package com.sovia.music.eq.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.*
import org.junit.Test

class SoviaPeakLimiterTest {
    @Test fun unityDelayPreservesPcmAndChannelOrder() {
        val limiter = PeakLimiter().apply { configure(48000, 2) }
        val frames = 900
        val source = ShortArray(frames * 2) { (it * 19 - 15000).toShort() }
        val input = ByteBuffer.allocate(source.size * 2).order(ByteOrder.nativeOrder())
        source.forEach { input.putShort(it) }
        input.flip()
        val output = ByteBuffer.allocate(input.remaining()).order(ByteOrder.nativeOrder())
        limiter.delayPcm(input, output)
        output.flip()
        val latency = limiter.latencyFrames * 2
        for (i in source.indices) assertEquals(if (i < latency) 0 else source[i-latency].toInt(), output.short.toInt())
        assertTrue(limiter.isResting)
    }

    @Test fun amplifiedAudioIsBoundedAndChunkIndependent() {
        val original = DoubleArray(16000) { 2.2 * sin(it * 0.031) }
        val a = PeakLimiter().apply { configure(48000, 2) }
        val b = PeakLimiter().apply { configure(48000, 2) }
        val whole = original.copyOf()
        a.process(whole, whole.size / 2)
        var index = 0
        while (index < original.size) {
            val end = minOf(index + 146, original.size)
            val part = original.copyOfRange(index, end)
            b.process(part, part.size / 2)
            for (i in part.indices) assertEquals(whole[index+i], part[i], 1e-12)
            index = end
        }
        assertTrue(whole.all { it.isFinite() && abs(it) <= 1.0 })
        a.reset()
        val clean = DoubleArray(100) { 0.1 }
        a.process(clean,50)
        assertTrue(clean.all { it == 0.0 })
    }

    @Test fun switchingFromRawToDoublePreservesDelay() {
        val a = PeakLimiter().apply { configure(1000,1) }
        val pcm = ByteBuffer.allocate(12).order(ByteOrder.nativeOrder())
        for (i in 1..6) pcm.putShort((i*1000).toShort())
        pcm.flip()
        a.delayPcm(pcm, ByteBuffer.allocate(12).order(ByteOrder.nativeOrder()))
        val samples = DoubleArray(6) { 0.0 }
        a.process(samples,6)
        assertEquals(2000/32768.0,samples[0],0.0)
        assertEquals(6000/32768.0,samples[4],0.0)
        assertEquals(0.0,samples[5],0.0)
    }
}
