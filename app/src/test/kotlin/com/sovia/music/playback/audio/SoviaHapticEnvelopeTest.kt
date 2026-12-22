package com.sovia.music.playback.audio

import com.sovia.music.constants.HapticFocus
import com.sovia.music.constants.HapticSensitivity
import org.junit.Assert.*
import org.junit.Test

class SoviaHapticEnvelopeTest {
    @Test fun silenceDoesNotProducePulse() {
        val meter=HapticEnvelope()
        assertNull(meter.measure(512,HapticFocus.BALANCE,HapticSensitivity.MEDIUM,0){0.toShort()})
    }
    @Test fun peaksAreBoundedAndRateLimited() {
        val meter=HapticEnvelope()
        val first=meter.measure(512,HapticFocus.BALANCE,HapticSensitivity.HIGH,100){12000.toShort()}
        assertNotNull(first)
        assertTrue(first!!.amplitude in 0..255)
        assertTrue(first.highlight)
        assertNull(meter.measure(512,HapticFocus.BALANCE,HapticSensitivity.HIGH,110){12000.toShort()})
        meter.reset()
        assertNull(meter.measure(512,HapticFocus.BALANCE,HapticSensitivity.MEDIUM,130){0.toShort()})
    }
}
