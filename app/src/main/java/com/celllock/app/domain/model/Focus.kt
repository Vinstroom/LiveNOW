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
    val DURATIONS = listOf(15, 30, 45, 60)

    /** XP for finishing a block: longer blocks pay more per minute. */
    fun rewardXp(minutes: Int): Int = when {
        minutes >= 60 -> 220
        minutes >= 45 -> 150
        minutes >= 30 -> 90
        minutes >= 15 -> 40
        else -> (minutes * 2).coerceAtLeast(0)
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
