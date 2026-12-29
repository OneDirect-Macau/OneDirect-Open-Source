package io.onedirect.kit.motion

import io.onedirect.kit.geo.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimetableTrainMotionTest {
    private val polyline = RoutePolyline.from(
        listOf(
            GeoCoordinate(12.0, 20.0),
            GeoCoordinate(12.0, 20.01),
        ),
    )!!
    private val outbound = ScheduledTrainRun(
        id = "RUN_OUT",
        lineId = "L1",
        lineName = "Harbor Line",
        directionId = "out",
        directionIndex = 0,
        departureAtEpochMillis = 1_000L,
        arrivalAtEpochMillis = 11_000L,
    )
    private val inbound = outbound.copy(
        id = "RUN_IN",
        directionId = "in",
        directionIndex = 1,
    )

    @Test
    fun `outbound and inbound trains move in opposite directions`() {
        val trains = timetableTrainsAt(
            runs = listOf(inbound, outbound),
            polyline = polyline,
            nowMillis = 6_000L,
        )

        assertEquals(listOf("RUN_IN", "RUN_OUT"), trains.map { it.id })
        assertTrue(trains.all { it.progress == 0.5f })
        val outboundTrain = trains.single { it.id == "RUN_OUT" }
        val inboundTrain = trains.single { it.id == "RUN_IN" }
        assertEquals(90f, outboundTrain.headingDegrees, 1f)
        assertEquals(270f, inboundTrain.headingDegrees, 1f)
        assertEquals(
            polyline.coordinateAt(polyline.totalLengthMeters / 2.0).longitude,
            outboundTrain.coordinate.longitude,
            1e-7,
        )
    }

    @Test
    fun `runs are only active inside departure and arrival interval`() {
        assertTrue(timetableTrainsAt(listOf(outbound), polyline, 999L).isEmpty())
        assertEquals(1, timetableTrainsAt(listOf(outbound), polyline, 1_000L).size)
        assertTrue(timetableTrainsAt(listOf(outbound), polyline, 11_000L).isEmpty())
    }

    @Test
    fun `train output is sorted capped and absent without geometry`() {
        val later = outbound.copy(
            id = "RUN_LATER",
            departureAtEpochMillis = 2_000L,
            arrivalAtEpochMillis = 12_000L,
        )

        val trains = timetableTrainsAt(
            runs = listOf(later, outbound),
            polyline = polyline,
            nowMillis = 6_000L,
            maxTrains = 1,
        )

        assertEquals(listOf("RUN_OUT"), trains.map { it.id })
        assertTrue(
            timetableTrainsAt(listOf(outbound), null, nowMillis = 6_000L).isEmpty(),
        )
    }
}
