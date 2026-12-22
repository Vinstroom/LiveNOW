package com.celllock.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.celllock.app.domain.model.Achievement
import com.celllock.app.domain.model.AiCoachConfig
import com.celllock.app.domain.model.AiCoachInsight
import com.celllock.app.domain.model.AlarmResponse
import com.celllock.app.domain.model.AppSessionLog
import com.celllock.app.domain.model.BodyProfile
import com.celllock.app.domain.model.CoachChatMessage
import com.celllock.app.domain.model.DailyTask
import com.celllock.app.domain.model.GateConfig
import com.celllock.app.domain.model.GateMessage
import com.celllock.app.domain.model.LockedApp
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.domain.model.TaskAlarm
import com.celllock.app.domain.model.UserProgress
import com.celllock.app.domain.model.WeightRecord

@Entity(tableName = "daily_tasks")
data class DailyTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val xpReward: Int = 15,
    val orderIndex: Int = 0,
    val isEnabled: Boolean = true,
    val isWeighInTask: Boolean = false,
    val targetAmount: Int = 0,
    val stepAmount: Int = 0,
    val unit: String = "",
    /** MealType id ("breakfast"…) for the Alimentación reminder tasks; "" = normal task. */
    val mealType: String = ""
)

/** One "dose" towards a quantified task (e.g. +500 ml of water). */
@Entity(
    tableName = "task_progress_entries",
    foreignKeys = [
        ForeignKey(
            entity = DailyTaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["taskId"]), Index(value = ["dateKey"])]
)
data class TaskProgressEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val dateKey: String,
    val amount: Int,
    val createdAtMillis: Long,
    val alarmId: Long?
)

/** Query projection: today's total per task. */
data class TaskProgressSum(
    val taskId: Long,
    val total: Int
)

@Entity(
    tableName = "daily_task_completions",
    primaryKeys = ["taskId", "dateKey"],
    foreignKeys = [
        ForeignKey(
            entity = DailyTaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["dateKey"]), Index(value = ["taskId"])]
)
data class DailyTaskCompletionEntity(
    val taskId: Long,
    val dateKey: String,
    val completedAtMillis: Long
)

@Entity(
    tableName = "daily_task_xp_claims",
    primaryKeys = ["taskId", "dateKey"],
    foreignKeys = [
        ForeignKey(
            entity = DailyTaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["dateKey"]), Index(value = ["taskId"])]
)
data class DailyTaskXpClaimEntity(
    val taskId: Long,
    val dateKey: String,
    val claimedAtMillis: Long
)

@Entity(
    tableName = "task_alarms",
    foreignKeys = [
        ForeignKey(
            entity = DailyTaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["taskId"])]
)
data class TaskAlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val hour: Int,
    val minute: Int,
    val daysMask: Int,
    val promptText: String,
    val snoozeMinutes: Int,
    val isEnabled: Boolean,
    val amount: Int = 0,
    val soundUri: String = "",
    val soundTitle: String = ""
)

/** One row per alarm per day holding the latest answer (Sí / No / Posponer). */
@Entity(
    tableName = "task_alarm_logs",
    primaryKeys = ["alarmId", "dateKey"],
    foreignKeys = [
        ForeignKey(
            entity = TaskAlarmEntity::class,
            parentColumns = ["id"],
            childColumns = ["alarmId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["dateKey"]), Index(value = ["alarmId"])]
)
data class TaskAlarmLogEntity(
    val alarmId: Long,
    val dateKey: String,
    val taskId: Long,
    val response: String,
    val respondedAtMillis: Long,
    val snoozeCount: Int
)

@Entity(tableName = "gate_messages")
data class GateMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val waitSeconds: Int = 5,
    val orderIndex: Int = 0,
    val isEnabled: Boolean = true
)

@Entity(tableName = "locked_apps")
data class LockedAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isEnabled: Boolean = true,
    val sessionLimitMinutes: Int = 10,
    val dailyLimitMinutes: Int = 60
)

@Entity(
    tableName = "daily_app_usage",
    primaryKeys = ["packageName", "dateKey"],
    indices = [Index(value = ["dateKey"])]
)
data class DailyAppUsageEntity(
    val packageName: String,
    val dateKey: String,
    val usedSeconds: Long = 0L
)

@Entity(
    tableName = "app_session_logs",
    indices = [Index(value = ["packageName", "dateKey"])]
)
data class AppSessionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val dateKey: String,
    val startedAtMillis: Long,
    val durationSeconds: Long,
    val resisted: Boolean,
    val xpAwarded: Boolean = false
)

@Entity(tableName = "gate_config")
data class GateConfigEntity(
    @PrimaryKey val id: Int = 1,
    val passwordHash: String = "",
    val passwordSalt: String = "",
    val isPasswordEnabled: Boolean = false,
    val passwordRepeatCount: Int = 2,
    val requireAllTasksToContinue: Boolean = false,
    val strictDailyLimit: Boolean = true,
    val defaultMessageWaitSeconds: Int = 5
)

@Entity(tableName = "user_progress")
data class UserProgressEntity(
    @PrimaryKey val id: Int = 1,
    val xp: Int = 0,
    val level: Int = 1,
    val currentStreakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val lastActiveDate: String = "",
    val totalResistedOpens: Int = 0,
    val totalTasksCompleted: Int = 0,
    val totalSessionsCompleted: Int = 0
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val iconName: String,
    val xpBonus: Int,
    val isUnlocked: Boolean = false,
    val unlockedAtMillis: Long? = null
)

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAtMillis: Long,
    val endedAtMillis: Long,
    val plannedMinutes: Int,
    val completed: Boolean,
    val xpDelta: Int,
    val dateKey: String
)

@Entity(tableName = "badge_unlocks", primaryKeys = ["categoryId", "level"])
data class BadgeUnlockEntity(
    val categoryId: String,
    val level: Int,
    val unlockedAtMillis: Long,
    val xpAwarded: Int,
    val seen: Boolean = false
)

@Entity(tableName = "body_profile")
data class BodyProfileEntity(
    @PrimaryKey val id: Int = 1,
    val heightCm: Float = 175f,
    val age: Int = 25,
    val isMale: Boolean = true,
    val isAthlete: Boolean = false,
    val targetWeightKg: Float? = null,
    val pairedScaleMac: String = "",
    val pairedScaleName: String = "",
    /** ISO date (yyyy-MM-dd); when set the age is derived from it. */
    val birthDate: String = ""
)

@Entity(
    tableName = "weight_records",
    indices = [Index(value = ["dateKey"]), Index(value = ["timestampMillis"])]
)
data class WeightRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val dateKey: String,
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

@Entity(tableName = "ai_coach_config")
data class AiCoachConfigEntity(
    @PrimaryKey val id: Int = 1,
    val mistralApiKey: String = "",
    val modelId: String = "mistral-5-flash",
    val mascotName: String = "Meek",
    val showMascotOnGate: Boolean = true
)

@Entity(tableName = "ai_coach_insights")
data class AiCoachInsightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val message: String,
    val mood: String = "HAPPY"
)

@Entity(tableName = "coach_chat_messages")
data class CoachChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val isUser: Boolean,
    val text: String,
    val timestampMillis: Long
)

// Domain <-> Entity mappers

fun DailyTaskEntity.toDomain(isCompletedToday: Boolean, progressToday: Int = 0): DailyTask = DailyTask(
    id = id,
    title = title,
    description = description,
    xpReward = xpReward,
    orderIndex = orderIndex,
    isEnabled = isEnabled,
    isCompletedToday = isCompletedToday,
    isWeighInTask = isWeighInTask,
    targetAmount = targetAmount,
    stepAmount = stepAmount,
    unit = unit,
    progressToday = progressToday,
    mealType = mealType
)

fun DailyTask.toEntity(): DailyTaskEntity = DailyTaskEntity(
    id = id,
    title = title,
    description = description,
    xpReward = xpReward,
    orderIndex = orderIndex,
    isEnabled = isEnabled,
    isWeighInTask = isWeighInTask,
    targetAmount = targetAmount.coerceAtLeast(0),
    stepAmount = stepAmount.coerceAtLeast(0),
    unit = unit.trim(),
    mealType = mealType
)

fun GateMessageEntity.toDomain(): GateMessage = GateMessage(
    id = id,
    text = text,
    waitSeconds = waitSeconds,
    orderIndex = orderIndex,
    isEnabled = isEnabled
)

fun GateMessage.toEntity(): GateMessageEntity = GateMessageEntity(
    id = id,
    text = text,
    waitSeconds = waitSeconds,
    orderIndex = orderIndex,
    isEnabled = isEnabled
)

fun LockedAppEntity.toDomain(usedTodaySeconds: Long): LockedApp = LockedApp(
    packageName = packageName,
    appName = appName,
    isEnabled = isEnabled,
    sessionLimitMinutes = sessionLimitMinutes,
    dailyLimitMinutes = dailyLimitMinutes,
    usedTodaySeconds = usedTodaySeconds
)

fun LockedApp.toEntity(): LockedAppEntity = LockedAppEntity(
    packageName = packageName,
    appName = appName,
    isEnabled = isEnabled,
    sessionLimitMinutes = sessionLimitMinutes,
    dailyLimitMinutes = dailyLimitMinutes
)

fun AppSessionLog.toEntity(): AppSessionLogEntity = AppSessionLogEntity(
    id = id,
    packageName = packageName,
    dateKey = dateKey,
    startedAtMillis = startedAtMillis,
    durationSeconds = durationSeconds,
    resisted = resisted
)

fun GateConfigEntity.toDomain(): GateConfig = GateConfig(
    passwordHash = passwordHash,
    passwordSalt = passwordSalt,
    isPasswordEnabled = isPasswordEnabled,
    passwordRepeatCount = passwordRepeatCount,
    requireAllTasksToContinue = requireAllTasksToContinue,
    strictDailyLimit = strictDailyLimit,
    defaultMessageWaitSeconds = defaultMessageWaitSeconds
)

fun GateConfig.toEntity(): GateConfigEntity = GateConfigEntity(
    id = 1,
    passwordHash = passwordHash,
    passwordSalt = passwordSalt,
    isPasswordEnabled = isPasswordEnabled,
    passwordRepeatCount = passwordRepeatCount,
    requireAllTasksToContinue = requireAllTasksToContinue,
    strictDailyLimit = strictDailyLimit,
    defaultMessageWaitSeconds = defaultMessageWaitSeconds
)

fun UserProgressEntity.toDomain(): UserProgress = UserProgress(
    xp = xp,
    level = level,
    currentStreakDays = currentStreakDays,
    bestStreakDays = bestStreakDays,
    lastActiveDate = lastActiveDate,
    totalResistedOpens = totalResistedOpens,
    totalTasksCompleted = totalTasksCompleted,
    totalSessionsCompleted = totalSessionsCompleted
)

fun UserProgress.toEntity(): UserProgressEntity = UserProgressEntity(
    id = 1,
    xp = xp,
    level = level,
    currentStreakDays = currentStreakDays,
    bestStreakDays = bestStreakDays,
    lastActiveDate = lastActiveDate,
    totalResistedOpens = totalResistedOpens,
    totalTasksCompleted = totalTasksCompleted,
    totalSessionsCompleted = totalSessionsCompleted
)

fun AchievementEntity.toDomain(): Achievement = Achievement(
    id = id,
    title = title,
    description = description,
    iconName = iconName,
    xpBonus = xpBonus,
    isUnlocked = isUnlocked,
    unlockedAtMillis = unlockedAtMillis
)

fun Achievement.toEntity(): AchievementEntity = AchievementEntity(
    id = id,
    title = title,
    description = description,
    iconName = iconName,
    xpBonus = xpBonus,
    isUnlocked = isUnlocked,
    unlockedAtMillis = unlockedAtMillis
)

fun BodyProfileEntity.toDomain(): BodyProfile = BodyProfile(
    heightCm = heightCm,
    age = com.celllock.app.domain.model.NutritionRules.ageFrom(birthDate) ?: age,
    birthDate = birthDate,
    isMale = isMale,
    isAthlete = isAthlete,
    targetWeightKg = targetWeightKg,
    pairedScaleMac = pairedScaleMac,
    pairedScaleName = pairedScaleName
)

fun BodyProfile.toEntity(): BodyProfileEntity = BodyProfileEntity(
    id = 1,
    heightCm = heightCm,
    age = age,
    isMale = isMale,
    isAthlete = isAthlete,
    targetWeightKg = targetWeightKg,
    pairedScaleMac = pairedScaleMac,
    pairedScaleName = pairedScaleName,
    birthDate = birthDate
)

fun WeightRecordEntity.toDomain(): WeightRecord = WeightRecord(
    id = id,
    timestampMillis = timestampMillis,
    dateKey = dateKey,
    weightKg = weightKg,
    impedanceOhm = impedanceOhm,
    bodyFatPercent = bodyFatPercent,
    muscleMassKg = muscleMassKg,
    musclePercent = musclePercent,
    waterPercent = waterPercent,
    boneMassKg = boneMassKg,
    bmi = bmi,
    visceralFat = visceralFat,
    bmrKcal = bmrKcal,
    source = source
)

fun WeightRecord.toEntity(): WeightRecordEntity = WeightRecordEntity(
    id = id,
    timestampMillis = timestampMillis,
    dateKey = dateKey,
    weightKg = weightKg,
    impedanceOhm = impedanceOhm,
    bodyFatPercent = bodyFatPercent,
    muscleMassKg = muscleMassKg,
    musclePercent = musclePercent,
    waterPercent = waterPercent,
    boneMassKg = boneMassKg,
    bmi = bmi,
    visceralFat = visceralFat,
    bmrKcal = bmrKcal,
    source = source
)

fun AiCoachConfigEntity.toDomain(): AiCoachConfig = AiCoachConfig(
    mistralApiKey = mistralApiKey,
    modelId = modelId,
    mascotName = mascotName,
    showMascotOnGate = showMascotOnGate
)

fun AiCoachConfig.toEntity(): AiCoachConfigEntity = AiCoachConfigEntity(
    id = 1,
    mistralApiKey = mistralApiKey,
    modelId = modelId,
    mascotName = mascotName,
    showMascotOnGate = showMascotOnGate
)

fun AiCoachInsightEntity.toDomain(): AiCoachInsight = AiCoachInsight(
    id = id,
    timestampMillis = timestampMillis,
    message = message,
    mood = runCatching { MascotMood.valueOf(mood) }.getOrDefault(MascotMood.HAPPY)
)

fun AiCoachInsight.toEntity(): AiCoachInsightEntity = AiCoachInsightEntity(
    id = id,
    timestampMillis = timestampMillis,
    message = message,
    mood = mood.name
)

fun CoachChatMessageEntity.toDomain(): CoachChatMessage = CoachChatMessage(
    id = id,
    isUser = isUser,
    text = text,
    timestampMillis = timestampMillis
)

fun CoachChatMessage.toEntity(): CoachChatMessageEntity = CoachChatMessageEntity(
    id = id,
    isUser = isUser,
    text = text,
    timestampMillis = timestampMillis
)

fun TaskAlarmEntity.toDomain(
    taskTitle: String,
    todayLog: TaskAlarmLogEntity?,
    unit: String = ""
): TaskAlarm = TaskAlarm(
    amount = amount,
    soundUri = soundUri,
    soundTitle = soundTitle,
    unit = unit,
    id = id,
    taskId = taskId,
    taskTitle = taskTitle,
    hour = hour,
    minute = minute,
    daysMask = daysMask,
    promptText = promptText,
    snoozeMinutes = snoozeMinutes,
    isEnabled = isEnabled,
    todayResponse = todayLog?.response?.let { raw ->
        AlarmResponse.entries.firstOrNull { it.name == raw }
    },
    todaySnoozeCount = todayLog?.snoozeCount ?: 0
)

fun TaskAlarm.toEntity(): TaskAlarmEntity = TaskAlarmEntity(
    id = id,
    taskId = taskId,
    hour = hour.coerceIn(0, 23),
    minute = minute.coerceIn(0, 59),
    daysMask = daysMask and TaskAlarm.EVERY_DAY_MASK,
    promptText = promptText.trim(),
    snoozeMinutes = snoozeMinutes.coerceIn(1, 120),
    isEnabled = isEnabled,
    amount = amount.coerceAtLeast(0),
    soundUri = soundUri,
    soundTitle = soundTitle
)


// ---------- Alimentación ----------

@Entity(tableName = "meals", indices = [Index(value = ["dateKey"])])
data class MealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateKey: String,
    val mealType: String,
    val loggedAtMillis: Long,
    val rawText: String,
    val comment: String,
    val aiParsed: Boolean
)

@Entity(
    tableName = "meal_items",
    foreignKeys = [
        ForeignKey(
            entity = MealEntity::class,
            parentColumns = ["id"],
            childColumns = ["mealId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["mealId"])]
)
data class MealItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mealId: Long,
    val name: String,
    val quantity: Double,
    val unit: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val sugar: Double,
    val fiber: Double,
    val recognized: Boolean = true,
    /** Micronutrients, see [com.celllock.app.domain.model.Micronutrient.encode]. */
    val micros: String = ""
)

/** Query projection: meal item joined with its meal's date and type. */
data class MealItemRow(
    val id: Long,
    val mealId: Long,
    val name: String,
    val quantity: Double,
    val unit: String,
    val grams: Double,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val sugar: Double,
    val fiber: Double,
    val recognized: Boolean,
    val micros: String = ""
)

/** Query projection: calories per day. */
data class DailyKcalRow(
    val dateKey: String,
    val kcal: Double
)

// ---------- Uso del teléfono (todas las apps) ----------

@Entity(tableName = "app_usage_daily", primaryKeys = ["dateKey", "packageName"], indices = [Index(value = ["dateKey"])])
data class AppUsageDailyEntity(
    val dateKey: String,
    val packageName: String,
    val appName: String,
    val category: String,
    val foregroundMs: Long,
    val launches: Int
)

@Entity(tableName = "usage_day_summary")
data class UsageDaySummaryEntity(
    @PrimaryKey val dateKey: String,
    val totalMs: Long,
    val unlocks: Int,
    val launches: Int,
    /** 24 comma-separated millisecond buckets (00h … 23h). */
    val hourlyCsv: String,
    val syncedAtMillis: Long
)
