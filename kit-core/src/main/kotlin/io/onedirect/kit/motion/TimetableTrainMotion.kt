package io.onedirect.kit.motion

import io.onedirect.kit.geo.GeoCoordinate

data class ScheduledTrainRun(
    val id: String,
    val lineId: String,
    val lineName: String,
    val directionId: String,
    val directionIndex: Int,
    val departureAtEpochMillis: Long,
    val arrivalAtEpochMillis: Long,
) {
    init {
        require(id.isNotBlank()) { "id must not be blank" }
        require(arrivalAtEpochMillis >= departureAtEpochMillis) {
            "arrivalAtEpochMillis must not precede departureAtEpochMillis"
        }
    }
}

data class TimetableTrainState(
    val id: String,
    val lineId: String,
    val lineName: String,
    val directionId: String,
    val directionIndex: Int,
    val departureAtEpochMillis: Long,
    val arrivalAtEpochMillis: Long,
    val coordinate: GeoCoordinate,
    val headingDegrees: Float,
    val progress: Float,
)

/**
 * Converts scheduled terminal runs into deterministic train positions on a
 * caller-supplied polyline. These are timetable estimates, not official live
 * vehicle positions.
 */
fun timetableTrainsAt(
    runs: List<ScheduledTrainRun>,
    polyline: RoutePolyline?,
    nowMillis: Long,
    maxTrains: Int = 16,
): List<TimetableTrainState> {
    if (polyline == null || polyline.totalLengthMeters <= 1.0) return emptyList()
    return runs.asSequence()
        .filter { run ->
            nowMillis >= run.departureAtEpochMillis &&
                nowMillis < run.arrivalAtEpochMillis
        }
        .sortedWith(
            compareBy(ScheduledTrainRun::departureAtEpochMillis)
                .thenBy(ScheduledTrainRun::id),
        )
        .take(maxTrains.coerceAtLeast(1))
        .map { run ->
            val duration = (
                run.arrivalAtEpochMillis - run.departureAtEpochMillis
                ).coerceAtLeast(1L)
            val progress = (
                (nowMillis - run.departureAtEpochMillis).toDouble() / duration
                ).coerceIn(0.0, 1.0)
            val geometryProgress = if (run.directionIndex == 0) {
                progress
            } else {
                1.0 - progress
            }
            val alongMeters = polyline.totalLengthMeters * geometryProgress
            val forwardBearing = polyline.forwardTangentBearingAt(
                alongRouteMeters = alongMeters,
                lookaheadMeters = 24.0,
            )
            val heading = if (run.directionIndex == 0) {
                forwardBearing
            } else {
                normalizedHeadingDegrees(forwardBearing + 180.0)
            }
            TimetableTrainState(
                id = run.id,
                lineId = run.lineId,
                lineName = run.lineName,
                directionId = run.directionId,
                directionIndex = run.directionIndex,
                departureAtEpochMillis = run.departureAtEpochMillis,
                arrivalAtEpochMillis = run.arrivalAtEpochMillis,
                coordinate = polyline.coordinateAt(alongMeters),
                headingDegrees = heading,
                progress = progress.toFloat(),
            )
        }
        .toList()
}
