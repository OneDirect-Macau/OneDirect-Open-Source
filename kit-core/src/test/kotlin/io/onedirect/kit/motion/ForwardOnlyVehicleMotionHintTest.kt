package io.onedirect.kit.motion

import io.onedirect.kit.geo.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ForwardOnlyVehicleMotionHintTest {
    private val corridor = RoutePolyline.from(
        listOf(
            GeoCoordinate(12.2000, 20.5400),
            GeoCoordinate(12.2000, 20.5490),
            GeoCoordinate(12.2002, 20.5490),
            GeoCoordinate(12.2002, 20.5400),
        ),
    )!!
    private val betweenArms = GeoCoordinate(12.2001, 20.5445)

    @Test
    fun `matching progress hint keeps an overlapping return arm distinct at start`() {
        val engine = ForwardOnlyVehicleMotionEngine()
        engine.setCheckpoints(
            checkpoints = listOf(
                VehicleCheckpoint(
                    vehicleId = "V1",
                    coordinate = betweenArms,
                    reportedProgressHintMeters = corridor.totalLengthMeters * 0.75,
                ),
            ),
            polyline = corridor,
            nowMillis = 1_000L,
        )

        val state = engine.tick(1_000L).single()

        assertTrue(
            state.routeProgressMeters!! > corridor.totalLengthMeters * 0.5,
        )
        assertEquals(270f, state.headingDegrees, 2f)
    }

    @Test
    fun `gain of a trusted hint on return arm moves the vehicle forward`() {
        val engine = ForwardOnlyVehicleMotionEngine()
        val outbound = corridor.project(GeoCoordinate(12.2000, 20.5445))!!
        engine.setCheckpoints(
            checkpoints = listOf(
                VehicleCheckpoint(
                    vehicleId = "V1",
                    coordinate = outbound.coordinate,
                    routeProgressMeters = outbound.alongRouteMeters,
                ),
            ),
            polyline = corridor,
            nowMillis = 1_000L,
        )
        engine.tick(1_000L)

        engine.setCheckpoints(
            checkpoints = listOf(
                VehicleCheckpoint(
                    vehicleId = "V1",
                    coordinate = betweenArms,
                    reportedProgressHintMeters = corridor.totalLengthMeters * 0.55,
                ),
            ),
            polyline = corridor,
            nowMillis = 2_000L,
        )
        var state = engine.tick(2_000L).single()
        repeat(300) { step ->
            state = engine.tick(2_000L + (step + 1) * 100L).single()
        }

        assertTrue(
            state.routeProgressMeters!! > corridor.totalLengthMeters * 0.5,
        )
        assertEquals(270f, state.headingDegrees, 3f)
    }

    @Test
    fun `negative progress hint is rejected at the data boundary`() {
        assertThrows(IllegalArgumentException::class.java) {
            VehicleCheckpoint(
                vehicleId = "V1",
                coordinate = betweenArms,
                reportedProgressHintMeters = -1.0,
            )
        }
    }
}
