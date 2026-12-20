package com.celllock.app.data.gamification

import com.celllock.app.domain.model.Achievement
import com.celllock.app.domain.model.UserProgress

object GamificationEngine {
    const val XP_RESISTED_OPEN = 25
    const val XP_SESSION_COMPLETED = 10
    const val RESIST_XP_COOLDOWN_MS = 15L * 60L * 1000L // 15 minutes per app
    const val MAX_REWARDED_RESISTS_PER_DAY = 5

    fun isResistXpEligible(
        nowMillis: Long,
        lastRewardedForAppMillis: Long?,
        rewardedTodayCount: Int
    ): Boolean {
        if (rewardedTodayCount >= MAX_REWARDED_RESISTS_PER_DAY) return false
        if (lastRewardedForAppMillis != null && (nowMillis - lastRewardedForAppMillis) < RESIST_XP_COOLDOWN_MS) {
            return false
        }
        return true
    }

    /**
     * Cumulative XP required to reach [level].
     * Level 1 = 0, Level 2 = 100, Level 3 = 300, Level 4 = 600, Level 5 = 1000, ...
     */
    fun xpForLevel(level: Int): Int {
        if (level <= 1) return 0
        return 50 * (level - 1) * level
    }

    fun levelForXp(xp: Int): Int {
        if (xp <= 0) return 1
        var level = 1
        while (xp >= xpForLevel(level + 1)) {
            level++
        }
        return level
    }

    fun xpProgressInCurrentLevel(progress: UserProgress): Float {
        val currentLevel = progress.level.coerceAtLeast(1)
        val levelStart = xpForLevel(currentLevel)
        val nextLevelStart = xpForLevel(currentLevel + 1)
        val span = (nextLevelStart - levelStart).coerceAtLeast(1)
        return ((progress.xp - levelStart).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }

    fun applyActivityAndXp(
        current: UserProgress,
        addedXp: Int,
        todayKey: String,
        yesterdayKey: String,
        resistedDelta: Int = 0,
        tasksDelta: Int = 0,
        sessionsDelta: Int = 0
    ): UserProgress {
        val newXp = (current.xp + addedXp.coerceAtLeast(0)).coerceAtLeast(0)
        val newLevel = levelForXp(newXp)

        val newStreak = when (current.lastActiveDate) {
            todayKey -> current.currentStreakDays.coerceAtLeast(1)
            yesterdayKey -> current.currentStreakDays.coerceAtLeast(0) + 1
            else -> 1
        }
        val newBestStreak = maxOf(current.bestStreakDays, newStreak)

        return current.copy(
            xp = newXp,
            level = newLevel,
            currentStreakDays = newStreak,
            bestStreakDays = newBestStreak,
            lastActiveDate = todayKey,
            totalResistedOpens = (current.totalResistedOpens + resistedDelta).coerceAtLeast(0),
            totalTasksCompleted = (current.totalTasksCompleted + tasksDelta).coerceAtLeast(0),
            totalSessionsCompleted = (current.totalSessionsCompleted + sessionsDelta).coerceAtLeast(0)
        )
    }

    fun evaluateNewlyUnlockedAchievements(
        progress: UserProgress,
        existing: List<Achievement>,
        nowMillis: Long
    ): List<Achievement> {
        return existing.filter { achievement ->
            !achievement.isUnlocked && meetsAchievementRequirement(achievement.id, progress)
        }.map { achievement ->
            achievement.copy(
                isUnlocked = true,
                unlockedAtMillis = nowMillis
            )
        }
    }

    private fun meetsAchievementRequirement(id: String, progress: UserProgress): Boolean {
        return when (id) {
            "first_resist" -> progress.totalResistedOpens >= 1
            "resist_5" -> progress.totalResistedOpens >= 5
            "resist_20" -> progress.totalResistedOpens >= 20
            "first_task" -> progress.totalTasksCompleted >= 1
            "tasks_10" -> progress.totalTasksCompleted >= 10
            "streak_3" -> progress.currentStreakDays >= 3
            else -> false
        }
    }
}
