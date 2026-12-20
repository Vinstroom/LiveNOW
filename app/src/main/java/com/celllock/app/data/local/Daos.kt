package com.celllock.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyTaskDao {
    @Query("SELECT * FROM daily_tasks ORDER BY orderIndex ASC, id ASC")
    fun observeAll(): Flow<List<DailyTaskEntity>>

    @Query("SELECT * FROM daily_tasks WHERE isEnabled = 1 ORDER BY orderIndex ASC, id ASC")
    suspend fun getEnabled(): List<DailyTaskEntity>

    @Query("SELECT COUNT(*) FROM daily_tasks")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tasks: List<DailyTaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: DailyTaskEntity): Long

    @Update
    suspend fun update(task: DailyTaskEntity): Int

    @Query("DELETE FROM daily_tasks WHERE id = :taskId")
    suspend fun deleteById(taskId: Long)

    @Query("UPDATE daily_tasks SET orderIndex = :orderIndex WHERE id = :taskId")
    suspend fun updateOrder(taskId: Long, orderIndex: Int)

    @Query("SELECT * FROM daily_task_completions WHERE dateKey = :dateKey")
    fun observeCompletionsForDate(dateKey: String): Flow<List<DailyTaskCompletionEntity>>

    @Query("SELECT * FROM daily_task_completions WHERE dateKey = :dateKey")
    suspend fun getCompletionsForDate(dateKey: String): List<DailyTaskCompletionEntity>

    @Query("SELECT * FROM daily_task_completions WHERE taskId = :taskId AND dateKey = :dateKey LIMIT 1")
    suspend fun getCompletion(taskId: Long, dateKey: String): DailyTaskCompletionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletion(completion: DailyTaskCompletionEntity)

    @Query("DELETE FROM daily_task_completions WHERE taskId = :taskId AND dateKey = :dateKey")
    suspend fun deleteCompletion(taskId: Long, dateKey: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertXpClaimIgnore(claim: DailyTaskXpClaimEntity): Long

    @Query("SELECT * FROM daily_tasks WHERE isWeighInTask = 1 LIMIT 1")
    suspend fun getWeighInTask(): DailyTaskEntity?

    @Query("SELECT * FROM daily_tasks WHERE id = :taskId LIMIT 1")
    suspend fun getById(taskId: Long): DailyTaskEntity?

    @Query("SELECT taskId, SUM(amount) AS total FROM task_progress_entries WHERE dateKey = :dateKey GROUP BY taskId")
    fun observeProgressForDate(dateKey: String): Flow<List<TaskProgressSum>>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM task_progress_entries WHERE taskId = :taskId AND dateKey = :dateKey")
    suspend fun getProgressTotal(taskId: Long, dateKey: String): Int

    @Insert
    suspend fun insertProgress(entry: TaskProgressEntryEntity): Long

    @Query(
        "DELETE FROM task_progress_entries WHERE id = (SELECT id FROM task_progress_entries " +
            "WHERE taskId = :taskId AND dateKey = :dateKey ORDER BY id DESC LIMIT 1)"
    )
    suspend fun deleteLastProgress(taskId: Long, dateKey: String)
}

@Dao
interface TaskAlarmDao {
    @Query("SELECT * FROM task_alarms ORDER BY hour ASC, minute ASC, id ASC")
    fun observeAll(): Flow<List<TaskAlarmEntity>>

    @Query("SELECT * FROM task_alarms ORDER BY hour ASC, minute ASC, id ASC")
    suspend fun getAll(): List<TaskAlarmEntity>

    @Query("SELECT * FROM task_alarms WHERE id = :alarmId LIMIT 1")
    suspend fun getById(alarmId: Long): TaskAlarmEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(alarm: TaskAlarmEntity): Long

    @Update
    suspend fun update(alarm: TaskAlarmEntity): Int

    @Query("DELETE FROM task_alarms WHERE id = :alarmId")
    suspend fun deleteById(alarmId: Long)

    @Query("SELECT * FROM task_alarms WHERE taskId = :taskId")
    suspend fun getForTask(taskId: Long): List<TaskAlarmEntity>

    @Query("UPDATE task_alarms SET isEnabled = :enabled WHERE id = :alarmId")
    suspend fun setEnabled(alarmId: Long, enabled: Boolean)

    @Query("SELECT * FROM task_alarm_logs WHERE dateKey = :dateKey")
    fun observeLogsForDate(dateKey: String): Flow<List<TaskAlarmLogEntity>>

    @Query("SELECT * FROM task_alarm_logs WHERE alarmId = :alarmId AND dateKey = :dateKey LIMIT 1")
    suspend fun getLog(alarmId: Long, dateKey: String): TaskAlarmLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: TaskAlarmLogEntity)
}

@Dao
interface GateMessageDao {
    @Query("SELECT * FROM gate_messages ORDER BY orderIndex ASC, id ASC")
    fun observeAll(): Flow<List<GateMessageEntity>>

    @Query("SELECT * FROM gate_messages WHERE isEnabled = 1 ORDER BY orderIndex ASC, id ASC")
    suspend fun getEnabled(): List<GateMessageEntity>

    @Query("SELECT COUNT(*) FROM gate_messages")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(messages: List<GateMessageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: GateMessageEntity): Long

    @Update
    suspend fun update(message: GateMessageEntity): Int

    @Query("DELETE FROM gate_messages WHERE id = :messageId")
    suspend fun deleteById(messageId: Long)

    @Query("UPDATE gate_messages SET orderIndex = :orderIndex WHERE id = :messageId")
    suspend fun updateOrder(messageId: Long, orderIndex: Int)
}

@Dao
interface LockedAppDao {
    @Query("SELECT * FROM locked_apps ORDER BY appName ASC")
    fun observeAll(): Flow<List<LockedAppEntity>>

    @Query("SELECT * FROM locked_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): LockedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: LockedAppEntity)

    @Query("DELETE FROM locked_apps WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)

    @Query("UPDATE locked_apps SET isEnabled = :enabled WHERE packageName = :packageName")
    suspend fun setEnabled(packageName: String, enabled: Boolean)

    @Query(
        "UPDATE locked_apps SET sessionLimitMinutes = :sessionLimitMinutes, " +
            "dailyLimitMinutes = :dailyLimitMinutes WHERE packageName = :packageName"
    )
    suspend fun updateLimits(packageName: String, sessionLimitMinutes: Int, dailyLimitMinutes: Int)

    @Query("SELECT * FROM daily_app_usage WHERE dateKey = :dateKey")
    fun observeUsageForDate(dateKey: String): Flow<List<DailyAppUsageEntity>>

    @Query("SELECT * FROM daily_app_usage WHERE packageName = :packageName AND dateKey = :dateKey LIMIT 1")
    suspend fun getUsage(packageName: String, dateKey: String): DailyAppUsageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUsage(usage: DailyAppUsageEntity)

    @Query("DELETE FROM daily_app_usage WHERE packageName = :packageName")
    suspend fun deleteUsageForPackage(packageName: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSessionLog(log: AppSessionLogEntity)

    @Query(
        "SELECT MAX(startedAtMillis) FROM app_session_logs " +
            "WHERE packageName = :packageName AND resisted = 1 AND xpAwarded = 1"
    )
    suspend fun getLastRewardedResistMillis(packageName: String): Long?

    @Query(
        "SELECT COUNT(*) FROM app_session_logs " +
            "WHERE dateKey = :dateKey AND resisted = 1 AND xpAwarded = 1"
    )
    suspend fun countRewardedResistsForDate(dateKey: String): Int
}

@Dao
interface GateConfigDao {
    @Query("SELECT * FROM gate_config WHERE id = 1 LIMIT 1")
    fun observe(): Flow<GateConfigEntity?>

    @Query("SELECT * FROM gate_config WHERE id = 1 LIMIT 1")
    suspend fun get(): GateConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(config: GateConfigEntity)
}

@Dao
interface GamificationDao {
    @Query("SELECT * FROM user_progress WHERE id = 1 LIMIT 1")
    fun observeProgress(): Flow<UserProgressEntity?>

    @Query("SELECT * FROM user_progress WHERE id = 1 LIMIT 1")
    suspend fun getProgress(): UserProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: UserProgressEntity)

    @Query("SELECT * FROM achievements ORDER BY isUnlocked DESC, xpBonus ASC, id ASC")
    fun observeAchievements(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements")
    suspend fun getAchievements(): List<AchievementEntity>

    @Query("SELECT COUNT(*) FROM achievements")
    suspend fun countAchievements(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAchievementsIgnore(achievements: List<AchievementEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAchievements(achievements: List<AchievementEntity>)
}

@Dao
interface ScaleDao {
    @Query("SELECT * FROM body_profile WHERE id = 1 LIMIT 1")
    fun observeProfile(): Flow<BodyProfileEntity?>

    @Query("SELECT * FROM body_profile WHERE id = 1 LIMIT 1")
    suspend fun getProfile(): BodyProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: BodyProfileEntity)

    @Query("SELECT * FROM weight_records ORDER BY timestampMillis DESC")
    fun observeWeightRecords(): Flow<List<WeightRecordEntity>>

    @Query("SELECT * FROM weight_records ORDER BY timestampMillis DESC LIMIT :limit")
    suspend fun getRecentWeightRecords(limit: Int): List<WeightRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeightRecord(record: WeightRecordEntity): Long

    @Query("DELETE FROM weight_records WHERE id = :recordId")
    suspend fun deleteWeightRecord(recordId: Long)

    @Query("SELECT COUNT(*) FROM weight_records WHERE dateKey = :dateKey")
    suspend fun countForDate(dateKey: String): Int
}

@Dao
interface AiCoachDao {
    @Query("SELECT * FROM ai_coach_config WHERE id = 1 LIMIT 1")
    fun observeConfig(): Flow<AiCoachConfigEntity?>

    @Query("SELECT * FROM ai_coach_config WHERE id = 1 LIMIT 1")
    suspend fun getConfig(): AiCoachConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: AiCoachConfigEntity)

    @Query("SELECT * FROM ai_coach_insights ORDER BY timestampMillis DESC LIMIT 1")
    fun observeLatestInsight(): Flow<AiCoachInsightEntity?>

    @Query("SELECT * FROM ai_coach_insights ORDER BY timestampMillis DESC LIMIT 1")
    suspend fun getLatestInsight(): AiCoachInsightEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInsight(insight: AiCoachInsightEntity): Long

    @Query("SELECT * FROM coach_chat_messages ORDER BY timestampMillis ASC, id ASC")
    fun observeChatMessages(): Flow<List<CoachChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: CoachChatMessageEntity): Long

    @Query("DELETE FROM coach_chat_messages")
    suspend fun clearChat()
}


@Dao
interface FocusDao {
    @Insert
    suspend fun insert(session: FocusSessionEntity): Long

    @Query("SELECT COALESCE(SUM(plannedMinutes), 0) FROM focus_sessions WHERE completed = 1")
    fun observeCompletedMinutes(): Flow<Int>

    @Query("SELECT COUNT(*) FROM focus_sessions WHERE completed = 1")
    fun observeCompletedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM focus_sessions WHERE completed = 0")
    fun observeAbortedCount(): Flow<Int>

    @Query("SELECT * FROM focus_sessions ORDER BY startedAtMillis DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<FocusSessionEntity>>
}

@Dao
interface BadgeDao {
    @Query("SELECT * FROM badge_unlocks ORDER BY unlockedAtMillis ASC")
    fun observeUnlocks(): Flow<List<BadgeUnlockEntity>>

    @Query("SELECT * FROM badge_unlocks")
    suspend fun getUnlocks(): List<BadgeUnlockEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(unlocks: List<BadgeUnlockEntity>): List<Long>

    @Query("UPDATE badge_unlocks SET seen = 1 WHERE seen = 0")
    suspend fun markAllSeen()

    @Query("SELECT COUNT(*) FROM task_alarm_logs WHERE response = 'YES'")
    fun observeRemindersDone(): Flow<Int>

    @Query("SELECT COUNT(*) FROM weight_records")
    fun observeWeighIns(): Flow<Int>

    @Query("SELECT COUNT(*) FROM meals")
    fun observeMealsLogged(): Flow<Int>
}

@Dao
interface FoodDao {
    @Query("SELECT * FROM meals WHERE dateKey = :dateKey ORDER BY loggedAtMillis ASC")
    fun observeMealsForDate(dateKey: String): Flow<List<MealEntity>>

    @Query(
        "SELECT i.* FROM meal_items i INNER JOIN meals m ON m.id = i.mealId " +
            "WHERE m.dateKey = :dateKey ORDER BY i.id ASC"
    )
    fun observeItemsForDate(dateKey: String): Flow<List<MealItemRow>>

    @Query("SELECT * FROM meals WHERE dateKey = :dateKey ORDER BY loggedAtMillis ASC")
    suspend fun getMealsForDate(dateKey: String): List<MealEntity>

    @Query(
        "SELECT i.* FROM meal_items i INNER JOIN meals m ON m.id = i.mealId " +
            "WHERE m.dateKey = :dateKey ORDER BY i.id ASC"
    )
    suspend fun getItemsForDate(dateKey: String): List<MealItemRow>

    @Query(
        "SELECT m.dateKey AS dateKey, COALESCE(SUM(i.kcal), 0) AS kcal FROM meals m " +
            "LEFT JOIN meal_items i ON i.mealId = m.id " +
            "WHERE m.dateKey >= :fromKey AND m.dateKey <= :toKey GROUP BY m.dateKey"
    )
    fun observeDailyKcal(fromKey: String, toKey: String): Flow<List<DailyKcalRow>>

    @Query("SELECT COUNT(*) FROM meals WHERE dateKey = :dateKey AND mealType = :mealType")
    suspend fun countMeals(dateKey: String, mealType: String): Int

    @Insert
    suspend fun insertMeal(meal: MealEntity): Long

    @Insert
    suspend fun insertItems(items: List<MealItemEntity>)

    @Query("DELETE FROM meals WHERE id = :mealId")
    suspend fun deleteMeal(mealId: Long)

    @Query("DELETE FROM meal_items WHERE id = :itemId")
    suspend fun deleteItem(itemId: Long)

    @Query("SELECT * FROM daily_tasks WHERE mealType = :mealType LIMIT 1")
    suspend fun getMealTask(mealType: String): DailyTaskEntity?

    @Query("SELECT * FROM daily_tasks WHERE mealType != ''")
    fun observeMealTasks(): Flow<List<DailyTaskEntity>>
}

@Dao
interface UsageDao {
    @Query("SELECT * FROM usage_day_summary WHERE dateKey = :dateKey LIMIT 1")
    fun observeSummary(dateKey: String): Flow<UsageDaySummaryEntity?>

    @Query("SELECT * FROM usage_day_summary WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getSummary(dateKey: String): UsageDaySummaryEntity?

    @Query("SELECT * FROM usage_day_summary WHERE dateKey >= :fromKey ORDER BY dateKey ASC")
    fun observeSummariesSince(fromKey: String): Flow<List<UsageDaySummaryEntity>>

    @Query("SELECT * FROM usage_day_summary WHERE dateKey >= :fromKey ORDER BY dateKey ASC")
    suspend fun getSummariesSince(fromKey: String): List<UsageDaySummaryEntity>

    @Query("SELECT * FROM app_usage_daily WHERE dateKey = :dateKey ORDER BY foregroundMs DESC")
    fun observeApps(dateKey: String): Flow<List<AppUsageDailyEntity>>

    @Query("SELECT * FROM app_usage_daily WHERE dateKey = :dateKey ORDER BY foregroundMs DESC")
    suspend fun getApps(dateKey: String): List<AppUsageDailyEntity>

    @Query("DELETE FROM app_usage_daily WHERE dateKey = :dateKey")
    suspend fun deleteAppsForDate(dateKey: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApps(apps: List<AppUsageDailyEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSummary(summary: UsageDaySummaryEntity)

    @androidx.room.Transaction
    suspend fun replaceDay(summary: UsageDaySummaryEntity, apps: List<AppUsageDailyEntity>) {
        deleteAppsForDate(summary.dateKey)
        insertApps(apps)
        upsertSummary(summary)
    }
}
