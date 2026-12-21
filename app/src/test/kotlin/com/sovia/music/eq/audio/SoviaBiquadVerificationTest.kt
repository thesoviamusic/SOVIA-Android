package com.sovia.music.eq.audio

import com.sovia.music.eq.data.FilterType
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class SoviaBiquadVerificationTest {
    @Test fun agreesWithStandardTransferFunction() {
        for (rate in listOf(44100,48000,96000,192000))
            for (type in FilterType.entries)
                for (frequency in listOf(20.0,1000.0,15000.0))
                    for (gain in listOf(-12.0,0.0,12.0))
                        for (q in listOf(0.1,0.707,10.0)) {
                            val c = DoubleArray(5)
                            Biquad.coefficients(type,frequency,gain,q,rate,c)
                            val w = 2*PI*frequency/rate
                            val cosW = cos(w)
                            val alpha = sin(w)/(2*q)
                            val a = 10.0.pow(gain/40)
                            val d = 2*sqrt(a)*alpha
                            val v = when(type) {
                                FilterType.PK -> doubleArrayOf(1+alpha*a,-2*cosW,1-alpha*a,1+alpha/a,-2*cosW,1-alpha/a)
                                FilterType.LPQ -> doubleArrayOf((1-cosW)/2,1-cosW,(1-cosW)/2,1+alpha,-2*cosW,1-alpha)
                                FilterType.HPQ -> doubleArrayOf((1+cosW)/2,-1-cosW,(1+cosW)/2,1+alpha,-2*cosW,1-alpha)
                                FilterType.LSC -> doubleArrayOf(a*((a+1)-(a-1)*cosW+d),2*a*((a-1)-(a+1)*cosW),a*((a+1)-(a-1)*cosW-d),(a+1)+(a-1)*cosW+d,-2*((a-1)+(a+1)*cosW),(a+1)+(a-1)*cosW-d)
                                FilterType.HSC -> doubleArrayOf(a*((a+1)+(a-1)*cosW+d),-2*a*((a-1)+(a+1)*cosW),a*((a+1)+(a-1)*cosW-d),(a+1)-(a-1)*cosW+d,2*((a-1)-(a+1)*cosW),(a+1)-(a-1)*cosW-d)
                            }
                            val expected = doubleArrayOf(v[0]/v[3],v[1]/v[3],v[2]/v[3],v[4]/v[3],v[5]/v[3])
                            assertArrayEquals(expected,c,1e-11)
                            for (probe in listOf(20.0,200.0,1000.0,5000.0,20000.0)) {
                                val z = 2*PI*probe/rate
                                val nr = c[0]+c[1]*cos(z)+c[2]*cos(2*z)
                                val ni = c[1]*sin(z)+c[2]*sin(2*z)
                                val dr = 1+c[3]*cos(z)+c[4]*cos(2*z)
                                val di = c[3]*sin(z)+c[4]*sin(2*z)
                                val db = 10*log10(max(1e-20,nr*nr+ni*ni)/max(1e-20,dr*dr+di*di))
                                assertEquals(db,Biquad.magnitudeDb(c,0,probe,rate),1e-5)
                            }
                        }
    }

    @Test fun boundariesAreSafe() {
        assertArrayEquals(doubleArrayOf(20.0),ResponseCurve.logSpaced(1),0.0)
        assertTrue(ResponseCurve.logSpaced(0).isEmpty())
        val c = DoubleArray(5)
        Biquad.coefficients(FilterType.PK,Double.NaN,3.0,1.0,48000,c)
        assertArrayEquals(doubleArrayOf(1.0,0.0,0.0,0.0,0.0),c,0.0)
    }
}
