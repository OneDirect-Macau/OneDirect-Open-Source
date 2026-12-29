package io.onedirect.kit.eta

data class EtaRefreshTarget(
    val routeId: String,
    val stopId: String,
    val direction: Int,
)

object EtaPollingPolicy {
    const val REFRESH_INTERVAL_MILLIS: Long = 15_000L
    const val MAX_REFRESH_INTERVAL_MILLIS: Long = 30_000L
    const val LOCATION_DEBOUNCE_MILLIS: Long = 350L
    const val REQUEST_BATCH_SIZE: Int = 6
    const val MAX_CONCURRENT_REQUESTS: Int = 3
    const val MIN_CYCLE_GAP_MILLIS: Long = 1_000L

    fun refreshDelayMillis(
        elapsedMillis: Long = 0L,
        intervalMillis: Long = REFRESH_INTERVAL_MILLIS,
    ): Long {
        val clampedInterval = intervalMillis.coerceIn(
            MIN_CYCLE_GAP_MILLIS,
            MAX_REFRESH_INTERVAL_MILLIS,
        )
        val remaining = clampedInterval - elapsedMillis.coerceAtLeast(0L)
        return remaining.coerceIn(
            MIN_CYCLE_GAP_MILLIS,
            MAX_REFRESH_INTERVAL_MILLIS,
        )
    }
}

fun etaSessionKey(targets: List<EtaRefreshTarget>): String =
    targets
        .map { "${it.routeId}|${it.stopId}|${it.direction}" }
        .sorted()
        .joinToString(",")

fun shouldRestartEtaPolling(
    previousSessionKey: String?,
    nextSessionKey: String,
    previousIntervalMillis: Long?,
    nextIntervalMillis: Long?,
    pollingActive: Boolean,
): Boolean = !pollingActive ||
    previousSessionKey != nextSessionKey ||
    previousIntervalMillis != nextIntervalMillis

/**
 * Collapses duplicate route/stop/direction targets, groups targets that can
 * share one upstream request, then splits those groups into bounded batches.
 */
fun etaRequestBatches(
    targets: List<EtaRefreshTarget>,
    batchSize: Int = EtaPollingPolicy.REQUEST_BATCH_SIZE,
): List<List<List<EtaRefreshTarget>>> {
    if (targets.isEmpty()) return emptyList()
    val grouped = targets
        .distinctBy { Triple(it.routeId, it.stopId, it.direction) }
        .groupBy { it.routeId to it.direction }
        .values
        .toList()
    return grouped.chunked(batchSize.coerceAtLeast(1))
}
