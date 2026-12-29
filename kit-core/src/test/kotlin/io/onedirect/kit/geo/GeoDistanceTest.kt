package io.onedirect.kit.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoDistanceTest {
    @Test
    fun `identical coordinates have zero distance`() {
        val point = GeoCoordinate(12.0, 20.0)

        assertEquals(0.0, point.distanceMeters(point), 0.0)
    }

    @Test
    fun `one degree of latitude uses great-circle distance`() {
        val distance = GeoCoordinate(12.0, 20.0)
            .distanceMeters(GeoCoordinate(13.0, 20.0))

        assertEquals(111_194.93, distance, 0.1)
        assertTrue(distance > 111_000.0)
    }

    @Test
    fun `distance is symmetric and ignores direction`() {
        val first = GeoCoordinate(12.0, 20.0)
        val second = GeoCoordinate(12.01, 20.02)

        assertEquals(
            first.distanceMeters(second),
            second.distanceMeters(first),
            1e-9,
        )
    }
}
