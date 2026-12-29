package io.onedirect.kit.map

import io.onedirect.kit.geo.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteMapDisplayPolicyTest {
    private val outbound = RouteMapDirection(
        routeId = "R1",
        directionIndex = 0,
        stops = listOf(
            RouteMapStop("OUT_A", "Harbor North", GeoCoordinate(12.0, 20.0)),
            RouteMapStop("SHARED", "Central", GeoCoordinate(12.01, 20.01)),
        ),
    )
    private val inbound = RouteMapDirection(
        routeId = "R1",
        directionIndex = 1,
        stops = listOf(
            RouteMapStop("RET_A", "Tech Park", GeoCoordinate(12.02, 20.02)),
            RouteMapStop("RET_B", "Garden", GeoCoordinate(12.03, 20.03)),
        ),
    )
    private val directions = listOf(outbound, inbound)

    @Test
    fun `route preview shows selected stops individually and hides unrelated layers`() {
        val selection = MapDisplaySelection(selectedRouteId = "R1")

        val visibility = mapLayerVisibility(selection)

        assertTrue(visibility.showSelectedRouteStops)
        assertFalse(visibility.showUnrelatedBusStops)
        assertFalse(visibility.showBusStopClusters)
        assertFalse(visibility.showLrtLines)
        assertFalse(visibility.showLrtStations)
        assertFalse(visibility.showBaseTransitSymbols)
        assertEquals(0.0, routeMapClusterRadiusPx(14.0, selection), 0.0)
        assertFalse(showBackgroundBusStopLabels(18.0, selection))
    }

    @Test
    fun `selected bus stop hides rail overlay but keeps other bus stops visible`() {
        val visibility = mapLayerVisibility(
            MapDisplaySelection(selectedBusStopId = "STOP_1"),
        )

        assertFalse(visibility.showLrtLines)
        assertFalse(visibility.showLrtStations)
        assertTrue(visibility.showBusStopClusters)
        assertTrue(visibility.showUnrelatedBusStops)
        assertFalse(visibility.showSelectedRouteStops)
        assertFalse(visibility.showBaseTransitSymbols)
    }

    @Test
    fun `default map keeps rail overlay and only enables clusters below open zoom`() {
        val selection = MapDisplaySelection()
        val visibility = mapLayerVisibility(selection)

        assertTrue(visibility.showLrtLines)
        assertTrue(visibility.showLrtStations)
        assertTrue(visibility.showBusStopClusters)
        assertEquals(42.0, routeMapClusterRadiusPx(14.9, selection), 0.0)
        assertEquals(0.0, routeMapClusterRadiusPx(15.0, selection), 0.0)
        assertTrue(showBackgroundBusStopLabels(15.5, selection))
        assertFalse(showBackgroundBusStopLabels(15.49, selection))
    }

    @Test
    fun `route preview stops only contain the selected direction`() {
        val outboundStops = routePreviewStops(directions, 0)
        val inboundStops = routePreviewStops(directions, 1)

        assertEquals(listOf("OUT_A", "SHARED"), outboundStops.map { it.id })
        assertEquals(listOf("RET_A", "RET_B"), inboundStops.map { it.id })
        assertTrue(outboundStops.all { it.routeIds == setOf("R1") })
        assertFalse(inboundStops.any { it.id == "OUT_A" })
    }

    @Test
    fun `direction selection clamps to available ordered directions`() {
        assertEquals(
            0,
            routePreviewDirection(directions.reversed(), -3)?.directionIndex,
        )
        assertEquals(
            1,
            routePreviewDirection(directions.reversed(), 99)?.directionIndex,
        )
        assertEquals(null, routePreviewDirection(emptyList(), 0))
    }

    @Test
    fun `route geometry prefers catalog then live then stop coordinates`() {
        val catalog = listOf(
            GeoCoordinate(12.0, 20.0),
            GeoCoordinate(12.01, 20.01),
        )
        val live = listOf(
            GeoCoordinate(12.1, 20.1),
            GeoCoordinate(12.2, 20.2),
        )

        assertEquals(
            catalog,
            routePreviewGeometry(directions, 0, catalog, live),
        )
        assertEquals(
            live,
            routePreviewGeometry(directions, 0, emptyList(), live),
        )
        assertEquals(
            outbound.stops.map(RouteMapStop::coordinate),
            routePreviewGeometry(directions, 0, emptyList(), emptyList()),
        )
    }

    @Test
    fun `single stop is not treated as route line geometry`() {
        val single = listOf(
            outbound.copy(stops = outbound.stops.take(1)),
        )

        assertTrue(
            routePreviewGeometry(single, 0, emptyList(), emptyList()).isEmpty(),
        )
    }

    @Test
    fun `basemap transit and poi symbols hide without hiding road labels`() {
        assertTrue(shouldHideBaseMapSymbolLayer("poi-label", "symbol"))
        assertTrue(shouldHideBaseMapSymbolLayer("transit-label", "symbol"))
        assertTrue(shouldHideBaseMapSymbolLayer("rail-station-label", "symbol"))
        assertFalse(shouldHideBaseMapSymbolLayer("road-label", "symbol"))
        assertFalse(shouldHideBaseMapSymbolLayer("rail-line", "line"))
        assertFalse(
            shouldHideBaseMapSymbolLayer(
                "map-pointAnnotation-layer-1",
                "symbol",
            ),
        )
        assertTrue(
            shouldHideBaseMapSymbolLayer(
                "custom-label",
                "symbol",
                """{"source-layer":"transit"}""",
            ),
        )
    }
}
