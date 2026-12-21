package com.sovia.music.playback.audio

import org.junit.Assert.*
import org.junit.Test

class CodecHeaderReaderTest {
    private fun rawFlac(depth: Int): ByteArray = ByteArray(34).apply {
        val bits = depth - 1
        this[12] = (bits ushr 4).toByte()
        this[13] = ((bits and 15) shl 4).toByte()
    }
    @Test fun rawAndBoxedFlacDepths() {
        for (depth in listOf(8, 16, 24, 32)) {
            val raw = rawFlac(depth)
            assertEquals(depth, CodecHeaderReader.flacDepth(raw))
            val block = byteArrayOf(0, 0, 0, 34) + raw
            assertEquals(depth, CodecHeaderReader.flacDepth(block))
            assertEquals(depth, CodecHeaderReader.flacDepth("fLaC".toByteArray() + block))
        }
    }
    @Test fun malformedFlacDoesNotReadPastBuffer() {
        assertNull(CodecHeaderReader.flacDepth("fLaC".toByteArray() + byteArrayOf(0, 0, 0, 34) + ByteArray(14)))
        assertNull(CodecHeaderReader.flacDepth(ByteArray(12)))
    }
    @Test fun alacConfigDepthAndVersion() {
        val config = ByteArray(24).apply { this[5] = 24 }
        assertEquals(24, CodecHeaderReader.alacDepth(config))
        assertEquals(24, CodecHeaderReader.alacDepth(ByteArray(4) + config))
        assertEquals(24, CodecHeaderReader.alacDepth(ByteArray(4) + "alac".toByteArray() + ByteArray(4) + config))
        config[4] = 1
        assertNull(CodecHeaderReader.alacDepth(config))
    }
    @Test fun truncatedAlacDoesNotInventDepth() {
        assertNull(CodecHeaderReader.alacDepth(ByteArray(23).apply { this[5] = 24 }))
    }
}
