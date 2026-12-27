package com.sovia.music.module.bridge

import com.sovia.music.module.api.LicenseServer
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import kotlin.io.encoding.Base64

class WireBoundsTest {
    @Test
    fun malformedAndOversizedJsonAreRejectedAsEmptyValues() {
        assertEquals(JsonNull, Wire.parse("{not-json"))
        assertEquals(JsonNull, Wire.parse(" ".repeat(1_048_577)))
        assertEquals(Wire.Empty, Wire.objectOf("[1,2,3]"))
    }

    @Test
    fun hostMapsIgnoreNonTextAndExcessiveEntries() {
        val json = buildJsonObject {
            repeat(140) { put("header-$it", "value-$it") }
            put("invalid", 42)
        }
        val mapped = Wire.mapFrom(json)
        assertEquals(128, mapped.size)
        assertNull(mapped["invalid"])
    }

    @Test
    fun oversizedWidevineInitializationDataIsRejected() {
        val encoded = Base64.encode(ByteArray(256 * 1_024 + 1))
        val response = buildJsonObject {
            put("found", buildJsonObject {
                put("url", "https://media.example.test/stream.mpd")
                put("format", "Dash")
                put("widevine", buildJsonObject {
                    put("license", "license-1")
                    put("initData", kotlinx.serialization.json.buildJsonArray { add(kotlinx.serialization.json.JsonPrimitive(encoded)) })
                })
                put("matched", buildJsonObject {
                    put("id", "track-1")
                    put("title", "Track")
                    put("artist", "Artist")
                    put("confidence", 0.9)
                })
            })
        }

        assertThrows(IllegalArgumentException::class.java) {
            Wire.resultFrom(response) { LicenseServer { byteArrayOf() } }
        }
    }
}
