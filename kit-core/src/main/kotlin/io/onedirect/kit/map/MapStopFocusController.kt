package io.onedirect.kit.map

import io.onedirect.kit.geo.GeoCoordinate
import kotlin.math.exp
import kotlin.math.cos

data class MapCameraState(
    val center: GeoCoordinate,
    val zoom: Double,
    val bearing: Double = 0.0,
    val pitch: Double = 0.0,
) {
    init {
        require(zoom.isFinite()) { "zoom must be finite" }
        require(bearing.isFinite()) { "bearing must be finite" }
        require(pitch.isFinite() && pitch in 0.0..85.0) {
            "pitch must be finite and within 0..85 degrees"
        }
    }
}

data class BuildingFocusColor(
    val red: Int,
    val green: Int,
    val blue: Int,
    val alpha: Double,
) {
    init {
        require(red in 0..255 && green in 0..255 && blue in 0..255) {
            "RGB channels must be within 0..255"
        }
        require(alpha in 0.0..1.0) { "alpha must be within 0..1" }
    }
}

/**
 * Visual parameters for 3D stop focus. The alpha values intentionally remain
 * between 40% and 50% for focused buildings and unselected markers.
 */
data class MapFocusConfig(
    val focusMarkerScale: Float = 1.5f,
    val bounceStartScale: Float = 0.88f,
    val secondaryMarkerOpacity: Double = 0.40,
    val buildingFocusOpacity: Double = 0.45,
    val settleSeconds: Double = 0.8,
    val orbitSeconds: Double = 32.0,
    val targetZoom: Double = 18.0,
    val targetPitchDegrees: Double = 55.0,
    val cameraLatitudeOffset: Double = 0.00035,
    val orbitEnabled: Boolean = false,
    val bounceDurationSeconds: Double = 1.2,
    val lightBuildingColor: BuildingFocusColor = BuildingFocusColor(
        red = 0xD2,
        green = 0xD7,
        blue = 0xDC,
        alpha = buildingFocusOpacity,
    ),
    val darkBuildingColor: BuildingFocusColor = BuildingFocusColor(
        red = 0x4B,
        green = 0x55,
        blue = 0x62,
        alpha = buildingFocusOpacity,
    ),
) {
    init {
        require(focusMarkerScale > 0f && focusMarkerScale.isFinite()) {
            "focusMarkerScale must be positive and finite"
        }
        require(bounceStartScale > 0f && bounceStartScale.isFinite()) {
            "bounceStartScale must be positive and finite"
        }
        require(secondaryMarkerOpacity in 0.0..1.0) {
            "secondaryMarkerOpacity must be within 0..1"
        }
        require(buildingFocusOpacity in 0.40..0.50) {
            "buildingFocusOpacity must stay within the 40%-50% focus range"
        }
        require(settleSeconds > 0.0 && settleSeconds.isFinite()) {
            "settleSeconds must be positive and finite"
        }
        require(orbitSeconds > 0.0 && orbitSeconds.isFinite()) {
            "orbitSeconds must be positive and finite"
        }
        require(targetZoom.isFinite()) { "targetZoom must be finite" }
        require(targetPitchDegrees in 0.0..85.0) {
            "targetPitchDegrees must be within 0..85 degrees"
        }
        require(cameraLatitudeOffset.isFinite()) { "cameraLatitudeOffset must be finite" }
        require(bounceDurationSeconds > 0.0 && bounceDurationSeconds.isFinite()) {
            "bounceDurationSeconds must be positive and finite"
        }
        require(lightBuildingColor.alpha in 0.40..0.50) {
            "lightBuildingColor alpha must stay within 40%-50%"
        }
        require(darkBuildingColor.alpha in 0.40..0.50) {
            "darkBuildingColor alpha must stay within 40%-50%"
        }
    }
}

enum class MarkerBouncePhase {
    STATIONARY,
    LAUNCHING,
    BOUNCING,
    SETTLED,
}

data class MapFocusFrame(
    val generation: Long,
    val active: Boolean,
    val stationAnchor: GeoCoordinate,
    val camera: MapCameraState,
    val markerScale: Float,
    val markerBouncePhase: MarkerBouncePhase,
    val secondaryMarkerOpacity: Double,
    val buildingOpacity: Double,
    val buildingColor: BuildingFocusColor,
)

private data class FocusSession(
    val generation: Long,
    val station: GeoCoordinate,
    val startCamera: MapCameraState,
    val startedAtMillis: Long,
)

/**
 * Map-engine-independent controller for a selected stop.
 *
 * The stop's geographic coordinate is a dead-locked marker anchor: it never
 * changes between frames. The camera center alone receives a small latitude
 * offset so the selected marker stays clear of a pitched, focused 3D view.
 */
class MapStopFocusController(
    private val config: MapFocusConfig = MapFocusConfig(),
) {
    private var nextGeneration: Long = 0L
    private var session: FocusSession? = null

    val generation: Long get() = nextGeneration
    val selectedStation: GeoCoordinate? get() = session?.station
    val hasSelection: Boolean get() = session != null

    fun selectStation(
        station: GeoCoordinate,
        currentCamera: MapCameraState,
        nowMillis: Long,
    ): Long {
        require(nowMillis >= 0L) { "nowMillis must not be negative" }
        nextGeneration += 1L
        session = FocusSession(
            generation = nextGeneration,
            station = station,
            startCamera = currentCamera,
            startedAtMillis = nowMillis,
        )
        return nextGeneration
    }

    fun frameAt(
        nowMillis: Long,
        expectedGeneration: Long? = null,
        darkTheme: Boolean = false,
    ): MapFocusFrame? {
        require(nowMillis >= 0L) { "nowMillis must not be negative" }
        val activeSession = session ?: return null
        if (
            expectedGeneration != null &&
            expectedGeneration != activeSession.generation
        ) {
            return null
        }
        val elapsedSeconds =
            (nowMillis - activeSession.startedAtMillis).coerceAtLeast(0L) / 1_000.0
        val anchor = stationAnchor(activeSession.station, config)
        val camera = focusCameraFrame(
            elapsedSeconds = elapsedSeconds,
            startCamera = activeSession.startCamera,
            targetCenter = anchor.cameraCenter,
            config = config,
        )
        val bounce = markerBounce(
            elapsedSeconds = elapsedSeconds,
            config = config,
        )
        return MapFocusFrame(
            generation = activeSession.generation,
            active = true,
            stationAnchor = anchor.markerCoordinate,
            camera = camera,
            markerScale = bounce.scale,
            markerBouncePhase = bounce.phase,
            secondaryMarkerOpacity = config.secondaryMarkerOpacity,
            buildingOpacity = config.buildingFocusOpacity,
            buildingColor = buildingColor(darkTheme = darkTheme, config = config),
        )
    }

    /**
     * Any pan, zoom, rotate, or shove cancels in-flight focus work and clears
     * the now-stale selection. The incremented generation invalidates any
     * queued frame computed for the previous session.
     */
    fun onUserGesture(): MapFocusFrame? {
        nextGeneration += 1L
        session = null
        return null
    }

    fun clearSelection(): MapFocusFrame? = onUserGesture()
}

data class SelectedStationAnchorResult(
    val markerCoordinate: GeoCoordinate,
    val cameraCenter: GeoCoordinate,
)

fun stationAnchor(
    station: GeoCoordinate,
    config: MapFocusConfig = MapFocusConfig(),
): SelectedStationAnchorResult = SelectedStationAnchorResult(
    markerCoordinate = station,
    cameraCenter = station.copy(
        latitude = station.latitude - config.cameraLatitudeOffset,
    ),
)

fun focusMarkerOpacity(
    isFocused: Boolean,
    hasSelection: Boolean,
    config: MapFocusConfig = MapFocusConfig(),
): Double = when {
    !hasSelection || isFocused -> 1.0
    else -> config.secondaryMarkerOpacity
}

fun markerScaleForSelection(
    selected: Boolean,
    config: MapFocusConfig = MapFocusConfig(),
): Float = if (selected) config.focusMarkerScale else 1.0f

fun buildingColor(
    darkTheme: Boolean,
    config: MapFocusConfig = MapFocusConfig(),
): BuildingFocusColor =
    if (darkTheme) config.darkBuildingColor else config.lightBuildingColor

fun buildingOpacityForFocus(
    hasSelection: Boolean,
    config: MapFocusConfig = MapFocusConfig(),
): Double = if (hasSelection) config.buildingFocusOpacity else 1.0

fun focusOrbitBearing(
    elapsedSeconds: Double,
    orbitSeconds: Double = 32.0,
    settleSeconds: Double = 0.8,
    initialBearing: Double = 0.0,
): Double = initialBearing +
    ((elapsedSeconds - settleSeconds).coerceAtLeast(0.0) / orbitSeconds) * 360.0

fun focusCameraSettleProgress(
    elapsedSeconds: Double,
    settleSeconds: Double = 0.8,
): Double {
    if (settleSeconds <= 0.0) return 1.0
    val progress = (elapsedSeconds / settleSeconds).coerceIn(0.0, 1.0)
    return progress * progress * (3.0 - 2.0 * progress)
}

fun focusCameraFrame(
    elapsedSeconds: Double,
    startCamera: MapCameraState,
    targetCenter: GeoCoordinate,
    config: MapFocusConfig = MapFocusConfig(),
): MapCameraState {
    val progress = focusCameraSettleProgress(
        elapsedSeconds = elapsedSeconds,
        settleSeconds = config.settleSeconds,
    )
    val bearing = if (config.orbitEnabled) {
        focusOrbitBearing(
            elapsedSeconds = elapsedSeconds,
            orbitSeconds = config.orbitSeconds,
            settleSeconds = config.settleSeconds,
            initialBearing = startCamera.bearing,
        )
    } else {
        startCamera.bearing
    }
    return MapCameraState(
        center = GeoCoordinate(
            latitude = interpolate(
                startCamera.center.latitude,
                targetCenter.latitude,
                progress,
            ),
            longitude = interpolate(
                startCamera.center.longitude,
                targetCenter.longitude,
                progress,
            ),
        ),
        zoom = interpolate(startCamera.zoom, config.targetZoom, progress),
        bearing = bearing,
        pitch = interpolate(startCamera.pitch, config.targetPitchDegrees, progress),
    )
}

data class MarkerBounceSample(
    val scale: Float,
    val phase: MarkerBouncePhase,
)

fun markerBounce(
    elapsedSeconds: Double,
    config: MapFocusConfig = MapFocusConfig(),
): MarkerBounceSample {
    val t = elapsedSeconds.coerceAtLeast(0.0)
    if (t >= config.bounceDurationSeconds) {
        return MarkerBounceSample(
            scale = config.focusMarkerScale,
            phase = MarkerBouncePhase.SETTLED,
        )
    }
    val target = config.focusMarkerScale
    val delta = config.bounceStartScale - target
    val scale = target + delta * exp(-6.0 * t) * cos(12.0 * t)
    val phase = if (t < config.bounceDurationSeconds * 0.15) {
        MarkerBouncePhase.LAUNCHING
    } else {
        MarkerBouncePhase.BOUNCING
    }
    return MarkerBounceSample(scale = scale.toFloat(), phase = phase)
}

private fun interpolate(start: Double, end: Double, progress: Double): Double =
    start + (end - start) * progress
