package io.onedirect.kit.cluster

import io.onedirect.kit.geo.GeoCoordinate
import kotlin.math.PI
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

data class ScreenPoint(
    val x: Double,
    val y: Double,
)

data class ScreenRect(
    val left: Double,
    val top: Double,
    val right: Double,
    val bottom: Double,
) {
    val width: Double get() = right - left
    val height: Double get() = bottom - top

    /** Edge-touching markers are intentionally not considered overlapping. */
    fun intersects(other: ScreenRect): Boolean =
        left < other.right &&
            right > other.left &&
            top < other.bottom &&
            bottom > other.top
}

data class MarkerCoverSpec(
    val widthPx: Double,
    val heightPx: Double,
    val anchorYFraction: Double = 0.5,
) {
    init {
        require(widthPx.isFinite() && widthPx > 0.0) { "widthPx must be positive" }
        require(heightPx.isFinite() && heightPx > 0.0) { "heightPx must be positive" }
        require(anchorYFraction.isFinite() && anchorYFraction in 0.0..1.0) {
            "anchorYFraction must be within 0..1"
        }
    }

    fun boundsAt(point: ScreenPoint): ScreenRect {
        val top = point.y - heightPx * anchorYFraction
        return ScreenRect(
            left = point.x - widthPx / 2.0,
            top = top,
            right = point.x + widthPx / 2.0,
            bottom = top + heightPx,
        )
    }
}

data class ScreenViewport(
    val widthPx: Double,
    val heightPx: Double,
    val bufferPx: Double = 0.0,
) {
    val bounds: ScreenRect
        get() = ScreenRect(
            left = -bufferPx,
            top = -bufferPx,
            right = widthPx + bufferPx,
            bottom = heightPx + bufferPx,
        )

    fun contains(point: ScreenPoint): Boolean =
        point.x in -bufferPx..(widthPx + bufferPx) &&
            point.y in -bufferPx..(heightPx + bufferPx)
}

data class MarkerCameraSnapshot(
    val center: GeoCoordinate,
    val zoom: Double,
) {
    init {
        require(zoom.isFinite()) { "zoom must be finite" }
    }
}

data class ProjectedStation<T>(
    val item: T,
    val point: ScreenPoint,
)

data class StationCluster<T>(
    val items: List<T>,
    val representativeItem: T,
    val screenCenter: ScreenPoint,
)

data class StationViewportPlan<T>(
    val visibleStations: List<ProjectedStation<T>>,
    val clusters: List<StationCluster<T>>,
    val individualStations: List<T>,
    val hasOverlap: Boolean,
) {
    companion object {
        fun <T> empty(): StationViewportPlan<T> = StationViewportPlan(
            visibleStations = emptyList(),
            clusters = emptyList(),
            individualStations = emptyList(),
            hasOverlap = false,
        )
    }
}

data class FocusedStationRenderPlan<T>(
    val individualStations: List<T>,
    val clusters: List<StationCluster<T>>,
)

fun <T> StationViewportPlan<T>.hasSameAssignmentsAs(
    other: StationViewportPlan<T>,
): Boolean =
    hasOverlap == other.hasOverlap &&
        visibleStations.map { it.item } == other.visibleStations.map { it.item } &&
        clusters.map { it.items } == other.clusters.map { it.items }

fun <T> StationViewportPlan<T>.renderWithFocusedStation(
    focusedStation: T?,
    idOf: (T) -> String,
): FocusedStationRenderPlan<T> {
    if (focusedStation == null) {
        return FocusedStationRenderPlan(
            individualStations = individualStations,
            clusters = clusters.filter { it.items.size >= 2 },
        )
    }
    val focusedId = idOf(focusedStation)
    val visibleFocused = visibleStations
        .firstOrNull { idOf(it.item) == focusedId }
        ?.item
    val pointsById = visibleStations.associate { idOf(it.item) to it.point }
    val individuals = individualStations
        .filterNot { idOf(it) == focusedId }
        .toMutableList()
    val renderedClusters = buildList {
        clusters.forEach { cluster ->
            if (cluster.items.size < 2) return@forEach
            val remaining = cluster.items.filterNot { idOf(it) == focusedId }
            when (remaining.size) {
                0 -> Unit
                1 -> individuals += remaining.single()
                else -> add(
                    cluster.copy(
                        items = remaining,
                        representativeItem = remaining.first(),
                        screenCenter = remaining
                            .mapNotNull { pointsById[idOf(it)] }
                            .averagePoint(),
                    ),
                )
            }
        }
    }
    visibleFocused?.let { station ->
        if (individuals.none { idOf(it) == focusedId }) {
            individuals += station
        }
    }
    return FocusedStationRenderPlan(
        individualStations = individuals.distinctBy(idOf),
        clusters = renderedClusters,
    )
}

fun projectCoordinateToViewport(
    coordinate: GeoCoordinate,
    cameraCenter: GeoCoordinate,
    zoom: Double,
    viewportWidthPx: Double,
    viewportHeightPx: Double,
): ScreenPoint {
    val worldSize = worldSize(zoom)
    var deltaX = coordinate.worldX() - cameraCenter.worldX()
    if (deltaX > 0.5) deltaX -= 1.0
    if (deltaX < -0.5) deltaX += 1.0
    val deltaY = coordinate.worldY() - cameraCenter.worldY()
    return ScreenPoint(
        x = viewportWidthPx / 2.0 + deltaX * worldSize,
        y = viewportHeightPx / 2.0 + deltaY * worldSize,
    )
}

private fun worldSize(zoom: Double): Double = 512.0 * 2.0.pow(zoom)

private fun GeoCoordinate.worldX(): Double = (longitude + 180.0) / 360.0

private fun GeoCoordinate.worldY(): Double {
    val latitudeRadians = latitude.coerceIn(-85.05112878, 85.05112878) * PI / 180.0
    return 0.5 - ln(
        (1.0 + sin(latitudeRadians)) /
            (1.0 - sin(latitudeRadians)),
    ) / (4.0 * PI)
}

internal fun List<ScreenPoint>.averagePoint(): ScreenPoint = ScreenPoint(
    x = sumOf(ScreenPoint::x) / size,
    y = sumOf(ScreenPoint::y) / size,
)

