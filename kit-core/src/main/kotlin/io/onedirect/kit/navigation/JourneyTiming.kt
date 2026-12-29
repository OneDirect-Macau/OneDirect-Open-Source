package io.onedirect.kit.navigation

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val CLOCK_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

data class JourneyTiming(
    val effectiveDepartureAtEpochMillis: Long,
    val departureInMinutes: Int,
    val durationMinutes: Int,
    val arrivalAtEpochMillis: Long,
)

/**
 * Normalizes a selected departure against the clock and derives a rounded-up
 * wait, total duration, and absolute arrival instant.
 */
fun journeyTimingAt(
    nowEpochMillis: Long,
    totalMinutes: Int,
    selectedDepartureAtEpochMillis: Long? = null,
): JourneyTiming {
    require(totalMinutes >= 0) { "totalMinutes must not be negative" }
    val departure = (selectedDepartureAtEpochMillis ?: nowEpochMillis)
        .coerceAtLeast(nowEpochMillis)
    val remainingMillis = (departure - nowEpochMillis).coerceAtLeast(0L)
    val departureInMinutes = if (remainingMillis == 0L) {
        0
    } else {
        ((remainingMillis + 59_999L) / 60_000L).toInt()
    }
    return JourneyTiming(
        effectiveDepartureAtEpochMillis = departure,
        departureInMinutes = departureInMinutes,
        durationMinutes = totalMinutes,
        arrivalAtEpochMillis = departure + totalMinutes * 60_000L,
    )
}

fun nextLocalDepartureAt(
    nowEpochMillis: Long,
    hour: Int,
    minute: Int,
    zone: ZoneId,
): Long {
    val now = Instant.ofEpochMilli(nowEpochMillis).atZone(zone)
    var candidate = now.toLocalDate()
        .atTime(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        .atZone(zone)
    if (candidate.toInstant().toEpochMilli() + 60_000L <= nowEpochMillis) {
        candidate = candidate.plusDays(1)
    }
    return candidate.toInstant().toEpochMilli()
}

fun formatLocalClock(epochMillis: Long, zone: ZoneId): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(zone)
        .format(CLOCK_FORMATTER)

fun localHourAndMinute(epochMillis: Long, zone: ZoneId): Pair<Int, Int> {
    val time = Instant.ofEpochMilli(epochMillis).atZone(zone)
    return time.hour to time.minute
}
