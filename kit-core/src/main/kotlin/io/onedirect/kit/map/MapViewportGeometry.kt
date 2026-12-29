package io.onedirect.kit.map

import io.onedirect.kit.cluster.ScreenPoint
import io.onedirect.kit.geo.GeoCoordinate
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.tan

data class ViewportPadding(
    val left: Double = 0.0,
    val top: Double = 0.0,
    val right: Double = 0.0,
    val bottom: Double = 0.0,
) {
    init {
        require(
            left.isFinite() &&
                top.isFinite() &&
                right.isFinite() &&
                bottom.isFinite(),
        ) {
            "Viewport padding values must be finite"
        }
        require(left >= 0.0 && top >= 0.0 && right >= 0.0 && bottom >= 0.0) {
            "Viewport padding values must be non-negative"
        }
    }

    companion object {
        val None = ViewportPadding()
    }
}

data class MapViewportSize(
    val widthPx: Double,
    val heightPx: Double,
) {
    init {
        require(widthPx.isFinite() && widthPx > 0.0) {
            "widthPx must be positive and finite"
        }
        require(heightPx.isFinite() && heightPx > 0.0) {
            "heightPx must be positive and finite"
        }
    }
}

data class GeoBounds(
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double,
) {
    init {
        GeoCoordinate(south, west)
        GeoCoordinate(north, east)
        require(south <= north) { "south must not exceed north" }
        require(west <= east) { "west must not exceed east" }
    }

    val centerLatitude: Double get() = (south + north) / 2.0
    val centerLongitude: Double get() = (west + east) / 2.0
    val center: GeoCoordinate get() = GeoCoordinate(centerLatitude, centerLongitude)

    fun contains(coordinate: GeoCoordinate): Boolean =
        coordinate.latitude in south..north &&
            coordinate.longitude in west..east

    companion object {
        fun from(coordinates: List<GeoCoordinate>): GeoBounds? {
            if (coordinates.isEmpty()) return null
            return GeoBounds(
                south = coordinates.minOf(GeoCoordinate::latitude),
                west = coordinates.minOf(GeoCoordinate::longitude),
                north = coordinates.maxOf(GeoCoordinate::latitude),
                east = coordinates.maxOf(GeoCoordinate::longitude),
            )
        }
    }
}

data class MapCameraFrame(
    val center: GeoCoordinate,
    val zoom: Double,
) {
    init {
        require(zoom.isFinite()) { "zoom must be finite" }
    }
}

data class MapCameraProjection(
    val center: GeoCoordinate,
    val zoom: Double,
    val viewport: MapViewportSize,
    val bearingDegrees: Double = 0.0,
    val pitchDegrees: Double = 0.0,
    val density: Double = 1.0,
    val padding: ViewportPadding = ViewportPadding.None,
) {
    init {
        require(zoom.isFinite()) { "zoom must be finite" }
        require(bearingDegrees.isFinite()) { "bearingDegrees must be finite" }
        require(pitchDegrees.isFinite() && pitchDegrees in 0.0..85.0) {
            "pitchDegrees must be within 0..85"
        }
        require(density.isFinite() && density > 0.0) {
            "density must be positive and finite"
        }
    }
}

data class MapViewportPolicy(
    val regularPanelFraction: Double = 0.44,
    val compactPanelFraction: Double = 0.62,
    val compactHeightDp: Double = 550.0,
    val maxFitZoom: Double = 22.0,
) {
    init {
        require(regularPanelFraction in 0.0..0.85) {
            "regularPanelFraction must be within 0..0.85"
        }
        require(compactPanelFraction in 0.0..0.85) {
            "compactPanelFraction must be within 0..0.85"
        }
        require(compactHeightDp.isFinite() && compactHeightDp > 0.0) {
            "compactHeightDp must be positive and finite"
        }
        require(maxFitZoom.isFinite() && maxFitZoom > 0.0) {
            "maxFitZoom must be positive and finite"
        }
    }
}

fun panelHeightFraction(
    viewportHeightDp: Double,
    policy: MapViewportPolicy = MapViewportPolicy(),
): Double {
    require(viewportHeightDp.isFinite() && viewportHeightDp >= 0.0) {
        "viewportHeightDp must be finite and non-negative"
    }
    return if (viewportHeightDp < policy.compactHeightDp) {
        policy.compactPanelFraction
    } else {
        policy.regularPanelFraction
    }
}

/**
 * Reserves the safe top area and the sheet-covered bottom region while keeping
 * the map content area at least one pixel wide and high.
 */
fun mapViewportPadding(
    viewport: MapViewportSize,
    safeTopPx: Int,
    horizontalPaddingPx: Int,
    panelHeightFraction: Double,
): ViewportPadding {
    val width = viewport.widthPx.coerceAtLeast(1.0)
    val height = viewport.heightPx.coerceAtLeast(1.0)
    val horizontal = horizontalPaddingPx
        .coerceAtLeast(0)
        .coerceAtMost((width / 3.0).toInt())
    val top = safeTopPx
        .coerceAtLeast(0)
        .coerceAtMost((height - 1.0).toInt().coerceAtLeast(0))
    val requestedBottom = (
        height * panelHeightFraction.coerceIn(0.0, 0.85)
        ).roundToInt()
    val bottom = requestedBottom.coerceIn(
        0,
        (height - top - 1.0).toInt().coerceAtLeast(0),
    )
    return ViewportPadding(
        left = horizontal.toDouble(),
        top = top.toDouble(),
        right = horizontal.toDouble(),
        bottom = bottom.toDouble(),
    )
}

/**
 * Fits geographic bounds into the unobscured region defined by [padding].
 * The camera center, not marker coordinates, absorbs the vertical offset, so
 * the returned frame can be applied directly without also setting camera
 * padding. Use [projectCoordinateToViewport] with [ViewportPadding.None] to
 * inspect the fitted result; padded projection is for interactive cameras
 * whose center remains on the original anchor.
 */
fun fitBoundsToViewport(
    bounds: GeoBounds,
    viewport: MapViewportSize,
    padding: ViewportPadding,
    density: Double,
    maxZoom: Double = 22.0,
): MapCameraFrame {
    require(density.isFinite() && density > 0.0) {
        "density must be positive and finite"
    }
    require(maxZoom.isFinite() && maxZoom > 0.0) {
        "maxZoom must be positive and finite"
    }
    val contentWidth = (
        viewport.widthPx - padding.left - padding.right
        ).coerceAtLeast(1.0)
    val contentHeight = (
        viewport.heightPx - padding.top - padding.bottom
        ).coerceAtLeast(1.0)
    val westX = mercatorX(bounds.west)
    val eastX = mercatorX(bounds.east)
    val southY = mercatorY(bounds.south)
    val northY = mercatorY(bounds.north)
    val xSpan = (eastX - westX).coerceAtLeast(1e-12)
    // Web Mercator Y increases southward, so southY is the larger value.
    val ySpan = (southY - northY).coerceAtLeast(1e-12)
    val scale = MAP_TILE_SIZE * max(density, 0.01)
    val zoomX = log2(contentWidth / (scale * xSpan))
    val zoomY = log2(contentHeight / (scale * ySpan))
    val zoom = minOf(zoomX, zoomY).coerceAtMost(maxZoom)
    val worldSize = scale * 2.0.pow(zoom)
    val visibleCenterY =
        (padding.top + (viewport.heightPx - padding.bottom)) / 2.0
    val centerY = (southY + northY) / 2.0 +
        (viewport.heightPx / 2.0 - visibleCenterY) / worldSize
    return MapCameraFrame(
        center = GeoCoordinate(
            latitude = inverseMercatorY(centerY),
            longitude = bounds.centerLongitude,
        ),
        zoom = zoom,
    )
}

fun MapCameraFrame.projection(
    viewport: MapViewportSize,
    bearingDegrees: Double = 0.0,
    pitchDegrees: Double = 0.0,
    density: Double = 1.0,
    padding: ViewportPadding = ViewportPadding.None,
): MapCameraProjection = MapCameraProjection(
    center = center,
    zoom = zoom,
    viewport = viewport,
    bearingDegrees = bearingDegrees,
    pitchDegrees = pitchDegrees,
    density = density,
    padding = padding,
)

/**
 * Projects a coordinate to screen pixels using Web Mercator plus bearing,
 * pitched perspective, display density, and camera padding. Returns null when
 * a point falls behind the pitched horizon.
 */
fun projectCoordinateToViewport(
    coordinate: GeoCoordinate,
    camera: MapCameraProjection,
): ScreenPoint? {
    val worldSize = MAP_TILE_SIZE * camera.density * 2.0.pow(camera.zoom)
    var deltaX = mercatorX(coordinate.longitude) -
        mercatorX(camera.center.longitude)
    if (deltaX > 0.5) deltaX -= 1.0
    if (deltaX < -0.5) deltaX += 1.0
    val deltaY = mercatorY(coordinate.latitude) -
        mercatorY(camera.center.latitude)
    val dx = deltaX * worldSize
    val dy = deltaY * worldSize

    val bearing = camera.bearingDegrees * PI / 180.0
    val cosBearing = cos(bearing)
    val sinBearing = sin(bearing)
    val rotatedX = dx * cosBearing + dy * sinBearing
    val rotatedY = -dx * sinBearing + dy * cosBearing

    val centerX = (
        camera.padding.left +
            (camera.viewport.widthPx - camera.padding.right)
        ) / 2.0
    val centerY = (
        camera.padding.top +
            (camera.viewport.heightPx - camera.padding.bottom)
        ) / 2.0

    val pitch = camera.pitchDegrees * PI / 180.0
    val focal = 0.5 * camera.viewport.heightPx /
        tan(CAMERA_FOV_RADIANS / 2.0)
    val depth = focal - rotatedY * sin(pitch)
    if (depth <= 1.0) return null

    val scale = focal / depth
    return ScreenPoint(
        x = centerX + rotatedX * scale,
        y = centerY + rotatedY * cos(pitch) * scale,
    )
}

/**
 * Eases viewport padding from the pre-selection frame to the sheet-aware
 * target frame using the same smoothstep as the camera settle.
 */
fun focusViewportPadding(
    elapsedSeconds: Double,
    start: ViewportPadding,
    target: ViewportPadding,
    settleSeconds: Double = 0.8,
): ViewportPadding {
    val progress = focusCameraSettleProgress(
        elapsedSeconds = elapsedSeconds,
        settleSeconds = settleSeconds,
    )
    return ViewportPadding(
        left = interpolate(start.left, target.left, progress),
        top = interpolate(start.top, target.top, progress),
        right = interpolate(start.right, target.right, progress),
        bottom = interpolate(start.bottom, target.bottom, progress),
    )
}

private const val MAP_TILE_SIZE = 512.0
private const val CAMERA_FOV_RADIANS = 0.6435011087932844
private const val MAX_MERCATOR_LATITUDE = 85.05112878

private fun mercatorX(longitude: Double): Double = (longitude + 180.0) / 360.0

private fun mercatorY(latitude: Double): Double {
    val radians = latitude.coerceIn(
        -MAX_MERCATOR_LATITUDE,
        MAX_MERCATOR_LATITUDE,
    ) * PI / 180.0
    return 0.5 - ln(tan(PI / 4.0 + radians / 2.0)) / (2.0 * PI)
}

private fun inverseMercatorY(normalizedY: Double): Double {
    val mercator = (0.5 - normalizedY) * 2.0 * PI
    return atan(sinh(mercator)) * 180.0 / PI
}

private fun interpolate(start: Double, end: Double, progress: Double): Double =
    start + (end - start) * progress
