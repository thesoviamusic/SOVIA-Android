package com.mochyy.mochymusic.sovia.ads

internal enum class VerifiedPlan { UNKNOWN, FREE, PREMIUM }

/** Pure policy; no provider requests, entitlement writes or playback commands. */
internal data class PlaybackAdPolicy(
    val completed: Int = 0,
    val plan: VerifiedPlan = VerifiedPlan.UNKNOWN,
    val tokenExpiresAt: Long = 0L,
) {
    fun effectivePlan(now: Long): VerifiedPlan =
        if (now >= tokenExpiresAt) VerifiedPlan.UNKNOWN else plan

    fun eligible(now: Long): Boolean = completed >= AdLabState.SONG_INTERVAL &&
        effectivePlan(now) == VerifiedPlan.FREE

    fun playbackFinished(endedCount: Int, playTimeMs: Long, adCount: Int): PlaybackAdPolicy =
        if (endedCount <= 0 || playTimeMs < 30_000L || adCount != 0) this
        else copy(completed = (completed + 1).coerceAtMost(AdLabState.SONG_INTERVAL))

    fun withToken(claim: Any?, expiresAt: Long, now: Long): PlaybackAdPolicy {
        val verified = if (expiresAt <= now) VerifiedPlan.UNKNOWN else when (claim) {
            true -> VerifiedPlan.PREMIUM
            false -> VerifiedPlan.FREE
            else -> VerifiedPlan.UNKNOWN
        }
        return copy(plan = verified, tokenExpiresAt = if (verified == VerifiedPlan.UNKNOWN) 0 else expiresAt)
    }
}
