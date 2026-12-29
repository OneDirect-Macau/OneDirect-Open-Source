package io.onedirect.kit.map

import io.onedirect.kit.geo.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteGeometryProjectionTest {
    private val origin = GeoCoordinate(10.0, 20.0)
    private val corner = GeoCoordinate(10.0, 20.01)
    private val destination = GeoCoordinate(10.02, 20.01)
    private val geometry = listOf(origin, corner, destination)

    @Test
    fun `projection picks the closest segment and interpolates along it`() {
        val target = GeoCoordinate(10.005, 20.01)

        val projection = projectCoordinateOntoRoute(target, geometry)!!

        assertEquals(1, projection.segmentIndex)
        assertEquals(0.25f, projection.fraction, 1e-6f)
        assertEquals(target.latitude, projection.coordinate.latitude, 1e-7)
        assertEquals(target.longitude, projection.coordinate.longitude, 1e-7)
        assertEquals(0.0, projection.distanceMeters, 0.01)
        assertEquals(projection.coordinate, snapCoordinateToRoute(target, geometry))
    }

    @Test
    fun `off-route point clamps to closest segment and reports offset`() {
        val target = GeoCoordinate(10.0004, 20.009)

        val projection = projectCoordinateOntoRoute(target, geometry)!!

        assertEquals(0, projection.segmentIndex)
        assertEquals(0.9f, projection.fraction, 1e-6f)
        assertTrue(projection.distanceMeters > 0.0)
        assertEquals(10.0, projection.coordinate.latitude, 1e-7)
        assertEquals(20.009, projection.coordinate.longitude, 1e-7)
    }

    @Test
    fun `split geometry returns passed and upcoming halves without duplicates`() {
        val target = GeoCoordinate(10.005, 20.01)

        val split = splitRouteGeometryAt(target, geometry)!!

        assertEquals(
            listOf(origin, corner, target),
            split.passed,
        )
        assertEquals(
            listOf(target, destination),
            split.upcoming,
        )
    }

    @Test
    fun `geometry shorter than two points cannot project or split`() {
        val single = listOf(origin)

        assertNull(projectCoordinateOntoRoute(origin, emptyList()))
        assertNull(projectCoordinateOntoRoute(origin, single))
        assertNull(snapCoordinateToRoute(origin, single))
        assertNull(splitRouteGeometryAt(origin, single))
    }
}
