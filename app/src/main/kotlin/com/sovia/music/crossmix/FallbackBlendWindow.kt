package com.sovia.music.crossmix

/**
 * Unlocked fallback transitions obey the same length policy as regular
 * unmatched candidates, while respecting the actual available media window.
 * A nonpositive available duration is treated as unknown.
 */
internal object FallbackBlendWindow {
    private const val UnmatchedLimitMs = 8_500.0
    private const val MinBlendMs = 3_500.0
    private const val AlwaysMixFloorMs = 6_000.0

    fun durationMs(desiredMs: Double, scale: Double, alwaysMix: Boolean, availableMs: Long): Long {
        require(scale.isFinite() && scale > 0.0)
        val floor = if (alwaysMix) AlwaysMixFloorMs else MinBlendMs
        val ceiling = maxOf(floor * 1.35, UnmatchedLimitMs * scale)
        val preferred = if (desiredMs.isFinite() && desiredMs > 0.0) desiredMs else ceiling
        val duration = preferred.coerceIn(floor, ceiling).toLong().coerceAtLeast(1L)
        return if (availableMs > 0L) minOf(duration, availableMs) else duration
    }
}
