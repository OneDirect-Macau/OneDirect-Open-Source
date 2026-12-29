package io.onedirect.kit.eta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EtaPollingPolicyTest {
    @Test
    fun `refresh delay is anchored to cycle start and hard clamped`() {
        assertEquals(
            15_000L,
            EtaPollingPolicy.refreshDelayMillis(elapsedMillis = 0L),
        )
        assertEquals(
            5_000L,
            EtaPollingPolicy.refreshDelayMillis(elapsedMillis = 10_000L),
        )
        assertEquals(
            1_000L,
            EtaPollingPolicy.refreshDelayMillis(elapsedMillis = 50_000L),
        )
        assertEquals(
            1_000L,
            EtaPollingPolicy.refreshDelayMillis(
                elapsedMillis = 0L,
                intervalMillis = 100L,
            ),
        )
        assertEquals(
            30_000L,
            EtaPollingPolicy.refreshDelayMillis(
                elapsedMillis = 0L,
                intervalMillis = 50_000L,
            ),
        )
    }

    @Test
    fun `session key ignores target order`() {
        val first = EtaRefreshTarget("R1", "S1", 0)
        val second = EtaRefreshTarget("R2", "S2", 1)

        assertEquals(
            etaSessionKey(listOf(first, second)),
            etaSessionKey(listOf(second, first)),
        )
        assertEquals("R1|S1|0,R2|S2|1", etaSessionKey(listOf(first, second)))
    }

    @Test
    fun `polling restarts only when inactive target set or cadence changes`() {
        assertTrue(
            shouldRestartEtaPolling(null, "a", null, 15_000L, pollingActive = false),
        )
        assertTrue(
            shouldRestartEtaPolling("a", "b", 15_000L, 15_000L, pollingActive = true),
        )
        assertTrue(
            shouldRestartEtaPolling("a", "a", 15_000L, 30_000L, pollingActive = true),
        )
        assertFalse(
            shouldRestartEtaPolling("a", "a", 15_000L, 15_000L, pollingActive = true),
        )
    }

    @Test
    fun `request batching deduplicates groups by route and direction and chunks`() {
        val targets = buildList {
            repeat(7) { index ->
                add(EtaRefreshTarget("R$index", "STOP_$index", 0))
            }
            add(EtaRefreshTarget("R0", "STOP_0", 0))
            add(EtaRefreshTarget("R0", "STOP_1", 0))
            add(EtaRefreshTarget("R0", "STOP_0", 1))
        }

        val batches = etaRequestBatches(targets, batchSize = 3)

        assertEquals(listOf(3, 3, 2), batches.map { it.size })
        assertEquals(
            listOf("STOP_0", "STOP_1"),
            batches.first().first().map(EtaRefreshTarget::stopId),
        )
        assertEquals(
            8,
            batches.flatten().flatten().map { it.routeId to it.direction }.toSet().size,
        )
        assertTrue(etaRequestBatches(emptyList()).isEmpty())
    }
}
