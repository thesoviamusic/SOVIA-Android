package com.sovia.music.playback.audio

import androidx.media3.common.Format
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import com.sovia.music.eq.AudioFxService
import com.sovia.music.eq.audio.ReplayGainTags
import com.sovia.music.eq.audio.TrackLevel
import java.nio.ByteBuffer

@UnstableApi
class CrossmixClockSink(
    delegate: AudioSink,
    private val processor: CrossmixTransitionAudioProcessor,
    private val audioFx: AudioFxService? = null,
    private val replayGain: ReplayGainTags? = null,
    private val trackLevel: TrackLevel? = null,
    private val spectrum: AudioSpectrum? = null,
) : ForwardingAudioSink(delegate) {

    private val clock = BufferTimestampGate()
    private var requestedVolume = 1f
    private var lastGain: Float? = null

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        if (clock.accept(presentationTimeUs)) {
            processor.onInputTimestamp(presentationTimeUs)
            spectrum?.onBuffer(buffer, presentationTimeUs)
        }
        refreshGain()
        return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
    }

    override fun setVolume(volume: Float) {
        requestedVolume = volume
        refreshGain(force = true)
    }

    private fun refreshGain(force: Boolean = false) {
        val fx = audioFx
        val base = fx?.volumeCurve?.gain(requestedVolume) ?: requestedVolume
        val tags = if (fx != null) replayGain?.linear(fx.replayGain, fx.normalize) ?: 1f else 1f
        val level = if (fx?.normalize == true && replayGain?.present != true)
            trackLevel?.linear?.coerceIn(0.03f, 1f) ?: 1f
        else 1f
        val gain = PlaybackGain.combine(base, tags, level)
        if (force || gain != lastGain) {
            super.setVolume(gain)
            lastGain = gain
        }
    }

    override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
        spectrum?.configure(inputFormat)
        super.configure(inputFormat, specifiedBufferSize, outputChannels)
        clock.reset()
        lastGain = null
    }

    override fun flush() {
        clock.reset()
        spectrum?.flush()
        super.flush()
    }

    override fun setOutputStreamOffsetUs(outputStreamOffsetUs: Long) {
        processor.onStreamOffset(outputStreamOffsetUs)
        spectrum?.onStreamOffset(outputStreamOffsetUs)
        super.setOutputStreamOffsetUs(outputStreamOffsetUs)
    }
}
