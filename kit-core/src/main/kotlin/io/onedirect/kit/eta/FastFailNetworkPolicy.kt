package io.onedirect.kit.eta

/**
 * Transport-agnostic timeout values for weak-network ETA requests.
 *
 * Adapters should copy these values into their HTTP client (for example,
 * OkHttp or Ktor) and disable automatic retry storms at the connection layer.
 */
data class NetworkTimeoutPolicy(
    val connectTimeoutMillis: Long = 3_000L,
    val readTimeoutMillis: Long = 4_000L,
    val writeTimeoutMillis: Long = 4_000L,
    val callTimeoutMillis: Long = 6_000L,
) {
    init {
        require(connectTimeoutMillis > 0L) { "connectTimeoutMillis must be positive" }
        require(readTimeoutMillis > 0L) { "readTimeoutMillis must be positive" }
        require(writeTimeoutMillis > 0L) { "writeTimeoutMillis must be positive" }
        require(callTimeoutMillis > 0L) { "callTimeoutMillis must be positive" }
        val longestStage = maxOf(
            connectTimeoutMillis,
            readTimeoutMillis,
            writeTimeoutMillis,
        )
        require(callTimeoutMillis >= longestStage) {
            "callTimeoutMillis must cover every individual timeout stage"
        }
    }

    companion object {
        val FastFail: NetworkTimeoutPolicy = NetworkTimeoutPolicy()
    }
}

object FastFailTimeouts {
    const val CONNECT_TIMEOUT_MILLIS: Long = 3_000L
    const val READ_TIMEOUT_MILLIS: Long = 4_000L
    const val WRITE_TIMEOUT_MILLIS: Long = 4_000L
    const val CALL_TIMEOUT_MILLIS: Long = 6_000L

    val policy: NetworkTimeoutPolicy = NetworkTimeoutPolicy(
        connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS,
        readTimeoutMillis = READ_TIMEOUT_MILLIS,
        writeTimeoutMillis = WRITE_TIMEOUT_MILLIS,
        callTimeoutMillis = CALL_TIMEOUT_MILLIS,
    )
}

data class FailureBackoffDecision(
    val consecutiveFailures: Int,
    val retryDelayMillis: Long,
)

/**
 * Bounded failure policy: the first failure waits 5 seconds, the second and
 * subsequent consecutive failures wait at least 18 seconds. A server-provided
 * Retry-After can only extend the local policy delay.
 */
class ConsecutiveFailureBackoff(
    private val failuresBeforeBackoff: Int = 2,
    private val firstFailureRetryMillis: Long = 5_000L,
    private val backoffMillis: Long = 18_000L,
) {
    init {
        require(failuresBeforeBackoff >= 2) {
            "failuresBeforeBackoff must be at least 2"
        }
        require(firstFailureRetryMillis > 0L) { "firstFailureRetryMillis must be positive" }
        require(backoffMillis > 0L) { "backoffMillis must be positive" }
    }

    var consecutiveFailures: Int = 0
        private set

    fun onSuccess() {
        consecutiveFailures = 0
    }

    fun onFailure(retryAfterMillis: Long? = null): FailureBackoffDecision {
        consecutiveFailures += 1
        val localDelay = if (consecutiveFailures >= failuresBeforeBackoff) {
            backoffMillis
        } else {
            firstFailureRetryMillis
        }
        val serverDelay = retryAfterMillis?.coerceAtLeast(0L) ?: 0L
        return FailureBackoffDecision(
            consecutiveFailures = consecutiveFailures,
            retryDelayMillis = maxOf(localDelay, serverDelay),
        )
    }
}

enum class EtaPhase {
    WARMING,
    LIVE,
    PREVIOUS,
    OFFLINE,
}

data class EtaState(
    val phase: EtaPhase,
    val etaMinutes: Int?,
    val lastSuccessAtMillis: Long?,
    val consecutiveFailures: Int,
    val retryDelayMillis: Long?,
) {
    companion object {
        val Warming = EtaState(
            phase = EtaPhase.WARMING,
            etaMinutes = null,
            lastSuccessAtMillis = null,
            consecutiveFailures = 0,
            retryDelayMillis = null,
        )
    }
}

/**
 * Pure ETA presentation state machine.
 *
 * Live data becomes Previous for a bounded retention window after a failure.
 * Once the window expires (or when no successful sample exists), the state is
 * Offline and no stale ETA is exposed. Consecutive failures share one backoff
 * counter that resets on success.
 */
class EtaStateMachine(
    private val previousRetentionMillis: Long = 90_000L,
    private val backoff: ConsecutiveFailureBackoff = ConsecutiveFailureBackoff(),
) {
    init {
        require(previousRetentionMillis >= 0L) {
            "previousRetentionMillis must not be negative"
        }
    }

    var state: EtaState = EtaState.Warming
        private set

    private var lastGoodEtaMinutes: Int? = null

    fun onSuccess(
        etaMinutes: Int,
        nowMillis: Long,
    ): EtaState {
        require(etaMinutes >= 0) { "ETA minutes must not be negative" }
        require(nowMillis >= 0L) { "nowMillis must not be negative" }
        backoff.onSuccess()
        lastGoodEtaMinutes = etaMinutes
        state = EtaState(
            phase = EtaPhase.LIVE,
            etaMinutes = etaMinutes,
            lastSuccessAtMillis = nowMillis,
            consecutiveFailures = 0,
            retryDelayMillis = null,
        )
        return state
    }

    fun onFailure(
        nowMillis: Long,
        retryAfterMillis: Long? = null,
    ): EtaState {
        require(nowMillis >= 0L) { "nowMillis must not be negative" }
        val retry = backoff.onFailure(retryAfterMillis)
        val lastSuccess = state.lastSuccessAtMillis
        val ageMillis = lastSuccess?.let { (nowMillis - it).coerceAtLeast(0L) }
        val preservePrevious = lastGoodEtaMinutes != null &&
            ageMillis != null &&
            ageMillis <= previousRetentionMillis

        state = if (preservePrevious) {
            state.copy(
                phase = EtaPhase.PREVIOUS,
                etaMinutes = lastGoodEtaMinutes,
                consecutiveFailures = retry.consecutiveFailures,
                retryDelayMillis = retry.retryDelayMillis,
            )
        } else {
            state.copy(
                phase = EtaPhase.OFFLINE,
                etaMinutes = null,
                consecutiveFailures = retry.consecutiveFailures,
                retryDelayMillis = retry.retryDelayMillis,
            )
        }
        return state
    }

    /**
     * Time-driven expiry without requiring another failed request. A Previous
     * state becomes Offline immediately after the retention window elapses.
     */
    fun stateAt(nowMillis: Long): EtaState {
        require(nowMillis >= 0L) { "nowMillis must not be negative" }
        if (state.phase != EtaPhase.PREVIOUS) return state
        val lastSuccess = state.lastSuccessAtMillis ?: return state
        val ageMillis = (nowMillis - lastSuccess).coerceAtLeast(0L)
        if (ageMillis <= previousRetentionMillis) return state

        state = state.copy(
            phase = EtaPhase.OFFLINE,
            etaMinutes = null,
        )
        return state
    }

    fun reset(): EtaState {
        backoff.onSuccess()
        lastGoodEtaMinutes = null
        state = EtaState.Warming
        return state
    }
}

