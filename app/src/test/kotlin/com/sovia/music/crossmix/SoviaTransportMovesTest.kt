package com.sovia.music.crossmix

import com.sovia.music.constants.TransportEffect
import org.junit.Assert.*
import org.junit.Test

class SoviaTransportMovesTest {
    @Test fun allTransportGainsRemainFinite() {
        for(effect in TransportEffect.entries) for(role in CrossmixRole.entries) {
            for(duration in listOf(0f,1f,800f,6000f,Float.NaN,Float.POSITIVE_INFINITY)) {
                for(progress in listOf(-1f,0f,0.25f,0.5f,0.75f,1f,2f,Float.NaN)) {
                    val out=FxParams()
                    effect.evaluate(role,progress,duration,out)
                    assertTrue(out.gain.isFinite())
                    assertTrue(out.gain in 0f..1f)
                    assertTrue(out.deckAmount.isFinite())
                }
            }
        }
    }
}
