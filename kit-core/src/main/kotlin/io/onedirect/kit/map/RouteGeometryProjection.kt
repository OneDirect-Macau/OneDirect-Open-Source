package io.onedirect.kit.map

import io.onedirect.kit.geo.GeoCoordinate
import io.onedirect.kit.geo.distanceMeters
import kotlin.math.cos

data class RoutePointProjection(
    val coordinate: GeoCoordinate,
    val distanceMeters: Double,
    val segmentIndex: Int,
    val fraction: Float,
)

data class RouteGeometrySplit(
    val passed: List<GeoCoordinate>,
    val upcoming: List<GeoCoordinate>,
)

/**
 * Projects a point onto the closest segment of a route geometry using a local
 * equirectangular approximation, then measures the offset with haversine.
 */
fun projectCoordinateOntoRoute(
    point: GeoCoordinate,
    geometry: List<GeoCoordinate>,
): RoutePointProjection? {
    if (geometry.size < 2) return null
    val longitudeScale = cos(Math.toRadians(point.latitude.coerceIn(-85.0, 85.0)))
    var best: RoutePointProjection? = null

    for (index in 0 until geometry.lastIndex) {
        val start = geometry[index]
        val end = geometry[index + 1]
        val dx = (end.longitude - start.longitude) * longitudeScale
        val dy = end.latitude - start.latitude
        val lengthSquared = dx * dx + dy * dy
        val fraction = if (lengthSquared <= 1e-18) {
            0.0
        } else {
            val px = (point.longitude - start.longitude) * longitudeScale
            val py = point.latitude - start.latitude
            ((px * dx + py * dy) / lengthSquared).coerceIn(0.0, 1.0)
        }
        val snapped = GeoCoordinate(
            latitude = start.latitude + (end.latitude - start.latitude) * fraction,
            longitude = start.longitude + (end.longitude - start.longitude) * fraction,
        )
        val distance = point.distanceMeters(snapped)
        if (best == null || distance < best.distanceMeters) {
            best = RoutePointProjection(
                coordinate = snapped,
                distanceMeters = distance,
                segmentIndex = index,
                fraction = fraction.toFloat(),
            )
        }
    }
    return best
}

fun snapCoordinateToRoute(
    point: GeoCoordinate,
    geometry: List<GeoCoordinate>,
): GeoCoordinate? = projectCoordinateOntoRoute(point, geometry)?.coordinate

/**
 * Splits route geometry at the closest point to [target]. The passed side runs
 * from the origin to the projection; the upcoming side continues to the end.
 */
fun splitRouteGeometryAt(
    target: GeoCoordinate,
    geometry: List<GeoCoordinate>,
): RouteGeometrySplit? {
    val projection = projectCoordinateOntoRoute(target, geometry) ?: return null
    val passed = (geometry.take(projection.segmentIndex + 1) + projection.coordinate)
        .removeConsecutiveDuplicates()
    val upcoming = (
        listOf(projection.coordinate) + geometry.drop(projection.segmentIndex + 1)
        ).removeConsecutiveDuplicates()
    return RouteGeometrySplit(passed = passed, upcoming = upcoming)
}

private fun List<GeoCoordinate>.removeConsecutiveDuplicates(): List<GeoCoordinate> =
    buildList(size) {
        this@removeConsecutiveDuplicates.forEach { coordinate ->
            if (lastOrNull() != coordinate) add(coordinate)
        }
    }
