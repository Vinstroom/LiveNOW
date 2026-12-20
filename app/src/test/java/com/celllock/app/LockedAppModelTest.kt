package com.celllock.app

import com.celllock.app.domain.model.LockedApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockedAppModelTest {

    @Test
    fun secondsConversion_matchesMinutes() {
        val app = LockedApp(
            packageName = "com.instagram.android",
            appName = "Instagram",
            sessionLimitMinutes = 10,
            dailyLimitMinutes = 60,
            usedTodaySeconds = 0L
        )

        assertEquals(600L, app.sessionLimitSeconds)
        assertEquals(3600L, app.dailyLimitSeconds)
    }

    @Test
    fun remainingTodaySeconds_clampsAtZero() {
        val partiallyUsed = LockedApp(
            packageName = "com.zhiliaoapp.musically",
            appName = "TikTok",
            sessionLimitMinutes = 5,
            dailyLimitMinutes = 30,
            usedTodaySeconds = 600L
        )
        assertEquals(1200L, partiallyUsed.remainingTodaySeconds)
        assertFalse(partiallyUsed.isDailyLimitReached)

        val overLimit = partiallyUsed.copy(usedTodaySeconds = 2000L)
        assertEquals(0L, overLimit.remainingTodaySeconds)
        assertTrue(overLimit.isDailyLimitReached)
    }

    @Test
    fun isDailyLimitReached_falseWhenDailyLimitIsZero() {
        val unlimited = LockedApp(
            packageName = "com.example.app",
            appName = "Example",
            sessionLimitMinutes = 10,
            dailyLimitMinutes = 0,
            usedTodaySeconds = 9999L
        )

        assertFalse(unlimited.isDailyLimitReached)
        assertEquals(0L, unlimited.remainingTodaySeconds)
    }
}
