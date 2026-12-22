package com.sovia.music.crossmix

import com.sovia.music.constants.TransportEffect
import kotlin.math.PI
import kotlin.math.sin

private class TransportEnvelope(progress: Float,durationMs: Float) {
    val t=if(progress.isFinite()) progress.coerceIn(0f,1f) else 0f
    private val duration=if(durationMs.isFinite()&&durationMs>0f) durationMs else 1f
    fun window(start: Float,end: Float)=ramp(t,start,end)
    fun fade(start: Float,end: Float)=smooth(window(start,end))
    fun pulse(start: Float,peak: Float,release: Float)=fade(start,peak)*(1f-fade(peak,release))
    fun deckStart(maximum: Float,portion: Float)=1f-minOf(maximum/duration,portion)
}

fun TransportEffect.evaluate(role: CrossmixRole,p: Float,lengthMs: Float,out: FxParams) {
    out.reset()
    val e=TransportEnvelope(p,lengthMs)
    val t=e.t
    val outgoing=role==CrossmixRole.Outgoing
    when(this) {
        TransportEffect.OFF -> out.gain=if(outgoing) 1f-smooth(t) else smooth(t)
        TransportEffect.ECHO -> {
            if(outgoing) {
                out.gain=1f-e.fade(0.05f,0.7f)
                out.echoBeats=0.75f
                out.echoSend=0.85f*e.fade(0f,0.4f)
                out.echoFeedback=0.55f+0.2f*e.window(0.3f,0.75f)
                out.echoTone=0.55f-0.25f*e.window(0.5f,1f)
                out.highCutHz=sweepDown(e.window(0.45f,1f),FxParams.OpenHz,4500f)
            } else {
                out.gain=e.fade(0f,0.75f)
                out.echoBeats=0.5f;out.echoSend=0.6f*e.pulse(0f,0.15f,0.85f)
                out.echoFeedback=0.45f;out.echoTone=0.5f
                out.lowCutHz=sweepDown(e.window(0f,0.6f),300f,0f)
            }
        }
        TransportEffect.REWIND,TransportEffect.TAPE_STOP -> {
            val rewind=this==TransportEffect.REWIND
            if(outgoing) {
                val start=e.deckStart(if(rewind) 2500f else 3000f,if(rewind) 0.6f else 0.7f)
                val amount=e.window(start,1f)
                if(amount>0f) {
                    out.deck=if(rewind) FxParams.Deck.SpinBack else FxParams.Deck.TapeStop
                    out.deckAmount=amount
                }
                out.highCutHz=sweepDown(amount,FxParams.OpenHz,if(rewind) 2400f else 1600f)
                if(rewind) out.reverbSend=0.35f*amount
                val dip=if(rewind) 0.25f else 0.2f
                out.gain=(1f-dip*e.fade(0f,start))*(1f-smooth(ramp(amount,if(rewind) 0.6f else 0.7f,1f)))
            } else {
                out.gain=e.fade(0f,if(rewind) 0.8f else 0.7f)
                out.highCutHz=sweepUp(e.window(0f,if(rewind) 0.9f else 1f),if(rewind) 700f else 900f,FxParams.OpenHz)
                if(rewind) out.reverbSend=0.4f*e.fade(0f,0.15f)*(1f-e.window(0.3f,1f))
                else out.crush=0.3f*(1f-e.window(0f,0.6f))
            }
        }
        TransportEffect.FAR_AWAY -> {
            out.gain=if(outgoing) 1f-e.fade(0.5f,1f) else e.fade(0f,0.35f)
            out.recede(if(outgoing) e.fade(0f,0.85f) else 1f-e.fade(0.1f,0.95f),
                side=if(outgoing) -1f else 1f)
        }
        TransportEffect.REVERB -> {
            if(outgoing) {
                out.gain=1f-e.fade(0.1f,0.75f)
                out.reverbSend=0.9f*e.fade(0f,0.6f)
                out.reverbSize=0.9f;out.reverbFreeze=0.6f*e.window(0.7f,1f)
                out.highCutHz=sweepDown(e.window(0.2f,1f),FxParams.OpenHz,2200f)
            } else {
                out.gain=e.fade(0.15f,0.9f)
                out.reverbSend=0.6f*e.fade(0f,0.15f)*(1f-e.fade(0.3f,1f))
                out.highCutHz=sweepUp(e.window(0.1f,0.9f),1200f,FxParams.OpenHz)
            }
        }
        TransportEffect.FILTER -> {
            val phase=sin(PI.toFloat()*t)
            out.resonance=0.707f+(if(outgoing) 0.55f else 0.35f)*phase
            if(outgoing) {
                out.highCutHz=sweepDown(smooth(t),FxParams.OpenHz,260f)
                out.gain=1f-e.fade(0.55f,1f)
            } else {
                out.lowCutHz=sweepDown(smooth(t),1400f,0f)
                out.gain=e.fade(0f,0.5f)
            }
        }
    }
}
