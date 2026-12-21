package com.sovia.music.crossmix

import org.junit.Assert.*
import org.junit.Test

class BeatAlignmentTest {
    @Test fun equalTempoDoesNotStretch() {
        val fit = BeatAlignment.align(500.0, 500.0, 0.1)!!
        assertEquals(1.0, fit.incomingSpeed, 0.0)
        assertEquals(1.0, fit.outgoingSpeed, 0.0)
    }
    @Test fun halfTimeIsRecognized() {
        assertEquals(2.0, BeatAlignment.choose(120.0,60.0,0.1)!!.factor,0.0)
        assertEquals(0.5, BeatAlignment.choose(60.0,120.0,0.1)!!.factor,0.0)
    }
    @Test fun onlySlowerDeckAccelerates() {
        val fit = BeatAlignment.align(500.0,550.0,0.11)!!
        assertEquals(1.1,fit.incomingSpeed,1e-8)
        assertEquals(1.0,fit.outgoingSpeed,0.0)
        assertNull(BeatAlignment.align(500.0,650.0,0.1))
    }
    @Test fun invalidTempoCannotProduceNonfinitePlan() {
        assertNull(BeatAlignment.choose(Double.NaN,120.0,0.1))
        assertNull(BeatAlignment.align(0.0,500.0,0.1))
    }
}
