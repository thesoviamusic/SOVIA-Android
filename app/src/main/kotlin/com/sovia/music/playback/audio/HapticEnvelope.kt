package com.sovia.music.playback.audio

import com.sovia.music.constants.HapticFocus
import com.sovia.music.constants.HapticSensitivity
import kotlin.math.pow
import kotlin.math.sqrt

/** Converts PCM energy to rate-limited vibration events without copying audio. */
internal class HapticEnvelope {
    data class Pulse(val amplitude: Int,val highlight: Boolean)
    private var focus: HapticFocus?=null
    private var low=0.0
    private var previous=0.0
    private var band=0.0
    private var amplitude=0f
    private var shortRms=0.0
    private var longRms=0.0
    private var lastPulse: Long?=null
    private var lastKick: Long?=null
    private var kickPending=false

    fun reset() {
        focus=null
        low=0.0
        previous=0.0
        band=0.0
        amplitude=0f
        shortRms=0.0
        longRms=0.0
        lastPulse=null
        lastKick=null
        kickPending=false
    }

    fun measure(count: Int, mode: HapticFocus, sensitivity: HapticSensitivity,
        nowMs: Long, sample: (Int)->Short): Pulse? {
        if(count<=0) return null
        if(focus!=mode) {
            low=0.0
            previous=0.0
            band=0.0
            focus=mode
        }
        var energy=0.0
        for(index in 0 until count) {
            val value=sample(index).toDouble()
            val filtered=when(mode) {
                HapticFocus.BALANCE -> value
                HapticFocus.BASS -> { low+=0.034*(value-low);low }
                HapticFocus.VIBE -> { low+=0.12*(value-low);low }
                HapticFocus.VOCAL -> {
                    low=0.959*(low+value-previous)
                    previous=value
                    band+=0.298*(low-band)
                    band
                }
            }
            energy+=filtered*filtered
        }
        val rms=sqrt(energy/count)
        val reference=when(sensitivity) {
            HapticSensitivity.HIGH->6000.0
            HapticSensitivity.MEDIUM->12000.0
            HapticSensitivity.LOW->22000.0
        }
        val intensity=(rms/reference).coerceIn(0.0,1.0).pow(1.5).toFloat()
        val goal=if(intensity<0.03f) 0f else intensity*255f
        amplitude+=(goal-amplitude)*if(goal>amplitude) 0.6f else 0.4f
        shortRms+=0.4*(rms-shortRms)
        longRms+=0.02*(rms-longRms)
        if(shortRms>longRms*1.6 && shortRms>1500.0 && elapsed(nowMs,lastKick,151L)) {
            kickPending=true
            lastKick=nowMs
        }
        if(!elapsed(nowMs,lastPulse,30L)) return null
        lastPulse=nowMs
        val output=amplitude.toInt().coerceIn(0,255)
        if(kickPending) {
            kickPending=false
            if(output>0) return Pulse(output.coerceAtLeast(150),true)
        }
        return if(output>40) Pulse(output/4,false) else null
    }

    private fun elapsed(now: Long,last: Long?,interval: Long)=
        last==null || now<last || now-last>=interval
}
