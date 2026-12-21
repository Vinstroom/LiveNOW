package com.celllock.app.domain.model

import java.time.LocalDate
import kotlinx.coroutines.flow.distinctUntilChanged

object DateUtils {
    fun todayKey(): String = LocalDate.now().toString()
    fun yesterdayKey(): String = LocalDate.now().minusDays(1).toString()

    /**
     * Emits today's key and a new one when the day changes (checked every 30 s, so it also
     * catches midnight after doze or a manual clock change). Data flows that should follow
     * "today" build on this instead of capturing [todayKey] once.
     */
    val todayFlow: kotlinx.coroutines.flow.Flow<String> = kotlinx.coroutines.flow.flow {
        while (true) {
            emit(todayKey())
            kotlinx.coroutines.delay(30_000L)
        }
    }.distinctUntilChanged()
}

data class DailyTask(
    val id: Long = 0,
    val title: String,
    val description: String = "",
    val xpReward: Int = 15,
    val orderIndex: Int = 0,
    val isEnabled: Boolean = true,
    val isCompletedToday: Boolean = false,
    val isWeighInTask: Boolean = false,
    /** Daily goal, e.g. 2500 (ml). 0 = plain check-off task. */
    val targetAmount: Int = 0,
    /** How much one "dose" adds, e.g. 500 (ml). */
    val stepAmount: Int = 0,
    val unit: String = "",
    /** Sum of today's progress entries. */
    val progressToday: Int = 0,
    /** Set for the Alimentación reminder tasks (see [MealType]). */
    val mealType: String = ""
) {
    val isMealTask: Boolean
        get() = mealType.isNotBlank()

    val isQuantified: Boolean
        get() = targetAmount > 0

    val progressFraction: Float
        get() = if (targetAmount > 0) (progressToday.toFloat() / targetAmount).coerceIn(0f, 1f) else 0f

    val effectiveStep: Int
        get() = when {
            stepAmount > 0 -> stepAmount
            targetAmount > 0 -> (targetAmount / 5).coerceAtLeast(1)
            else -> 0
        }

    fun formatAmount(value: Int): String = formatQuantity(value, unit)

    val progressLabel: String
        get() {
            val inLiters = unit.trim().equals("ml", ignoreCase = true) && targetAmount >= 1000
            val done = if (inLiters) formatLiters(progressToday) else progressToday.toString()
            return "$done / ${formatAmount(targetAmount)}"
        }
}

/** 2500 ml → "2.5 L", 500 ml → "500 ml", 3 vasos → "3 vasos". */
fun formatQuantity(value: Int, unit: String, withUnit: Boolean = true): String {
    val u = unit.trim()
    if (u.equals("ml", ignoreCase = true) && value >= 1000) {
        val text = formatLiters(value)
        return if (withUnit) "$text L" else text
    }
    return if (withUnit && u.isNotEmpty()) "$value $u" else "$value"
}

/** 2500 → "2.5", 3000 → "3", 500 → "0.5" (ml expressed in liters). */
fun formatLiters(ml: Int): String =
    if (ml % 1000 == 0) "${ml / 1000}"
    else String.format(java.util.Locale.US, "%.2f", ml / 1000.0).trimEnd('0').trimEnd('.')

/** Result of adding a dose to a quantified task. */
data class TaskProgressUpdate(
    val task: DailyTask,
    val newTotal: Int,
    val newlyCompleted: Boolean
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
    val pairedScaleName: String = "",
    /** yyyy-MM-dd, "" if unknown. */
    val birthDate: String = ""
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
    val modelId: String = "mistral-5-flash",
    val mascotName: String = "Meek",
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

// ---------- Task alarms (recurring reminders) ----------

enum class AlarmResponse {
    /** Alarm rang today but hasn't been answered yet. */
    PENDING,
    YES,
    NO,
    SNOOZED
}

data class TaskAlarm(
    val id: Long = 0,
    val taskId: Long,
    val taskTitle: String = "",
    val hour: Int,
    val minute: Int,
    /** Bit 0 = Monday … bit 6 = Sunday (java.time.DayOfWeek.value - 1). */
    val daysMask: Int = EVERY_DAY_MASK,
    val promptText: String = "",
    val snoozeMinutes: Int = 10,
    val isEnabled: Boolean = true,
    val todayResponse: AlarmResponse? = null,
    val todaySnoozeCount: Int = 0,
    /** Amount added to the task's daily goal when answered "Sí" (0 = just tick the task). */
    val amount: Int = 0,
    val unit: String = "",
    /** See [com.celllock.app.alarms.AlarmSound]; "" = phone alarm tone. */
    val soundUri: String = "",
    val soundTitle: String = ""
) {
    val amountLabel: String
        get() = if (amount > 0) formatQuantity(amount, unit) else ""

    val timeLabel: String
        get() = String.format(java.util.Locale.US, "%02d:%02d", hour, minute)

    /** The question the mascot asks when the alarm rings. */
    val question: String
        get() = promptText.trim().ifBlank {
            if (amount > 0) "¿Ya hiciste tus $amountLabel de \"$taskTitle\"?"
            else "¿Ya hiciste \"$taskTitle\"?"
        }

    fun isScheduledOn(dayOfWeek: java.time.DayOfWeek): Boolean =
        daysMask and (1 shl (dayOfWeek.value - 1)) != 0

    companion object {
        const val EVERY_DAY_MASK = 0b1111111
        const val WEEKDAYS_MASK = 0b0011111
        const val WEEKEND_MASK = 0b1100000
    }
}
