package com.celllock.app.domain.repository

import com.celllock.app.domain.model.Achievement
import com.celllock.app.domain.model.AiCoachConfig
import com.celllock.app.domain.model.AiCoachInsight
import com.celllock.app.domain.model.AlarmResponse
import com.celllock.app.domain.model.AppSessionLog
import com.celllock.app.domain.model.BodyProfile
import com.celllock.app.domain.model.CoachChatMessage
import com.celllock.app.domain.model.DailyTask
import com.celllock.app.domain.model.DateUtils
import com.celllock.app.domain.model.GateConfig
import com.celllock.app.domain.model.GateMessage
import com.celllock.app.domain.model.LockedApp
import com.celllock.app.domain.model.TaskAlarm
import com.celllock.app.domain.model.TaskProgressUpdate
import com.celllock.app.domain.model.UserProgress
import com.celllock.app.domain.model.WeightRecord
import kotlinx.coroutines.flow.Flow

interface DailyTaskRepository {
    /** null = follow "today", switching automatically at midnight. */
    fun observeTasksForDate(dateKey: String? = null): Flow<List<DailyTask>>
    suspend fun getEnabledTasksForDate(dateKey: String = DateUtils.todayKey()): List<DailyTask>
    suspend fun upsertTask(task: DailyTask): Long
    suspend fun deleteTask(taskId: Long)
    suspend fun toggleTaskCompletion(taskId: Long, dateKey: String = DateUtils.todayKey()): Boolean
    suspend fun markWeighInTaskCompletedToday(dateKey: String = DateUtils.todayKey()): DailyTask?
    suspend fun getTask(taskId: Long, dateKey: String = DateUtils.todayKey()): DailyTask?

    /** Marks the task done for [dateKey] (idempotent). Returns true only if it was newly completed. */
    suspend fun markTaskCompleted(taskId: Long, dateKey: String = DateUtils.todayKey()): Boolean

    /**
     * Adds a dose (e.g. +500 ml) to a quantified task. When today's total reaches the goal the
     * task is marked completed and [TaskProgressUpdate.newlyCompleted] is true.
     */
    suspend fun addProgress(
        taskId: Long,
        amount: Int,
        dateKey: String = DateUtils.todayKey(),
        alarmId: Long? = null
    ): TaskProgressUpdate?

    /** Removes today's last dose; un-completes the task if it falls below the goal. */
    suspend fun undoLastProgress(taskId: Long, dateKey: String = DateUtils.todayKey())
    suspend fun reorderTasks(orderedIds: List<Long>)
}

interface GateMessageRepository {
    fun observeMessages(): Flow<List<GateMessage>>
    suspend fun getEnabledMessages(): List<GateMessage>
    suspend fun upsertMessage(message: GateMessage): Long
    suspend fun deleteMessage(messageId: Long)
    suspend fun reorderMessages(orderedIds: List<Long>)
}

interface LockedAppRepository {
    /** null = follow "today" (daily usage resets at midnight). */
    fun observeLockedApps(dateKey: String? = null): Flow<List<LockedApp>>
    suspend fun getLockedApp(packageName: String, dateKey: String = DateUtils.todayKey()): LockedApp?
    suspend fun upsertLockedApp(app: LockedApp)
    suspend fun deleteLockedApp(packageName: String)
    suspend fun setAppEnabled(packageName: String, enabled: Boolean)
    suspend fun updateLimits(packageName: String, sessionLimitMinutes: Int, dailyLimitMinutes: Int)
    suspend fun addUsageSeconds(packageName: String, deltaSeconds: Long, dateKey: String = DateUtils.todayKey())
    suspend fun getUsageSecondsToday(packageName: String, dateKey: String = DateUtils.todayKey()): Long
    suspend fun recordSessionLog(log: AppSessionLog)
}

interface GateConfigRepository {
    fun observeConfig(): Flow<GateConfig>
    suspend fun getConfig(): GateConfig
    suspend fun updateConfig(config: GateConfig)
    suspend fun setPassword(rawPassword: String)
    suspend fun clearPassword()
    suspend fun verifyPassword(input: String): Boolean
}

interface GamificationRepository {
    fun observeProgress(): Flow<UserProgress>
    fun observeAchievements(): Flow<List<Achievement>>
    suspend fun getProgress(): UserProgress
    suspend fun awardTaskXp(xp: Int): UserProgress
    suspend fun awardTaskXpOnce(taskId: Long, xp: Int, dateKey: String = DateUtils.todayKey()): Int
    suspend fun canEarnResistXp(packageName: String, dateKey: String = DateUtils.todayKey()): Boolean
    suspend fun recordResistedOpen(packageName: String): UserProgress
    suspend fun recordSessionCompleted(): UserProgress
    /** Extra XP (Focus Mode, badges). Counts as activity for the streak. */
    suspend fun awardBonusXp(xp: Int): UserProgress
    /** Takes XP away (quitting Focus Mode early). Never below 0; returns how much was removed. */
    suspend fun deductXp(amount: Int): Int
    fun xpForLevel(level: Int): Int
    fun xpForNextLevel(level: Int): Int
    fun xpProgressInCurrentLevel(progress: UserProgress): Float
}

interface ScaleRepository {
    fun observeProfile(): Flow<BodyProfile>
    suspend fun getProfile(): BodyProfile
    suspend fun updateProfile(profile: BodyProfile)
    fun observeWeightRecords(): Flow<List<WeightRecord>>
    suspend fun getRecentWeightRecords(limit: Int = 30): List<WeightRecord>
    suspend fun saveWeightRecord(record: WeightRecord): Long
    suspend fun deleteWeightRecord(recordId: Long)
    suspend fun hasWeighedInForDate(dateKey: String = DateUtils.todayKey()): Boolean
}

interface AiCoachRepository {
    fun observeConfig(): Flow<AiCoachConfig>
    suspend fun getConfig(): AiCoachConfig
    suspend fun updateConfig(config: AiCoachConfig)
    fun observeLatestInsight(): Flow<AiCoachInsight?>
    suspend fun getLatestInsight(): AiCoachInsight?
    suspend fun saveInsight(insight: AiCoachInsight)
    fun observeChatMessages(): Flow<List<CoachChatMessage>>
    suspend fun addChatMessage(message: CoachChatMessage): Long
    suspend fun clearChat()
}

interface TaskAlarmRepository {
    /** null = follow "today". */
    fun observeAlarms(dateKey: String? = null): Flow<List<TaskAlarm>>
    suspend fun getAlarms(dateKey: String = DateUtils.todayKey()): List<TaskAlarm>
    suspend fun getAlarm(alarmId: Long, dateKey: String = DateUtils.todayKey()): TaskAlarm?
    suspend fun upsertAlarm(alarm: TaskAlarm): Long
    suspend fun deleteAlarm(alarmId: Long)
    suspend fun deleteAlarmsForTask(taskId: Long): List<Long>
    suspend fun setAlarmEnabled(alarmId: Long, enabled: Boolean)

    /** Stores today's answer for an alarm. SNOOZED increments the snooze counter. */
    suspend fun recordResponse(
        alarmId: Long,
        response: AlarmResponse,
        dateKey: String = DateUtils.todayKey()
    )
}
