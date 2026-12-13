package com.mochyy.mochymusic.sovia.ads

/** Provider-neutral readiness policy. No external SDK or network calls. */
internal enum class DeliveryFormat { NATIVE, FULL_SCREEN, VIDEO, AUDIO, SPONSORSHIP }
internal enum class DeliveryBlock { PROVIDER_NOT_CONNECTED, ACCOUNT_UNVERIFIED, APPROVAL_MISSING, RIGHTS_UNVERIFIED, PRIVACY_UNVERIFIED, CATEGORY_UNVERIFIED, UNSUPPORTED_FORMAT, PLAN_OR_THRESHOLD }

internal data class ProviderReadiness(
    val connected: Boolean = false,
    val publisherVerified: Boolean = false,
    val appApproved: Boolean = false,
    val rightsVerified: Boolean = false,
    val privacyVerified: Boolean = false,
    val categoryControlsVerified: Boolean = false,
    val supported: Set<DeliveryFormat> = emptySet(),
) {
    fun blockers(format: DeliveryFormat, policy: PlaybackAdPolicy, now: Long): Set<DeliveryBlock> = buildSet {
        if (!connected) add(DeliveryBlock.PROVIDER_NOT_CONNECTED)
        if (!publisherVerified) add(DeliveryBlock.ACCOUNT_UNVERIFIED)
        if (!appApproved) add(DeliveryBlock.APPROVAL_MISSING)
        if (!rightsVerified) add(DeliveryBlock.RIGHTS_UNVERIFIED)
        if (!privacyVerified) add(DeliveryBlock.PRIVACY_UNVERIFIED)
        if (!categoryControlsVerified) add(DeliveryBlock.CATEGORY_UNVERIFIED)
        if (format !in supported) add(DeliveryBlock.UNSUPPORTED_FORMAT)
        if (!policy.eligible(now)) add(DeliveryBlock.PLAN_OR_THRESHOLD)
    }
}

/** Only a disconnected implementation exists. Never expose a client-side activation toggle. */
internal interface SoviaProviderAdapter {
    val readiness: ProviderReadiness
}
internal object DisconnectedSoviaProvider : SoviaProviderAdapter {
    override val readiness = ProviderReadiness()
}

internal fun AdPlacement.requiredFormat(): DeliveryFormat = when (this) {
    AdPlacement.AUDIO -> DeliveryFormat.AUDIO
    AdPlacement.FULL_SCREEN, AdPlacement.PROMOTIONAL_POPUP -> DeliveryFormat.FULL_SCREEN
    AdPlacement.MUTED_VIDEO -> DeliveryFormat.VIDEO
    AdPlacement.SPONSORED_PLAYLIST, AdPlacement.SPONSORED_SESSION, AdPlacement.ARTIST_ALBUM,
    AdPlacement.CONCERT_EVENT, AdPlacement.BRAND_TAKEOVER -> DeliveryFormat.SPONSORSHIP
    else -> DeliveryFormat.NATIVE
}
