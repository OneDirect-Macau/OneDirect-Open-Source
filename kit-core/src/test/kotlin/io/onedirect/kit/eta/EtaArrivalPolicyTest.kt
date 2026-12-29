package io.onedirect.kit.eta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EtaArrivalPolicyTest {
    private val arrivalAt = 1_000_000L
    private val bus = EtaArrivalObservation(
        vehicleId = "V1",
        minutes = 1,
        arrivalAtEpochMillis = arrivalAt,
    )

    @Test
    fun `arrival stages cover approaching arrived departed and next vehicle`() {
        assertNull(etaArrivalStage(null, arrivalAt))
        assertNull(etaArrivalStage(EtaArrivalObservation(minutes = null), arrivalAt))
        assertEquals(
            EtaArrivalStage.APPROACHING,
            etaArrivalStage(bus, arrivalAt - 1L),
        )
        assertEquals(
            EtaArrivalStage.ARRIVED,
            etaArrivalStage(bus, arrivalAt),
        )
        assertEquals(
            EtaArrivalStage.ARRIVED,
            etaArrivalStage(bus, arrivalAt + ETA_ARRIVED_HOLD_MILLIS - 1L),
        )
        assertEquals(
            EtaArrivalStage.DEPARTED,
            etaArrivalStage(bus, arrivalAt + ETA_ARRIVED_HOLD_MILLIS),
        )
        assertEquals(
            EtaArrivalStage.AWAITING_NEXT_VEHICLE,
            etaArrivalStage(
                bus,
                arrivalAt + ETA_ARRIVED_HOLD_MILLIS + ETA_DEPARTED_HOLD_MILLIS,
            ),
        )
        assertEquals(
            EtaArrivalStage.APPROACHING,
            etaArrivalStage(bus.copy(arrivalAtEpochMillis = null), arrivalAt),
        )
    }

    @Test
    fun `vehicle identity must be present and different to detect the next bus`() {
        assertTrue(etaIsNextVehicle(bus, bus.copy(vehicleId = "V2")))
        assertFalse(etaIsNextVehicle(bus, bus.copy(vehicleId = "V1")))
        assertFalse(etaIsNextVehicle(bus, bus.copy(vehicleId = " ")))
        assertFalse(etaIsNextVehicle(bus.copy(vehicleId = null), bus))
    }

    @Test
    fun `hold keeps an imminent departing bus while the next bus arrives early`() {
        val nextBus = EtaArrivalObservation(
            vehicleId = "V2",
            minutes = 8,
            arrivalAtEpochMillis = arrivalAt + 480_000L,
        )

        val hold = etaArrivalHoldFor(
            previous = bus,
            incoming = nextBus,
            nowMillis = arrivalAt - 30_000L,
        )!!

        assertEquals("V1", hold.departing.vehicleId)
        assertEquals(arrivalAt - 30_000L, hold.departing.arrivalAtEpochMillis)
        assertEquals(
            etaArrivalHoldEnd(arrivalAt - 30_000L),
            hold.holdEndEpochMillis,
        )
        assertEquals(
            hold,
            etaArrivalHoldFor(nextBus, bus, arrivalAt, existing = hold),
        )
        assertEquals(
            hold.departing,
            effectiveEtaObservation(nextBus, hold, arrivalAt + 1_000L),
        )
        assertEquals(
            nextBus,
            effectiveEtaObservation(nextBus, hold, hold.holdEndEpochMillis + 1L),
        )
    }

    @Test
    fun `hold is not created for same vehicle ambiguous ids or non-imminent early update`() {
        val nextBus = bus.copy(vehicleId = "V2")

        assertNull(etaArrivalHoldFor(bus, bus.copy(minutes = 8), arrivalAt))
        assertNull(etaArrivalHoldFor(bus, nextBus.copy(vehicleId = null), arrivalAt))
        assertNull(
            etaArrivalHoldFor(
                bus.copy(minutes = 5),
                nextBus,
                arrivalAt - 61_000L,
            ),
        )
        assertNull(
            etaArrivalHoldFor(
                bus,
                nextBus,
                arrivalAt + ETA_ARRIVED_HOLD_MILLIS + ETA_DEPARTED_HOLD_MILLIS + 1L,
            ),
        )
    }
}
