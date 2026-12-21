package com.sovia.music.playback.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Counts consecutive quiet PCM16 frames without moving the caller's buffer cursor. */
internal class PcmSilenceTracker(durationUs: Long, threshold: Int) {
    private val duration = durationUs.coerceIn(1L, 86_400_000_000L)
    private val limit = threshold.coerceIn(1, 32768)
    private var quietFrames = 0L
    private var partialSamples = 0
    private var partialQuiet = true
    private var previousRate = 0
    private var previousChannels = 0

    @Volatile var isSilent = false
        private set

    @Synchronized fun reset() {
        quietFrames = 0L
        partialSamples = 0
        partialQuiet = true
        isSilent = false
    }

    @Synchronized fun scan(input: ByteBuffer, sampleRate: Int, channels: Int, notify: () -> Unit) {
        if (sampleRate !in 1..768000 || channels !in 1..256) return
        if (sampleRate != previousRate || channels != previousChannels) {
            reset()
            previousRate = sampleRate
            previousChannels = channels
        }

        val required = ((duration * sampleRate + 999_999L) / 1_000_000L).coerceAtLeast(1L)
        val samples = input.duplicate().order(ByteOrder.nativeOrder()).asShortBuffer()
        while (samples.hasRemaining()) {
            val sample = samples.get().toInt()
            if (sample <= -limit || sample >= limit) partialQuiet = false
            partialSamples++
            if (partialSamples == channels) {
                if (partialQuiet) {
                    if (quietFrames < required) quietFrames++
                    if (quietFrames == required && !isSilent) {
                        isSilent = true
                        // Mark the transition before invoking the callback.
                        notify()
                    }
                } else {
                    quietFrames = 0L
                    isSilent = false
                }
                partialSamples = 0
                partialQuiet = true
            }
        }
    }
}
