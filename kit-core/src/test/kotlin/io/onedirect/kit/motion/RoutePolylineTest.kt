package io.onedirect.kit.motion

import io.onedirect.kit.geo.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutePolylineTest {
    private val start = GeoCoordinate(12.0, 20.0)
    private val end = GeoCoordinate(12.0, 20.01)
    private val polyline = RoutePolyline.from(listOf(start, end))!!

    @Test
    fun `from requires two distinct points`() {
        assertNull(RoutePolyline.from(emptyList()))
        assertNull(RoutePolyline.from(listOf(start)))
        assertNull(RoutePolyline.from(listOf(start, start)))
        assertNotNull(RoutePolyline.from(listOf(start, end)))
    }

    @Test
    fun `projects midpoint onto the segment at half length`() {
        val midpoint = GeoCoordinate(
            start.latitude,
            (start.longitude + end.longitude) / 2.0,
        )

        val projection = polyline.project(midpoint)!!

        assertEquals(midpoint.longitude, projection.coordinate.longitude, 1e-7)
        assertEquals(start.latitude, projection.coordinate.latitude, 1e-7)
        assertEquals(polyline.totalLengthMeters / 2.0, projection.alongRouteMeters, 0.5)
        assertEquals(0.0, projection.offsetMeters, 0.01)
        assertEquals(90f, projection.tangentBearingDegrees, 0.5f)
    }

    @Test
    fun `off route point snaps to nearest point and reports offset`() {
        val midpoint = GeoCoordinate(
            start.latitude + 0.0002,
            (start.longitude + end.longitude) / 2.0,
        )

        val projection = polyline.project(midpoint)!!

        assertEquals(start.latitude, projection.coordinate.latitude, 1e-7)
        assertEquals(midpoint.longitude, projection.coordinate.longitude, 1e-7)
        assertEquals(22.0, projection.offsetMeters, 1.0)
    }

    @Test
    fun `continuity projection keeps closely spaced route arms distinct`() {
        val corridor = RoutePolyline.from(
            listOf(
                GeoCoordinate(12.2000, 20.5400),
                GeoCoordinate(12.2000, 20.5490),
                GeoCoordinate(12.2002, 20.5490),
                GeoCoordinate(12.2002, 20.5400),
            ),
        )!!
        val betweenArms = GeoCoordinate(12.2001, 20.5445)
        val outbound = corridor.project(
            GeoCoordinate(12.2000, 20.5445),
        )!!
        val returning = corridor.projectNear(
            coordinate = betweenArms,
            hintAlongRouteMeters = corridor.totalLengthMeters * 0.75,
            maxBackwardMeters = 50.0,
            maxForwardMeters = 80.0,
        )!!

        assertTrue(outbound.alongRouteMeters < corridor.totalLengthMeters * 0.5)
        assertTrue(returning.alongRouteMeters > corridor.totalLengthMeters * 0.5)
        assertEquals(270f, returning.tangentBearingDegrees, 2f)
        assertNull(
            corridor.projectNear(
                coordinate = betweenArms,
                hintAlongRouteMeters = 0.0,
                maxBackwardMeters = 0.0,
                maxForwardMeters = 50.0,
            ),
        )
    }

    @Test
    fun `coordinateAt interpolates along the polyline and clamps`() {
        assertEquals(
            start.longitude,
            polyline.coordinateAt(-50.0).longitude,
            1e-7,
        )
        assertEquals(
            end.longitude,
            polyline.coordinateAt(polyline.totalLengthMeters + 50.0).longitude,
            1e-7,
        )
        val midpoint = polyline.coordinateAt(polyline.totalLengthMeters / 2.0)
        assertEquals(start.latitude, midpoint.latitude, 1e-7)
        assertEquals(
            (start.longitude + end.longitude) / 2.0,
            midpoint.longitude,
            1e-5,
        )
    }

    @Test
    fun `heading helpers normalize angles and wrap across north`() {
        assertEquals(0f, normalizedHeadingDegrees(null), 0.0f)
        assertEquals(0f, normalizedHeadingDegrees(Double.NaN), 0.0f)
        assertEquals(0f, normalizedHeadingDegrees(360.0), 0.0f)
        assertEquals(350f, normalizedHeadingDegrees(-10.0), 0.0f)
        assertEquals(10f, normalizedHeadingDegrees(370.0), 0.0f)

        assertEquals(10f, shortestHeadingDelta(350f, 0f), 0.001f)
        assertEquals(-10f, shortestHeadingDelta(0f, 350f), 0.001f)
        assertEquals(180f, shortestHeadingDelta(0f, 180f), 0.001f)
        assertEquals(0f, shortestHeadingDelta(90f, 90f), 0.001f)
    }
}
