package com.sovia.music.eq.audio

import org.junit.Assert.*
import org.junit.Test

class PcmDspReplacementTest {
    @Test fun identityCascadePreservesSignal() {
        val input = doubleArrayOf(0.25,-0.5,0.1,-0.1)
        val original = input.copyOf()
        PcmBiquadCascade(doubleArrayOf(1.0,0.0,0.0,0.0,0.0),2,1.0).process(input,2)
        assertArrayEquals(original,input,1e-12)
    }

    @Test fun stateCarriesAcrossBufferBoundary() {
        val coeff = doubleArrayOf(0.5,0.25,0.0,-0.1,0.0)
        val entire = doubleArrayOf(1.0,0.0,0.0,0.0)
        PcmBiquadCascade(coeff,1,1.0).process(entire,4)
        val filter = PcmBiquadCascade(coeff,1,1.0)
        val head = doubleArrayOf(1.0,0.0); val tail = doubleArrayOf(0.0,0.0)
        filter.process(head,2)
        filter.process(tail,2)
        assertArrayEquals(entire,head+tail,1e-12)
    }

    @Test fun profileAdoptionPreservesUnchangedFilter() {
        val coeff = doubleArrayOf(0.5,0.25,0.1,-0.2,0.03)
        val previous = PcmBiquadCascade(coeff,1,1.0)
        previous.process(doubleArrayOf(1.0,0.5,-0.1),3)
        val replacement = PcmBiquadCascade(coeff,1,1.0)
        replacement.adoptHistory(previous)
        val a = doubleArrayOf(0.2,0.3); val b = a.copyOf()
        previous.process(a,2); replacement.process(b,2)
        assertArrayEquals(a,b,1e-12)
    }

    @Test fun disabledRotationIsTransparent() {
        val rotation = StereoRotation()
        val samples = shortArrayOf(2000,-1000,3000,-32768)
        val original = samples.copyOf()
        rotation.apply(samples,2,48000,false,0.9f,0.2f)
        assertArrayEquals(original,samples)
        assertTrue(rotation.settledOff)
    }

    @Test fun rotationReturnsToBypass() {
        val rotation = StereoRotation()
        val samples = ShortArray(2000) { 1000 }
        rotation.apply(samples,1000,48000,true,0.9f,0.2f)
        assertFalse(rotation.settledOff)
        rotation.apply(samples,1000,48000,false,0.9f,0.2f)
        assertTrue(rotation.settledOff)
    }
}
