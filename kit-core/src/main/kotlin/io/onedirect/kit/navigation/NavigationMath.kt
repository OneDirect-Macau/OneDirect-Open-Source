package io.onedirect.kit.navigation

import io.onedirect.kit.geo.GeoCoordinate
import io.onedirect.kit.geo.distanceMeters
import java.time.DayOfWeek
import java.time.LocalDateTime
import kotlin.math.ceil
import kotlin.math.pow

/**
 * Auditable transit-routing math shared by platform hosts. The formulas are
 * deterministic and contain no transport-provider state.
 */
object NavigationMath {
    const val DEFAULT_URBAN_DETOUR_FACTOR: Double = 1.28
    const val DEFAULT_WALKING_SLOPE_FACTOR: Double = 1.08
    const val WALK_SPEED_METERS_PER_SECOND: Double = 1.25
    const val BPR_ALPHA: Double = 0.15
    const val BPR_BETA: Double = 4.0
    const val LRT_CRUISE_SPEED_KMH: Double = 35.0
    const val LRT_DWELL_SECONDS: Double = 20.0

    enum class WaitConfidence {
        REALTIME,
        SCHEDULED,
    }

    data class WaitEstimate(
        val minutes: Double,
        val confidence: WaitConfidence,
    )

    data class RouteScore(
        val value: Double,
        val totalMinutes: Double,
        val walkingMinutes: Double,
        val transfers: Int,
        val etaVarianceMinutes: Double,
    )

    fun haversineMeters(from: GeoCoordinate, to: GeoCoordinate): Double =
        from.distanceMeters(to)

    fun urbanDistanceMeters(
        from: GeoCoordinate,
        to: GeoCoordinate,
        detourFactor: Double = DEFAULT_URBAN_DETOUR_FACTOR,
    ): Double {
        require(detourFactor in 1.22..1.38) {
            "detourFactor must be within 1.22..1.38"
        }
        return haversineMeters(from, to) * detourFactor
    }

    fun bprSpeedKmh(
        freeFlowSpeedKmh: Double,
        saturationRatio: Double,
        alpha: Double = BPR_ALPHA,
        beta: Double = BPR_BETA,
    ): Double {
        require(freeFlowSpeedKmh.isFinite() && freeFlowSpeedKmh > 0.0) {
            "freeFlowSpeedKmh must be positive and finite"
        }
        require(alpha.isFinite() && alpha >= 0.0) { "alpha must be non-negative" }
        require(beta.isFinite() && beta >= 0.0) { "beta must be non-negative" }
        val saturation = saturationRatio.coerceIn(0.0, 1.5)
        return freeFlowSpeedKmh / (1.0 + alpha * saturation.pow(beta))
    }

    fun signalWaitSeconds(saturationRatio: Double): Double =
        15.0 + 30.0 * saturationRatio.coerceIn(0.0, 1.5)

    fun segmentTravelSeconds(
        lengthMeters: Double,
        freeFlowSpeedKmh: Double,
        saturationRatio: Double,
        signalCount: Int,
        turnPenaltySeconds: Double = 0.0,
    ): Double {
        require(lengthMeters.isFinite() && lengthMeters >= 0.0) {
            "lengthMeters must be non-negative"
        }
        val speedMetersPerSecond = bprSpeedKmh(
            freeFlowSpeedKmh = freeFlowSpeedKmh,
            saturationRatio = saturationRatio,
        ) / 3.6
        return lengthMeters / speedMetersPerSecond +
            signalCount.coerceAtLeast(0) * signalWaitSeconds(saturationRatio) +
            turnPenaltySeconds.coerceAtLeast(0.0)
    }

    fun ewmaSpeed(
        observedSpeedKmh: Double,
        historicalSpeedKmh: Double,
        gamma: Double = 0.5,
    ): Double {
        require(gamma in 0.35..0.65) { "gamma must be within 0.35..0.65" }
        return gamma * observedSpeedKmh + (1.0 - gamma) * historicalSpeedKmh
    }

    fun walkingMinutes(
        distanceMeters: Double,
        detourFactor: Double = DEFAULT_URBAN_DETOUR_FACTOR,
        slopeFactor: Double = DEFAULT_WALKING_SLOPE_FACTOR,
    ): Double {
        require(distanceMeters.isFinite() && distanceMeters >= 0.0) {
            "distanceMeters must be non-negative"
        }
        require(detourFactor in 1.22..1.38) {
            "detourFactor must be within 1.22..1.38"
        }
        require(slopeFactor.isFinite() && slopeFactor >= 1.0) {
            "slopeFactor must be at least 1"
        }
        return distanceMeters * detourFactor * slopeFactor /
            (WALK_SPEED_METERS_PER_SECOND * 60.0)
    }

    fun expectedWaitMinutes(headwayMinutes: Double): Double =
        headwayMinutes.coerceAtLeast(0.0) / 2.0

    fun busWait(
        liveEtaMinutes: Int?,
        headwayMinutes: Double,
    ): WaitEstimate = if (liveEtaMinutes != null && liveEtaMinutes >= 0) {
        WaitEstimate(liveEtaMinutes.toDouble(), WaitConfidence.REALTIME)
    } else {
        WaitEstimate(
            expectedWaitMinutes(headwayMinutes),
            WaitConfidence.SCHEDULED,
        )
    }

    fun lrtRideMinutes(
        distanceMeters: Double,
        stopCount: Int,
        cruiseSpeedKmh: Double = LRT_CRUISE_SPEED_KMH,
    ): Double {
        require(distanceMeters.isFinite() && distanceMeters >= 0.0) {
            "distanceMeters must be non-negative"
        }
        require(cruiseSpeedKmh.isFinite() && cruiseSpeedKmh > 0.0) {
            "cruiseSpeedKmh must be positive"
        }
        return distanceMeters / (cruiseSpeedKmh * 1_000.0 / 60.0) +
            stopCount.coerceAtLeast(0) * LRT_DWELL_SECONDS / 60.0
    }

    fun feasibleTransferWaitMinutes(
        nextDepartureEtaMinutes: Double,
        transferWalkMinutes: Double,
        headwayMinutes: Double,
        safetyBufferMinutes: Double = 2.0,
    ): Double {
        require(nextDepartureEtaMinutes >= 0.0) {
            "nextDepartureEtaMinutes must be non-negative"
        }
        require(transferWalkMinutes >= 0.0) {
            "transferWalkMinutes must be non-negative"
        }
        require(safetyBufferMinutes >= 0.0) {
            "safetyBufferMinutes must be non-negative"
        }
        require(headwayMinutes > 0.0) { "headwayMinutes must be positive" }
        val required = transferWalkMinutes + safetyBufferMinutes
        if (nextDepartureEtaMinutes >= required) return nextDepartureEtaMinutes
        val missedDepartures = ceil(
            (required - nextDepartureEtaMinutes) / headwayMinutes,
        )
        return nextDepartureEtaMinutes + missedDepartures * headwayMinutes
    }

    fun routeScore(
        totalMinutes: Double,
        walkingMinutes: Double,
        transfers: Int,
        etaVarianceMinutes: Double,
        totalWeight: Double = 1.0,
        walkingWeight: Double = 0.25,
        transferWeight: Double = 2.0,
        varianceWeight: Double = 0.5,
    ): RouteScore = RouteScore(
        value = totalWeight * totalMinutes +
            walkingWeight * walkingMinutes +
            transferWeight * transfers.coerceAtLeast(0) +
            varianceWeight * etaVarianceMinutes.coerceAtLeast(0.0),
        totalMinutes = totalMinutes,
        walkingMinutes = walkingMinutes,
        transfers = transfers,
        etaVarianceMinutes = etaVarianceMinutes,
    )

    fun congestionRatio(time: LocalDateTime): Double {
        val minute = time.hour * 60 + time.minute
        val weekend = time.dayOfWeek == DayOfWeek.SATURDAY ||
            time.dayOfWeek == DayOfWeek.SUNDAY
        val peak = minute in 7 * 60 + 30 until 9 * 60 + 30 ||
            minute in 17 * 60 + 30 until 19 * 60 + 30
        return when {
            peak && !weekend -> 0.95
            peak -> 0.78
            minute in 10 * 60 until 17 * 60 -> 0.55
            minute in 19 * 60 + 30..23 * 60 -> 0.38
            else -> 0.24
        }
    }
}
