package com.celllock.app.usage

/** Minimal copy of an android.app.usage.UsageEvents.Event, so the math is unit-testable. */
data class RawUsageEvent(
    val type: Int,
    val packageName: String,
    val timestamp: Long
)

data class AppDayUsage(
    val packageName: String,
    val foregroundMs: Long,
    val launches: Int
)

data class DayUsage(
    val apps: List<AppDayUsage>,
    val unlocks: Int,
    /** 24 buckets of foreground milliseconds (00h … 23h). */
    val hourlyMs: LongArray
) {
    val totalMs: Long get() = apps.sumOf { it.foregroundMs }
    val launches: Int get() = apps.sumOf { it.launches }
}

/**
 * Rebuilds per-app screen time for one day from raw usage events.
 *
 * - An app is "in front" from ACTIVITY_RESUMED until another package resumes, the screen
 *   turns off or the device shuts down. ACTIVITY_PAUSED/STOPPED just mark when it stopped
 *   (used if nothing else comes before the screen goes off).
 * - Activities of the same package switching between themselves don't count as new launches.
 * - Time is clipped to [dayStart, dayEnd) so an app open across midnight is split correctly
 *   (pass events from a few hours before [dayStart]).
 * - [excluded] packages (launcher, System UI) take the foreground but aren't counted.
 */
object UsageComputation {
    const val ACTIVITY_RESUMED = 1
    const val ACTIVITY_PAUSED = 2
    const val SCREEN_INTERACTIVE = 15
    const val SCREEN_NON_INTERACTIVE = 16
    const val KEYGUARD_HIDDEN = 18
    const val ACTIVITY_STOPPED = 23
    const val DEVICE_SHUTDOWN = 26

    private const val HOUR_MS = 3_600_000L

    fun compute(
        events: List<RawUsageEvent>,
        dayStart: Long,
        dayEnd: Long,
        now: Long,
        excluded: Set<String>
    ): DayUsage {
        val totals = HashMap<String, Long>()
        val launches = HashMap<String, Int>()
        val hourly = LongArray(24)
        var unlocks = 0

        var current: String? = null
        var currentStart = 0L
        var pausedAt: Long? = null

        fun close(end: Long) {
            val pkg = current ?: return
            val from = maxOf(currentStart, dayStart)
            val to = minOf(end, dayEnd)
            if (to > from && pkg !in excluded) {
                totals[pkg] = (totals[pkg] ?: 0L) + (to - from)
                var t = from
                while (t < to) {
                    val hour = ((t - dayStart) / HOUR_MS).toInt().coerceIn(0, 23)
                    val bucketEnd = minOf(dayStart + (hour + 1) * HOUR_MS, to)
                    hourly[hour] += bucketEnd - t
                    t = if (bucketEnd > t) bucketEnd else to
                }
            }
            current = null
            pausedAt = null
        }

        for (e in events.sortedBy { it.timestamp }) {
            if (e.timestamp >= dayEnd) break
            when (e.type) {
                ACTIVITY_RESUMED -> {
                    if (current == e.packageName) {
                        pausedAt = null
                    } else {
                        close(pausedAt ?: e.timestamp)
                        current = e.packageName
                        currentStart = e.timestamp
                        pausedAt = null
                        if (e.timestamp >= dayStart && e.packageName !in excluded) {
                            launches[e.packageName] = (launches[e.packageName] ?: 0) + 1
                        }
                    }
                }
                ACTIVITY_PAUSED, ACTIVITY_STOPPED -> {
                    if (current == e.packageName && pausedAt == null) pausedAt = e.timestamp
                }
                SCREEN_NON_INTERACTIVE, DEVICE_SHUTDOWN -> close(pausedAt ?: e.timestamp)
                KEYGUARD_HIDDEN -> if (e.timestamp >= dayStart) unlocks++
            }
        }
        close(pausedAt ?: minOf(now, dayEnd))

        val apps = (totals.keys + launches.keys).toSet().map { pkg ->
            AppDayUsage(pkg, totals[pkg] ?: 0L, launches[pkg] ?: 0)
        }.filter { it.foregroundMs >= 1_000L }
            .sortedByDescending { it.foregroundMs }
        return DayUsage(apps = apps, unlocks = unlocks, hourlyMs = hourly)
    }
}
