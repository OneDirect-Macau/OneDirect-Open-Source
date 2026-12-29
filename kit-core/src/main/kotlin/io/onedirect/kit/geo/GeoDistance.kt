package io.onedirect.kit.geo

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val EARTH_RADIUS_METERS = 6_371_000.0

/**
 * Great-circle distance between two WGS84 coordinates using the haversine
 * formula. The output is always in metres.
 */
fun GeoCoordinate.distanceMeters(other: GeoCoordinate): Double {
    val latitude1 = Math.toRadians(latitude)
    val latitude2 = Math.toRadians(other.latitude)
    val deltaLatitude = latitude2 - latitude1
    val deltaLongitude = Math.toRadians(other.longitude - longitude)
    val sinLatitude = sin(deltaLatitude / 2.0)
    val sinLongitude = sin(deltaLongitude / 2.0)
    val haversine = sinLatitude * sinLatitude +
        cos(latitude1) * cos(latitude2) * sinLongitude * sinLongitude
    return 2.0 * EARTH_RADIUS_METERS *
        asin(sqrt(haversine.coerceIn(0.0, 1.0)))
}
