package io.onedirect.kit.motion

import kotlin.math.abs

const val VEHICLE_FALLBACK_VALIDITY_MILLIS: Long = 15_000L
const val VEHICLE_CHECKPOINT_DEFAULT_INTERVAL_MILLIS: Long = 15_000L
const val VEHICLE_CHECKPOINT_MIN_DELAY_MILLIS: Long = 2_000L
const val VEHICLE_CHECKPOINT_SAFETY_MARGIN_MILLIS: Long = 1_500L
const val DEFAULT_MAX_VEHICLE_SPEED_KPH: Double = 80.0

fun normalizedVehicleHeadingDegrees(bearingDegrees: Double?): Float =
    normalizedHeadingDegrees(bearingDegrees)

/**
 * Keeps a reported compass bearing only when it agrees with the direction of
 * the route at the snapped position. A missing or implausible bearing falls
 * back to the route tangent, then to north.
 */
fun resolveVehicleHeadingDegrees(
    reportedBearingDegrees: Double?,
    routeTangentDegrees: Float?,
    maxDeviationDegrees: Float = 60f,
): Float {
    require(maxDeviationDegrees.isFinite() && maxDeviationDegrees >= 0f) {
        "maxDeviationDegrees must be finite and non-negative"
    }
    val bearing = reportedBearingDegrees
        ?.takeIf(Double::isFinite)
        ?.let(::normalizedVehicleHeadingDegrees)
    val tangent = routeTangentDegrees
        ?.takeIf(Float::isFinite)
        ?.let { normalizedVehicleHeadingDegrees(it.toDouble()) }
    if (bearing == null) return tangent ?: 0f
    if (tangent == null) return bearing
    val deviation = abs(shortestHeadingDelta(tangent, bearing))
    return if (deviation <= maxDeviationDegrees) bearing else tangent
}

/**
 * Converts the first finite speed source to m/s and clamps impossible values.
 * Returns null when the upstream omitted a usable speed, allowing the motion
 * engine to infer speed from successive checkpoints instead of showing zero.
 */
fun reportedVehicleSpeedMetersPerSecond(
    predictionSpeedKph: Double?,
    trackingSpeedKph: Double? = null,
    directSpeedKph: Double? = null,
    maxSpeedKph: Double = DEFAULT_MAX_VEHICLE_SPEED_KPH,
): Double? {
    require(maxSpeedKph.isFinite() && maxSpeedKph > 0.0) {
        "maxSpeedKph must be positive and finite"
    }
    val kph = predictionSpeedKph?.takeIf(Double::isFinite)
        ?: trackingSpeedKph?.takeIf(Double::isFinite)
        ?: directSpeedKph?.takeIf(Double::isFinite)
        ?: return null
    return kph.coerceIn(0.0, maxSpeedKph) / 3.6
}

fun vehicleSpeedMetersPerSecond(
    predictionSpeedKph: Double?,
    trackingSpeedKph: Double? = null,
    directSpeedKph: Double? = null,
    maxSpeedKph: Double = DEFAULT_MAX_VEHICLE_SPEED_KPH,
): Double = reportedVehicleSpeedMetersPerSecond(
    predictionSpeedKph = predictionSpeedKph,
    trackingSpeedKph = trackingSpeedKph,
    directSpeedKph = directSpeedKph,
    maxSpeedKph = maxSpeedKph,
) ?: 0.0

/**
 * Resolves when a vehicle checkpoint expires, preferring an explicit validity
 * timestamp and otherwise aging from tracker or snapshot time.
 */
fun vehicleExpiresAtMillis(
    validUntilEpochMillis: Long?,
    trackingUpdatedAtEpochMillis: Long?,
    fallbackAnchorMillis: Long,
    fallbackValidityMillis: Long = VEHICLE_FALLBACK_VALIDITY_MILLIS,
): Long {
    require(fallbackValidityMillis >= 0L) {
        "fallbackValidityMillis must not be negative"
    }
    if (validUntilEpochMillis != null) return validUntilEpochMillis
    if (trackingUpdatedAtEpochMillis != null) {
        return trackingUpdatedAtEpochMillis + fallbackValidityMillis
    }
    return fallbackAnchorMillis + fallbackValidityMillis
}

/**
 * Pulls the next checkpoint forward so a vehicle does not disappear between
 * expiry and the next scheduled poll, while keeping request frequency bounded.
 */
fun vehicleCheckpointDelayMillis(
    earliestExpiryMillis: Long?,
    nowMillis: Long,
    preferredIntervalMillis: Long = VEHICLE_CHECKPOINT_DEFAULT_INTERVAL_MILLIS,
    minimumDelayMillis: Long = VEHICLE_CHECKPOINT_MIN_DELAY_MILLIS,
    maximumIntervalMillis: Long = VEHICLE_CHECKPOINT_DEFAULT_INTERVAL_MILLIS,
    safetyMarginMillis: Long = VEHICLE_CHECKPOINT_SAFETY_MARGIN_MILLIS,
): Long {
    require(minimumDelayMillis >= 0L) { "minimumDelayMillis must not be negative" }
    require(maximumIntervalMillis >= minimumDelayMillis) {
        "maximumIntervalMillis must not be less than minimumDelayMillis"
    }
    require(safetyMarginMillis >= 0L) { "safetyMarginMillis must not be negative" }
    val baseDelay = preferredIntervalMillis.coerceIn(
        minimumDelayMillis,
        maximumIntervalMillis,
    )
    val expiry = earliestExpiryMillis ?: return baseDelay
    val untilExpiry = expiry - nowMillis - safetyMarginMillis
    return untilExpiry.coerceIn(minimumDelayMillis, baseDelay)
}
