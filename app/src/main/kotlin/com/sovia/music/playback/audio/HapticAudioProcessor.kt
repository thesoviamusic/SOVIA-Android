package com.sovia.music.playback.audio

import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import com.sovia.music.constants.HapticFocus
import com.sovia.music.constants.HapticSensitivity
import java.nio.ByteBuffer
import java.nio.ByteOrder

@UnstableApi
@Suppress("DEPRECATION")
class HapticAudioProcessor(private val onHapticUpdate: (Int,Boolean)->Unit): AudioProcessor {
    private var pending=AudioProcessor.AudioFormat.NOT_SET
    private var channels=0
    private var rate=0
    private val meter=HapticEnvelope()
    private var buffer=EMPTY
    private var output=EMPTY
    private var ended=false
    private var wasEnabled=false

    @Volatile var enabled=false
    @Volatile var sensitivity=HapticSensitivity.MEDIUM
    @Volatile var focus=HapticFocus.VIBE

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if(inputAudioFormat.encoding!=C.ENCODING_PCM_16BIT ||
            inputAudioFormat.sampleRate<=0 || inputAudioFormat.channelCount<=0)
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        pending=inputAudioFormat
        return inputAudioFormat
    }

    override fun isActive()=true
    fun canBypass()=!enabled || rate<=0 || channels<=0

    fun inspect(inputBuffer: ByteBuffer) {
        if(canBypass()) {
            if(wasEnabled) meter.reset()
            wasEnabled=false
            return
        }
        if(!wasEnabled) meter.reset()
        wasEnabled=true
        val count=(inputBuffer.remaining()/2/channels)*channels
        if(count==0) return
        val pcm=inputBuffer.duplicate().order(ByteOrder.nativeOrder()).asShortBuffer()
        val pulse=meter.measure(count,focus,sensitivity,SystemClock.elapsedRealtime()) { pcm.get(it) }
        if(pulse!=null) onHapticUpdate(pulse.amplitude,pulse.highlight)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if(!inputBuffer.hasRemaining()) { output=EMPTY;return }
        inspect(inputBuffer)
        val size=inputBuffer.remaining()
        if(buffer.capacity()<size) buffer=ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        else buffer.clear()
        buffer.put(inputBuffer).flip()
        output=buffer
    }

    override fun queueEndOfStream() { ended=true }
    override fun getOutput(): ByteBuffer=output.also { output=EMPTY }
    override fun isEnded()=ended && output===EMPTY

    @Deprecated("Deprecated in AudioProcessor")
    override fun flush() {
        output=EMPTY
        ended=false
        wasEnabled=false
        meter.reset()
        val valid=pending!=AudioProcessor.AudioFormat.NOT_SET
        channels=if(valid) pending.channelCount else 0
        rate=if(valid) pending.sampleRate else 0
    }

    @Deprecated("Deprecated in AudioProcessor")
    override fun reset() {
        pending=AudioProcessor.AudioFormat.NOT_SET
        flush()
        buffer=EMPTY
    }

    private companion object {
        val EMPTY: ByteBuffer=ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    }
}
