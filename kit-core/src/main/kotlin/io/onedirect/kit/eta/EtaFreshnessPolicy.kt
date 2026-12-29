package io.onedirect.kit.eta

enum class EtaFreshness {
    CURRENT,
    PREVIOUS,
    HIDDEN,
}

/**
 * Platform-independent freshness rules for a countdown ETA.
 *
 * Upstream `stale` flags and very short TTLs are not reliable deadlines on
 * their own. Freshness follows the polling cadence, while an explicit cache
 * fallback or an unknown age is always reported as [EtaFreshness.PREVIOUS].
 */
object EtaFreshnessPolicy {
    const val POLL_INTERVAL_MILLIS: Long = 15_000L
    const val FRESH_WINDOW_MILLIS: Long = 3L * POLL_INTERVAL_MILLIS

    fun freshWindowSeconds(ttlSeconds: Long): Long =
        maxOf(FRESH_WINDOW_MILLIS, ttlSeconds.coerceAtLeast(0L) * 1_000L) / 1_000L

    fun effectiveAgeSeconds(
        baseAgeSeconds: Int?,
        sourceUpdatedAtEpochMillis: Long?,
        nowMillis: Long,
    ): Int? {
        if (baseAgeSeconds == null) return null
        val baseline = baseAgeSeconds.coerceAtLeast(0)
        if (sourceUpdatedAtEpochMillis == null || sourceUpdatedAtEpochMillis <= 0L) {
            return baseline
        }
        val elapsedSeconds = (
            (nowMillis - sourceUpdatedAtEpochMillis).coerceAtLeast(0L) / 1_000L
            ).toInt()
        return maxOf(baseline, elapsedSeconds)
    }

    fun freshness(
        minutes: Int?,
        ageSeconds: Int?,
        fromCache: Boolean,
        ttlSeconds: Long,
        retained: Boolean = false,
    ): EtaFreshness {
        if (minutes == null) return EtaFreshness.HIDDEN
        if (fromCache) return EtaFreshness.PREVIOUS
        if (retained) return EtaFreshness.CURRENT
        val age = ageSeconds ?: return EtaFreshness.PREVIOUS
        return if (age.toLong() <= freshWindowSeconds(ttlSeconds)) {
            EtaFreshness.CURRENT
        } else {
            EtaFreshness.PREVIOUS
        }
    }
}
