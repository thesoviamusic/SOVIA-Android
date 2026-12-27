package com.sovia.music.utils

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/**
 * PKCE S256 helpers for public OAuth clients.
 *
 * Verifiers are generated from cryptographically secure random bytes and are validated
 * before hashing so malformed input is never silently changed by character-set encoding.
 */
object Pkce {
    private const val MIN_VERIFIER_LENGTH = 43
    private const val MAX_VERIFIER_LENGTH = 128
    private const val MIN_RANDOM_BYTES = 32
    private const val MAX_RANDOM_BYTES = 96
    private val secureRandom = SecureRandom()
    private val urlEncoder = Base64.getUrlEncoder().withoutPadding()

    /**
     * Returns an RFC 7636-compatible verifier. 32 bytes produce the recommended
     * 43-character verifier; larger values are supported up to the protocol limit.
     */
    fun randomCode(bytes: Int = MIN_RANDOM_BYTES): String {
        require(bytes in MIN_RANDOM_BYTES..MAX_RANDOM_BYTES) {
            "PKCE verifier entropy must be between $MIN_RANDOM_BYTES and $MAX_RANDOM_BYTES bytes"
        }
        val raw = ByteArray(bytes)
        secureRandom.nextBytes(raw)
        return urlEncoder.encodeToString(raw)
    }

    /** Returns the RFC 7636 S256 challenge for a valid verifier. */
    fun challengeOf(verifier: String): String {
        require(verifier.length in MIN_VERIFIER_LENGTH..MAX_VERIFIER_LENGTH) {
            "PKCE verifier length must be between $MIN_VERIFIER_LENGTH and $MAX_VERIFIER_LENGTH characters"
        }
        require(verifier.all(::isUnreserved)) {
            "PKCE verifier may contain only letters, digits, '-', '.', '_', and '~'"
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(Charsets.US_ASCII))
        return urlEncoder.encodeToString(digest)
    }

    private fun isUnreserved(char: Char): Boolean =
        char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9' ||
            char == '-' || char == '.' || char == '_' || char == '~'
}
