package com.sovia.music.eq.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.sovia.music.eq.AudioFxService
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class EightDParams(
    val enabled: Boolean = false,
    val rotationSpeedHz: Float = 0.15f,
    val depth: Float = 0.85f,
    val reverbLevel: Float = 0.4f,
)

@UnstableApi
class EightDAudioProcessor(private val audioFx: AudioFxService) : BaseAudioProcessor() {
    private var rate = 0
    private val rotation = StereoRotation()
    private var samples = ShortArray(0)

    fun canBypass(): Boolean = rate <= 0 || (!audioFx.eightD.enabled && rotation.settledOff)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2) {
            rate = 0
            return AudioProcessor.AudioFormat.NOT_SET
        }
        rate = inputAudioFormat.sampleRate
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val length = inputBuffer.remaining()
        if (length == 0) return
        val out = replaceOutputBuffer(length).order(ByteOrder.nativeOrder())
        if (canBypass()) {
            out.put(inputBuffer).flip()
            return
        }
        val frames = length / 4
        val count = frames * 2
        if (samples.size < count) samples = ShortArray(count)
        inputBuffer.duplicate().order(ByteOrder.nativeOrder()).asShortBuffer().get(samples, 0, count)
        inputBuffer.position(inputBuffer.position() + count * 2)
        val params = audioFx.eightD
        rotation.apply(samples, frames, rate, params.enabled, params.depth, params.rotationSpeedHz)
        out.asShortBuffer().put(samples, 0, count)
        out.position(count * 2)
        out.put(inputBuffer)
        out.flip()
    }

    override fun onFlush() { rotation.reset(audioFx.eightD.depth) }
    override fun onReset() { rate = 0; rotation.reset(); samples = ShortArray(0) }
}
