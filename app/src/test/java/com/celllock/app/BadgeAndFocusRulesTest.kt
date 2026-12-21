package com.celllock.app

import com.celllock.app.domain.model.BadgeCategory
import com.celllock.app.domain.model.BadgeMetrics
import com.celllock.app.domain.model.BadgeRules
import com.celllock.app.domain.model.BadgeStatus
import com.celllock.app.domain.model.BadgeTier
import com.celllock.app.domain.model.FocusRules
import com.celllock.app.domain.model.FocusSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BadgeAndFocusRulesTest {

    @Test
    fun `ten league ranks from Hierro to Retador`() {
        assertEquals(10, BadgeTier.entries.size)
        assertEquals("Hierro", BadgeTier.forLevel(1)?.displayName)
        assertEquals("Retador", BadgeTier.forLevel(10)?.displayName)
        assertNull(BadgeTier.forLevel(0))
        assertEquals("Focus Mode III", BadgeCategory.FOCUS.rankTitle(3))
    }

    @Test
    fun `every category climbs with strictly growing thresholds`() {
        BadgeCategory.entries.forEach { category ->
            assertEquals(category.name, 10, category.thresholds.size)
            assertEquals(category.name, category.thresholds.sorted(), category.thresholds)
            assertEquals(category.name, category.thresholds.size, category.thresholds.toSet().size)
        }
    }

    @Test
    fun `focus minutes map to ranks`() {
        assertEquals(0, BadgeCategory.FOCUS.levelFor(14))
        assertEquals(1, BadgeCategory.FOCUS.levelFor(15))
        assertEquals(2, BadgeCategory.FOCUS.levelFor(60))
        assertEquals(3, BadgeCategory.FOCUS.levelFor(200))
        assertEquals(10, BadgeCategory.FOCUS.levelFor(50_000))
    }

    @Test
    fun `newly reached unlocks every skipped rank once`() {
        val metrics = BadgeMetrics(focusMinutes = 160, level = 1)
        val first = BadgeRules.newlyReached(metrics, emptySet())
        assertEquals(
            listOf(BadgeTier.IRON, BadgeTier.BRONZE, BadgeTier.SILVER),
            first.filter { it.first == BadgeCategory.FOCUS }.map { it.second }
        )
        val already = first.map { it.first to it.second.level }.toSet()
        assertTrue(BadgeRules.newlyReached(metrics, already).isEmpty())
    }

    @Test
    fun `status progress towards the next rank`() {
        val status = BadgeStatus(BadgeCategory.FOCUS, value = 105, level = 2, unlocks = emptyList())
        assertEquals(BadgeTier.SILVER, status.nextTier)
        assertEquals(150, status.nextThreshold)
        assertEquals(0.5f, status.progressToNext, 0.001f)
        assertFalse(status.isMaxed)
        assertEquals("45 min de Focus", BadgeCategory.FOCUS.amountLabel(45))
        assertEquals("1 pesaje", BadgeCategory.BODY.amountLabel(1))
    }

    @Test
    fun `quitting focus costs double the reward`() {
        val anchors = listOf(15, 30, 45, 60)
        assertEquals(listOf(40, 90, 150, 220), anchors.map { FocusRules.rewardXp(it) })
        assertEquals(listOf(80, 180, 300, 440), anchors.map { FocusRules.penaltyXp(it) })
    }

    @Test
    fun `focus allows 5 min to 2 h with growing reward`() {
        assertEquals(5, FocusRules.DURATIONS.first())
        assertEquals(120, FocusRules.DURATIONS.last())
        assertEquals(24, FocusRules.DURATIONS.size)
        val rewards = FocusRules.DURATIONS.map { FocusRules.rewardXp(it) }
        assertEquals(rewards.sorted(), rewards)
        assertEquals(480, FocusRules.rewardXp(120))
        assertEquals(10, FocusRules.rewardXp(5))
        assertEquals("1 h 30", FocusRules.formatDuration(90))
        assertEquals("2 h", FocusRules.formatDuration(120))
    }

    @Test
    fun `focus clock and remaining text`() {
        assertEquals("23:41", FocusRules.formatClock(23 * 60_000L + 41_000L))
        assertEquals("1:00:00", FocusRules.formatClock(60 * 60_000L))
        assertEquals("23 min", FocusRules.formatMinutesLeft(22 * 60_000L + 10_000L))
        assertEquals("menos de 1 min", FocusRules.formatMinutesLeft(30_000L))
        val session = FocusSession(startedAtMillis = 0L, endsAtMillis = 1_000L, minutes = 15)
        assertEquals(0.5f, session.progress(500L), 0.001f)
        assertTrue(session.isOver(1_000L))
        assertEquals(0L, session.remainingMillis(5_000L))
    }
}
