package com.celllock.app.domain.repository

import com.celllock.app.domain.model.Achievement
import com.celllock.app.domain.model.AiCoachConfig
import com.celllock.app.domain.model.AiCoachInsight
import com.celllock.app.domain.model.AppSessionLog
import com.celllock.app.domain.model.BodyProfile
import com.celllock.app.domain.model.CoachChatMessage
import com.celllock.app.domain.model.DailyTask
import com.celllock.app.domain.model.DateUtils
import com.celllock.app.domain.model.GateConfig
import com.celllock.app.domain.model.GateMessage
import com.celllock.app.domain.model.LockedApp
import com.celllock.app.domain.model.UserProgress
import com.celllock.app.domain.model.WeightRecord
import kotlinx.coroutines.flow.Flow

interface DailyTaskRepository {
    fun observeTasksForDate(dateKey: String = DateUtils.todayKey()): Flow<List<DailyTask>>
    suspend fun getEnabledTasksForDate(dateKey: String = DateUtils.todayKey()): List<DailyTask>
    suspend fun upsertTask(task: DailyTask): Long
    suspend fun deleteTask(taskId: Long)
    suspend fun toggleTaskCompletion(taskId: Long, dateKey: String = DateUtils.todayKey()): Boolean
    suspend fun markWeighInTaskCompletedToday(dateKey: String = DateUtils.todayKey()): DailyTask?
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
    fun observeLockedApps(dateKey: String = DateUtils.todayKey()): Flow<List<LockedApp>>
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
