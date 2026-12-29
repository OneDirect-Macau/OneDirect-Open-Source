package io.onedirect.kit.schedule

import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimetableScheduleCalculatorTest {
    private val zone = ZoneOffset.UTC
    private val serviceDate = LocalDate.of(2030, 1, 2)
    private val previousDate = serviceDate.minusDays(1)
    private val days = listOf(
        TimetableDay(previousDate, listOf("24:05", "24:10", "invalid")),
        TimetableDay(serviceDate, listOf("00:06", "00:06", "00:20")),
    )

    @Test
    fun `upcoming departures include previous-day rows and remove duplicates`() {
        val now = ZonedDateTime.of(2030, 1, 2, 0, 5, 0, 0, zone)

        val departures = TimetableScheduleCalculator.upcoming(days, now, zone)

        assertEquals(listOf("24:05", "00:06", "24:10"), departures.map { it.scheduledTime })
        assertEquals(listOf(0L, 60L, 300L), departures.map { it.secondsUntil })
        assertTrue(departures[0].isImminent)
        assertEquals(1, departures[0].minutesUntil)
        assertTrue(departures[1].isImminent)
        assertFalse(departures[2].isImminent)
        assertEquals(5, departures[2].minutesUntil)
    }

    @Test
    fun `grace window admits a just-departed service without admitting older ones`() {
        val now = ZonedDateTime.of(2030, 1, 2, 0, 5, 20, 0, zone)

        val withinGrace = TimetableScheduleCalculator.upcoming(
            days = days,
            now = now,
            zone = zone,
            graceSeconds = 30L,
        )
        val outsideGrace = TimetableScheduleCalculator.upcoming(
            days = days,
            now = now,
            zone = zone,
            graceSeconds = 10L,
        )

        assertEquals("24:05", withinGrace.first().scheduledTime)
        assertEquals(-20L, withinGrace.first().secondsUntil)
        assertEquals("00:06", outsideGrace.first().scheduledTime)
    }

    @Test
    fun `limit is positive clamped and empty timetable stays deterministic`() {
        val now = ZonedDateTime.of(2030, 1, 2, 0, 5, 0, 0, zone)

        val one = TimetableScheduleCalculator.upcoming(
            days = days,
            now = now,
            zone = zone,
            limit = 0,
        )
        val missing = TimetableScheduleCalculator.upcoming(
            days = listOf(TimetableDay(serviceDate, listOf("99:00", "bad"))),
            now = now,
            zone = zone,
        )

        assertEquals(1, one.size)
        assertTrue(missing.isEmpty())
    }
}
