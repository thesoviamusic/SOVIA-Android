package com.sovia.music.ui.player

import com.sovia.music.playback.StreamFacts
import com.sovia.music.ui.player.customize.coverArtBoxF
import com.sovia.music.ui.utils.KeyUtils
import org.junit.Assert.*
import org.junit.Test

class SoviaSmallPlaybackUiTest {
    @Test fun codecNamesRespectExplicitAudioFormat() {
        assertEquals("DOLBY ATMOS",StreamFacts.codecOf("audio/mp4","ec+3"))
        assertEquals("HE-AAC",StreamFacts.codecOf("audio/mp4","mp4a.40.5"))
        assertEquals("FLAC",StreamFacts.codecOf("audio/flac; charset=utf-8"))
        assertNull(StreamFacts.codecOf("unknown"))
    }
    @Test fun badgeHandlesInvalidAndLargeRates() {
        assertEquals("FLAC",streamBadgeText(StreamFacts("FLAC",0),true))
        assertEquals("FLAC · 44,1 KHz",streamBadgeText(StreamFacts("FLAC",44100),true))
        assertEquals("FLAC · 2147483,6 KHz",streamBadgeText(StreamFacts("FLAC",Int.MAX_VALUE),true))
    }
    @Test fun coverGeometryRejectsInvalidViewport() {
        val invalid=coverArtBoxF(true,Float.NaN,100f,0f,1f)
        assertEquals(0f,invalid.width,0f)
        val tiny=coverArtBoxF(true,1f,1f,100f,1f)
        assertTrue(tiny.width.isFinite()&&tiny.width>=0f)
        val normal=coverArtBoxF(false,360f,800f,24f,1f)
        assertEquals(504f,normal.height,0.001f)
    }
    @Test fun generatedKeysRemainUniqueAcrossKinds() {
        val keys=(0 until 100).flatMap{index->listOf(
            KeyUtils.generateUniqueKey("song","queue"),
            KeyUtils.generateIndexedKey("song",index,"queue"),
            KeyUtils.generateTimestampKey("song","queue")
        )}
        assertEquals(keys.size,keys.toSet().size)
    }
}
