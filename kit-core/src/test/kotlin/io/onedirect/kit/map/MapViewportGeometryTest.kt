package io.onedirect.kit.map

import io.onedirect.kit.geo.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapViewportGeometryTest {
    private val viewport = MapViewportSize(1080.0, 2400.0)
    private val center = GeoCoordinate(12.0, 20.0)
    private val baseProjection = MapCameraProjection(
        center = center,
        zoom = 16.0,
        viewport = viewport,
    )

    @Test
    fun `panel height uses taller compact fraction only on short viewports`() {
        assertEquals(0.44, panelHeightFraction(800.0), 0.001)
        assertEquals(0.62, panelHeightFraction(500.0), 0.001)
        assertEquals(0.62, panelHeightFraction(549.9), 0.001)
        assertEquals(0.44, panelHeightFraction(550.0), 0.001)
    }

    @Test
    fun `padding reserves safe top and bottom panel area`() {
        val padding = mapViewportPadding(
            viewport = viewport,
            safeTopPx = 72,
            horizontalPaddingPx = 48,
            panelHeightFraction = 0.40,
        )

        assertEquals(48.0, padding.left, 0.0)
        assertEquals(48.0, padding.right, 0.0)
        assertEquals(72.0, padding.top, 0.0)
        assertEquals(960.0, padding.bottom, 0.0)
        assertEquals(1368.0, 2400.0 - padding.top - padding.bottom, 0.0)
    }

    @Test
    fun `bounds include every valid coordinate and reject empty input`() {
        val coordinates = listOf(
            GeoCoordinate(12.19850, 20.54360),
            GeoCoordinate(12.19890, 20.54420),
            GeoCoordinate(12.19820, 20.54310),
        )
        val bounds = GeoBounds.from(coordinates)!!

        assertTrue(coordinates.all(bounds::contains))
        assertEquals(12.19855, bounds.centerLatitude, 0.000001)
        assertEquals(20.54365, bounds.centerLongitude, 0.000001)
        assertEquals(null, GeoBounds.from(emptyList()))
    }

    @Test
    fun `fit keeps short and long routes inside the unobscured viewport`() {
        val shortRoute = listOf(
            GeoCoordinate(12.1000, 20.5000),
            GeoCoordinate(12.1050, 20.5030),
        )
        val longRoute = listOf(
            GeoCoordinate(12.0500, 20.4500),
            GeoCoordinate(12.1500, 20.5500),
        )
        val padding = mapViewportPadding(
            viewport = viewport,
            safeTopPx = 231,
            horizontalPaddingPx = 63,
            panelHeightFraction = 0.40,
        )
        val density = 2.75
        val shortCamera = fitBoundsToViewport(
            bounds = GeoBounds.from(shortRoute)!!,
            viewport = viewport,
            padding = padding,
            density = density,
        )
        val longCamera = fitBoundsToViewport(
            bounds = GeoBounds.from(longRoute)!!,
            viewport = viewport,
            padding = padding,
            density = density,
        )

        assertTrue(shortCamera.zoom > longCamera.zoom)
        listOf(shortRoute to shortCamera, longRoute to longCamera)
            .forEach { (coordinates, frame) ->
                val projection = frame.projection(
                    viewport = viewport,
                    density = density,
                )
                coordinates.forEach { coordinate ->
                    val point = projectCoordinateToViewport(
                        coordinate,
                        projection,
                    )
                    assertNotNull(point)
                    assertTrue(
                        "left point=$point padding=$padding",
                        point!!.x >= padding.left - 0.001,
                    )
                    assertTrue(
                        "right point=$point padding=$padding",
                        point.x <= viewport.widthPx - padding.right + 0.001,
                    )
                    assertTrue(
                        "top point=$point padding=$padding",
                        point.y >= padding.top - 0.001,
                    )
                    assertTrue(
                        "bottom point=$point frame=$frame padding=$padding",
                        point.y <= viewport.heightPx - padding.bottom + 0.001,
                    )
                }
            }
    }

    @Test
    fun `projection centers coordinates inside padded area`() {
        val padding = ViewportPadding(
            left = 100.0,
            top = 200.0,
            right = 200.0,
            bottom = 400.0,
        )
        val point = projectCoordinateToViewport(
            center,
            baseProjection.copy(padding = padding),
        )!!

        assertEquals((100.0 + 880.0) / 2.0, point.x, 1e-6)
        assertEquals((200.0 + 2000.0) / 2.0, point.y, 1e-6)
    }

    @Test
    fun `bearing rotates east to north and pitch shrinks vertical offset`() {
        val east = GeoCoordinate(center.latitude, center.longitude + 0.001)
        val north = GeoCoordinate(center.latitude + 0.002, center.longitude)

        val flatEast = projectCoordinateToViewport(east, baseProjection)!!
        val rotatedEast = projectCoordinateToViewport(
            east,
            baseProjection.copy(bearingDegrees = 90.0),
        )!!
        assertEquals(540.0, rotatedEast.x, 1e-3)
        assertTrue(rotatedEast.y < 1200.0)
        assertTrue(flatEast.x > 540.0)

        val flatNorth = projectCoordinateToViewport(north, baseProjection)!!
        val pitchedNorth = projectCoordinateToViewport(
            north,
            baseProjection.copy(pitchDegrees = 45.0),
        )!!
        assertEquals(540.0, pitchedNorth.x, 1e-3)
        assertTrue(pitchedNorth.y < 1200.0)
        assertTrue(pitchedNorth.y > flatNorth.y)
    }

    @Test
    fun `density scales pixel offsets`() {
        val east = GeoCoordinate(center.latitude, center.longitude + 0.001)
        val normal = projectCoordinateToViewport(east, baseProjection)!!
        val dense = projectCoordinateToViewport(
            east,
            baseProjection.copy(density = 2.625),
        )!!

        assertEquals(540.0 + (normal.x - 540.0) * 2.625, dense.x, 1e-6)
        assertEquals(1200.0, dense.y, 1e-3)
    }

    @Test
    fun `focus padding eases smoothly from start to sheet-aware target`() {
        val start = ViewportPadding(top = 40.0, bottom = 220.0)
        val target = ViewportPadding(top = 100.0, bottom = 760.0)

        assertEquals(
            start,
            focusViewportPadding(0.0, start, target, settleSeconds = 0.8),
        )
        assertEquals(
            target,
            focusViewportPadding(0.8, start, target, settleSeconds = 0.8),
        )
        val midpoint = focusViewportPadding(
            0.4,
            start,
            target,
            settleSeconds = 0.8,
        )
        assertEquals(70.0, midpoint.top, 0.001)
        assertEquals(490.0, midpoint.bottom, 0.001)
    }
}
