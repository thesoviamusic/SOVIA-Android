package com.sovia.music.playback.audio

/**
 * Reads container metadata, not compressed samples. Format references:
 * https://www.rfc-editor.org/rfc/rfc9639.html (STREAMINFO)
 * https://android.googlesource.com/platform/external/alac/+/refs/heads/master/ALACMagicCookieDescription.txt
 * Legacy decoder initialization layouts are supported alongside raw config records.
 */
internal object CodecHeaderReader {
    private fun ByteArray.u(index: Int): Int = this[index].toInt() and 255

    private fun ByteArray.hasTag(start: Int, tag: String): Boolean =
        start >= 0 && start <= size - tag.length &&
            tag.indices.all { u(start + it) == tag[it].code }

    private fun depthAt(data: ByteArray, start: Int): Int? {
        if (start < 0 || start > data.size - 34) return null
        // 20 sample-rate bits + 3 channel bits precede the five bit depth bits.
        val packed = (data.u(start + 12) shl 8) + data.u(start + 13)
        return (((packed ushr 4) and 31) + 1).takeIf { it in 4..32 }
    }

    fun flacDepth(data: ByteArray): Int? {
        if (data.size == 34) return depthAt(data, 0)
        val signature = data.hasTag(0, "fLaC")
        var offset = if (signature) 4 else 0
        while (offset <= data.size - 4) {
            val type = data.u(offset) and 127
            val length = data.u(offset + 1) * 65536 + data.u(offset + 2) * 256 + data.u(offset + 3)
            val body = offset + 4
            if (length > data.size - body) return null
            if (type == 0) return if (length == 34) depthAt(data, body) else null
            if (!signature || data.u(offset) >= 128) return null
            offset = body + length
        }
        return null
    }

    private fun alacConfig(data: ByteArray, start: Int): Int? {
        if (start < 0 || start > data.size - 24 || data.u(start + 4) != 0) return null
        return data.u(start + 5).takeIf { it == 16 || it == 20 || it == 24 || it == 32 }
    }

    fun alacDepth(data: ByteArray): Int? {
        // A full-box type is followed by four version/flag bytes, then its config.
        for (i in (data.size - 32) downTo 0) {
            if (data.hasTag(i, "alac")) {
                alacConfig(data, i + 8)?.let { return it }
            }
        }
        if (data.size == 28 && (0..3).all { data.u(it) == 0 }) {
            alacConfig(data, 4)?.let { return it }
        }
        return if (data.size == 24 || data.size == 48) alacConfig(data, 0) else null
    }
}
