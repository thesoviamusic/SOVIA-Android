package com.sovia.music.playback

// Bound arithmetic well beyond the user-facing timer range.
internal const val MAX_SLEEP_MILLIS = 365L * 24 * 60 * 60 * 1000

internal fun sleepMillis(seconds: Long): Long =
    seconds.coerceIn(-MAX_SLEEP_MILLIS / 1000, MAX_SLEEP_MILLIS / 1000) * 1000

internal fun adjustedSleepMillis(remaining: Long, deltaSeconds: Long): Long =
    (remaining.coerceIn(0, MAX_SLEEP_MILLIS) + sleepMillis(deltaSeconds))
        .coerceIn(0, MAX_SLEEP_MILLIS)

internal data class SleepDeadline(val startedAt: Long, val durationMs: Long) {
    fun remaining(now: Long): Long {
        val elapsed = if (now <= startedAt) 0L else now - startedAt
        return (durationMs - elapsed.coerceAtMost(durationMs)).coerceAtLeast(0L)
    }
}
