package com.celllock.app

import com.celllock.app.data.gamification.GamificationEngine
import com.celllock.app.domain.model.Achievement
import com.celllock.app.domain.model.UserProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GamificationEngineTest {

    @Test
    fun xpForLevel_matchesExpectedCurve() {
        assertEquals(0, GamificationEngine.xpForLevel(0))
        assertEquals(0, GamificationEngine.xpForLevel(1))
        assertEquals(100, GamificationEngine.xpForLevel(2))
        assertEquals(300, GamificationEngine.xpForLevel(3))
        assertEquals(600, GamificationEngine.xpForLevel(4))
        assertEquals(1000, GamificationEngine.xpForLevel(5))
    }

    @Test
    fun levelForXp_handlesBoundariesCorrectly() {
        assertEquals(1, GamificationEngine.levelForXp(-10))
        assertEquals(1, GamificationEngine.levelForXp(0))
        assertEquals(1, GamificationEngine.levelForXp(99))
        assertEquals(2, GamificationEngine.levelForXp(100))
        assertEquals(2, GamificationEngine.levelForXp(299))
        assertEquals(3, GamificationEngine.levelForXp(300))
        assertEquals(4, GamificationEngine.levelForXp(600))
        assertEquals(5, GamificationEngine.levelForXp(1250))
    }

    @Test
    fun xpProgressInCurrentLevel_computesClampedFraction() {
        val startL1 = UserProgress(xp = 0, level = 1)
        assertEquals(0f, GamificationEngine.xpProgressInCurrentLevel(startL1), 0.0001f)

        val midL1 = UserProgress(xp = 50, level = 1)
        assertEquals(0.5f, GamificationEngine.xpProgressInCurrentLevel(midL1), 0.0001f)

        val midL2 = UserProgress(xp = 200, level = 2) // L2 spans 100..300
        assertEquals(0.5f, GamificationEngine.xpProgressInCurrentLevel(midL2), 0.0001f)

        val overflow = UserProgress(xp = 500, level = 2)
        assertEquals(1f, GamificationEngine.xpProgressInCurrentLevel(overflow), 0.0001f)
    }

    @Test
    fun applyActivityAndXp_handlesStreakStartContinueSameDayAndBreak() {
        val initial = UserProgress()

        // First activity ever starts streak at 1
        val day1 = GamificationEngine.applyActivityAndXp(
            current = initial,
            addedXp = 25,
            todayKey = "2026-05-01",
            yesterdayKey = "2026-04-30",
            resistedDelta = 1
        )
        assertEquals(1, day1.currentStreakDays)
        assertEquals(1, day1.bestStreakDays)
        assertEquals("2026-05-01", day1.lastActiveDate)
        assertEquals(25, day1.xp)
        assertEquals(1, day1.totalResistedOpens)

        // Same day keeps streak at 1
        val day1Again = GamificationEngine.applyActivityAndXp(
            current = day1,
            addedXp = 80,
            todayKey = "2026-05-01",
            yesterdayKey = "2026-04-30",
            tasksDelta = 1
        )
        assertEquals(1, day1Again.currentStreakDays)
        assertEquals(1, day1Again.bestStreakDays)
        assertEquals(105, day1Again.xp)
        assertEquals(2, day1Again.level)
        assertEquals(1, day1Again.totalTasksCompleted)

        // Next day increments streak to 2
        val day2 = GamificationEngine.applyActivityAndXp(
            current = day1Again,
            addedXp = 10,
            todayKey = "2026-05-02",
            yesterdayKey = "2026-05-01",
            sessionsDelta = 1
        )
        assertEquals(2, day2.currentStreakDays)
        assertEquals(2, day2.bestStreakDays)
        assertEquals(1, day2.totalSessionsCompleted)

        // Gap of more than 1 day resets current streak to 1 while preserving bestStreakDays
        val afterBreak = GamificationEngine.applyActivityAndXp(
            current = day2,
            addedXp = 20,
            todayKey = "2026-05-05",
            yesterdayKey = "2026-05-04"
        )
        assertEquals(1, afterBreak.currentStreakDays)
        assertEquals(2, afterBreak.bestStreakDays)
        assertEquals("2026-05-05", afterBreak.lastActiveDate)
    }

    @Test
    fun evaluateNewlyUnlockedAchievements_unlocksOnlyEligibleLockedAchievements() {
        val achievements = listOf(
            Achievement("first_resist", "Primer Escudo", "", "shield", 50, isUnlocked = false),
            Achievement("resist_5", "Mente de Acero", "", "bolt", 100, isUnlocked = false),
            Achievement("resist_20", "Maestro del Foco", "", "trophy", 250, isUnlocked = false),
            Achievement("first_task", "Primer Paso", "", "check_circle", 30, isUnlocked = true, unlockedAtMillis = 100L),
            Achievement("tasks_10", "Imparable", "", "star", 120, isUnlocked = false),
            Achievement("streak_3", "Racha de Fuego", "", "local_fire_department", 150, isUnlocked = false)
        )
        val progress = UserProgress(
            totalResistedOpens = 5,
            totalTasksCompleted = 10,
            currentStreakDays = 3
        )

        val unlocked = GamificationEngine.evaluateNewlyUnlockedAchievements(
            progress = progress,
            existing = achievements,
            nowMillis = 9999L
        )
        val unlockedIds = unlocked.map { it.id }.toSet()

        assertEquals(setOf("first_resist", "resist_5", "tasks_10", "streak_3"), unlockedIds)
        assertTrue(unlocked.all { it.isUnlocked && it.unlockedAtMillis == 9999L })
    }

    @Test
    fun isResistXpEligible_enforcesPerAppCooldownAndDailyCap() {
        val baseTime = 1_000_000_000L

        // First resist ever is eligible
        assertTrue(GamificationEngine.isResistXpEligible(baseTime, null, 0))

        // Immediately repeating within 15 min cooldown is rejected
        assertFalse(
            GamificationEngine.isResistXpEligible(
                nowMillis = baseTime + 60_000L,
                lastRewardedForAppMillis = baseTime,
                rewardedTodayCount = 1
            )
        )

        // After 15 minutes cooldown passes, eligible again if below daily cap
        assertTrue(
            GamificationEngine.isResistXpEligible(
                nowMillis = baseTime + GamificationEngine.RESIST_XP_COOLDOWN_MS,
                lastRewardedForAppMillis = baseTime,
                rewardedTodayCount = 1
            )
        )

        // Reaching daily cap blocks XP even for a fresh app with no cooldown
        assertFalse(
            GamificationEngine.isResistXpEligible(
                nowMillis = baseTime + GamificationEngine.RESIST_XP_COOLDOWN_MS * 2,
                lastRewardedForAppMillis = null,
                rewardedTodayCount = GamificationEngine.MAX_REWARDED_RESISTS_PER_DAY
            )
        )
    }
}
