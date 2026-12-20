package com.celllock.app.domain.model

import java.time.LocalDate

object DateUtils {
    fun todayKey(): String = LocalDate.now().toString()
    fun yesterdayKey(): String = LocalDate.now().minusDays(1).toString()
}

data class DailyTask(
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val xpReward: Int = 15,
    val orderIndex: Int = 0,
    val isEnabled: Boolean = true,
    val isCompletedToday: Boolean = false,
    val isWeighInTask: Boolean = false
)

data class GateMessage(
    val id: Long = 0,
    val text: String,
    val waitSeconds: Int = 5,
    val orderIndex: Int = 0,
    val isEnabled: Boolean = true
)

data class LockedApp(
    val packageName: String,
    val appName: String,
    val isEnabled: Boolean = true,
    val sessionLimitMinutes: Int = 10,
    val dailyLimitMinutes: Int = 60,
    val usedTodaySeconds: Long = 0L
) {
    val dailyLimitSeconds: Long
        get() = dailyLimitMinutes * 60L

    val sessionLimitSeconds: Long
        get() = sessionLimitMinutes * 60L

    val remainingTodaySeconds: Long
        get() = (dailyLimitSeconds - usedTodaySeconds).coerceAtLeast(0L)

    val isDailyLimitReached: Boolean
        get() = dailyLimitMinutes > 0 && usedTodaySeconds >= dailyLimitSeconds
}

data class GateConfig(
    val passwordHash: String = "",
    val passwordSalt: String = "",
    val isPasswordEnabled: Boolean = false,
    val passwordRepeatCount: Int = 2,
    val requireAllTasksToContinue: Boolean = false,
    val strictDailyLimit: Boolean = true,
    val defaultMessageWaitSeconds: Int = 5
)

data class UserProgress(
    val xp: Int = 0,
    val level: Int = 1,
    val currentStreakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val lastActiveDate: String = "",
    val totalResistedOpens: Int = 0,
    val totalTasksCompleted: Int = 0,
    val totalSessionsCompleted: Int = 0
)

data class Achievement(
    val id: String,
    val title: String,
    val description: String,
    val iconName: String,
    val xpBonus: Int,
    val isUnlocked: Boolean,
    val unlockedAtMillis: Long? = null
)

data class ActiveSessionState(
    val packageName: String,
    val appName: String,
    val sessionRemainingSeconds: Long,
    val sessionTotalSeconds: Long,
    val dailyRemainingSeconds: Long,
    val dailyTotalSeconds: Long,
    val isExpired: Boolean = false
)

enum class GateTriggerReason {
    APP_OPEN,
    SESSION_EXPIRED,
    DAILY_LIMIT_REACHED,
    DEMO_PREVIEW
}

data class AppSessionLog(
    val id: Long = 0,
    val packageName: String,
    val dateKey: String = DateUtils.todayKey(),
    val startedAtMillis: Long = System.currentTimeMillis(),
    val durationSeconds: Long = 0L,
    val resisted: Boolean = false
)

data class InstalledAppInfo(
    val packageName: String,
    val appName: String
)

data class BodyProfile(
    val heightCm: Float = 175f,
    val age: Int = 25,
    val isMale: Boolean = true,
    val isAthlete: Boolean = false,
    val targetWeightKg: Float? = null,
    val pairedScaleMac: String = "",
    val pairedScaleName: String = ""
)

data class WeightRecord(
    val id: Long = 0,
    val timestampMillis: Long = System.currentTimeMillis(),
    val dateKey: String = DateUtils.todayKey(),
    val weightKg: Double,
    val impedanceOhm: Double = 0.0,
    val bodyFatPercent: Double = 0.0,
    val muscleMassKg: Double = 0.0,
    val musclePercent: Double = 0.0,
    val waterPercent: Double = 0.0,
    val boneMassKg: Double = 0.0,
    val bmi: Double = 0.0,
    val visceralFat: Int = 0,
    val bmrKcal: Int = 0,
    val source: String = "BLE"
)

data class AiCoachConfig(
    val mistralApiKey: String = "",
    val modelId: String = "deepseek-v4.1-flash-1017",
    val mascotName: String = "Bit",
    val showMascotOnGate: Boolean = true
)

enum class MascotMood {
    HAPPY,
    PROUD,
    THINKING,
    STRICT,
    CHEERING,
    SLEEPY
}

data class AiCoachInsight(
    val id: Long = 0,
    val timestampMillis: Long = System.currentTimeMillis(),
    val message: String,
    val mood: MascotMood = MascotMood.HAPPY
)

data class CoachChatMessage(
    val id: Long = 0,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis()
)
