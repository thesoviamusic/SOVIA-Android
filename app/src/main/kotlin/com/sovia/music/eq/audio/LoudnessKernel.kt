package com.sovia.music.eq.audio

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.tanh

/** Stateful stereo-linked PCM dynamics; owned by a single playback processor. */
internal class LoudnessKernel {
    private var rate=0
    private var blend=0f
    private var envelope=0f
    private var compressorGain=1f
    private var normalization=1f
    private var protection=1f
    private var attack=0f
    private var release=0f
    private var recovery=0f

    fun reset(sampleRate: Int, enabled: Boolean, boostDb: Float, normalizationDb: Float) {
        rate=sampleRate.coerceAtLeast(0)
        blend=if(enabled) 1f else 0f
        envelope=0f
        compressorGain=dbGain(sanitize(boostDb,12f))
        normalization=normalizationTarget(normalizationDb)
        protection=1f
        attack=coefficient(0.008f)
        release=coefficient(0.18f)
        recovery=coefficient(0.08f)
    }

    fun canBypass(enabled: Boolean, normalizationDb: Float): Boolean {
        if(rate<=0 || enabled || blend!=0f ||
            normalizationTarget(normalizationDb)>1.001f || abs(normalization-1f)>0.001f) return false
        normalization=1f
        protection=1f
        return true
    }

    /** Processes complete interleaved frames in place, returning compression meter dB. */
    fun process(pcm: ShortArray, frames: Int, channels: Int, enabled: Boolean,
        boostDb: Float, compression: Float, normalizationDb: Float): Float {
        require(channels in 1..2 && frames>=0 && frames<=pcm.size/channels)
        if(frames==0 || rate<=0 || canBypass(enabled,normalizationDb)) return 0f
        val target=if(enabled) 1f else 0f
        val normTarget=normalizationTarget(normalizationDb)
        val normalizeOnly=target==0f && blend==0f
        val strength=sanitize(compression,1f)
        val threshold=-10f-24f*strength
        val ratioLoss=3f*strength/(1f+3f*strength)
        val makeup=-threshold*ratioLoss*0.5f
        val boost=sanitize(boostDb,12f)
        val toggleStep=1f/(rate*0.15f)
        var reduction=0f
        var minimum=1f
        var cursor=0
        var remaining=frames
        while(remaining>0) {
            val count=if(normalizeOnly) remaining else minOf(32,remaining)
            val attenuation=if(normalizeOnly) 0f else
                minOf(0f,threshold-20f*log10(envelope.coerceAtLeast(1e-6f)))*ratioLoss
            reduction=minOf(reduction,attenuation)
            val goal=if(normalizeOnly) compressorGain else dbGain(boost+makeup+attenuation)
            val gainStep=(goal-compressorGain)/count
            val normStep=(normTarget-normalization)/count
            repeat(count) {
                normalization+=normStep
                val left=pcm[cursor]*(1f/32768f)*normalization
                val right=if(channels==2) pcm[cursor+1]*(1f/32768f)*normalization else left
                val peak=maxOf(abs(left),abs(right))
                if(!normalizeOnly) {
                    envelope+=(peak-envelope)*if(peak>envelope) attack else release
                    compressorGain+=gainStep
                    blend=if(target>blend) minOf(target,blend+toggleStep) else maxOf(target,blend-toggleStep)
                }
                val wetGain=if(normalizeOnly) 1f else compressorGain
                val wetPeak=peak*wetGain
                val allowed=if(wetPeak>CEILING) CEILING/wetPeak else 1f
                protection=minOf(allowed,protection+(1f-protection)*recovery)
                minimum=minOf(minimum,protection)
                val applied=wetGain*protection
                val scale=if(normalizeOnly) applied else 1f+(applied-1f)*blend
                pcm[cursor]=encode(left*scale)
                if(channels==2) pcm[cursor+1]=encode(right*scale)
                cursor+=channels
            }
            compressorGain=goal
            normalization=normTarget
            remaining-=count
        }
        return if(normalizeOnly) 0f else
            (reduction+20f*log10(minimum.coerceAtLeast(1e-6f)))*blend
    }

    private fun coefficient(seconds: Float): Float =
        if(rate<=0) 0f else 1f-exp(-1f/(rate*seconds))

    private companion object {
        const val CEILING=0.944f
        fun sanitize(value: Float, maximum: Float)=if(value.isFinite()) value.coerceIn(0f,maximum) else 0f
        fun dbGain(db: Float)=10f.pow(db/20f)
        fun normalizationTarget(db: Float): Float {
            val safe=sanitize(db,3f)
            return if(safe>0.01f) dbGain(safe) else 1f
        }
        fun encode(value: Float): Short {
            val magnitude=abs(value)
            val shaped=if(magnitude<=0.95f) value else
                (0.95f+0.05f*tanh((magnitude-0.95f)/0.05f))*if(value<0f) -1f else 1f
            return (shaped*32767f).roundToInt().coerceIn(-32768,32767).toShort()
        }
    }
}
