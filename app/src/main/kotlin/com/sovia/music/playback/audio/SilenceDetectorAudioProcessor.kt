package com.sovia.music.playback.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

@UnstableApi
@Suppress("DEPRECATION")
class SilenceDetectorAudioProcessor(
    private val minSilenceDurationUs: Long = 2_000_000L,
    private val silenceThreshold: Int = 256,
    private val onLongSilence: () -> Unit,
) : AudioProcessor {
    private var pending = AudioProcessor.AudioFormat.NOT_SET
    private var current = AudioProcessor.AudioFormat.NOT_SET
    private var storage = EMPTY
    private var output = EMPTY
    private var ended = false
    private val tracker = PcmSilenceTracker(minSilenceDurationUs, silenceThreshold)

    @Volatile var instantModeEnabled = false

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT ||
            inputAudioFormat.sampleRate <= 0 || inputAudioFormat.channelCount <= 0) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        pending = inputAudioFormat
        return inputAudioFormat
    }

    override fun isActive(): Boolean = true

    fun canBypass(): Boolean {
        if (!instantModeEnabled) tracker.reset()
        return !instantModeEnabled || current == AudioProcessor.AudioFormat.NOT_SET
    }

    fun inspect(inputBuffer: ByteBuffer) {
        if (!instantModeEnabled) {
            tracker.reset()
            return
        }
        if (current != AudioProcessor.AudioFormat.NOT_SET) {
            tracker.scan(inputBuffer, current.sampleRate, current.channelCount, onLongSilence)
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        inspect(inputBuffer)
        val length = inputBuffer.remaining()
        if (storage.capacity() < length) {
            storage = ByteBuffer.allocateDirect(length).order(ByteOrder.nativeOrder())
        }
        storage.clear()
        storage.put(inputBuffer)
        storage.flip()
        output = storage
    }

    fun resetTracking() = tracker.reset()
    fun isCurrentlySilent(): Boolean = tracker.isSilent

    override fun queueEndOfStream() { ended = true }

    override fun getOutput(): ByteBuffer {
        val result = output
        output = EMPTY
        return result
    }

    override fun isEnded(): Boolean = ended && !output.hasRemaining()

    @Deprecated("Deprecated in AudioProcessor")
    override fun flush() {
        current = pending
        output = EMPTY
        ended = false
        tracker.reset()
    }

    @Deprecated("Deprecated in AudioProcessor")
    override fun reset() {
        pending = AudioProcessor.AudioFormat.NOT_SET
        flush()
        storage = EMPTY
    }

    companion object {
        private val EMPTY = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    }
}
