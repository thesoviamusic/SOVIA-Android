package com.sovia.music.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PkceTest {
    @Test
    fun generatedVerifierMeetsRfcLengthAndAlphabet() {
        val verifier = Pkce.randomCode()
        assertEquals(43, verifier.length)
        assertTrue(verifier.all {
            it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' ||
                it == '-' || it == '.' || it == '_' || it == '~'
        })
        assertFalse(verifier.contains('='))
    }

    @Test
    fun challengeUsesSha256AndUrlSafeEncoding() {
        // RFC 7636 Appendix B test vector.
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        assertEquals(
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSBSZ5B4",
            Pkce.challengeOf(verifier),
        )
    }

    @Test
    fun invalidVerifierIsRejectedRatherThanSilentlyReencoded() {
        val invalid = listOf("short", "a".repeat(129), "a".repeat(42) + "!", "a".repeat(42) + "é")
        invalid.forEach { value ->
            try {
                Pkce.challengeOf(value)
                throw AssertionError("Expected invalid verifier to be rejected")
            } catch (_: IllegalArgumentException) {
                // Expected.
            }
        }
    }

    @Test
    fun randomByteBoundsAreEnforced() {
        listOf(0, 16, 97).forEach { bytes ->
            try {
                Pkce.randomCode(bytes)
                throw AssertionError("Expected invalid entropy size to be rejected")
            } catch (_: IllegalArgumentException) {
                // Expected.
            }
        }
        assertEquals(128, Pkce.randomCode(96).length)
    }
}
