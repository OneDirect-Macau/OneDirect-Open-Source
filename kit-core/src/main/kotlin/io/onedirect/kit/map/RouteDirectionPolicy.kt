package io.onedirect.kit.map

import io.onedirect.kit.geo.GeoCoordinate
import io.onedirect.kit.geo.distanceMeters

/**
 * Keeps route detail focused on the same stop when the direction changes.
 *
 * A matching stop identifier (ignoring a `/` platform suffix) wins. Otherwise
 * the geographically nearest stop to the previous anchor is selected, and the
 * first stop is the final deterministic fallback.
 */
fun matchRouteStopForDirection(
    stops: List<RouteMapStop>,
    preferredStopId: String?,
    referenceCoordinate: GeoCoordinate?,
): RouteMapStop? {
    if (stops.isEmpty()) return null
    val normalizedPreferred = preferredStopId
        ?.takeIf(String::isNotBlank)
        ?.uppercase()
        ?.substringBefore('/')
    if (normalizedPreferred != null) {
        stops.firstOrNull {
            it.id.uppercase().substringBefore('/') == normalizedPreferred
        }?.let { return it }
    }
    if (referenceCoordinate != null) {
        stops.minByOrNull {
            it.coordinate.distanceMeters(referenceCoordinate)
        }?.let { return it }
    }
    return stops.firstOrNull()
}
