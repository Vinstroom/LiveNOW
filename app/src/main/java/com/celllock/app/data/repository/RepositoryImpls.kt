package com.celllock.app.data.repository

import androidx.room.withTransaction
import com.celllock.app.data.gamification.GamificationEngine
import com.celllock.app.data.local.AppSessionLogEntity
import com.celllock.app.data.local.CellLockDatabase
import com.celllock.app.data.local.DailyAppUsageEntity
import com.celllock.app.data.local.DailyTaskCompletionEntity
import com.celllock.app.data.local.DailyTaskXpClaimEntity
import com.celllock.app.data.local.toDomain
import com.celllock.app.data.local.toEntity
import com.celllock.app.data.security.PasswordHasher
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
import com.celllock.app.domain.repository.AiCoachRepository
import com.celllock.app.domain.repository.DailyTaskRepository
import com.celllock.app.domain.repository.GamificationRepository
import com.celllock.app.domain.repository.GateConfigRepository
import com.celllock.app.domain.repository.GateMessageRepository
import com.celllock.app.domain.repository.LockedAppRepository
import com.celllock.app.domain.repository.ScaleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class DailyTaskRepositoryImpl(private val db: CellLockDatabase) : DailyTaskRepository {
    private val dao = db.dailyTaskDao()

    override fun observeTasksForDate(dateKey: String): Flow<List<DailyTask>> {
        return combine(
            dao.observeAll(),
            dao.observeCompletionsForDate(dateKey)
        ) { tasks, completions ->
            val completedIds = completions.mapTo(HashSet()) { it.taskId }
            tasks.map { it.toDomain(isCompletedToday = it.id in completedIds) }
        }
    }

    override suspend fun getEnabledTasksForDate(dateKey: String): List<DailyTask> {
        val tasks = dao.getEnabled()
        val completedIds = dao.getCompletionsForDate(dateKey).mapTo(HashSet()) { it.taskId }
        return tasks.map { it.toDomain(isCompletedToday = it.id in completedIds) }
    }

    override suspend fun upsertTask(task: DailyTask): Long {
        val entity = task.toEntity()
        return if (entity.id == 0L) {
            dao.insert(entity)
        } else {
            val updatedRows = dao.update(entity)
            if (updatedRows > 0) entity.id else dao.insert(entity)
        }
    }

    override suspend fun deleteTask(taskId: Long) {
        dao.deleteById(taskId)
    }

    override suspend fun toggleTaskCompletion(taskId: Long, dateKey: String): Boolean {
        return db.withTransaction {
            val existing = dao.getCompletion(taskId, dateKey)
            if (existing != null) {
                dao.deleteCompletion(taskId, dateKey)
                false
            } else {
                dao.insertCompletion(
                    DailyTaskCompletionEntity(
                        taskId = taskId,
                        dateKey = dateKey,
                        completedAtMillis = System.currentTimeMillis()
                    )
                )
                true
            }
        }
    }

    override suspend fun markWeighInTaskCompletedToday(dateKey: String): DailyTask? {
        return db.withTransaction {
            val weighTask = dao.getWeighInTask() ?: return@withTransaction null
            val existing = dao.getCompletion(weighTask.id, dateKey)
            if (existing == null) {
                dao.insertCompletion(
                    DailyTaskCompletionEntity(
                        taskId = weighTask.id,
                        dateKey = dateKey,
                        completedAtMillis = System.currentTimeMillis()
                    )
                )
            }
            weighTask.toDomain(isCompletedToday = true)
        }
    }

    override suspend fun reorderTasks(orderedIds: List<Long>) {
        db.withTransaction {
            orderedIds.forEachIndexed { index, id ->
                dao.updateOrder(id, index)
            }
        }
    }
}

class GateMessageRepositoryImpl(private val db: CellLockDatabase) : GateMessageRepository {
    private val dao = db.gateMessageDao()

    override fun observeMessages(): Flow<List<GateMessage>> {
        return dao.observeAll().map { list -> list.map { it.toDomain() } }
    }

    override suspend fun getEnabledMessages(): List<GateMessage> {
        return dao.getEnabled().map { it.toDomain() }
    }

    override suspend fun upsertMessage(message: GateMessage): Long {
        val entity = message.toEntity()
        return if (entity.id == 0L) {
            dao.insert(entity)
        } else {
            val updatedRows = dao.update(entity)
            if (updatedRows > 0) entity.id else dao.insert(entity)
        }
    }

    override suspend fun deleteMessage(messageId: Long) {
        dao.deleteById(messageId)
    }

    override suspend fun reorderMessages(orderedIds: List<Long>) {
        db.withTransaction {
            orderedIds.forEachIndexed { index, id ->
                dao.updateOrder(id, index)
            }
        }
    }
}

class LockedAppRepositoryImpl(private val db: CellLockDatabase) : LockedAppRepository {
    private val dao = db.lockedAppDao()

    override fun observeLockedApps(dateKey: String): Flow<List<LockedApp>> {
        return combine(
            dao.observeAll(),
            dao.observeUsageForDate(dateKey)
        ) { apps, usages ->
            val usageByPackage = usages.associateBy({ it.packageName }, { it.usedSeconds })
            apps.map { entity ->
                entity.toDomain(usedTodaySeconds = usageByPackage[entity.packageName] ?: 0L)
            }
        }
    }

    override suspend fun getLockedApp(packageName: String, dateKey: String): LockedApp? {
        val entity = dao.getByPackage(packageName) ?: return null
        val usedSeconds = dao.getUsage(packageName, dateKey)?.usedSeconds ?: 0L
        return entity.toDomain(usedTodaySeconds = usedSeconds)
    }

    override suspend fun upsertLockedApp(app: LockedApp) {
        dao.upsert(app.toEntity())
    }

    override suspend fun deleteLockedApp(packageName: String) {
        db.withTransaction {
            dao.deleteUsageForPackage(packageName)
            dao.deleteByPackage(packageName)
        }
    }

    override suspend fun setAppEnabled(packageName: String, enabled: Boolean) {
        dao.setEnabled(packageName, enabled)
    }

    override suspend fun updateLimits(
        packageName: String,
        sessionLimitMinutes: Int,
        dailyLimitMinutes: Int
    ) {
        dao.updateLimits(
            packageName = packageName,
            sessionLimitMinutes = sessionLimitMinutes.coerceAtLeast(1),
            dailyLimitMinutes = dailyLimitMinutes.coerceAtLeast(0)
        )
    }

    override suspend fun addUsageSeconds(
        packageName: String,
        deltaSeconds: Long,
        dateKey: String
    ) {
        if (deltaSeconds <= 0L) return
        db.withTransaction {
            val current = dao.getUsage(packageName, dateKey)?.usedSeconds ?: 0L
            dao.upsertUsage(
                DailyAppUsageEntity(
                    packageName = packageName,
                    dateKey = dateKey,
                    usedSeconds = current + deltaSeconds
                )
            )
        }
    }

    override suspend fun getUsageSecondsToday(packageName: String, dateKey: String): Long {
        return dao.getUsage(packageName, dateKey)?.usedSeconds ?: 0L
    }

    override suspend fun recordSessionLog(log: AppSessionLog) {
        dao.insertSessionLog(log.toEntity())
    }
}

class GateConfigRepositoryImpl(private val db: CellLockDatabase) : GateConfigRepository {
    private val dao = db.gateConfigDao()

    override fun observeConfig(): Flow<GateConfig> {
        return dao.observe().map { it?.toDomain() ?: GateConfig() }
    }

    override suspend fun getConfig(): GateConfig {
        return dao.get()?.toDomain() ?: GateConfig()
    }

    override suspend fun updateConfig(config: GateConfig) {
        dao.upsert(config.toEntity())
    }

    override suspend fun setPassword(rawPassword: String) {
        if (rawPassword.isBlank()) {
            clearPassword()
            return
        }
        db.withTransaction {
            val current = dao.get()?.toDomain() ?: GateConfig()
            val salt = PasswordHasher.generateSalt()
            val hash = PasswordHasher.hashPassword(rawPassword, salt)
            dao.upsert(
                current.copy(
                    passwordHash = hash,
                    passwordSalt = salt,
                    isPasswordEnabled = true
                ).toEntity()
            )
        }
    }

    override suspend fun clearPassword() {
        db.withTransaction {
            val current = dao.get()?.toDomain() ?: GateConfig()
            dao.upsert(
                current.copy(
                    passwordHash = "",
                    passwordSalt = "",
                    isPasswordEnabled = false
                ).toEntity()
            )
        }
    }

    override suspend fun verifyPassword(input: String): Boolean {
        val config = getConfig()
        if (!config.isPasswordEnabled) return true
        return PasswordHasher.verify(input, config.passwordSalt, config.passwordHash)
    }
}

class GamificationRepositoryImpl(private val db: CellLockDatabase) : GamificationRepository {
    private val dao = db.gamificationDao()
    private val lockedAppDao = db.lockedAppDao()
    private val dailyTaskDao = db.dailyTaskDao()

    override fun observeProgress(): Flow<UserProgress> {
        return dao.observeProgress().map { it?.toDomain() ?: UserProgress() }
    }

    override fun observeAchievements(): Flow<List<Achievement>> {
        return dao.observeAchievements().map { list -> list.map { it.toDomain() } }
    }

    override suspend fun getProgress(): UserProgress {
        return dao.getProgress()?.toDomain() ?: UserProgress()
    }

    override suspend fun awardTaskXp(xp: Int): UserProgress {
        return applyProgressUpdate(
            addedXp = xp.coerceAtLeast(0),
            tasksDelta = 1
        )
    }

    override suspend fun awardTaskXpOnce(taskId: Long, xp: Int, dateKey: String): Int {
        val safeXp = xp.coerceAtLeast(0)
        return db.withTransaction {
            val insertedRowId = dailyTaskDao.insertXpClaimIgnore(
                DailyTaskXpClaimEntity(
                    taskId = taskId,
                    dateKey = dateKey,
                    claimedAtMillis = System.currentTimeMillis()
                )
            )
            if (insertedRowId == -1L) {
                0
            } else {
                applyProgressUpdate(
                    addedXp = safeXp,
                    tasksDelta = 1
                )
                safeXp
            }
        }
    }

    override suspend fun canEarnResistXp(packageName: String, dateKey: String): Boolean {
        val now = System.currentTimeMillis()
        val lastRewarded = lockedAppDao.getLastRewardedResistMillis(packageName)
        val todayCount = lockedAppDao.countRewardedResistsForDate(dateKey)
        return GamificationEngine.isResistXpEligible(
            nowMillis = now,
            lastRewardedForAppMillis = lastRewarded,
            rewardedTodayCount = todayCount
        )
    }

    override suspend fun recordResistedOpen(packageName: String): UserProgress {
        return db.withTransaction {
            val now = System.currentTimeMillis()
            val today = DateUtils.todayKey()
            val lastRewarded = lockedAppDao.getLastRewardedResistMillis(packageName)
            val todayCount = lockedAppDao.countRewardedResistsForDate(today)
            val eligible = GamificationEngine.isResistXpEligible(
                nowMillis = now,
                lastRewardedForAppMillis = lastRewarded,
                rewardedTodayCount = todayCount
            )

            lockedAppDao.insertSessionLog(
                AppSessionLogEntity(
                    packageName = packageName,
                    dateKey = today,
                    startedAtMillis = now,
                    durationSeconds = 0L,
                    resisted = true,
                    xpAwarded = eligible
                )
            )

            if (eligible) {
                applyProgressUpdate(
                    addedXp = GamificationEngine.XP_RESISTED_OPEN,
                    resistedDelta = 1
                )
            } else {
                dao.getProgress()?.toDomain() ?: UserProgress()
            }
        }
    }

    override suspend fun recordSessionCompleted(): UserProgress {
        return applyProgressUpdate(
            addedXp = GamificationEngine.XP_SESSION_COMPLETED,
            sessionsDelta = 1
        )
    }

    override fun xpForLevel(level: Int): Int = GamificationEngine.xpForLevel(level)

    override fun xpForNextLevel(level: Int): Int = GamificationEngine.xpForLevel(level + 1)

    override fun xpProgressInCurrentLevel(progress: UserProgress): Float =
        GamificationEngine.xpProgressInCurrentLevel(progress)

    private suspend fun applyProgressUpdate(
        addedXp: Int,
        resistedDelta: Int = 0,
        tasksDelta: Int = 0,
        sessionsDelta: Int = 0
    ): UserProgress {
        return db.withTransaction {
            val nowMillis = System.currentTimeMillis()
            val current = dao.getProgress()?.toDomain() ?: UserProgress()
            val updated = GamificationEngine.applyActivityAndXp(
                current = current,
                addedXp = addedXp,
                todayKey = DateUtils.todayKey(),
                yesterdayKey = DateUtils.yesterdayKey(),
                resistedDelta = resistedDelta,
                tasksDelta = tasksDelta,
                sessionsDelta = sessionsDelta
            )

            val existingAchievements = dao.getAchievements().map { it.toDomain() }
            val newlyUnlocked = GamificationEngine.evaluateNewlyUnlockedAchievements(
                progress = updated,
                existing = existingAchievements,
                nowMillis = nowMillis
            )

            val finalProgress = if (newlyUnlocked.isNotEmpty()) {
                val bonusXp = newlyUnlocked.sumOf { it.xpBonus }
                val totalXp = updated.xp + bonusXp
                dao.upsertAchievements(newlyUnlocked.map { it.toEntity() })
                updated.copy(
                    xp = totalXp,
                    level = GamificationEngine.levelForXp(totalXp)
                )
            } else {
                updated
            }

            dao.upsertProgress(finalProgress.toEntity())
            finalProgress
        }
    }
}

class ScaleRepositoryImpl(private val db: CellLockDatabase) : ScaleRepository {
    private val dao = db.scaleDao()

    override fun observeProfile(): Flow<BodyProfile> {
        return dao.observeProfile().map { it?.toDomain() ?: BodyProfile() }
    }

    override suspend fun getProfile(): BodyProfile {
        return dao.getProfile()?.toDomain() ?: BodyProfile()
    }

    override suspend fun updateProfile(profile: BodyProfile) {
        dao.upsertProfile(profile.toEntity())
    }

    override fun observeWeightRecords(): Flow<List<WeightRecord>> {
        return dao.observeWeightRecords().map { list -> list.map { it.toDomain() } }
    }

    override suspend fun getRecentWeightRecords(limit: Int): List<WeightRecord> {
        return dao.getRecentWeightRecords(limit).map { it.toDomain() }
    }

    override suspend fun saveWeightRecord(record: WeightRecord): Long {
        return dao.insertWeightRecord(record.toEntity())
    }

    override suspend fun deleteWeightRecord(recordId: Long) {
        dao.deleteWeightRecord(recordId)
    }

    override suspend fun hasWeighedInForDate(dateKey: String): Boolean {
        return dao.countForDate(dateKey) > 0
    }
}

class AiCoachRepositoryImpl(private val db: CellLockDatabase) : AiCoachRepository {
    private val dao = db.aiCoachDao()

    override fun observeConfig(): Flow<AiCoachConfig> {
        return dao.observeConfig().map { it?.toDomain() ?: AiCoachConfig() }
    }

    override suspend fun getConfig(): AiCoachConfig {
        return dao.getConfig()?.toDomain() ?: AiCoachConfig()
    }

    override suspend fun updateConfig(config: AiCoachConfig) {
        dao.upsertConfig(config.toEntity())
    }

    override fun observeLatestInsight(): Flow<AiCoachInsight?> {
        return dao.observeLatestInsight().map { it?.toDomain() }
    }

    override suspend fun getLatestInsight(): AiCoachInsight? {
        return dao.getLatestInsight()?.toDomain()
    }

    override suspend fun saveInsight(insight: AiCoachInsight) {
        dao.insertInsight(insight.toEntity())
    }

    override fun observeChatMessages(): Flow<List<CoachChatMessage>> {
        return dao.observeChatMessages().map { list -> list.map { it.toDomain() } }
    }

    override suspend fun addChatMessage(message: CoachChatMessage): Long {
        return dao.insertChatMessage(message.toEntity())
    }

    override suspend fun clearChat() {
        dao.clearChat()
    }
}
