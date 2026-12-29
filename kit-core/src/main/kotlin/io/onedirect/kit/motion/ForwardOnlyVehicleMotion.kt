package io.onedirect.kit.motion

import io.onedirect.kit.geo.GeoCoordinate
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/** Tunable constants for continuous, forward-only route motion. */
data class ForwardOnlyMotionConfig(
    val positionSmoothingTauMillis: Double = 650.0,
    val headingSmoothingTauMillis: Double = 250.0,
    val maxFrameDeltaMillis: Long = 250L,
    val defaultSpeedMetersPerSecond: Double = 4.0,
    val maxVehicleSpeedMetersPerSecond: Double = 80.0 / 3.6,
    val maxDisplaySpeedMetersPerSecond: Double = 80.0 / 3.6,
    val maxHeadingTurnRateDegreesPerSecond: Double = 240.0,
    val headingLookaheadMeters: Double = 6.0,
    val continuityBackwardToleranceMeters: Double = 35.0,
    val continuityMinForwardMeters: Double = 80.0,
    val continuityForwardPaddingMeters: Double = 30.0,
    val reportedProgressHintWindowMeters: Double = 350.0,
    val maxExtrapolationMillis: Long = 60_000L,
) {
    init {
        require(positionSmoothingTauMillis.isFinite() && positionSmoothingTauMillis > 0.0) {
            "positionSmoothingTauMillis must be positive and finite"
        }
        require(headingSmoothingTauMillis.isFinite() && headingSmoothingTauMillis > 0.0) {
            "headingSmoothingTauMillis must be positive and finite"
        }
        require(maxFrameDeltaMillis > 0L) { "maxFrameDeltaMillis must be positive" }
        require(defaultSpeedMetersPerSecond.isFinite() && defaultSpeedMetersPerSecond >= 0.0) {
            "defaultSpeedMetersPerSecond must be finite and non-negative"
        }
        require(maxVehicleSpeedMetersPerSecond.isFinite() && maxVehicleSpeedMetersPerSecond > 0.0) {
            "maxVehicleSpeedMetersPerSecond must be positive and finite"
        }
        require(maxDisplaySpeedMetersPerSecond.isFinite() && maxDisplaySpeedMetersPerSecond > 0.0) {
            "maxDisplaySpeedMetersPerSecond must be positive and finite"
        }
        require(
            maxHeadingTurnRateDegreesPerSecond.isFinite() &&
                maxHeadingTurnRateDegreesPerSecond > 0.0,
        ) {
            "maxHeadingTurnRateDegreesPerSecond must be positive and finite"
        }
        require(headingLookaheadMeters.isFinite() && headingLookaheadMeters >= 0.0) {
            "headingLookaheadMeters must be finite and non-negative"
        }
        require(
            continuityBackwardToleranceMeters.isFinite() &&
                continuityBackwardToleranceMeters >= 0.0,
        ) {
            "continuityBackwardToleranceMeters must be finite and non-negative"
        }
        require(continuityMinForwardMeters.isFinite() && continuityMinForwardMeters >= 0.0) {
            "continuityMinForwardMeters must be finite and non-negative"
        }
        require(
            continuityForwardPaddingMeters.isFinite() &&
                continuityForwardPaddingMeters >= 0.0,
        ) {
            "continuityForwardPaddingMeters must be finite and non-negative"
        }
        require(
            reportedProgressHintWindowMeters.isFinite() &&
                reportedProgressHintWindowMeters >= 0.0,
        ) {
            "reportedProgressHintWindowMeters must be finite and non-negative"
        }
        require(maxExtrapolationMillis >= 0L) { "maxExtrapolationMillis must not be negative" }
    }
}

/**
 * One upstream vehicle observation. Missing speed is different from an
 * explicit zero: [hasReportedSpeed] lets callers distinguish a stop from an
 * omitted field that the engine should estimate.
 */
data class VehicleCheckpoint(
    val vehicleId: String,
    val coordinate: GeoCoordinate,
    val headingDegrees: Float = 0f,
    val reportedBearingDegrees: Double? = null,
    val routeProgressMeters: Double? = null,
    /**
     * Upstream progress hint mapped onto the route polyline. It disambiguates
     * loops and closely overlapping outbound/return arms.
     */
    val reportedProgressHintMeters: Double? = null,
    val speedMetersPerSecond: Double = 0.0,
    val hasReportedSpeed: Boolean = false,
) {
    init {
        require(vehicleId.isNotBlank()) { "vehicleId must not be blank" }
        require(headingDegrees.isFinite()) { "headingDegrees must be finite" }
        require(
            reportedBearingDegrees == null || reportedBearingDegrees.isFinite(),
        ) {
            "reportedBearingDegrees must be finite when supplied"
        }
        require(routeProgressMeters == null || routeProgressMeters.isFinite()) {
            "routeProgressMeters must be finite when supplied"
        }
        require(
            reportedProgressHintMeters == null ||
                reportedProgressHintMeters.isFinite(),
        ) {
            "reportedProgressHintMeters must be finite when supplied"
        }
        require(
            reportedProgressHintMeters == null ||
                reportedProgressHintMeters >= 0.0,
        ) {
            "reportedProgressHintMeters must not be negative"
        }
        require(speedMetersPerSecond.isFinite() && speedMetersPerSecond >= 0.0) {
            "speedMetersPerSecond must be finite and non-negative"
        }
    }
}

/** Render-ready state for one vehicle after smoothing and route projection. */
data class VehicleMotionState(
    val vehicleId: String,
    val coordinate: GeoCoordinate,
    val headingDegrees: Float,
    val routeProgressMeters: Double?,
    val speedMetersPerSecond: Double,
    val reportedBearingDegrees: Double? = null,
    val reportedCoordinate: GeoCoordinate? = null,
)

/**
 * Stateful per-vehicle motion model operating only on route arc length.
 *
 * Invariants:
 * - displayed progress is monotonic and never moves backwards;
 * - rendered coordinates come from the displayed route point, so GPS jitter
 *   cannot slide a vehicle sideways off the route;
 * - continuity-aware projection keeps nearby outbound/return arms distinct;
 * - empty snapshots retain the last estimate instead of blinking vehicles off;
 * - route tangent drives heading, including smooth 180-degree turns.
 */
class ForwardOnlyVehicleMotionEngine(
    private val config: ForwardOnlyMotionConfig = ForwardOnlyMotionConfig(),
) {
    private data class Track(
        val vehicleId: String,
        var hasRouteProgress: Boolean,
        var displayedProgressMeters: Double,
        var anchorProgressMeters: Double,
        var anchorAtMillis: Long,
        var speedMetersPerSecond: Double,
        var displayedHeadingDegrees: Float,
        var targetHeadingDegrees: Float,
        var reportedBearingDegrees: Double?,
        var fallbackCoordinate: GeoCoordinate,
        var lastTickAtMillis: Long,
        var lastObservedProgressMeters: Double,
        var lastObservedAtMillis: Long,
        var checkpointCount: Int,
        var lastReportedProgressHintMeters: Double?,
        var lastReportedProgressAtMillis: Long?,
    )

    private val tracks = LinkedHashMap<String, Track>()
    private var polyline: RoutePolyline? = null

    fun setCheckpoints(
        checkpoints: List<VehicleCheckpoint>,
        polyline: RoutePolyline?,
        nowMillis: Long,
    ) {
        require(nowMillis >= 0L) { "nowMillis must not be negative" }
        updatePolyline(polyline, nowMillis)
        if (checkpoints.isEmpty()) return

        checkpoints.forEach { checkpoint ->
            val existing = tracks[checkpoint.vehicleId]
            if (existing == null) {
                tracks[checkpoint.vehicleId] = createTrack(
                    checkpoint = checkpoint,
                    line = this.polyline,
                    nowMillis = nowMillis,
                )
            } else {
                updateTrack(
                    track = existing,
                    checkpoint = checkpoint,
                    line = this.polyline,
                    nowMillis = nowMillis,
                )
            }
        }
    }

    /** Advances all tracks and returns deterministic render-ready snapshots. */
    fun tick(nowMillis: Long): List<VehicleMotionState> {
        require(nowMillis >= 0L) { "nowMillis must not be negative" }
        val result = mutableListOf<VehicleMotionState>()
        val line = polyline
        tracks.values.forEach { track ->
            val dtMillis = (nowMillis - track.lastTickAtMillis)
                .coerceIn(0L, config.maxFrameDeltaMillis)
                .toDouble()
            track.lastTickAtMillis = nowMillis

            var coordinate = track.fallbackCoordinate
            if (track.hasRouteProgress && line != null) {
                val predicted = predictedProgress(track, line, nowMillis)
                if (dtMillis > 0.0 && predicted > track.displayedProgressMeters) {
                    val alpha = 1.0 -
                        exp(-dtMillis / config.positionSmoothingTauMillis)
                    val easedStep =
                        (predicted - track.displayedProgressMeters) * alpha
                    val maximumStep =
                        config.maxDisplaySpeedMetersPerSecond * dtMillis / 1_000.0
                    val forwardStep = min(easedStep, maximumStep).coerceAtLeast(0.0)
                    track.displayedProgressMeters = (
                        track.displayedProgressMeters + forwardStep
                        ).coerceIn(track.displayedProgressMeters, predicted)
                }
                track.displayedProgressMeters = track.displayedProgressMeters
                    .coerceIn(0.0, line.totalLengthMeters)
                coordinate = line.coordinateAt(track.displayedProgressMeters)

                track.targetHeadingDegrees = line.forwardTangentBearingAt(
                    alongRouteMeters = track.displayedProgressMeters,
                    lookaheadMeters = config.headingLookaheadMeters,
                )
                if (dtMillis > 0.0) {
                    smoothHeading(track, dtMillis)
                }
            } else {
                track.displayedHeadingDegrees = track.targetHeadingDegrees
            }

            result += VehicleMotionState(
                vehicleId = track.vehicleId,
                coordinate = coordinate,
                headingDegrees = track.displayedHeadingDegrees,
                routeProgressMeters = if (track.hasRouteProgress) {
                    track.displayedProgressMeters
                } else {
                    null
                },
                speedMetersPerSecond = track.speedMetersPerSecond,
                reportedBearingDegrees = track.reportedBearingDegrees,
                reportedCoordinate = track.fallbackCoordinate,
            )
        }
        return result.sortedBy(VehicleMotionState::vehicleId)
    }

    /** True while any vehicle still needs sub-second motion or heading updates. */
    fun needsAnimation(nowMillis: Long): Boolean {
        require(nowMillis >= 0L) { "nowMillis must not be negative" }
        val line = polyline ?: return false
        return tracks.values.any { track ->
            if (!track.hasRouteProgress) return@any false
            val predicted = predictedProgress(track, line, nowMillis)
            val predictedAhead = predictedProgress(track, line, nowMillis + 100L)
            val targetHeading = line.forwardTangentBearingAt(
                alongRouteMeters = track.displayedProgressMeters,
                lookaheadMeters = config.headingLookaheadMeters,
            )
            val headingDelta = abs(
                shortestHeadingDelta(
                    track.displayedHeadingDegrees,
                    targetHeading,
                ),
            )
            abs(predictedAhead - predicted) > 0.01 ||
                abs(predicted - track.displayedProgressMeters) > 0.02 ||
                headingDelta > 0.5f
        }
    }

    fun isEmpty(): Boolean = tracks.isEmpty()

    /** Explicitly forgets vehicles and route state when the caller changes view. */
    fun clear() {
        tracks.clear()
        polyline = null
    }

    private fun createTrack(
        checkpoint: VehicleCheckpoint,
        line: RoutePolyline?,
        nowMillis: Long,
    ): Track {
        val reportedHint = checkpoint.reportedProgressHintMeters
            ?.takeIf { it.isFinite() && it >= 0.0 }
            ?.coerceIn(0.0, line?.totalLengthMeters ?: Double.MAX_VALUE)
        val progress = if (line != null) {
            reportedHint?.let { hint ->
                line.projectNear(
                    coordinate = checkpoint.coordinate,
                    hintAlongRouteMeters = hint,
                    maxBackwardMeters = config.reportedProgressHintWindowMeters,
                    maxForwardMeters = config.reportedProgressHintWindowMeters,
                )?.alongRouteMeters
            }
                ?: checkpoint.routeProgressMeters
                ?.takeIf(Double::isFinite)
                ?.coerceIn(0.0, line.totalLengthMeters)
                ?: line.project(checkpoint.coordinate)?.alongRouteMeters
        } else {
            null
        }
        val initialHeading = if (line != null && progress != null) {
            line.tangentBearingAt(progress)
        } else {
            checkpoint.reportedBearingDegrees?.let(::normalizedHeadingDegrees)
                ?: normalizedHeadingDegrees(checkpoint.headingDegrees.toDouble())
        }
        return Track(
            vehicleId = checkpoint.vehicleId,
            hasRouteProgress = progress != null,
            displayedProgressMeters = progress ?: 0.0,
            anchorProgressMeters = progress ?: 0.0,
            anchorAtMillis = nowMillis,
            speedMetersPerSecond = resolvedCheckpointSpeed(checkpoint, null),
            displayedHeadingDegrees = initialHeading,
            targetHeadingDegrees = initialHeading,
            reportedBearingDegrees = checkpoint.reportedBearingDegrees,
            fallbackCoordinate = checkpoint.coordinate,
            lastTickAtMillis = nowMillis,
            lastObservedProgressMeters = progress ?: 0.0,
            lastObservedAtMillis = nowMillis,
            checkpointCount = 1,
            lastReportedProgressHintMeters = reportedHint,
            lastReportedProgressAtMillis = reportedHint?.let { nowMillis },
        )
    }

    private fun updateTrack(
        track: Track,
        checkpoint: VehicleCheckpoint,
        line: RoutePolyline?,
        nowMillis: Long,
    ) {
        track.reportedBearingDegrees = checkpoint.reportedBearingDegrees
        // The next render happens immediately after this checkpoint. Do not
        // fold time since the previous animation frame into that frame.
        track.lastTickAtMillis = nowMillis
        track.fallbackCoordinate = checkpoint.coordinate

        if (line == null) {
            if (!track.hasRouteProgress) {
                val heading = checkpoint.reportedBearingDegrees
                    ?.let(::normalizedHeadingDegrees)
                    ?: normalizedHeadingDegrees(checkpoint.headingDegrees.toDouble())
                track.displayedHeadingDegrees = heading
                track.targetHeadingDegrees = heading
            }
            return
        }

        val reportedHint = checkpoint.reportedProgressHintMeters
            ?.takeIf { it.isFinite() && it >= 0.0 }
            ?.coerceIn(0.0, line.totalLengthMeters)
        val previousHint = track.lastReportedProgressHintMeters
        val previousHintAt = track.lastReportedProgressAtMillis
        val hintElapsedSeconds = if (previousHintAt != null) {
            (nowMillis - previousHintAt).coerceAtLeast(0L) / 1_000.0
        } else {
            0.0
        }
        val hintDelta = if (reportedHint != null && previousHint != null) {
            reportedHint - previousHint
        } else {
            null
        }
        if (reportedHint != null) {
            track.lastReportedProgressHintMeters = reportedHint
            track.lastReportedProgressAtMillis = nowMillis
        }
        val hintMeasuredSpeed = hintDelta
            ?.takeIf { hintElapsedSeconds >= 1.0 && it >= 0.5 }
            ?.div(hintElapsedSeconds)
            ?.coerceAtMost(config.maxVehicleSpeedMetersPerSecond)
        val hintStationary = hintElapsedSeconds >= 3.0 &&
            hintDelta != null &&
            abs(hintDelta) <= 0.5

        val currentEstimate = if (track.hasRouteProgress) {
            predictedProgress(track, line, nowMillis)
        } else {
            0.0
        }
        val elapsedSeconds = (
            (nowMillis - track.anchorAtMillis).coerceAtLeast(0L) / 1_000.0
            ).coerceAtMost(300.0)
        val forwardWindow = max(
            config.continuityMinForwardMeters,
            config.maxVehicleSpeedMetersPerSecond * elapsedSeconds +
                config.continuityForwardPaddingMeters,
        )
        val trustedHint = reportedHint?.takeIf { hint ->
            !track.hasRouteProgress ||
                hint + config.reportedProgressHintWindowMeters >=
                track.displayedProgressMeters
        }
        val projection = if (trustedHint != null) {
            line.projectNear(
                coordinate = checkpoint.coordinate,
                hintAlongRouteMeters = trustedHint,
                maxBackwardMeters = config.reportedProgressHintWindowMeters,
                maxForwardMeters = config.reportedProgressHintWindowMeters,
            ) ?: if (track.hasRouteProgress) {
                line.projectNear(
                    coordinate = checkpoint.coordinate,
                    hintAlongRouteMeters = currentEstimate,
                    maxBackwardMeters = config.continuityBackwardToleranceMeters,
                    maxForwardMeters = forwardWindow,
                )
            } else {
                null
            }
        } else if (track.hasRouteProgress) {
            line.projectNear(
                coordinate = checkpoint.coordinate,
                hintAlongRouteMeters = currentEstimate,
                maxBackwardMeters = config.continuityBackwardToleranceMeters,
                maxForwardMeters = forwardWindow,
            )
        } else {
            line.project(checkpoint.coordinate)
        }
        val observedProgress = projection?.alongRouteMeters
            ?: if (!track.hasRouteProgress) {
                checkpoint.routeProgressMeters?.takeIf(Double::isFinite)
            } else {
                null
            }
        if (observedProgress == null) {
            if (track.hasRouteProgress) freezeAtDisplayedProgress(track, nowMillis)
            return
        }
        if (
            track.hasRouteProgress &&
            observedProgress + config.continuityBackwardToleranceMeters <
            track.displayedProgressMeters
        ) {
            freezeAtDisplayedProgress(track, nowMillis)
            return
        }
        if (!track.hasRouteProgress) {
            val clamped = observedProgress.coerceIn(0.0, line.totalLengthMeters)
            val tangent = line.tangentBearingAt(clamped)
            track.hasRouteProgress = true
            track.displayedProgressMeters = clamped
            track.anchorProgressMeters = clamped
            track.anchorAtMillis = nowMillis
            track.lastObservedProgressMeters = clamped
            track.lastObservedAtMillis = nowMillis
            track.speedMetersPerSecond = resolvedCheckpointSpeed(checkpoint, null)
            track.displayedHeadingDegrees = tangent
            track.targetHeadingDegrees = tangent
            track.checkpointCount = 1
            return
        }

        val observedDelta =
            observedProgress - track.lastObservedProgressMeters
        val observedSeconds = (
            (nowMillis - track.lastObservedAtMillis).coerceAtLeast(0L) / 1_000.0
            )
        val measuredSpeed =
            if (observedSeconds >= 1.0 && observedDelta >= 0.5) {
                (observedDelta / observedSeconds).coerceAtMost(
                    config.maxVehicleSpeedMetersPerSecond,
                )
            } else {
                null
            }
        track.anchorProgressMeters =
            observedProgress.coerceIn(0.0, line.totalLengthMeters)
        track.anchorAtMillis = nowMillis
        track.speedMetersPerSecond = when {
            checkpoint.hasReportedSpeed ||
                checkpoint.speedMetersPerSecond > 0.0 -> {
                resolvedCheckpointSpeed(checkpoint, measuredSpeed)
            }
            hintStationary -> 0.0
            hintMeasuredSpeed != null -> hintMeasuredSpeed
            measuredSpeed != null -> measuredSpeed
            track.checkpointCount > 0 && observedDelta <= 0.5 -> 0.0
            else -> track.speedMetersPerSecond.coerceIn(
                0.0,
                config.maxVehicleSpeedMetersPerSecond,
            )
        }
        track.lastObservedProgressMeters = track.anchorProgressMeters
        track.lastObservedAtMillis = nowMillis
        track.checkpointCount += 1
        track.targetHeadingDegrees = line.forwardTangentBearingAt(
            alongRouteMeters = track.displayedProgressMeters,
            lookaheadMeters = config.headingLookaheadMeters,
        )
    }

    private fun updatePolyline(
        newPolyline: RoutePolyline?,
        nowMillis: Long,
    ) {
        val oldPolyline = polyline
        if (
            oldPolyline === newPolyline ||
            oldPolyline?.points == newPolyline?.points
        ) {
            polyline = newPolyline
            return
        }
        if (oldPolyline != null && newPolyline != null) {
            tracks.values.forEach { track ->
                if (!track.hasRouteProgress) return@forEach
                val coordinate =
                    oldPolyline.coordinateAt(track.displayedProgressMeters)
                val projection = newPolyline.project(coordinate)
                if (projection == null) {
                    track.hasRouteProgress = false
                } else {
                    track.displayedProgressMeters =
                        projection.alongRouteMeters
                    track.anchorProgressMeters =
                        projection.alongRouteMeters
                    track.anchorAtMillis = nowMillis
                    track.lastObservedProgressMeters =
                        projection.alongRouteMeters
                    track.lastObservedAtMillis = nowMillis
                    track.fallbackCoordinate = coordinate
                }
            }
        }
        polyline = newPolyline
    }

    private fun freezeAtDisplayedProgress(
        track: Track,
        nowMillis: Long,
    ) {
        val held = track.displayedProgressMeters
        track.anchorProgressMeters = held
        track.anchorAtMillis = nowMillis
        track.speedMetersPerSecond = 0.0
        track.lastObservedProgressMeters = held
        track.lastObservedAtMillis = nowMillis
    }

    private fun resolvedCheckpointSpeed(
        checkpoint: VehicleCheckpoint,
        measuredSpeed: Double?,
    ): Double {
        val reported = checkpoint.speedMetersPerSecond
            .takeIf { it.isFinite() && it >= 0.0 }
        return when {
            checkpoint.hasReportedSpeed ||
                (reported != null && reported > 0.0) -> {
                reported?.coerceAtMost(
                    config.maxVehicleSpeedMetersPerSecond,
                ) ?: 0.0
            }
            measuredSpeed != null -> measuredSpeed
            else -> config.defaultSpeedMetersPerSecond.coerceIn(
                0.0,
                config.maxVehicleSpeedMetersPerSecond,
            )
        }
    }

    private fun smoothHeading(track: Track, dtMillis: Double) {
        val delta = shortestHeadingDelta(
            track.displayedHeadingDegrees,
            track.targetHeadingDegrees,
        )
        if (abs(delta) <= 0.01f) {
            track.displayedHeadingDegrees = track.targetHeadingDegrees
            return
        }
        val alpha = 1.0 -
            exp(-dtMillis / config.headingSmoothingTauMillis)
        val easedStep = (delta * alpha).toFloat()
        val maximumStep = (
            config.maxHeadingTurnRateDegreesPerSecond *
                min(dtMillis, 50.0) / 1_000.0
            ).toFloat()
        val applied = easedStep.coerceIn(-maximumStep, maximumStep)
        track.displayedHeadingDegrees = normalizedHeadingDegrees(
            (track.displayedHeadingDegrees + applied).toDouble(),
        )
        if (
            abs(
                shortestHeadingDelta(
                    track.displayedHeadingDegrees,
                    track.targetHeadingDegrees,
                ),
            ) <= 0.05f
        ) {
            track.displayedHeadingDegrees = track.targetHeadingDegrees
        }
    }

    private fun predictedProgress(
        track: Track,
        line: RoutePolyline,
        nowMillis: Long,
    ): Double {
        val elapsedSeconds = (
            (nowMillis - track.anchorAtMillis)
                .coerceIn(0L, config.maxExtrapolationMillis) / 1_000.0
            )
        return (
            track.anchorProgressMeters +
                track.speedMetersPerSecond * elapsedSeconds
            ).coerceIn(track.displayedProgressMeters, line.totalLengthMeters)
    }
}
