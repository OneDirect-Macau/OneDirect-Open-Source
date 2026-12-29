package io.onedirect.kit.navigation

import io.onedirect.kit.geo.GeoCoordinate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationMathTest {
    private val origin = GeoCoordinate(12.0, 20.0)
    private val destination = GeoCoordinate(12.01, 20.0)

    @Test
    fun `haversine and urban distance stay in metres`() {
        val direct = NavigationMath.haversineMeters(origin, destination)
        val urban = NavigationMath.urbanDistanceMeters(origin, destination)

        assertEquals(1_111.95, direct, 0.1)
        assertEquals(direct * 1.28, urban, 0.001)
        assertThrows(IllegalArgumentException::class.java) {
            NavigationMath.urbanDistanceMeters(origin, destination, detourFactor = 2.0)
        }
    }

    @Test
    fun `BPR speed and segment travel account for congestion signals and turns`() {
        val freeFlow = 30.0
        val congested = NavigationMath.bprSpeedKmh(freeFlow, saturationRatio = 1.0)

        assertEquals(30.0 / 1.15, congested, 1e-9)
        assertEquals(
            NavigationMath.bprSpeedKmh(freeFlow, 1.5),
            NavigationMath.bprSpeedKmh(freeFlow, 9.0),
            1e-9,
        )

        val seconds = NavigationMath.segmentTravelSeconds(
            lengthMeters = 500.0,
            freeFlowSpeedKmh = 20.0,
            saturationRatio = 0.5,
            signalCount = 2,
            turnPenaltySeconds = 8.0,
        )
        assertTrue(seconds > 100.0)
        assertThrows(IllegalArgumentException::class.java) {
            NavigationMath.bprSpeedKmh(0.0, 0.5)
        }
    }

    @Test
    fun `walking wait and rail helpers are deterministic and auditable`() {
        assertEquals(
            0.5 * 40.0 + 0.5 * 20.0,
            NavigationMath.ewmaSpeed(40.0, 20.0, gamma = 0.5),
            1e-9,
        )
        assertThrows(IllegalArgumentException::class.java) {
            NavigationMath.ewmaSpeed(40.0, 20.0, gamma = 0.8)
        }
        assertEquals(
            1000.0 * 1.28 * 1.08 / 75.0,
            NavigationMath.walkingMinutes(1000.0),
            1e-9,
        )
        assertEquals(4.0, NavigationMath.expectedWaitMinutes(8.0), 0.0)

        val live = NavigationMath.busWait(liveEtaMinutes = 3, headwayMinutes = 8.0)
        val scheduled = NavigationMath.busWait(liveEtaMinutes = null, headwayMinutes = 8.0)
        assertEquals(NavigationMath.WaitConfidence.REALTIME, live.confidence)
        assertEquals(3.0, live.minutes, 0.0)
        assertEquals(NavigationMath.WaitConfidence.SCHEDULED, scheduled.confidence)
        assertEquals(4.0, scheduled.minutes, 0.0)

        assertEquals(
            3500.0 / (35_000.0 / 60.0) + 2 * 20.0 / 60.0,
            NavigationMath.lrtRideMinutes(3500.0, 2),
            1e-9,
        )
    }

    @Test
    fun `transfer protection waits for the first feasible departure`() {
        assertEquals(
            6.0,
            NavigationMath.feasibleTransferWaitMinutes(
                nextDepartureEtaMinutes = 1.0,
                transferWalkMinutes = 2.0,
                headwayMinutes = 5.0,
            ),
            1e-9,
        )
        assertEquals(
            4.0,
            NavigationMath.feasibleTransferWaitMinutes(
                nextDepartureEtaMinutes = 4.0,
                transferWalkMinutes = 2.0,
                headwayMinutes = 5.0,
            ),
            1e-9,
        )
    }

    @Test
    fun `route score exposes explainable components and congestion profile`() {
        val score = NavigationMath.routeScore(
            totalMinutes = 20.0,
            walkingMinutes = 5.0,
            transfers = 1,
            etaVarianceMinutes = 2.0,
        )

        assertEquals(24.25, score.value, 1e-9)
        assertEquals(20.0, score.totalMinutes, 0.0)
        assertEquals(5.0, score.walkingMinutes, 0.0)
        assertEquals(1, score.transfers)
        assertEquals(2.0, score.etaVarianceMinutes, 0.0)

        assertEquals(
            0.95,
            NavigationMath.congestionRatio(LocalDateTime.of(2030, 1, 7, 8, 0)),
            0.0,
        )
        assertEquals(
            0.78,
            NavigationMath.congestionRatio(LocalDateTime.of(2030, 1, 5, 8, 0)),
            0.0,
        )
        assertEquals(
            0.55,
            NavigationMath.congestionRatio(LocalDateTime.of(2030, 1, 7, 12, 0)),
            0.0,
        )
        assertEquals(
            0.38,
            NavigationMath.congestionRatio(LocalDateTime.of(2030, 1, 7, 20, 0)),
            0.0,
        )
        assertEquals(
            0.24,
            NavigationMath.congestionRatio(LocalDateTime.of(2030, 1, 7, 3, 0)),
            0.0,
        )
    }
}
