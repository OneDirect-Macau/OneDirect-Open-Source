package io.onedirect.kit.map

import io.onedirect.kit.geo.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RouteDirectionPolicyTest {
    private val stops = listOf(
        RouteMapStop("S1/A", "Harbor North", GeoCoordinate(12.00, 20.00)),
        RouteMapStop("S2/B", "Central", GeoCoordinate(12.01, 20.01)),
        RouteMapStop("S3/C", "Tech Park", GeoCoordinate(12.03, 20.03)),
    )

    @Test
    fun `matching stop code wins across platform suffix and case`() {
        val match = matchRouteStopForDirection(
            stops = stops,
            preferredStopId = "s1/b",
            referenceCoordinate = GeoCoordinate(12.03, 20.03),
        )

        assertEquals("S1/A", match?.id)
    }

    @Test
    fun `missing matching code falls back to nearest stop`() {
        val match = matchRouteStopForDirection(
            stops = stops,
            preferredStopId = null,
            referenceCoordinate = GeoCoordinate(12.0101, 20.0101),
        )

        assertEquals("S2/B", match?.id)
    }

    @Test
    fun `no reference chooses first stop and empty input returns null`() {
        assertEquals(
            "S1/A",
            matchRouteStopForDirection(stops, "UNKNOWN", null)?.id,
        )
        assertNull(matchRouteStopForDirection(emptyList(), "S1/A", null))
    }
}
