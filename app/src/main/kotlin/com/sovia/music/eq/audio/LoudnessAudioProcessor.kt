package com.sovia.music.eq.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import com.sovia.music.eq.AudioFxService
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class LoudnessParams(
    val enabled: Boolean=false,
    val boostDb: Float=4f,
    val compression: Float=0.3f,
)

@UnstableApi
@Suppress("DEPRECATION")
class LoudnessAudioProcessor(
    private val service: AudioFxService,
    private val level: TrackLevel=TrackLevel(),
): AudioProcessor {
    private var pending=AudioProcessor.AudioFormat.NOT_SET
    private var channels=0
    private val dynamics=LoudnessKernel()
    private var storage=EMPTY
    private var output=EMPTY
    private var samples=ShortArray(0)
    private var ended=false

    private fun normDb()=if(service.normalize) level.boostDb else 0f

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        pending=if(inputAudioFormat.encoding==C.ENCODING_PCM_16BIT &&
            inputAudioFormat.channelCount in 1..2 && inputAudioFormat.sampleRate>0)
            inputAudioFormat else AudioProcessor.AudioFormat.NOT_SET
        return pending
    }

    override fun isActive()=pending!=AudioProcessor.AudioFormat.NOT_SET

    fun canBypass(): Boolean {
        if(channels==0 || !dynamics.canBypass(service.loudness.enabled,normDb())) return false
        if(service.loudnessReductionDb!=0f) service.loudnessReductionDb=0f
        return true
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes=inputBuffer.remaining()
        if(bytes==0) return
        if(storage.capacity()<bytes) storage=ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder())
        else storage.clear()
        output=storage
        val settings=service.loudness
        val normalization=normDb()
        if(channels==0 || dynamics.canBypass(settings.enabled,normalization)) {
            service.loudnessReductionDb=0f
            storage.put(inputBuffer).flip()
            return
        }
        val frames=bytes/(channels*2)
        val count=frames*channels
        if(samples.size<count) samples=ShortArray(count)
        inputBuffer.duplicate().order(ByteOrder.nativeOrder()).asShortBuffer().get(samples,0,count)
        inputBuffer.position(inputBuffer.position()+count*2)
        service.loudnessReductionDb=dynamics.process(samples,frames,channels,settings.enabled,
            settings.boostDb,settings.compression,normalization)
        storage.asShortBuffer().put(samples,0,count)
        storage.position(count*2)
        // Media3 supplies complete frames. Preserve any unexpected trailing bytes rather than stall.
        storage.put(inputBuffer)
        storage.flip()
    }

    override fun queueEndOfStream() { ended=true }
    override fun getOutput(): ByteBuffer=output.also { output=EMPTY }
    override fun isEnded()=ended && output===EMPTY

    @Deprecated("Deprecated in Java")
    override fun flush() {
        ended=false
        output=EMPTY
        val valid=pending!=AudioProcessor.AudioFormat.NOT_SET
        channels=if(valid) pending.channelCount else 0
        val settings=service.loudness
        dynamics.reset(if(valid) pending.sampleRate else 0,settings.enabled,settings.boostDb,normDb())
        service.loudnessReductionDb=0f
    }

    override fun reset() {
        pending=AudioProcessor.AudioFormat.NOT_SET
        flush()
        storage=EMPTY
        samples=ShortArray(0)
    }

    private companion object {
        val EMPTY: ByteBuffer=ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
    }
}
