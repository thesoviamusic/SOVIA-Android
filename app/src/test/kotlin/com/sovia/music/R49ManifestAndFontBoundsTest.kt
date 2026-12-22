package com.sovia.music

import com.sovia.music.modules.web.WebModuleManifest
import com.sovia.music.ui.theme.FontMetadataParser
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class R49ManifestAndFontBoundsTest {
    @Test
    fun oversizedManifestIsRejected() {
        val oversized = " ".repeat(2 * 1024 * 1024 + 1)
        assertNull(WebModuleManifest.parse(oversized))
        assertFalse(WebModuleManifest.isWebsite(oversized))
    }

    @Test
    fun incompleteFontDirectoryReturnsDefaultMetadata() {
        val bytes = ByteArray(12)
        bytes[5] = 1
        val result = FontMetadataParser.parseBytes(bytes)
        assertNull(result.familyName)
        assertFalse(result.isVariable)
    }
}
