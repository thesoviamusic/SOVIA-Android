package com.mochyy.mochymusic.module.applemusic

import java.net.URI
import java.nio.ByteBuffer
import java.util.Base64

/**
 * SOVIA's bounded HLS and Widevine metadata adapter for Apple's web-playback playlists.
 * It changes playlist metadata only; the platform CDM remains responsible for decryption.
 */
internal object AppleHls {
    const val WidevineKeyFormat = "urn:uuid:edef8ba9-79d6-4ace-a3c8-27dcd51d21ed"

    class WidevineKey(
        val uri: String,
        val pssh: ByteArray,
        val keyId: ByteArray,
    )

    private data class Attribute(val value: String, val quoted: Boolean)

    private val systemId = byteArrayOf(
        0xed.toByte(), 0xef.toByte(), 0x8b.toByte(), 0xa9.toByte(),
        0x79, 0xd6.toByte(), 0x4a, 0xce.toByte(), 0xa3.toByte(),
        0xc8.toByte(), 0x27, 0xdc.toByte(), 0xd5.toByte(), 0x1d,
        0x21, 0xed.toByte(),
    )

    fun segmentCount(media: String): Int =
        media.lineSequence().count { it.isNotBlank() && !it.trimStart().startsWith("#") }

    /** Extracts a 16-byte key identifier from a data URI or a version-0/1 PSSH box. */
    fun legacyKey(media: String): Pair<String, ByteArray>? {
        for (line in media.lineSequence()) {
            if (!line.startsWith("#EXT-X-KEY:")) continue
            val attrs = attributes(line)
            val uri = attrs["URI"]?.value ?: continue
            val format = attrs["KEYFORMAT"]?.value
            if (format != null && format != WidevineKeyFormat && !uri.startsWith("data:")) continue
            val payload = decodeDataUri(uri) ?: continue
            val keyId = when (payload.size) {
                KEY_ID_SIZE -> payload
                else -> extractKeyId(payload) ?: continue
            }
            if (keyId.size == KEY_ID_SIZE) return uri to keyId
        }
        return null
    }

    /** Creates a version-0 Widevine PSSH carrying the supplied 16-byte key identifier. */
    fun psshFor(keyId: ByteArray): ByteArray {
        require(keyId.size == KEY_ID_SIZE) { "A Widevine key identifier must be 16 bytes" }
        val payload = byteArrayOf(0x08, 0x01, 0x12, KEY_ID_SIZE.toByte()) + keyId
        val boxSize = PSSH_FIXED_SIZE + payload.size
        return ByteBuffer.allocate(boxSize)
            .putInt(boxSize)
            .put("pssh".encodeToByteArray())
            .putInt(0)
            .put(systemId)
            .putInt(payload.size)
            .put(payload)
            .array()
    }

    /**
     * Produces the playlist understood by the platform HLS parser:
     * the selected key is represented as a PSSH data URI and media/map URIs are absolute.
     */
    fun rewriteLegacy(media: String, base: String, keyUri: String, pssh: ByteArray): String {
        val psshUri = "data:text/plain;base64," + Base64.getEncoder().encodeToString(pssh)
        return media.lineSequence().mapNotNull { line ->
            when {
                line.startsWith("#EXT-X-KEY:") -> {
                    if (attributes(line)["URI"]?.value != keyUri) {
                        null
                    } else {
                        """#EXT-X-KEY:METHOD=${playerMethod(attributes(line)["METHOD"]?.value)},URI="$psshUri",KEYFORMAT="$WidevineKeyFormat",KEYFORMATVERSIONS="1""""
                    }
                }
                line.startsWith("#EXT-X-MAP:") -> {
                    val uri = attributes(line)["URI"]?.value ?: return@mapNotNull line
                    replaceUriAttribute(line, resolve(base, uri))
                }
                line.isNotBlank() && !line.trimStart().startsWith("#") -> resolve(base, line.trim())
                else -> line
            }
        }.joinToString("\n")
    }

    /** HLS parsers commonly accept these method tokens; Apple's ISO label maps to CTR. */
    internal fun playerMethod(method: String?): String = when (method?.uppercase()) {
        "NONE" -> "NONE"
        "AES-128" -> "AES-128"
        "SAMPLE-AES" -> "SAMPLE-AES"
        "SAMPLE-AES-CENC" -> "SAMPLE-AES-CENC"
        "SAMPLE-AES-CTR", "ISO-23001-7" -> "SAMPLE-AES-CTR"
        else -> "SAMPLE-AES-CTR"
    }

    /** Finds the 16-byte key identifier in the PSSH data's protobuf field 2. */
    internal fun keyIdOf(pssh: ByteArray): ByteArray =
        extractKeyId(pssh) ?: ByteArray(0)

    internal fun attribute(line: String, name: String): String? =
        attributes(line)[name.uppercase()]?.value

    private fun attributes(line: String): Map<String, Attribute> {
        val colon = line.indexOf(':')
        if (colon < 0 || colon == line.lastIndex) return emptyMap()

        val input = line.substring(colon + 1)
        val result = LinkedHashMap<String, Attribute>()
        var cursor = 0
        while (cursor < input.length) {
            while (cursor < input.length && (input[cursor] == ',' || input[cursor].isWhitespace())) cursor++
            val keyStart = cursor
            while (cursor < input.length && input[cursor] != '=' && input[cursor] != ',') cursor++
            if (cursor >= input.length || input[cursor] != '=') {
                while (cursor < input.length && input[cursor] != ',') cursor++
                continue
            }

            val key = input.substring(keyStart, cursor).trim().uppercase()
            cursor++
            while (cursor < input.length && input[cursor].isWhitespace()) cursor++
            val quoted = cursor < input.length && input[cursor] == '"'
            val value = if (quoted) {
                cursor++
                val start = cursor
                while (cursor < input.length && input[cursor] != '"') cursor++
                input.substring(start, cursor).also {
                    if (cursor < input.length) cursor++
                }
            } else {
                val start = cursor
                while (cursor < input.length && input[cursor] != ',') cursor++
                input.substring(start, cursor).trim()
            }
            if (key.isNotEmpty()) result[key] = Attribute(value, quoted)
        }
        return result
    }

    private fun replaceUriAttribute(line: String, uri: String): String {
        val colon = line.indexOf(':')
        if (colon < 0) return line
        val attrs = attributes(line)
        if (!attrs.containsKey("URI")) return line
        val rebuilt = attrs.entries.joinToString(",") { (name, attribute) ->
            val value = if (name == "URI") uri else attribute.value
            val quote = name == "URI" || attribute.quoted
            "$name=" + if (quote) "\"$value\"" else value
        }
        return line.substring(0, colon + 1) + rebuilt
    }

    private fun decodeDataUri(uri: String): ByteArray? {
        if (!uri.startsWith("data:", ignoreCase = true)) return null
        val separator = uri.indexOf(',')
        if (separator < 0) return null
        val metadata = uri.substring(5, separator)
        if (!metadata.split(';').any { it.equals("base64", ignoreCase = true) }) return null
        return runCatching { Base64.getDecoder().decode(uri.substring(separator + 1)) }.getOrNull()
    }

    private fun extractKeyId(bytes: ByteArray): ByteArray? {
        val payload = psshPayload(bytes) ?: bytes
        return protobufKeyId(payload)
    }

    private fun psshPayload(box: ByteArray): ByteArray? {
        if (box.size < PSSH_FIXED_SIZE) return null
        val declaredSize = readInt(box, 0) ?: return null
        if (declaredSize != box.size || box.copyOfRange(4, 8).decodeToString() != "pssh") return null

        val version = box[8].toInt() and 0xff
        if (version !in 0..1) return null
        var cursor = PSSH_HEADER_SIZE

        if (version == 1) {
            val keyCount = readInt(box, cursor) ?: return null
            cursor += INT_SIZE
            if (keyCount < 0 || keyCount > (box.size - cursor) / KEY_ID_SIZE) return null
            cursor += keyCount * KEY_ID_SIZE
        }

        val dataLength = readInt(box, cursor) ?: return null
        cursor += INT_SIZE
        if (dataLength < 0 || dataLength > box.size - cursor) return null
        if (cursor + dataLength != declaredSize) return null
        return box.copyOfRange(cursor, cursor + dataLength)
    }

    private fun protobufKeyId(data: ByteArray): ByteArray? {
        var cursor = 0
        while (cursor < data.size) {
            val tag = readVarint(data, cursor) ?: return null
            cursor = tag.second
            val field = (tag.first ushr 3).toInt()
            val wireType = (tag.first and 0x07).toInt()
            if (field == 0) return null

            when (wireType) {
                0 -> {
                    val value = readVarint(data, cursor) ?: return null
                    cursor = value.second
                }
                1 -> cursor += 8
                2 -> {
                    val length = readVarint(data, cursor) ?: return null
                    cursor = length.second
                    val size = length.first
                    if (size < 0L || size > (data.size - cursor).toLong()) return null
                    val end = cursor + size.toInt()
                    if (field == 2 && size == KEY_ID_SIZE.toLong()) return data.copyOfRange(cursor, end)
                    cursor = end
                }
                5 -> cursor += 4
                else -> return null
            }
            if (cursor > data.size) return null
        }
        return null
    }

    private fun readVarint(bytes: ByteArray, start: Int): Pair<Long, Int>? {
        var value = 0L
        var shift = 0
        var cursor = start
        while (cursor < bytes.size && shift < 64) {
            val next = bytes[cursor++].toInt() and 0xff
            if (shift == 63 && (next and 0xfe) != 0) return null
            value = value or ((next and 0x7f).toLong() shl shift)
            if ((next and 0x80) == 0) return value to cursor
            shift += 7
        }
        return null
    }

    private fun readInt(bytes: ByteArray, offset: Int): Int? {
        if (offset < 0 || offset > bytes.size - INT_SIZE) return null
        return ByteBuffer.wrap(bytes, offset, INT_SIZE).int
    }

    private fun resolve(base: String, uri: String): String =
        runCatching { URI(base).resolve(URI(uri)).toString() }.getOrElse { uri }

    private const val KEY_ID_SIZE = 16
    private const val INT_SIZE = 4
    private const val PSSH_HEADER_SIZE = 28
    private const val PSSH_FIXED_SIZE = 32
}

/** Searches a byte array for a complete key identifier without allocating a copy. */
internal fun ByteArray.indexOf(needle: ByteArray): Int {
    if (needle.isEmpty() || needle.size > size) return -1
    val lastStart = size - needle.size
    for (start in 0..lastStart) {
        var matches = true
        for (offset in needle.indices) {
            if (this[start + offset] != needle[offset]) {
                matches = false
                break
            }
        }
        if (matches) return start
    }
    return -1
}
