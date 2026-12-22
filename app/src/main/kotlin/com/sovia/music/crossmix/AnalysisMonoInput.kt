package com.sovia.music.crossmix

import java.nio.ShortBuffer

/** Streaming mono conversion with continuous interpolation across decoder chunks. */
internal class AnalysisMonoInput(private val outputRate: Int) {
    init { require(outputRate > 0) }
    private val block = FloatArray(8192)
    private var offset = 0
    private var phase = 0.0
    private var previous = 0f
    private var lastRate = 0
    private var lastChannels = 0

    fun push(pcm: ShortBuffer, channels: Int, inputRate: Int, emit: (FloatArray, Int) -> Unit) {
        if (channels !in 1..64 || inputRate !in 8000..384000) return
        if (lastRate != inputRate || lastChannels != channels) {
            phase = 0.0
            previous = 0f
            lastRate = inputRate
            lastChannels = channels
        }
        val frames = pcm.remaining() / channels
        val stride = inputRate.toDouble() / outputRate
        val scale = 1f / (32768f * channels)
        for (frame in 0 until frames) {
            var sum = 0
            repeat(channels) { sum += pcm.get().toInt() }
            val current = sum * scale
            while (phase <= 1.0) {
                block[offset++] = previous + (current - previous) * phase.toFloat()
                if (offset == block.size) {
                    emit(block, offset)
                    offset = 0
                }
                phase += stride
            }
            phase -= 1.0
            previous = current
        }
        if (offset > 0) {
            emit(block, offset)
            offset = 0
        }
    }
}
