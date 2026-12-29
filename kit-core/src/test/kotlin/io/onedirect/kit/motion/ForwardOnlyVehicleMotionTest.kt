package io.onedirect.kit.motion

import io.onedirect.kit.geo.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ForwardOnlyVehicleMotionTest {
    private val line = RoutePolyline.from(
        listOf(
            GeoCoordinate(12.2000, 20.5400),
            GeoCoordinate(12.2000, 20.5500),
        ),
    )!!

    private fun checkpoint(
        progressMeters: Double,
        speedMetersPerSecond: Double,
        headingDegrees: Float = 90f,
        id: String = "vehicle-1",
        reportedBearingDegrees: Double? = null,
        hasReportedSpeed: Boolean = speedMetersPerSecond > 0.0,
        route: RoutePolyline = line,
    ): VehicleCheckpoint = VehicleCheckpoint(
        vehicleId = id,
        coordinate = route.coordinateAt(progressMeters),
        headingDegrees = headingDegrees,
        reportedBearingDegrees = reportedBearingDegrees,
        routeProgressMeters = progressMeters,
        speedMetersPerSecond = speedMetersPerSecond,
        hasReportedSpeed = hasReportedSpeed,
    )

    @Test
    fun `vehicle advances smoothly and never moves backwards between checkpoints`() {
        val engine = ForwardOnlyVehicleMotionEngine()
        val startTime = 1_000_000L
        engine.setCheckpoints(listOf(checkpoint(100.0, 10.0)), line, startTime)

        var previousProgress = 100.0
        var maxStep = 0.0
        var previousCoordinate = line.coordinateAt(100.0)
        for (step in 1..450) {
            val marker = engine.tick(startTime + step * 33L).single()
            val progress = marker.routeProgressMeters!!
            assertTrue(progress >= previousProgress - 1e-6)
            maxStep = maxOf(maxStep, progress - previousProgress)
            assertTrue(
                marker.coordinate.longitude >=
                    previousCoordinate.longitude - 1e-9,
            )
            previousProgress = progress
            previousCoordinate = marker.coordinate
        }

        assertTrue(previousProgress in 235.0..248.0)
        assertTrue("per-frame jump too large: $maxStep", maxStep < 0.8)
    }

    @Test
    fun `forward checkpoint correction converges without teleporting`() {
        val engine = ForwardOnlyVehicleMotionEngine()
        val startTime = 2_000_000L
        engine.setCheckpoints(listOf(checkpoint(100.0, 10.0)), line, startTime)
        var now = startTime
        while (now < startTime + 14_900L) {
            now += 33L
            engine.tick(now)
        }
        val beforeCorrection = engine.tick(now).single().routeProgressMeters!!

        val checkpointTime = now + 100L
        engine.setCheckpoints(
            listOf(checkpoint(270.0, 12.0)),
            line,
            checkpointTime,
        )
        val immediatelyAfter =
            engine.tick(checkpointTime).single().routeProgressMeters!!
        assertEquals(beforeCorrection, immediatelyAfter, 0.01)

        var previous = immediatelyAfter
        var maxStepAfter = 0.0
        var current = checkpointTime
        for (step in 1..300) {
            current += 33L
            val progress =
                engine.tick(current).single().routeProgressMeters!!
            assertTrue(progress >= previous - 1e-6)
            maxStepAfter = maxOf(maxStepAfter, progress - previous)
            previous = progress
        }

        val expected = 270.0 + 12.0 * (300 * 33L / 1000.0)
        assertTrue("expected near $expected, got $previous", abs(previous - expected) < 15.0)
        assertTrue("correction step too large: $maxStepAfter", maxStepAfter < 1.0)
    }

    @Test
    fun `large plausible forward correction is rate limited`() {
        val engine = ForwardOnlyVehicleMotionEngine()
        val startedAt = 3_000_000L
        engine.setCheckpoints(
            listOf(
                checkpoint(
                    100.0,
                    0.0,
                    hasReportedSpeed = true,
                ),
            ),
            line,
            startedAt,
        )
        engine.tick(startedAt)

        val correctionAt = startedAt + 15_000L
        engine.setCheckpoints(
            listOf(
                checkpoint(
                    350.0,
                    0.0,
                    hasReportedSpeed = true,
                ),
            ),
            line,
            correctionAt,
        )
        val immediate =
            engine.tick(correctionAt).single().routeProgressMeters!!
        assertEquals(100.0, immediate, 0.01)

        var previous = immediate
        var current = correctionAt
        repeat(60) {
            current += 33L
            val progress =
                engine.tick(current).single().routeProgressMeters!!
            assertTrue(progress >= previous)
            previous = progress
        }
        assertTrue("large jump must be eased, got $previous", previous < 200.0)

        repeat(2_200) {
            current += 33L
            val progress =
                engine.tick(current).single().routeProgressMeters!!
            assertTrue(progress >= previous)
            previous = progress
        }
        assertEquals(350.0, previous, 0.1)
    }

    @Test
    fun `implausibly large forward outlier is ignored`() {
        val engine = ForwardOnlyVehicleMotionEngine()
        val startedAt = 3_500_000L
        engine.setCheckpoints(
            listOf(
                checkpoint(
                    100.0,
                    0.0,
                    hasReportedSpeed = true,
                ),
            ),
            line,
            startedAt,
        )
        engine.tick(startedAt)
        engine.setCheckpoints(
            listOf(
                checkpoint(
                    700.0,
                    0.0,
                    hasReportedSpeed = true,
                ),
            ),
            line,
            startedAt + 15_000L,
        )

        val marker = engine.tick(startedAt + 15_000L).single()

        assertEquals(100.0, marker.routeProgressMeters!!, 0.01)
    }

    @Test
    fun `backward checkpoint cannot pull a vehicle backwards`() {
        val engine = ForwardOnlyVehicleMotionEngine()
        val startedAt = 4_000_000L
        engine.setCheckpoints(
            listOf(checkpoint(300.0, 10.0)),
            line,
            startedAt,
        )
        repeat(150) { engine.tick(startedAt + (it + 1) * 33L) }
        val rendered = engine
            .tick(startedAt + 5_000L)
            .single()
            .routeProgressMeters!!
        assertTrue(rendered > 340.0)

        engine.setCheckpoints(
            listOf(checkpoint(250.0, 10.0)),
            line,
            startedAt + 5_000L,
        )
        var previous = engine
            .tick(startedAt + 5_000L)
            .single()
            .routeProgressMeters!!
        assertEquals(rendered, previous, 0.001)
        repeat(100) {
            val progress = engine
                .tick(startedAt + 5_000L + (it + 1) * 33L)
                .single()
                .routeProgressMeters!!
            assertTrue(progress >= previous)
            previous = progress
        }

        engine.setCheckpoints(
            listOf(checkpoint(380.0, 10.0)),
            line,
            startedAt + 10_000L,
        )
        repeat(100) {
            val progress = engine
                .tick(startedAt + 10_000L + (it + 1) * 33L)
                .single()
                .routeProgressMeters!!
            assertTrue(progress >= previous)
            previous = progress
        }
        assertTrue(previous > rendered)
    }

    @Test
    fun `empty snapshots retain the last vehicle estimate`() {
        val engine = ForwardOnlyVehicleMotionEngine()
        val startedAt = 5_000_000L
        engine.setCheckpoints(
            listOf(checkpoint(100.0, 10.0)),
            line,
            startedAt,
        )
        val first = engine.tick(startedAt + 1_000L).single()

        engine.setCheckpoints(emptyList(), line, startedAt + 20_000L)
        val afterGap = engine.tick(startedAt + 20_000L).single()
        val muchLater = engine.tick(startedAt + 300_000L).single()

        assertTrue(afterGap.routeProgressMeters!! >= first.routeProgressMeters!!)
        assertTrue(
            muchLater.routeProgressMeters!! >= afterGap.routeProgressMeters!!,
        )
        assertFalse(engine.isEmpty())

        engine.clear()
        assertTrue(engine.isEmpty())
        assertTrue(engine.tick(startedAt + 301_000L).isEmpty())
    }

    @Test
    fun `missing speed estimates forward while explicit zero stays stopped`() {
        val estimating = ForwardOnlyVehicleMotionEngine()
        val startedAt = 6_000_000L
        estimating.setCheckpoints(
            listOf(
                checkpoint(
                    100.0,
                    0.0,
                    hasReportedSpeed = false,
                ),
            ),
            line,
            startedAt,
        )
        var estimated = estimating.tick(startedAt).single()
        repeat(450) { step ->
            estimated = estimating
                .tick(startedAt + (step + 1) * 33L)
                .single()
        }
        assertTrue(estimated.routeProgressMeters!! > 150.0)
        assertTrue(estimated.speedMetersPerSecond > 0.0)

        val stopped = ForwardOnlyVehicleMotionEngine()
        stopped.setCheckpoints(
            listOf(
                checkpoint(
                    100.0,
                    0.0,
                    hasReportedSpeed = true,
                ),
            ),
            line,
            startedAt,
        )
        val held = stopped.tick(startedAt + 1_000L).single()
        assertEquals(100.0, held.routeProgressMeters!!, 0.01)
        assertFalse(stopped.needsAnimation(startedAt + 1_000L))
    }

    @Test
    fun `heading follows route tangent and ignores noisy reported bearing`() {
        val engine = ForwardOnlyVehicleMotionEngine()
        val startedAt = 7_000_000L
        engine.setCheckpoints(
            listOf(
                checkpoint(
                    100.0,
                    5.0,
                    headingDegrees = 0f,
                    reportedBearingDegrees = 270.0,
                ),
            ),
            line,
            startedAt,
        )

        val marker = engine.tick(startedAt + 1_000L).single()

        assertEquals(90f, marker.headingDegrees, 1f)
    }

    @Test
    fun `vehicle turns smoothly across a corner`() {
        val corner = RoutePolyline.from(
            listOf(
                GeoCoordinate(12.2000, 20.5400),
                GeoCoordinate(12.2000, 20.5450),
                GeoCoordinate(12.2050, 20.5450),
            ),
        )!!
        val cornerAlong = corner
            .project(GeoCoordinate(12.2000, 20.5450))!!
            .alongRouteMeters
        val engine = ForwardOnlyVehicleMotionEngine()
        val startedAt = 8_000_000L
        engine.setCheckpoints(
            listOf(
                checkpoint(
                    progressMeters = cornerAlong - 3.0,
                    speedMetersPerSecond = 10.0,
                    route = corner,
                ),
            ),
            corner,
            startedAt,
        )

        val firstTurn = engine.tick(startedAt + 33L).single()
        assertTrue(
            firstTurn.headingDegrees > 1f &&
                firstTurn.headingDegrees < 90f,
        )

        var heading = firstTurn.headingDegrees
        var now = startedAt + 33L
        repeat(100) {
            now += 33L
            heading = engine.tick(now).single().headingDegrees
        }
        assertTrue(abs(shortestHeadingDelta(heading, 0f)) < 3f)
    }

    @Test
    fun `u turn rotates instead of driving backwards`() {
        val uTurn = RoutePolyline.from(
            listOf(
                GeoCoordinate(12.2000, 20.5400),
                GeoCoordinate(12.2030, 20.5400),
                GeoCoordinate(12.2000, 20.5400),
            ),
        )!!
        val turnAlong = uTurn
            .project(GeoCoordinate(12.2030, 20.5400))!!
            .alongRouteMeters
        val engine = ForwardOnlyVehicleMotionEngine()
        val startedAt = 9_000_000L
        engine.setCheckpoints(
            listOf(
                checkpoint(
                    progressMeters = turnAlong - 2.0,
                    speedMetersPerSecond = 10.0,
                    headingDegrees = 0f,
                    route = uTurn,
                ),
            ),
            uTurn,
            startedAt,
        )

        val first = engine.tick(startedAt + 33L).single()
        assertTrue(first.headingDegrees > 1f && first.headingDegrees < 179f)

        var previousProgress = first.routeProgressMeters!!
        var heading = first.headingDegrees
        var now = startedAt + 33L
        repeat(100) {
            now += 33L
            val marker = engine.tick(now).single()
            assertTrue(marker.routeProgressMeters!! >= previousProgress)
            previousProgress = marker.routeProgressMeters!!
            heading = marker.headingDegrees
        }
        assertTrue(abs(shortestHeadingDelta(heading, 180f)) < 3f)
    }

    @Test
    fun `equivalent replacement polyline does not reset displayed progress`() {
        val engine = ForwardOnlyVehicleMotionEngine()
        val startedAt = 11_000_000L
        engine.setCheckpoints(
            listOf(checkpoint(100.0, 10.0)),
            line,
            startedAt,
        )
        repeat(150) { engine.tick(startedAt + (it + 1) * 33L) }
        val before = engine
            .tick(startedAt + 5_000L)
            .single()
            .routeProgressMeters!!

        val replacement = RoutePolyline.from(line.points)!!
        engine.setCheckpoints(emptyList(), replacement, startedAt + 5_000L)
        val after = engine
            .tick(startedAt + 5_000L)
            .single()
            .routeProgressMeters!!

        assertEquals(before, after, 0.001)
    }

    @Test
    fun `without a polyline vehicle keeps its raw coordinate and heading`() {
        val engine = ForwardOnlyVehicleMotionEngine()
        val startedAt = 12_000_000L
        val coordinate = GeoCoordinate(12.2345, 20.5678)
        engine.setCheckpoints(
            listOf(
                VehicleCheckpoint(
                    vehicleId = "raw",
                    coordinate = coordinate,
                    headingDegrees = 45f,
                    reportedBearingDegrees = 45.0,
                ),
            ),
            null,
            startedAt,
        )

        val marker = engine.tick(startedAt + 1_000L).single()

        assertEquals(coordinate, marker.coordinate)
        assertEquals(45f, marker.headingDegrees, 0.01f)
        assertNull(marker.routeProgressMeters)
        assertFalse(engine.needsAnimation(startedAt + 1_000L))
    }
}
