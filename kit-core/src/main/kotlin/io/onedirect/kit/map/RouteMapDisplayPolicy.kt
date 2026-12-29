package io.onedirect.kit.map

import io.onedirect.kit.cluster.ClusterZoomPolicy
import io.onedirect.kit.geo.GeoCoordinate

data class RouteMapStop(
    val id: String,
    val name: String,
    val coordinate: GeoCoordinate,
    val routeIds: Set<String> = emptySet(),
)

data class RouteMapDirection(
    val routeId: String,
    val directionIndex: Int,
    val stops: List<RouteMapStop>,
)

data class MapDisplaySelection(
    val selectedBusStopId: String? = null,
    val selectedRouteId: String? = null,
) {
    val routePreviewActive: Boolean get() = selectedRouteId != null
}

data class MapLayerVisibility(
    val showLrtLines: Boolean,
    val showLrtStations: Boolean,
    val showBaseTransitSymbols: Boolean,
    val showBusStopClusters: Boolean,
    val showUnrelatedBusStops: Boolean,
    val showSelectedRouteStops: Boolean,
)

/**
 * Keeps route previews visually focused: opening a route opens every stop
 * marker individually, hides clusters and unrelated bus stops, removes the
 * rail overlay, and never dims it behind route content.
 */
fun mapLayerVisibility(
    selection: MapDisplaySelection,
    lrtOverlayEnabled: Boolean = true,
): MapLayerVisibility {
    val routePreview = selection.routePreviewActive
    val railVisible = lrtOverlayEnabled &&
        selection.selectedBusStopId == null &&
        !routePreview
    return MapLayerVisibility(
        showLrtLines = railVisible,
        showLrtStations = railVisible,
        showBaseTransitSymbols = false,
        showBusStopClusters = !routePreview,
        showUnrelatedBusStops = !routePreview,
        showSelectedRouteStops = routePreview,
    )
}

fun routeMapClusterRadiusPx(
    zoom: Double,
    selection: MapDisplaySelection,
    policy: ClusterZoomPolicy = ClusterZoomPolicy(),
): Double =
    if (selection.routePreviewActive) 0.0 else policy.radiusAt(zoom)

fun showBackgroundBusStopLabels(
    zoom: Double,
    selection: MapDisplaySelection,
    labelZoom: Double = 15.5,
): Boolean = !selection.routePreviewActive &&
    zoom.isFinite() &&
    zoom >= labelZoom

/**
 * Selects the ordered direction for a route preview. Out-of-range indices
 * clamp to the first or last available direction instead of returning an
 * unrelated route arm.
 */
fun routePreviewDirection(
    directions: List<RouteMapDirection>,
    selectedDirection: Int,
): RouteMapDirection? {
    if (directions.isEmpty()) return null
    val ordered = directions.sortedBy(RouteMapDirection::directionIndex)
    return ordered.getOrNull(
        selectedDirection.coerceIn(0, ordered.lastIndex),
    )
}

/**
 * Returns only the stops for the selected route direction and stamps the
 * route id onto each copy so map filtering stays explicit.
 */
fun routePreviewStops(
    directions: List<RouteMapDirection>,
    selectedDirection: Int,
): List<RouteMapStop> {
    val direction = routePreviewDirection(directions, selectedDirection)
        ?: return emptyList()
    return direction.stops.map { stop ->
        stop.copy(routeIds = setOf(direction.routeId))
    }
}

/**
 * Geometry precedence for a route preview:
 * 1. selected-direction catalog polyline;
 * 2. live direction-aware geometry;
 * 3. selected-direction stop coordinates, only when at least two exist.
 */
fun routePreviewGeometry(
    directions: List<RouteMapDirection>,
    selectedDirection: Int,
    catalogGeometry: List<GeoCoordinate>,
    liveGeometry: List<GeoCoordinate>,
): List<GeoCoordinate> {
    if (catalogGeometry.size >= 2) return catalogGeometry.toList()
    if (liveGeometry.size >= 2) return liveGeometry.toList()
    val stopGeometry = routePreviewDirection(directions, selectedDirection)
        ?.stops
        .orEmpty()
        .map(RouteMapStop::coordinate)
    return if (stopGeometry.size >= 2) stopGeometry else emptyList()
}

/**
 * Identifies basemap POI and transit symbol layers that should be hidden when
 * the app draws its own transit markers. Road labels and annotation layers are
 * deliberately preserved.
 */
fun shouldHideBaseMapSymbolLayer(
    layerId: String,
    layerType: String,
    layerPropertiesJson: String = "",
): Boolean {
    if (!layerType.equals("symbol", ignoreCase = true)) return false
    val normalizedId = layerId.lowercase()
    if (normalizedId.contains("annotation")) return false
    val properties = layerPropertiesJson.lowercase()
    val isPoiLayer =
        normalizedId.contains("poi") ||
            POI_SOURCE_LAYER.containsMatchIn(properties)
    val isTransitLayer =
        TRANSIT_LAYER_TOKEN.containsMatchIn(normalizedId) ||
            TRANSIT_PROPERTY_TOKEN.containsMatchIn(properties)
    return isPoiLayer || isTransitLayer
}

private val POI_SOURCE_LAYER = Regex(
    """"source-layer"\s*:\s*"poi"""",
    RegexOption.IGNORE_CASE,
)

private val TRANSIT_LAYER_TOKEN = Regex(
    """(^|[-_])(transit|transport|transportation|bus|rail|railway|station|stops?|airport|ferry|metro|subway)([-_]|$)""",
    RegexOption.IGNORE_CASE,
)

private val TRANSIT_PROPERTY_TOKEN = Regex(
    """(?:^|[^a-z])(transit|transport|transportation|bus|rail|railway|station|stops?|airport|ferry|metro|subway)(?:[^a-z]|$)""",
    RegexOption.IGNORE_CASE,
)
