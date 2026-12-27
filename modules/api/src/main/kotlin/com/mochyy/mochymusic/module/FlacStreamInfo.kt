package com.mochyy.mochymusic.module

import java.util.Locale

/** Audio properties decoded from the mandatory FLAC STREAMINFO metadata block. */
data class FlacStreamInfo(
    val bitsPerSample: Int,
    val sampleRate: Int,
    val channels: Int,
) {
    val hiRes: Boolean
        get() = bitsPerSample > 16 || sampleRate > 48_000

    val shortLabel: String
        get() = if (hiRes) "Hi-Res FLAC" else "FLAC"

    val label: String
        get() {
            val rate = if (sampleRate % 1_000 == 0) {
                (sampleRate / 1_000).toString()
            } else {
                String.format(Locale.ROOT, "%.1f", sampleRate / 1_000.0)
            }
            return "$shortLabel · $bitsPerSample-bit / $rate kHz"
        }
}

/** Bounded parser for the FLAC marker and its first STREAMINFO block. */
object FlacStreamInfoParser {
    private const val MarkerSize = 4
    private const val MetadataHeaderSize = 4
    private const val StreamInfoSize = 34
    private const val RequiredPrefixSize = MarkerSize + MetadataHeaderSize + StreamInfoSize
    private const val StreamInfoBlockType = 0

    fun parse(prefix: ByteArray): FlacStreamInfo? {
        if (prefix.size < RequiredPrefixSize) return null
        if (prefix[0] != 0x66.toByte() ||
            prefix[1] != 0x4c.toByte() ||
            prefix[2] != 0x61.toByte() ||
            prefix[3] != 0x43.toByte()
        ) {
            return null
        }

        val blockType = prefix[MarkerSize].toInt() and 0x7f
        if (blockType != StreamInfoBlockType) return null

        val blockLength =
            ((prefix[5].toInt() and 0xff) shl 16) or
                ((prefix[6].toInt() and 0xff) shl 8) or
                (prefix[7].toInt() and 0xff)
        if (blockLength != StreamInfoSize) return null

        val offset = MarkerSize + MetadataHeaderSize
        val sampleRate = ((prefix[offset + 10].toInt() and 0xff) shl 12) or
            ((prefix[offset + 11].toInt() and 0xff) shl 4) or
            ((prefix[offset + 12].toInt() and 0xf0) ushr 4)
        val channels = (((prefix[offset + 12].toInt() and 0x0e) ushr 1) + 1)
        val bitsPerSample = (
            (((prefix[offset + 12].toInt() and 0x01) shl 4) or
                ((prefix[offset + 13].toInt() and 0xf0) ushr 4)) + 1
            )

        if (sampleRate !in 1..768_000 || channels !in 1..8 || bitsPerSample !in 4..32) {
            return null
        }

        return FlacStreamInfo(
            bitsPerSample = bitsPerSample,
            sampleRate = sampleRate,
            channels = channels,
        )
    }
}
