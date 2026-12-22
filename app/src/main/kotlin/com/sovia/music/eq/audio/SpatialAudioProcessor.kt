package com.sovia.music.eq.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import com.sovia.music.eq.AudioFxService
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.tanh

enum class SpatialMode { Crossfeed, Speakers }

data class SpatialParams(
    val enabled: Boolean=false,
    val mode: SpatialMode=SpatialMode.Crossfeed,
    val cutoffHz: Float=700f,
    val feedDb: Float=4.5f,
    val speakerAngle: Float=30f,
    val amount: Float=1f,
    val surround: Boolean=false,
    val mono: Boolean=false,
)

@UnstableApi
@Suppress("DEPRECATION")
class SpatialAudioProcessor(private val service: AudioFxService): AudioProcessor {
    private var pending=AudioProcessor.AudioFormat.NOT_SET
    private var rate=0
    private var channels=0
    private var storage=EMPTY
    private var output=EMPTY
    private var ended=false
    private var crossfeed: CrossfeedRenderer?=null
    private var speakers: SphericalHeadRenderer?=null
    private var angle=Float.NaN
    private var frame=FloatArray(0)
    private var wet=0f
    private var monoMix=0f

    override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val n=inputAudioFormat.channelCount
        pending=if(inputAudioFormat.encoding==C.ENCODING_PCM_16BIT && inputAudioFormat.sampleRate>0 &&
            (n==2 || n in 3..8 && service.spatial.surround)) inputAudioFormat
            else AudioProcessor.AudioFormat.NOT_SET
        return if(pending==AudioProcessor.AudioFormat.NOT_SET||n==2) pending
            else AudioProcessor.AudioFormat(pending.sampleRate,2,C.ENCODING_PCM_16BIT)
    }

    override fun isActive()=pending!=AudioProcessor.AudioFormat.NOT_SET
    private fun target(p: SpatialParams)=if(p.enabled&&!service.stage.enabled) safe(p.amount,0f,0f,1f) else 0f

    fun canBypass(): Boolean {
        val p=service.spatial
        return channels==2 && target(p)==0f && wet==0f && !p.mono && monoMix==0f
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if(!inputBuffer.hasRemaining()) return
        if(channels<2) {
            inputBuffer.position(inputBuffer.limit())
            return
        }
        val frames=inputBuffer.remaining()/(channels*2)
        val settings=service.spatial
        val size=if(channels>2) frames*4 else inputBuffer.remaining()
        if(storage.capacity()<size) storage=ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())
        else storage.clear()
        output=storage
        if(channels==2 && target(settings)==0f && wet==0f && !settings.mono && monoMix==0f) {
            storage.put(inputBuffer).flip()
            return
        }
        val samples=inputBuffer.duplicate().order(ByteOrder.nativeOrder()).asShortBuffer()
        val destination=storage.asShortBuffer()
        val step=1f/(rate*0.15f)
        val amount=target(settings)
        val monoTarget=if(settings.mono) 1f else 0f
        val useHead=channels>2||settings.mode==SpatialMode.Speakers
        if(useHead) {
            val requestedAngle=safe(settings.speakerAngle,30f,5f,90f)
            if(speakers==null || channels==2 && requestedAngle!=angle) {
                speakers=SphericalHeadRenderer(rate,if(channels>2) positions(channels) else floatArrayOf(-requestedAngle,requestedAngle))
                angle=requestedAngle
            }
        } else {
            val cutoff=safe(settings.cutoffHz,700f,300f,2000f)
            val feed=safe(settings.feedDb,4.5f,1f,15f)
            if(crossfeed?.cutoff!=cutoff||crossfeed?.feed!=feed) crossfeed=CrossfeedRenderer(rate,cutoff,feed,crossfeed)
        }
        val head=speakers
        val cf=crossfeed
        repeat(frames) {
            if(channels>2) {
                for(i in 0 until channels) frame[i]=samples.get()/32768f
                head!!.render(frame)
                val gain=if(channels<=4) 0.70f else if(channels<=6) 0.55f else 0.48f
                var l=head.left*gain
                var r=head.right*gain
                if(settings.mono) { val centre=(l+r)*0.5f;l=centre;r=centre }
                destination.put(encode(l)).put(encode(r))
            } else {
                var l=samples.get()/32768f
                var r=samples.get()/32768f
                monoMix=move(monoMix,monoTarget,step)
                val centre=(l+r)*0.5f
                l+=(centre-l)*monoMix
                r+=(centre-r)*monoMix
                wet=move(wet,amount,step)
                val renderedL: Float
                val renderedR: Float
                if(useHead) {
                    frame[0]=l;frame[1]=r
                    head!!.render(frame)
                    renderedL=head.left*0.6f;renderedR=head.right*0.6f
                } else {
                    cf!!.render(l,r)
                    renderedL=cf.left;renderedR=cf.right
                }
                destination.put(encode(l+(renderedL-l)*wet))
                    .put(encode(r+(renderedR-r)*wet))
            }
        }
        inputBuffer.position(inputBuffer.position()+frames*channels*2)
        storage.position(frames*4)
        if(channels==2) storage.put(inputBuffer)
        else inputBuffer.position(inputBuffer.limit())
        storage.flip()
    }

    override fun queueEndOfStream(){ended=true}
    override fun getOutput(): ByteBuffer=output.also { output=EMPTY }
    override fun isEnded()=ended&&output===EMPTY

    @Deprecated("Deprecated in Java")
    override fun flush() {
        output=EMPTY;ended=false
        val valid=pending!=AudioProcessor.AudioFormat.NOT_SET
        val nextRate=if(valid) pending.sampleRate else 0
        val nextChannels=if(valid) pending.channelCount else 0
        if(nextRate!=rate||nextChannels!=channels) {
            rate=nextRate;channels=nextChannels;frame=FloatArray(channels)
            speakers=null;crossfeed=null;angle=Float.NaN
        }
        speakers?.clear();crossfeed?.clear()
        val p=service.spatial
        wet=target(p);monoMix=if(p.mono) 1f else 0f
    }

    override fun reset() {
        pending=AudioProcessor.AudioFormat.NOT_SET
        flush();storage=EMPTY
    }

    private companion object {
        val EMPTY: ByteBuffer=ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
        fun safe(v: Float,fallback: Float,lo: Float,hi: Float)=if(v.isFinite()) v.coerceIn(lo,hi) else fallback
        fun move(v: Float,t: Float,step: Float)=if(v<t) minOf(t,v+step) else maxOf(t,v-step)
        fun encode(v: Float): Short {
            if(!v.isFinite()) return 0
            val m=abs(v)
            val x=if(m<=0.9f) v else (0.9f+0.1f*tanh((m-0.9f)/0.1f))*if(v<0) -1f else 1f
            return (x*32767f).roundToInt().coerceIn(-32768,32767).toShort()
        }
        fun positions(n: Int)=when(n) {
            3->floatArrayOf(-30f,30f,0f)
            4->floatArrayOf(-30f,30f,-110f,110f)
            5->floatArrayOf(-30f,30f,0f,-110f,110f)
            6->floatArrayOf(-30f,30f,0f,Float.NaN,-110f,110f)
            7->floatArrayOf(-30f,30f,0f,Float.NaN,180f,-90f,90f)
            else->floatArrayOf(-30f,30f,0f,Float.NaN,-150f,150f,-90f,90f)
        }
    }
}
