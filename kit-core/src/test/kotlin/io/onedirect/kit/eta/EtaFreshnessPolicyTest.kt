package io.onedirect.kit.eta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EtaFreshnessPolicyTest {
    @Test
    fun `fresh window respects the polling floor and larger server ttl`() {
        assertEquals(45L, EtaFreshnessPolicy.freshWindowSeconds(0L))
        assertEquals(45L, EtaFreshnessPolicy.freshWindowSeconds(45L))
        assertEquals(90L, EtaFreshnessPolicy.freshWindowSeconds(90L))
    }

    @Test
    fun `effective age ages from source timestamp without going backwards`() {
        assertNull(
            EtaFreshnessPolicy.effectiveAgeSeconds(null, 10_000L, 50_000L),
        )
        assertEquals(
            10,
            EtaFreshnessPolicy.effectiveAgeSeconds(10, null, 50_000L),
        )
        assertEquals(
            40,
            EtaFreshnessPolicy.effectiveAgeSeconds(10, 10_000L, 50_000L),
        )
        assertEquals(
            20,
            EtaFreshnessPolicy.effectiveAgeSeconds(20, 50_000L, 40_000L),
        )
    }

    @Test
    fun `freshness maps cache retention missing time and age boundaries`() {
        assertEquals(
            EtaFreshness.HIDDEN,
            EtaFreshnessPolicy.freshness(
                minutes = null,
                ageSeconds = 5,
                fromCache = false,
                ttlSeconds = 15,
            ),
        )
        assertEquals(
            EtaFreshness.PREVIOUS,
            EtaFreshnessPolicy.freshness(5, 5, true, 15),
        )
        assertEquals(
            EtaFreshness.CURRENT,
            EtaFreshnessPolicy.freshness(5, null, false, 15, retained = true),
        )
        assertEquals(
            EtaFreshness.PREVIOUS,
            EtaFreshnessPolicy.freshness(5, null, false, 15),
        )
        assertEquals(
            EtaFreshness.CURRENT,
            EtaFreshnessPolicy.freshness(5, 45, false, 15),
        )
        assertEquals(
            EtaFreshness.PREVIOUS,
            EtaFreshnessPolicy.freshness(5, 46, false, 15),
        )
        assertEquals(
            EtaFreshness.CURRENT,
            EtaFreshnessPolicy.freshness(5, 90, false, 90),
        )
    }
}
