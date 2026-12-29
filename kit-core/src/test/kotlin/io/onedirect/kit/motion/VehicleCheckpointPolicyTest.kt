package io.onedirect.kit.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VehicleCheckpointPolicyTest {
    @Test
    fun `heading keeps plausible bearing and rejects implausible deviation`() {
        assertEquals(
            350f,
            resolveVehicleHeadingDegrees(
                reportedBearingDegrees = 350.0,
                routeTangentDegrees = 0f,
            ),
            0.001f,
        )
        assertEquals(
            90f,
            resolveVehicleHeadingDegrees(
                reportedBearingDegrees = 270.0,
                routeTangentDegrees = 90f,
            ),
            0.001f,
        )
        assertEquals(
            0f,
            resolveVehicleHeadingDegrees(
                reportedBearingDegrees = Double.NaN,
                routeTangentDegrees = null,
            ),
            0.0f,
        )
        assertEquals(
            45f,
            resolveVehicleHeadingDegrees(
                reportedBearingDegrees = Double.NaN,
                routeTangentDegrees = 45f,
            ),
            0.0f,
        )
        assertEquals(
            350f,
            resolveVehicleHeadingDegrees(
                reportedBearingDegrees = 350.0,
                routeTangentDegrees = null,
            ),
            0.0f,
        )
    }

    @Test
    fun `speed prefers the first finite source and clamps impossible values`() {
        assertEquals(
            10.0,
            reportedVehicleSpeedMetersPerSecond(36.0, 72.0, 9.0)!!,
            0.0,
        )
        assertEquals(
            10.0,
            reportedVehicleSpeedMetersPerSecond(Double.NaN, 36.0, 9.0)!!,
            0.0,
        )
        assertNull(
            reportedVehicleSpeedMetersPerSecond(Double.NaN, null, null),
        )
        assertEquals(
            80.0 / 3.6,
            reportedVehicleSpeedMetersPerSecond(500.0)!!,
            0.0,
        )
        assertEquals(0.0, vehicleSpeedMetersPerSecond(null), 0.0)
    }

    @Test
    fun `expiry prefers prediction then tracker then fallback anchor`() {
        assertEquals(
            90_000L,
            vehicleExpiresAtMillis(90_000L, 40_000L, 30_000L),
        )
        assertEquals(
            55_000L,
            vehicleExpiresAtMillis(null, 40_000L, 30_000L),
        )
        assertEquals(
            45_000L,
            vehicleExpiresAtMillis(null, null, 30_000L),
        )
        assertEquals(
            34_000L,
            vehicleExpiresAtMillis(null, null, 30_000L, fallbackValidityMillis = 4_000L),
        )
    }

    @Test
    fun `checkpoint delay pulls forward for expiry and respects bounds`() {
        assertEquals(
            15_000L,
            vehicleCheckpointDelayMillis(null, nowMillis = 10_000L),
        )
        assertEquals(
            3_500L,
            vehicleCheckpointDelayMillis(
                earliestExpiryMillis = 15_000L,
                nowMillis = 10_000L,
            ),
        )
        assertEquals(
            2_000L,
            vehicleCheckpointDelayMillis(
                earliestExpiryMillis = 11_000L,
                nowMillis = 10_000L,
            ),
        )
        assertEquals(
            10_000L,
            vehicleCheckpointDelayMillis(
                earliestExpiryMillis = 100_000L,
                nowMillis = 10_000L,
                preferredIntervalMillis = 15_000L,
                maximumIntervalMillis = 10_000L,
            ),
        )
    }
}
