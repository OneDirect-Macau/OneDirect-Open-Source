package io.onedirect.kit.eta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class EtaStateMachineTest {
    @Test
    fun `fast fail timeout policy is exactly three four six seconds`() {
        val policy = FastFailTimeouts.policy

        assertEquals(3_000L, policy.connectTimeoutMillis)
        assertEquals(4_000L, policy.readTimeoutMillis)
        assertEquals(4_000L, policy.writeTimeoutMillis)
        assertEquals(6_000L, policy.callTimeoutMillis)
        assertTrue(policy.callTimeoutMillis < 15_000L)
    }

    @Test
    fun `call timeout must cover every timeout stage`() {
        assertThrows(IllegalArgumentException::class.java) {
            NetworkTimeoutPolicy(
                connectTimeoutMillis = 3_000L,
                readTimeoutMillis = 4_000L,
                writeTimeoutMillis = 4_000L,
                callTimeoutMillis = 3_500L,
            )
        }
    }

    @Test
    fun `success moves warming to live and failure at ninety seconds keeps previous`() {
        val machine = EtaStateMachine()
        assertEquals(EtaPhase.WARMING, machine.state.phase)

        val live = machine.onSuccess(etaMinutes = 7, nowMillis = 1_000_000L)
        assertEquals(EtaPhase.LIVE, live.phase)
        assertEquals(7, live.etaMinutes)
        assertNull(live.retryDelayMillis)

        val previous = machine.onFailure(
            nowMillis = 1_090_000L,
        )
        assertEquals(EtaPhase.PREVIOUS, previous.phase)
        assertEquals(7, previous.etaMinutes)
        assertEquals(1, previous.consecutiveFailures)
        assertEquals(5_000L, previous.retryDelayMillis)
    }

    @Test
    fun `expired or missing live sample moves directly offline without stale ETA`() {
        val expiredMachine = EtaStateMachine().apply {
            onSuccess(etaMinutes = 4, nowMillis = 1_000_000L)
        }
        val expired = expiredMachine.onFailure(nowMillis = 1_090_001L)

        assertEquals(EtaPhase.OFFLINE, expired.phase)
        assertNull(expired.etaMinutes)
        assertEquals(5_000L, expired.retryDelayMillis)

        val cold = EtaStateMachine().onFailure(nowMillis = 1_000_000L)
        assertEquals(EtaPhase.OFFLINE, cold.phase)
        assertNull(cold.etaMinutes)
    }

    @Test
    fun `stateAt expires previous exactly after retention window`() {
        val machine = EtaStateMachine().apply {
            onSuccess(etaMinutes = 3, nowMillis = 2_000_000L)
            onFailure(nowMillis = 2_010_000L)
        }

        assertEquals(
            EtaPhase.PREVIOUS,
            machine.stateAt(nowMillis = 2_090_000L).phase,
        )
        val offline = machine.stateAt(nowMillis = 2_090_001L)
        assertEquals(EtaPhase.OFFLINE, offline.phase)
        assertNull(offline.etaMinutes)
    }

    @Test
    fun `backoff escalates on second consecutive failure and success resets it`() {
        val backoff = ConsecutiveFailureBackoff()

        val first = backoff.onFailure()
        val second = backoff.onFailure()
        val third = backoff.onFailure(retryAfterMillis = 2_000L)

        assertEquals(1, first.consecutiveFailures)
        assertEquals(5_000L, first.retryDelayMillis)
        assertEquals(2, second.consecutiveFailures)
        assertEquals(18_000L, second.retryDelayMillis)
        assertEquals(3, third.consecutiveFailures)
        assertEquals(18_000L, third.retryDelayMillis)

        backoff.onSuccess()
        val afterRecovery = backoff.onFailure()
        assertEquals(1, afterRecovery.consecutiveFailures)
        assertEquals(5_000L, afterRecovery.retryDelayMillis)
    }

    @Test
    fun `server retry after extends but never shortens local backoff`() {
        val backoff = ConsecutiveFailureBackoff()

        assertEquals(45_000L, backoff.onFailure(retryAfterMillis = 45_000L).retryDelayMillis)
        assertEquals(18_000L, backoff.onFailure(retryAfterMillis = 2_000L).retryDelayMillis)
        assertEquals(18_000L, backoff.onFailure(retryAfterMillis = -5_000L).retryDelayMillis)
    }

    @Test
    fun `reset clears ETA and failure history`() {
        val machine = EtaStateMachine().apply {
            onSuccess(etaMinutes = 8, nowMillis = 1_000L)
            onFailure(nowMillis = 2_000L)
        }

        val reset = machine.reset()

        assertEquals(EtaPhase.WARMING, reset.phase)
        assertNull(reset.etaMinutes)
        assertEquals(0, reset.consecutiveFailures)
        assertFalse(machine.state.phase == EtaPhase.PREVIOUS)
    }
}

