package com.sovia.music.eq.audio

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class SoviaLoudnessKernelTest {
    @Test fun disabledDynamicsDoesNotModifyPcm() {
        val kernel=LoudnessKernel()
        kernel.reset(48000,false,4f,0f)
        val pcm=shortArrayOf(-32768,32767,123,-456)
        val before=pcm.copyOf()
        assertEquals(0f,kernel.process(pcm,2,2,false,4f,0.3f,0f),0f)
        assertArrayEquals(before,pcm)
    }
    @Test fun steadyWetOutputStaysBelowCeiling() {
        val kernel=LoudnessKernel()
        kernel.reset(48000,true,12f,3f)
        val pcm=ShortArray(8192) { if(it%2==0) 32767 else -32768 }
        val reduction=kernel.process(pcm,4096,2,true,12f,0.3f,3f)
        assertTrue(reduction.isFinite())
        assertTrue(pcm.all { abs(it.toInt())<=30933 })
    }
    @Test fun normalizedMonoIsBoundedAndInvalidParametersAreSafe() {
        val kernel=LoudnessKernel()
        kernel.reset(44100,false,Float.NaN,3f)
        val pcm=ShortArray(1024){32767}
        kernel.process(pcm,1024,1,false,Float.NaN,Float.NaN,3f)
        assertTrue(pcm.all { it in 0..30933 })
        kernel.reset(44100,true,Float.NaN,Float.NaN)
        assertTrue(kernel.process(pcm,1024,1,true,Float.NaN,Float.NaN,Float.NaN).isFinite())
    }
}
