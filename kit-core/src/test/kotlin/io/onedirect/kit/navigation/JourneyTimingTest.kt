package io.onedirect.kit.navigation

import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class JourneyTimingTest {
    private val zone = ZoneOffset.UTC

    @Test
    fun `departure is clamped to now and partial minutes round up`() {
        val now = Instant.parse("2030-01-02T08:00:00Z").toEpochMilli()

        val immediate = journeyTimingAt(now, totalMinutes = 25)
        val delayed = journeyTimingAt(
            nowEpochMillis = now,
            totalMinutes = 25,
            selectedDepartureAtEpochMillis = now + 60_001L,
        )
        val past = journeyTimingAt(
            nowEpochMillis = now,
            totalMinutes = 25,
            selectedDepartureAtEpochMillis = now - 60_000L,
        )

        assertEquals(now, immediate.effectiveDepartureAtEpochMillis)
        assertEquals(0, immediate.departureInMinutes)
        assertEquals(25, immediate.durationMinutes)
        assertEquals(now + 25 * 60_000L, immediate.arrivalAtEpochMillis)
        assertEquals(2, delayed.departureInMinutes)
        assertEquals(now, past.effectiveDepartureAtEpochMillis)
    }

    @Test
    fun `next local departure rolls to tomorrow only after the one-minute window`() {
        val atScheduledMinute = Instant.parse("2030-01-02T08:00:30Z").toEpochMilli()
        val justAfterMinute = Instant.parse("2030-01-02T08:01:00Z").toEpochMilli()

        assertEquals(
            Instant.parse("2030-01-02T08:00:00Z").toEpochMilli(),
            nextLocalDepartureAt(atScheduledMinute, hour = 8, minute = 0, zone = zone),
        )
        assertEquals(
            Instant.parse("2030-01-03T08:00:00Z").toEpochMilli(),
            nextLocalDepartureAt(justAfterMinute, hour = 8, minute = 0, zone = zone),
        )
    }

    @Test
    fun `clock helpers format and extract fields in the supplied zone`() {
        val epoch = Instant.parse("2030-01-02T08:07:00Z").toEpochMilli()

        assertEquals("08:07", formatLocalClock(epoch, zone))
        assertEquals(8 to 7, localHourAndMinute(epoch, zone))
    }
}
