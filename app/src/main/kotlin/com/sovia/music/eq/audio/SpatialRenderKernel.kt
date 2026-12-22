package com.sovia.music.eq.audio

import kotlin.math.*

/** Two-channel streaming crossfeed with independent filter state per input. */
internal class CrossfeedRenderer(
    rate: Int,val cutoff: Float,val feed: Float,prior: CrossfeedRenderer?,
) {
    private val lowPole: Float
    private val lowGain: Float
    private val highPole: Float
    private val highGain: Float
    private val trim: Float
    private val low: FloatArray = prior?.low?.copyOf() ?: FloatArray(2)
    private val high: FloatArray = prior?.high?.copyOf() ?: FloatArray(2)
    private val last: FloatArray = prior?.last?.copyOf() ?: FloatArray(2)
    var left=0f
        private set
    var right=0f
        private set

    init {
        require(rate>0 && cutoff in 300f..2000f && feed in 1f..15f)
        val attenuation=feed.toDouble()
        val lowDb=-attenuation*5.0/6.0-3.0
        val highDb=attenuation/6.0-3.0
        val opposite=10.0.pow(lowDb/20.0)
        val shelf=1.0-10.0.pow(highDb/20.0)
        val highHz=cutoff*2.0.pow((lowDb-20.0*log10(shelf))/12.0)
        val pl=exp(-2*PI*cutoff/rate)
        val ph=exp(-2*PI*highHz/rate)
        lowPole=pl.toFloat()
        lowGain=(opposite*(1-pl)).toFloat()
        highPole=ph.toFloat()
        highGain=(1-shelf*(1-ph)).toFloat()
        trim=(1/(1-shelf+opposite)).toFloat()
    }

    fun render(l: Float,r: Float) {
        update(0,l);update(1,r)
        left=(high[0]+low[1])*trim
        right=(high[1]+low[0])*trim
    }

    private fun update(i: Int,x: Float) {
        low[i]=lowGain*x+lowPole*low[i]
        high[i]=highGain*x+highPole*(high[i]-last[i])
        last[i]=x
    }
    fun clear() {
        low.fill(0f);high.fill(0f);last.fill(0f);left=0f;right=0f
    }
}

/** Analytic spherical-head rendering, per-ear fractional delay and shadow filter. */
internal class SphericalHeadRenderer(rate: Int,azimuths: FloatArray) {
    private class Ear(val delay: Float,val b0: Float,val b1: Float,val a1: Float) {
        var x=0f
        var y=0f
        fun filter(input: Float): Float {
            val next=b0*input+b1*x-a1*y
            x=input;y=next
            return next
        }
        fun clear(){x=0f;y=0f}
    }
    private data class Response(val delay: Double,val b0: Double,val b1: Double,val a1: Double)
    private val count=azimuths.size
    private val ringSize=256
    private val history=Array(count){FloatArray(ringSize)}
    private val weights=FloatArray(count)
    private val ears: Array<Ear>
    private var cursor=0
    var left=0f
        private set
    var right=0f
        private set

    init {
        require(rate>0 && count>0 && azimuths.all { it.isFinite() || it.isNaN() })
        val responses=Array(count*2){i ->
            val angle=azimuths[i/2]
            val lfe=angle.isNaN()
            weights[i/2]=if(lfe) 0.5f else if(abs(angle)<1f) 0.71f else 1f
            val k=2.0*rate
            if(lfe) {
                val pole=2*PI*120
                val n=k+pole
                Response(0.0,pole/n,pole/n,(pole-k)/n)
            } else {
                val earAngle=if(i%2==0) -90.0 else 90.0
                val radians=Math.toRadians(abs(((angle-earAngle+540.0)%360.0)-180.0))
                val shadow=1.05+0.95*cos(radians*PI/(150*PI/180))
                val pole=2*343.0/0.0875
                val n=pole+k
                val time=0.0875/343.0*(if(radians<PI/2) -cos(radians) else radians-PI/2)
                Response(time,(pole+shadow*k)/n,(pole-shadow*k)/n,(pole-k)/n)
            }
        }
        val earliest=responses.minOf { it.delay }
        ears=Array(responses.size){i ->
            val p=responses[i]
            Ear(((p.delay-earliest)*rate).toFloat().coerceIn(0f,(ringSize-2).toFloat()),
                p.b0.toFloat(),p.b1.toFloat(),p.a1.toFloat())
        }
    }

    fun render(frame: FloatArray) {
        var l=0f;var r=0f
        for(i in 0 until count) {
            val samples=history[i]
            samples[cursor]=frame[i]
            val weight=weights[i]
            l+=read(samples,ears[i*2])*weight
            r+=read(samples,ears[i*2+1])*weight
        }
        cursor=(cursor+1) and (ringSize-1)
        left=l;right=r
    }

    private fun read(samples: FloatArray,ear: Ear): Float {
        val whole=ear.delay.toInt()
        val frac=ear.delay-whole
        val near=(cursor-whole) and (ringSize-1)
        val far=(near-1) and (ringSize-1)
        return ear.filter(samples[near]+(samples[far]-samples[near])*frac)
    }

    fun clear() {
        history.forEach { it.fill(0f) }
        ears.forEach { it.clear() }
        cursor=0;left=0f;right=0f
    }
}
