package com.sovia.music.ui.component

import org.junit.Assert.*
import org.junit.Test

class SoviaHomePresentationTest {
    @Test fun preservesUniqueKeysAndEveryDuplicateOccurrence() {
        val raw = listOf("song", "song", "sovia-home-occurrence:0", "album", "album")
        val keys = HomeItemIdentity.unique(raw)
        assertEquals(raw.size,keys.size)
        assertEquals(raw.size,keys.toSet().size)
        assertEquals("song",keys[0])
        assertEquals(raw[2],keys[2])
        assertEquals("album",keys[3])
        assertEquals(keys,HomeItemIdentity.unique(raw))
    }

    @Test fun gradientIsBoundedAndMonotonic() {
        val stops = HomeGlowMath.alphaStops(1f)
        assertEquals(13,stops.size)
        assertEquals(230,stops.first())
        assertEquals(0,stops.last())
        assertTrue(stops.asList().zipWithNext().all { (a,b) -> a >= b })
        assertTrue(HomeGlowMath.alphaStops(Float.NaN).all { it == 0 })
    }

    @Test fun tonePrefersCredibleColorOverGrey() {
        val grey = HomeGlowMath.Swatch(100,0f,0f,0.5f)
        val color = HomeGlowMath.Swatch(30,180f,0.9f,0.8f)
        val tiny = HomeGlowMath.Swatch(2,10f,0.8f,0.5f)
        assertEquals(HomeGlowMath.Tone(180f,0.6f,0.32f),
            HomeGlowMath.tone(listOf(grey,color,tiny)))
        assertEquals(HomeGlowMath.Tone(0f,0f,0.32f),HomeGlowMath.tone(listOf(grey,tiny)))
        assertNull(HomeGlowMath.tone(emptyList()))
    }

    @Test fun missingArtworkReusesAvailableTone() {
        assertEquals("blue" to "blue",HomeGlowMath.pair(null,"blue"))
        assertEquals("red" to "red",HomeGlowMath.pair("red",null))
        assertEquals("red" to "blue",HomeGlowMath.pair("red","blue"))
        assertNull(HomeGlowMath.pair<String>(null,null))
    }
}
