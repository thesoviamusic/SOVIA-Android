package com.sovia.music.eq.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log2

/** A linked-channel lookahead limiter with a fixed audio delay. */
class PeakLimiter {
    var latencyFrames = 0
        private set

    private var channelCount = 0
    private var width = 1
    private var holdLength = 0
    private var release = 0.0
    private var delay = DoubleArray(0)
    private var bytes = ByteArray(0)
    private var cursor = 0
    private var raw = false
    private var leaf = 1
    private var tree = DoubleArray(2) { 1.0 }
    private var history = DoubleArray(1) { 1.0 }
    private var slot = 0
    private var sum = 1.0
    private var attenuated = 0
    private var envelope = 1.0
    private var hold = 0

    val isResting: Boolean get() = envelope == 1.0 && attenuated == 0

    fun configure(sampleRate: Int, channels: Int) {
        require(sampleRate > 0 && channels in 1..32)
        channelCount = channels
        latencyFrames = (sampleRate * 0.005).toInt().coerceAtLeast(1)
        width = latencyFrames + 1
        holdLength = (sampleRate * 0.025).toInt()
        release = -Math.expm1(-1.0 / (0.15 * sampleRate))
        delay = DoubleArray(latencyFrames * channels)
        bytes = ByteArray(delay.size * 2)
        leaf = 1
        while (leaf < width) leaf *= 2
        tree = DoubleArray(leaf * 2)
        history = DoubleArray(width)
        reset()
    }

    fun reset() {
        delay.fill(0.0)
        bytes.fill(0)
        cursor = 0
        raw = false
        tree.fill(1.0)
        history.fill(1.0)
        slot = 0
        sum = width.toDouble()
        attenuated = 0
        envelope = 1.0
        hold = 0
    }

    fun process(buffer: DoubleArray, frames: Int) {
        if (channelCount == 0) return
        require(frames >= 0 && frames <= buffer.size / channelCount)
        if (raw) switchToDouble()
        val count = frames * channelCount
        if (isResting && (0 until count).all { buffer[it].isFinite() && abs(buffer[it]) <= 1.0 }) {
            for (i in 0 until count) {
                val previous = delay[cursor]
                delay[cursor] = buffer[i]
                buffer[i] = previous
                advance()
            }
            return
        }
        repeat(frames) { frame ->
            val offset = frame * channelCount
            var peak = 0.0
            for (ch in 0 until channelCount) {
                val at = offset + ch
                if (!buffer[at].isFinite()) buffer[at] = 0.0
                peak = maxOf(peak, abs(buffer[at]))
            }
            val target = if (peak > 1.0) 1.0 / peak else 1.0
            if (target < 1.0) hold = holdLength else if (hold > 0) hold--
            val recovering = envelope + (1.0 - envelope) * release
            val allowed = if (hold > 0) envelope else if (recovering > 0.999999) 1.0 else recovering
            envelope = minOf(target, allowed)
            val gain = updateWindow(envelope)
            for (ch in 0 until channelCount) {
                val at = offset + ch
                val previous = delay[cursor]
                delay[cursor] = buffer[at]
                buffer[at] = (previous * gain).coerceIn(-1.0, 1.0)
                advance()
            }
        }
    }

    private fun advance() {
        cursor++
        if (cursor == delay.size) cursor = 0
    }

    // A fixed-size minimum segment tree tracks the lookahead envelope.
    private fun updateWindow(value: Double): Double {
        var p = leaf + slot
        tree[p] = value
        while (p > 1) {
            p /= 2
            tree[p] = minOf(tree[p * 2], tree[p * 2 + 1])
        }
        val minimum = tree[1]
        val old = history[slot]
        if (old < 1.0) attenuated--
        if (minimum < 1.0) attenuated++
        history[slot] = minimum
        sum += minimum - old
        slot = (slot + 1) % width
        if (attenuated == 0) {
            sum = width.toDouble()
            return 1.0
        }
        return (sum / width).coerceIn(0.0, 1.0)
    }

    /** Resting PCM fast path: circular byte buffer, no per-sample conversion. */
    fun delayPcm(input: ByteBuffer, out: ByteBuffer) {
        if (channelCount == 0) return
        require(isResting) { "PCM bypass requires unity gain" }
        val frameBytes = channelCount * 2
        var remaining = input.remaining() / frameBytes * frameBytes
        require(out.remaining() >= remaining)
        if (!raw) {
            val target = ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder())
            for (sample in delay) target.putShort(toPcm(sample))
            raw = true
        }
        var position = cursor * 2
        while (remaining > 0) {
            val count = minOf(remaining, bytes.size - position)
            out.put(bytes, position, count)
            input.get(bytes, position, count)
            remaining -= count
            position = (position + count) % bytes.size
        }
        cursor = position / 2
        // The caller supplies whole PCM frames.
        if (input.hasRemaining()) input.position(input.limit())
    }

    private fun switchToDouble() {
        val source = ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder())
        for (i in delay.indices) delay[i] = source.short / 32768.0
        raw = false
    }

    companion object {
        fun boostRoomDb(frequency: Double): Double =
            4.0 + 3.0 * maxOf(0.0, log2(frequency / 1000.0))
    }
}
