package io.onedirect.kit.map

import io.onedirect.kit.geo.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MapStopFocusControllerTest {
    private val station = GeoCoordinate(latitude = 22.1987, longitude = 113.5439)
    private val startCenter = GeoCoordinate(latitude = 22.1900, longitude = 113.5300)
    private val startCamera = MapCameraState(
        center = startCenter,
        zoom = 13.6,
        bearing = 35.0,
        pitch = 0.0,
    )

    @Test
    fun `geo anchor keeps the marker on the selected coordinate and offsets only camera center`() {
        val anchor = stationAnchor(station)

        assertEquals(station, anchor.markerCoordinate)
        assertEquals(station.longitude, anchor.cameraCenter.longitude, 0.0)
        assertEquals(station.latitude - 0.00035, anchor.cameraCenter.latitude, 0.0000001)
        assertTrue(anchor.cameraCenter != station)
    }

    @Test
    fun `focus camera settles smoothly without orbiting away from the anchor`() {
        val controller = MapStopFocusController()
        controller.selectStation(station, startCamera, nowMillis = 10_000L)

        val initial = requireNotNull(controller.frameAt(10_000L))
        assertEquals(startCenter, initial.camera.center)
        assertEquals(13.6, initial.camera.zoom, 0.0001)
        assertEquals(35.0, initial.camera.bearing, 0.0001)
        assertEquals(0.0, initial.camera.pitch, 0.0001)
        assertEquals(station, initial.stationAnchor)

        val settled = requireNotNull(
            controller.frameAt(10_000L + (MapFocusConfig().settleSeconds * 1_000).toLong()),
        )
        assertEquals(station.latitude - 0.00035, settled.camera.center.latitude, 0.0001)
        assertEquals(station.longitude, settled.camera.center.longitude, 0.0001)
        assertEquals(18.0, settled.camera.zoom, 0.0001)
        assertEquals(55.0, settled.camera.pitch, 0.0001)
        assertEquals(35.0, settled.camera.bearing, 0.0001)
        assertEquals(station, settled.stationAnchor)

        val later = requireNotNull(controller.frameAt(18_000L))
        assertEquals(35.0, later.camera.bearing, 0.0001)
        assertEquals(station, later.stationAnchor)
    }

    @Test
    fun `smoothstep progress matches quarter and midpoint samples`() {
        assertEquals(0.0, focusCameraSettleProgress(0.0), 0.0001)
        assertEquals(
            0.5,
            focusCameraSettleProgress(MapFocusConfig().settleSeconds / 2.0),
            0.0001,
        )
        assertEquals(
            0.15625,
            focusCameraSettleProgress(MapFocusConfig().settleSeconds / 4.0),
            0.0001,
        )
        assertEquals(
            1.0,
            focusCameraSettleProgress(MapFocusConfig().settleSeconds),
            0.0001,
        )
    }

    @Test
    fun `selected marker bounces in place from point eighty-eight to one point five`() {
        val config = MapFocusConfig()
        val start = markerBounce(0.0, config)
        val overshoot = markerBounce(0.26, config)
        val settled = markerBounce(config.bounceDurationSeconds, config)

        assertEquals(0.88f, start.scale, 0.0001f)
        assertEquals(MarkerBouncePhase.LAUNCHING, start.phase)
        assertTrue(overshoot.scale > 1.5f)
        assertEquals(MarkerBouncePhase.BOUNCING, overshoot.phase)
        assertEquals(1.5f, settled.scale, 0.0001f)
        assertEquals(MarkerBouncePhase.SETTLED, settled.phase)
        assertEquals(1.5f, markerScaleForSelection(true), 0.0001f)
        assertEquals(1.0f, markerScaleForSelection(false), 0.0001f)
    }

    @Test
    fun `building and non-focused marker opacity stay inside approved ranges`() {
        val controller = MapStopFocusController()
        controller.selectStation(station, startCamera, nowMillis = 1_000L)
        val frame = requireNotNull(controller.frameAt(1_500L))

        assertEquals(0.45, frame.buildingOpacity, 0.0001)
        assertTrue(frame.buildingOpacity in 0.40..0.50)
        assertEquals(0.40, frame.secondaryMarkerOpacity, 0.0001)
        assertEquals(1.0, focusMarkerOpacity(true, true), 0.0)
        assertEquals(0.40, focusMarkerOpacity(false, true), 0.0)
        assertEquals(1.0, focusMarkerOpacity(false, false), 0.0)
        assertEquals(0.45, buildingOpacityForFocus(true), 0.0)
        assertEquals(1.0, buildingOpacityForFocus(false), 0.0)
    }

    @Test
    fun `light and dark focused buildings both use forty-five percent alpha`() {
        val light = buildingColor(darkTheme = false)
        val dark = buildingColor(darkTheme = true)

        assertEquals(0xD2, light.red)
        assertEquals(0xD7, light.green)
        assertEquals(0xDC, light.blue)
        assertEquals(0.45, light.alpha, 0.0001)
        assertEquals(0x4B, dark.red)
        assertEquals(0x55, dark.green)
        assertEquals(0x62, dark.blue)
        assertEquals(0.45, dark.alpha, 0.0001)
        val controller = MapStopFocusController().apply {
            selectStation(station, startCamera, 1L)
        }
        val frame = requireNotNull(controller.frameAt(1L, darkTheme = true))
        assertEquals(0.45, frame.buildingColor.alpha, 0.0001)
    }

    @Test
    fun `user gesture cancels focus and invalidates stale generation frames`() {
        val controller = MapStopFocusController()
        val generation = controller.selectStation(station, startCamera, nowMillis = 1_000L)
        assertTrue(controller.hasSelection)
        assertTrue(controller.frameAt(1_100L, expectedGeneration = generation) != null)

        assertNull(controller.onUserGesture())

        assertFalse(controller.hasSelection)
        assertNull(controller.selectedStation)
        assertTrue(controller.generation > generation)
        assertNull(controller.frameAt(1_200L, expectedGeneration = generation))
    }

    @Test
    fun `new selection supersedes old generation`() {
        val controller = MapStopFocusController()
        val firstGeneration = controller.selectStation(station, startCamera, 1_000L)
        val secondStation = GeoCoordinate(22.1578, 113.5413)
        val secondGeneration = controller.selectStation(secondStation, startCamera, 2_000L)

        assertNull(controller.frameAt(2_100L, expectedGeneration = firstGeneration))
        val current = requireNotNull(
            controller.frameAt(2_100L, expectedGeneration = secondGeneration),
        )
        assertEquals(secondStation, current.stationAnchor)
        assertTrue(secondGeneration > firstGeneration)
    }

    @Test
    fun `building focus opacity outside forty to fifty percent is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            MapFocusConfig(buildingFocusOpacity = 0.30)
        }
        assertThrows(IllegalArgumentException::class.java) {
            MapFocusConfig(buildingFocusOpacity = 0.60)
        }
    }

    @Test
    fun `optional orbit moves bearing but never changes the geographic anchor`() {
        val config = MapFocusConfig(orbitEnabled = true)
        val controller = MapStopFocusController(config)
        controller.selectStation(station, startCamera, nowMillis = 0L)
        val frame = requireNotNull(
            controller.frameAt(
                nowMillis = ((config.settleSeconds + config.orbitSeconds / 2.0) * 1_000).toLong(),
            ),
        )

        assertEquals(215.0, frame.camera.bearing, 0.0001)
        assertEquals(station, frame.stationAnchor)
        assertEquals(station.latitude - config.cameraLatitudeOffset, frame.camera.center.latitude, 0.0001)
    }
}

