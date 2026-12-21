package com.celllock.app.domain.model

/** A running Focus Mode block. */
data class FocusSession(
    val startedAtMillis: Long,
    val endsAtMillis: Long,
    val minutes: Int
) {
    fun remainingMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        (endsAtMillis - nowMillis).coerceAtLeast(0L)

    fun isOver(nowMillis: Long = System.currentTimeMillis()): Boolean = nowMillis >= endsAtMillis

    fun progress(nowMillis: Long = System.currentTimeMillis()): Float {
        val total = (endsAtMillis - startedAtMillis).coerceAtLeast(1L)
        return ((nowMillis - startedAtMillis).toFloat() / total).coerceIn(0f, 1f)
    }
}

sealed class FocusResult {
    abstract val minutes: Int

    data class Completed(override val minutes: Int, val xpEarned: Int) : FocusResult()
    data class Aborted(override val minutes: Int, val xpLost: Int, val minutesDone: Int) : FocusResult()
}

data class FocusHistoryEntry(
    val id: Long,
    val startedAtMillis: Long,
    val plannedMinutes: Int,
    val completed: Boolean,
    val xpDelta: Int
)

data class FocusStats(
    val completedSessions: Int = 0,
    val completedMinutes: Int = 0,
    val abortedSessions: Int = 0,
    val recent: List<FocusHistoryEntry> = emptyList()
)

object FocusRules {
    /** Any block from 5 min to 2 h, in 5-minute steps. */
    const val MIN_MINUTES = 5
    const val MAX_MINUTES = 120
    val DURATIONS: List<Int> = (MIN_MINUTES..MAX_MINUTES step 5).toList()

    /** (minutes, xp) anchors; XP is interpolated between them, so longer blocks pay more per minute. */
    private val XP_CURVE = listOf(0 to 0, 10 to 20, 15 to 40, 30 to 90, 45 to 150, 60 to 220, 90 to 350, 120 to 480)

    /** XP for finishing a block of [minutes]. */
    fun rewardXp(minutes: Int): Int {
        if (minutes <= 0) return 0
        val m = minutes.coerceAtMost(MAX_MINUTES)
        val upper = XP_CURVE.indexOfFirst { it.first >= m }
        if (upper <= 0) return XP_CURVE.first { it.first >= m }.second
        val (m0, x0) = XP_CURVE[upper - 1]
        val (m1, x1) = XP_CURVE[upper]
        return (x0 + (x1 - x0) * (m - m0).toDouble() / (m1 - m0)).let { kotlin.math.round(it).toInt() }
    }

    /** "45 min", "1 h", "1 h 30". */
    fun formatDuration(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60}"
    }

    /** Quitting early costs double what the block would have paid. */
    fun penaltyXp(minutes: Int): Int = rewardXp(minutes) * 2

    /** "23:41" or "1:02:05". */
    fun formatClock(millis: Long): String {
        val totalSeconds = ((millis + 999L) / 1000L).coerceAtLeast(0L)
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        return if (h > 0) String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(java.util.Locale.US, "%02d:%02d", m, s)
    }

    /** "23 min", "1 min", "menos de 1 min". */
    fun formatMinutesLeft(millis: Long): String {
        val minutes = ((millis + 59_999L) / 60_000L).toInt()
        return when {
            millis <= 0L -> "0 min"
            millis < 60_000L -> "menos de 1 min"
            else -> "$minutes min"
        }
    }
}
