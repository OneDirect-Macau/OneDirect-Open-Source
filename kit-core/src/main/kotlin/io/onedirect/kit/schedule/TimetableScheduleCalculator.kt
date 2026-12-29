package io.onedirect.kit.schedule

import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.ceil

data class TimetableDay(
    val date: LocalDate,
    val serviceTimes: List<String>,
)

data class UpcomingDeparture(
    val scheduledTime: String,
    val secondsUntil: Long,
    val departureAtEpochMillis: Long,
) {
    val isImminent: Boolean get() = secondsUntil <= 60L

    val minutesUntil: Int
        get() = ceil(secondsUntil.coerceAtLeast(0L) / 60.0)
            .toInt()
            .coerceAtLeast(1)
}

/**
 * Expands caller-supplied timetable rows into deterministic upcoming
 * departures. Previous-day rows can be included so after-midnight trips keep
 * working across the date boundary.
 */
object TimetableScheduleCalculator {
    fun upcoming(
        days: List<TimetableDay>,
        now: ZonedDateTime,
        zone: ZoneId,
        limit: Int = 3,
        graceSeconds: Long = 30L,
    ): List<UpcomingDeparture> {
        val localNow = now.withZoneSameInstant(zone)
        val cutoff = localNow.minusSeconds(graceSeconds.coerceAtLeast(0L))
        return days.asSequence()
            .flatMap { day ->
                day.serviceTimes.asSequence().mapNotNull { rawTime ->
                    val minutes = parseServiceMinutes(rawTime) ?: return@mapNotNull null
                    val departure = day.date
                        .atStartOfDay(zone)
                        .plusMinutes(minutes.toLong())
                    if (departure.isBefore(cutoff)) return@mapNotNull null
                    UpcomingDeparture(
                        scheduledTime = rawTime.trim(),
                        secondsUntil = Duration.between(localNow, departure).seconds,
                        departureAtEpochMillis = departure.toInstant().toEpochMilli(),
                    )
                }
            }
            .distinctBy(UpcomingDeparture::departureAtEpochMillis)
            .sortedBy(UpcomingDeparture::departureAtEpochMillis)
            .take(limit.coerceAtLeast(1))
            .toList()
    }

    private fun parseServiceMinutes(value: String): Int? {
        val parts = value.trim().split(':', limit = 2)
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..47 || minute !in 0..59) return null
        return hour * 60 + minute
    }
}
