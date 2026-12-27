package com.mochyy.mochymusic.module

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlacStreamInfoTest {
    private fun header(sampleRate: Int, bits: Int, channels: Int = 2): ByteArray {
        val bytes = ByteArray(42)
        bytes[0] = 0x66
        bytes[1] = 0x4c
        bytes[2] = 0x61
        bytes[3] = 0x43
        bytes[4] = 0x80.toByte()
        bytes[7] = 34
        bytes[18] = (sampleRate ushr 12).toByte()
        bytes[19] = (sampleRate ushr 4).toByte()
        bytes[20] = (
            ((sampleRate and 0x0f) shl 4) or
                (((channels - 1) and 0x07) shl 1) or
                (((bits - 1) ushr 4) and 0x01)
            ).toByte()
        bytes[21] = (((bits - 1) and 0x0f) shl 4).toByte()
        return bytes
    }

    @Test
    fun readsStandardCdQualityStreamInfo() {
        val info = FlacStreamInfoParser.parse(header(44_100, 16))
        assertEquals(16, info?.bitsPerSample)
        assertEquals(44_100, info?.sampleRate)
        assertEquals(2, info?.channels)
        assertEquals("FLAC · 16-bit / 44.1 kHz", info?.label)
        assertTrue(info?.hiRes == false)
    }

    @Test
    fun readsHighResolutionStreamInfo() {
        val info = FlacStreamInfoParser.parse(header(96_000, 24, channels = 2))
        assertEquals(24, info?.bitsPerSample)
        assertEquals(96_000, info?.sampleRate)
        assertEquals("Hi-Res FLAC · 24-bit / 96 kHz", info?.label)
        assertTrue(info?.hiRes == true)
    }

    @Test
    fun rejectsTruncatedOrNonFlacPrefixes() {
        assertNull(FlacStreamInfoParser.parse(header(44_100, 16).copyOf(41)))
        assertNull(FlacStreamInfoParser.parse("<html>".encodeToByteArray()))
        assertNull(FlacStreamInfoParser.parse(byteArrayOf(0x66, 0x4c, 0x61, 0x43)))
    }

    @Test
    fun rejectsUnexpectedMetadataBlockTypeAndLength() {
        val wrongType = header(44_100, 16).also { it[4] = 0x81.toByte() }
        val wrongLength = header(44_100, 16).also { it[7] = 33 }
        assertNull(FlacStreamInfoParser.parse(wrongType))
        assertNull(FlacStreamInfoParser.parse(wrongLength))
    }

    @Test
    fun rejectsInvalidStreamProperties() {
        assertNull(FlacStreamInfoParser.parse(header(0, 16)))
        assertNull(FlacStreamInfoParser.parse(header(44_100, 33)))
        assertNull(FlacStreamInfoParser.parse(header(44_100, 16, channels = 9)))
    }
}
