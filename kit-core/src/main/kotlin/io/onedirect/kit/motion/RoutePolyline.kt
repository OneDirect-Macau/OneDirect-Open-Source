package io.onedirect.kit.motion

import io.onedirect.kit.geo.GeoCoordinate
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot

data class RouteProjection(
    val coordinate: GeoCoordinate,
    val alongRouteMeters: Double,
    val offsetMeters: Double,
    val tangentBearingDegrees: Float,
)

/**
 * Dense route polyline with local equirectangular projection.
 *
 * Distances are metres in a local tangent plane, which is accurate for urban
 * routes and keeps projection deterministic without a map SDK.
 */
class RoutePolyline private constructor(
    val points: List<GeoCoordinate>,
    private val planarX: DoubleArray,
    private val planarY: DoubleArray,
    private val segmentLengths: DoubleArray,
    private val cumulativeLengths: DoubleArray,
    val totalLengthMeters: Double,
) {
    fun project(coordinate: GeoCoordinate): RouteProjection? = projectWithin(
        coordinate = coordinate,
        minimumAlongRouteMeters = null,
        maximumAlongRouteMeters = null,
        tieBreakHintMeters = null,
    )

    /**
     * Projects within a continuity window around [hintAlongRouteMeters].
     *
     * This prevents a nearby outbound or return arm from stealing a vehicle
     * checkpoint when both run beside each other or cross.
     */
    fun projectNear(
        coordinate: GeoCoordinate,
        hintAlongRouteMeters: Double,
        maxBackwardMeters: Double,
        maxForwardMeters: Double,
    ): RouteProjection? {
        if (!hintAlongRouteMeters.isFinite()) return null
        val backward = maxBackwardMeters
            .takeIf { it.isFinite() && it > 0.0 }
            ?: 0.0
        val forward = maxForwardMeters
            .takeIf { it.isFinite() && it > 0.0 }
            ?: 0.0
        val minimum = (hintAlongRouteMeters - backward)
            .coerceIn(0.0, totalLengthMeters)
        val maximum = (hintAlongRouteMeters + forward)
            .coerceIn(0.0, totalLengthMeters)
        if (minimum > maximum) return null
        return projectWithin(
            coordinate = coordinate,
            minimumAlongRouteMeters = minimum,
            maximumAlongRouteMeters = maximum,
            tieBreakHintMeters = hintAlongRouteMeters,
        )
    }

    fun coordinateAt(alongRouteMeters: Double): GeoCoordinate {
        if (points.size == 1) return points.first()
        val clamped = alongRouteMeters.coerceIn(0.0, totalLengthMeters)
        var index = 0
        while (
            index < segmentLengths.lastIndex &&
            cumulativeLengths[index + 1] < clamped
        ) {
            index += 1
        }
        val segmentLength = segmentLengths[index]
        val progress = if (segmentLength <= 1e-9) {
            0.0
        } else {
            ((clamped - cumulativeLengths[index]) / segmentLength)
                .coerceIn(0.0, 1.0)
        }
        val start = points[index]
        val end = points[index + 1]
        return GeoCoordinate(
            latitude = start.latitude + (end.latitude - start.latitude) * progress,
            longitude = start.longitude + (end.longitude - start.longitude) * progress,
        )
    }

    fun tangentBearingAt(alongRouteMeters: Double): Float {
        if (points.size < 2) return 0f
        val clamped = alongRouteMeters.coerceIn(0.0, totalLengthMeters)
        var index = 0
        while (
            index < segmentLengths.lastIndex &&
            cumulativeLengths[index + 1] < clamped
        ) {
            index += 1
        }
        return bearingBetween(points[index], points[index + 1])
    }

    /**
     * Average forward heading over [lookaheadMeters].
     *
     * Dense geometry contains small left/right zigzags. Following a single raw
     * segment can make a vehicle marker chatter sideways instead of turning
     * smoothly through the road bend.
     */
    fun forwardTangentBearingAt(
        alongRouteMeters: Double,
        lookaheadMeters: Double,
    ): Float {
        if (points.size < 2) return 0f
        val start = alongRouteMeters.coerceIn(0.0, totalLengthMeters)
        val window = lookaheadMeters
            .takeIf { it.isFinite() && it > 0.0 }
            ?.coerceAtLeast(1.0)
            ?: 3.0
        val remaining = totalLengthMeters - start
        return if (remaining >= 0.5) {
            bearingBetween(
                coordinateAt(start),
                coordinateAt((start + window).coerceAtMost(totalLengthMeters)),
            )
        } else {
            bearingBetween(
                coordinateAt((start - window).coerceAtLeast(0.0)),
                coordinateAt(start),
            )
        }
    }

    private fun projectWithin(
        coordinate: GeoCoordinate,
        minimumAlongRouteMeters: Double?,
        maximumAlongRouteMeters: Double?,
        tieBreakHintMeters: Double?,
    ): RouteProjection? {
        if (points.size < 2) return null
        val reference = points.first()
        val metersPerLongitude = METERS_PER_DEGREE_LONGITUDE *
            cos(Math.toRadians(reference.latitude))
        val px = planarX[0] + (coordinate.longitude - reference.longitude) *
            metersPerLongitude
        val py = planarY[0] + (coordinate.latitude - reference.latitude) *
            METERS_PER_DEGREE_LATITUDE

        var bestDistance = Double.MAX_VALUE
        var bestHintDistance = Double.MAX_VALUE
        var bestSegment = 0
        var bestProgress = 0.0
        var bestAlongRoute = 0.0
        for (index in 0 until points.size - 1) {
            val segmentStart = cumulativeLengths[index]
            val segmentEnd = segmentStart + segmentLengths[index]
            if (
                minimumAlongRouteMeters != null &&
                segmentEnd < minimumAlongRouteMeters - 1e-6
            ) {
                continue
            }
            if (
                maximumAlongRouteMeters != null &&
                segmentStart > maximumAlongRouteMeters + 1e-6
            ) {
                break
            }
            val ax = planarX[index]
            val ay = planarY[index]
            val bx = planarX[index + 1]
            val by = planarY[index + 1]
            val dx = bx - ax
            val dy = by - ay
            val lengthSquared = dx * dx + dy * dy
            val progress = if (lengthSquared <= 1e-9) {
                0.0
            } else {
                (((px - ax) * dx + (py - ay) * dy) / lengthSquared)
                    .coerceIn(0.0, 1.0)
            }
            val alongRoute = segmentStart + segmentLengths[index] * progress
            if (
                minimumAlongRouteMeters != null &&
                alongRoute < minimumAlongRouteMeters - 1e-6
            ) {
                continue
            }
            if (
                maximumAlongRouteMeters != null &&
                alongRoute > maximumAlongRouteMeters + 1e-6
            ) {
                continue
            }
            val qx = ax + progress * dx
            val qy = ay + progress * dy
            val distance = hypot(px - qx, py - qy)
            val hintDistance = tieBreakHintMeters
                ?.let { abs(alongRoute - it) }
                ?: 0.0
            if (
                distance < bestDistance - 1e-6 ||
                (
                    abs(distance - bestDistance) <= 1e-6 &&
                        hintDistance < bestHintDistance
                    )
            ) {
                bestDistance = distance
                bestHintDistance = hintDistance
                bestSegment = index
                bestProgress = progress
                bestAlongRoute = alongRoute
            }
        }
        if (bestDistance == Double.MAX_VALUE) return null
        val start = points[bestSegment]
        val end = points[bestSegment + 1]
        return RouteProjection(
            coordinate = GeoCoordinate(
                latitude = start.latitude +
                    (end.latitude - start.latitude) * bestProgress,
                longitude = start.longitude +
                    (end.longitude - start.longitude) * bestProgress,
            ),
            alongRouteMeters = bestAlongRoute,
            offsetMeters = bestDistance,
            tangentBearingDegrees = bearingBetween(start, end),
        )
    }

    companion object {
        private const val METERS_PER_DEGREE_LATITUDE = 110_540.0
        private const val METERS_PER_DEGREE_LONGITUDE = 111_320.0

        fun from(coordinates: List<GeoCoordinate>): RoutePolyline? {
            val cleaned = buildList {
                coordinates.forEach { coordinate ->
                    if (lastOrNull() != coordinate) add(coordinate)
                }
            }
            if (cleaned.size < 2) return null
            val reference = cleaned.first()
            val metersPerLongitude = METERS_PER_DEGREE_LONGITUDE *
                cos(Math.toRadians(reference.latitude))
            val xs = DoubleArray(cleaned.size)
            val ys = DoubleArray(cleaned.size)
            cleaned.forEachIndexed { index, coordinate ->
                xs[index] = (coordinate.longitude - reference.longitude) *
                    metersPerLongitude
                ys[index] = (coordinate.latitude - reference.latitude) *
                    METERS_PER_DEGREE_LATITUDE
            }
            val lengths = DoubleArray(cleaned.size - 1)
            val cumulative = DoubleArray(cleaned.size - 1)
            var running = 0.0
            for (index in 0 until cleaned.size - 1) {
                val length = hypot(
                    xs[index + 1] - xs[index],
                    ys[index + 1] - ys[index],
                )
                lengths[index] = length
                cumulative[index] = running
                running += length
            }
            if (running <= 1e-6) return null
            return RoutePolyline(
                points = cleaned,
                planarX = xs,
                planarY = ys,
                segmentLengths = lengths,
                cumulativeLengths = cumulative,
                totalLengthMeters = running,
            )
        }

        private fun bearingBetween(
            start: GeoCoordinate,
            end: GeoCoordinate,
        ): Float {
            val metersPerLongitude = METERS_PER_DEGREE_LONGITUDE *
                cos(Math.toRadians(start.latitude))
            val east = (end.longitude - start.longitude) * metersPerLongitude
            val north = (end.latitude - start.latitude) *
                METERS_PER_DEGREE_LATITUDE
            if (abs(east) < 1e-9 && abs(north) < 1e-9) return 0f
            val degrees = Math.toDegrees(atan2(east, north))
            return normalizedHeadingDegrees(degrees)
        }
    }
}

fun normalizedHeadingDegrees(bearing: Double?): Float {
    if (bearing == null || !bearing.isFinite()) return 0f
    val normalized = ((bearing % 360.0) + 360.0) % 360.0
    return if (normalized >= 360.0) 0f else normalized.toFloat()
}

fun shortestHeadingDelta(fromDegrees: Float, toDegrees: Float): Float {
    var delta = ((toDegrees - fromDegrees) % 360f + 360f) % 360f
    if (delta > 180f) delta -= 360f
    return delta
}
