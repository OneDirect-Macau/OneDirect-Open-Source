package io.onedirect.kit.eta

const val ETA_ARRIVED_HOLD_MILLIS: Long = 12_000L
const val ETA_DEPARTED_HOLD_MILLIS: Long = 30_000L
const val ETA_IMMINENT_WINDOW_MILLIS: Long = 60_000L

enum class EtaArrivalStage {
    APPROACHING,
    ARRIVED,
    DEPARTED,
    AWAITING_NEXT_VEHICLE,
}

/**
 * Minimal ETA observation needed to derive a client-side arrival phase.
 * Missing arrival timestamps are treated as approaching, never as an
 * authoritative vehicle state.
 */
data class EtaArrivalObservation(
    val vehicleId: String? = null,
    val minutes: Int? = null,
    val arrivalAtEpochMillis: Long? = null,
)

data class EtaArrivalHold(
    val departing: EtaArrivalObservation,
    val holdEndEpochMillis: Long,
)

fun etaArrivalStage(
    estimate: EtaArrivalObservation?,
    nowMillis: Long,
): EtaArrivalStage? {
    if (estimate == null || estimate.minutes == null) return null
    val arrivalAt = estimate.arrivalAtEpochMillis
        ?: return EtaArrivalStage.APPROACHING
    val elapsed = nowMillis - arrivalAt
    return when {
        elapsed < 0L -> EtaArrivalStage.APPROACHING
        elapsed < ETA_ARRIVED_HOLD_MILLIS -> EtaArrivalStage.ARRIVED
        elapsed < ETA_ARRIVED_HOLD_MILLIS + ETA_DEPARTED_HOLD_MILLIS ->
            EtaArrivalStage.DEPARTED
        else -> EtaArrivalStage.AWAITING_NEXT_VEHICLE
    }
}

fun etaArrivalHoldEnd(arrivalAtEpochMillis: Long): Long =
    arrivalAtEpochMillis + ETA_ARRIVED_HOLD_MILLIS + ETA_DEPARTED_HOLD_MILLIS

fun etaIsNextVehicle(
    previous: EtaArrivalObservation,
    incoming: EtaArrivalObservation,
): Boolean {
    val previousVehicle = previous.vehicleId
        ?.takeIf(String::isNotBlank)
        ?: return false
    val incomingVehicle = incoming.vehicleId
        ?.takeIf(String::isNotBlank)
        ?: return false
    return previousVehicle != incomingVehicle
}

fun etaArrivalHoldFor(
    previous: EtaArrivalObservation?,
    incoming: EtaArrivalObservation?,
    nowMillis: Long,
    existing: EtaArrivalHold? = null,
): EtaArrivalHold? {
    if (existing != null && nowMillis <= existing.holdEndEpochMillis) return existing
    if (previous == null || incoming == null) return null
    if (previous.minutes == null) return null
    if (!etaIsNextVehicle(previous, incoming)) return null
    val arrivalAt = previous.arrivalAtEpochMillis ?: return null
    val elapsed = nowMillis - arrivalAt
    if (elapsed > ETA_ARRIVED_HOLD_MILLIS + ETA_DEPARTED_HOLD_MILLIS) return null
    val approachingImminently = elapsed < 0L && (
        previous.minutes <= 1 || -elapsed <= ETA_IMMINENT_WINDOW_MILLIS
        )
    if (elapsed < 0L && !approachingImminently) return null
    val anchor = minOf(arrivalAt, nowMillis)
    val departing = if (anchor == arrivalAt) {
        previous
    } else {
        previous.copy(arrivalAtEpochMillis = anchor)
    }
    return EtaArrivalHold(
        departing = departing,
        holdEndEpochMillis = etaArrivalHoldEnd(anchor),
    )
}

fun effectiveEtaObservation(
    latest: EtaArrivalObservation?,
    hold: EtaArrivalHold?,
    nowMillis: Long,
): EtaArrivalObservation? {
    if (hold != null && nowMillis <= hold.holdEndEpochMillis) return hold.departing
    return latest
}
