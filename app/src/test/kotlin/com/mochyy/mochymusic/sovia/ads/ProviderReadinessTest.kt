package com.mochyy.mochymusic.sovia.ads

import org.junit.Assert.*
import org.junit.Test

class ProviderReadinessTest {
    @Test fun disconnectedAlwaysBlocked() {
        val p = PlaybackAdPolicy(completed = 4, plan = VerifiedPlan.FREE, tokenExpiresAt = 100)
        for (format in DeliveryFormat.entries) {
            assertTrue(DeliveryBlock.PROVIDER_NOT_CONNECTED in DisconnectedSoviaProvider.readiness.blockers(format, p, 1))
        }
    }
    @Test fun hypotheticalReadinessStillRequiresEntitlementAndFormat() {
        val r = ProviderReadiness(true, true, true, true, true, true, setOf(DeliveryFormat.NATIVE))
        val p = PlaybackAdPolicy(completed = 4, plan = VerifiedPlan.FREE, tokenExpiresAt = 100)
        assertTrue(r.blockers(DeliveryFormat.NATIVE, p, 1).isEmpty())
        assertTrue(DeliveryBlock.UNSUPPORTED_FORMAT in r.blockers(DeliveryFormat.AUDIO, p, 1))
        assertTrue(DeliveryBlock.PLAN_OR_THRESHOLD in r.blockers(DeliveryFormat.NATIVE, p, 100))
        assertTrue(DeliveryBlock.PLAN_OR_THRESHOLD in r.blockers(DeliveryFormat.NATIVE, p.copy(plan = VerifiedPlan.PREMIUM), 1))
    }
    @Test fun allFormatsMapped() {
        assertEquals(14, AdPlacement.entries.size)
        assertEquals(DeliveryFormat.AUDIO, AdPlacement.AUDIO.requiredFormat())
        assertEquals(DeliveryFormat.NATIVE, AdPlacement.HOME.requiredFormat())
        assertEquals(DeliveryFormat.SPONSORSHIP, AdPlacement.SPONSORED_PLAYLIST.requiredFormat())
    }
}
