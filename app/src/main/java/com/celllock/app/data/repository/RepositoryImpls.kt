package com.celllock.app.data.repository

import com.celllock.app.scale.BodyCompositionCalculator

import androidx.room.withTransaction
import com.celllock.app.data.gamification.GamificationEngine
import com.celllock.app.data.local.AppSessionLogEntity
import com.celllock.app.data.local.CellLockDatabase
import com.celllock.app.data.local.DailyAppUsageEntity
import com.celllock.app.data.local.DailyTaskCompletionEntity
import com.celllock.app.data.local.DailyTaskXpClaimEntity
import com.celllock.app.data.local.TaskAlarmLogEntity
import com.celllock.app.data.local.TaskProgressEntryEntity
import com.celllock.app.data.local.toDomain
import com.celllock.app.data.local.toEntity
import com.celllock.app.data.security.PasswordHasher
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
import com.celllock.app.domain.repository.AiCoachRepository
import com.celllock.app.domain.repository.DailyTaskRepository
import com.celllock.app.domain.repository.GamificationRepository
import com.celllock.app.domain.repository.GateConfigRepository
import com.celllock.app.domain.repository.GateMessageRepository
import com.celllock.app.domain.repository.LockedAppRepository
import com.celllock.app.domain.repository.ScaleRepository
import com.celllock.app.domain.repository.TaskAlarmRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest

class DailyTaskRepositoryImpl(private val db: CellLockDatabase) : DailyTaskRepository {
    private val dao = db.dailyTaskDao()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun observeTasksForDate(dateKey: String?): Flow<List<DailyTask>> =
        if (dateKey != null) observeTasksForDateOn(dateKey)
        else DateUtils.todayFlow.flatMapLatest { observeTasksForDateOn(it) }

    private fun observeTasksForDateOn(dateKey: String): Flow<List<DailyTask>> {
        return combine(
            dao.observeAll(),
            dao.observeCompletionsForDate(dateKey),
            dao.observeProgressForDate(dateKey)
        ) { tasks, completions, progress ->
            val completedIds = completions.mapTo(HashSet()) { it.taskId }
            val totals = progress.associate { it.taskId to it.total }
            tasks.map {
                it.toDomain(
                    isCompletedToday = it.id in completedIds,
                    progressToday = totals[it.id] ?: 0
                )
            }
        }
    }

    override suspend fun getEnabledTasksForDate(dateKey: String): List<DailyTask> {
        val tasks = dao.getEnabled()
        val completedIds = dao.getCompletionsForDate(dateKey).mapTo(HashSet()) { it.taskId }
        return tasks.map {
            it.toDomain(
                isCompletedToday = it.id in completedIds,
                progressToday = if (it.targetAmount > 0) dao.getProgressTotal(it.id, dateKey) else 0
            )
        }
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

    override suspend fun getTask(taskId: Long, dateKey: String): DailyTask? {
        val entity = dao.getById(taskId) ?: return null
        return entity.toDomain(
            isCompletedToday = dao.getCompletion(taskId, dateKey) != null,
            progressToday = dao.getProgressTotal(taskId, dateKey)
        )
    }

    override suspend fun addProgress(
        taskId: Long,
        amount: Int,
        dateKey: String,
        alarmId: Long?
    ): TaskProgressUpdate? {
        if (amount <= 0) return null
        return db.withTransaction {
            val entity = dao.getById(taskId) ?: return@withTransaction null
            dao.insertProgress(
                TaskProgressEntryEntity(
                    taskId = taskId,
                    dateKey = dateKey,
                    amount = amount,
                    createdAtMillis = System.currentTimeMillis(),
                    alarmId = alarmId
                )
            )
            val total = dao.getProgressTotal(taskId, dateKey)
            val alreadyCompleted = dao.getCompletion(taskId, dateKey) != null
            val reachesGoal = entity.targetAmount > 0 && total >= entity.targetAmount
            if (reachesGoal && !alreadyCompleted) {
                dao.insertCompletion(
                    DailyTaskCompletionEntity(
                        taskId = taskId,
                        dateKey = dateKey,
                        completedAtMillis = System.currentTimeMillis()
                    )
                )
            }
            TaskProgressUpdate(
                task = entity.toDomain(
                    isCompletedToday = alreadyCompleted || reachesGoal,
                    progressToday = total
                ),
                newTotal = total,
                newlyCompleted = reachesGoal && !alreadyCompleted
            )
        }
    }

    override suspend fun undoLastProgress(taskId: Long, dateKey: String) {
        db.withTransaction {
            val entity = dao.getById(taskId) ?: return@withTransaction
            dao.deleteLastProgress(taskId, dateKey)
            val total = dao.getProgressTotal(taskId, dateKey)
            if (entity.targetAmount > 0 && total < entity.targetAmount) {
                dao.deleteCompletion(taskId, dateKey)
            }
        }
    }

    override suspend fun markTaskCompleted(taskId: Long, dateKey: String): Boolean {
        return db.withTransaction {
            if (dao.getById(taskId) == null) return@withTransaction false
            if (dao.getCompletion(taskId, dateKey) != null) return@withTransaction false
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

class TaskAlarmRepositoryImpl(private val db: CellLockDatabase) : TaskAlarmRepository {
    private val dao = db.taskAlarmDao()
    private val taskDao = db.dailyTaskDao()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun observeAlarms(dateKey: String?): Flow<List<TaskAlarm>> =
        if (dateKey != null) observeAlarmsOn(dateKey)
        else DateUtils.todayFlow.flatMapLatest { observeAlarmsOn(it) }

    private fun observeAlarmsOn(dateKey: String): Flow<List<TaskAlarm>> {
        return combine(
            dao.observeAll(),
            taskDao.observeAll(),
            dao.observeLogsForDate(dateKey)
        ) { alarms, tasks, logs ->
            val tasksById = tasks.associateBy { it.id }
            val logsByAlarm = logs.associateBy { it.alarmId }
            alarms.map {
                val task = tasksById[it.taskId]
                it.toDomain(task?.title.orEmpty(), logsByAlarm[it.id], task?.unit.orEmpty())
            }
        }
    }

    override suspend fun getAlarms(dateKey: String): List<TaskAlarm> {
        return dao.getAll().map { alarm ->
            val task = taskDao.getById(alarm.taskId)
            alarm.toDomain(
                taskTitle = task?.title.orEmpty(),
                todayLog = dao.getLog(alarm.id, dateKey),
                unit = task?.unit.orEmpty()
            )
        }
    }

    override suspend fun getAlarm(alarmId: Long, dateKey: String): TaskAlarm? {
        val alarm = dao.getById(alarmId) ?: return null
        val task = taskDao.getById(alarm.taskId)
        return alarm.toDomain(
            taskTitle = task?.title.orEmpty(),
            todayLog = dao.getLog(alarmId, dateKey),
            unit = task?.unit.orEmpty()
        )
    }

    override suspend fun upsertAlarm(alarm: TaskAlarm): Long {
        val entity = alarm.toEntity()
        return if (entity.id == 0L) {
            dao.insert(entity)
        } else {
            val updatedRows = dao.update(entity)
            if (updatedRows > 0) entity.id else dao.insert(entity)
        }
    }

    override suspend fun deleteAlarm(alarmId: Long) {
        dao.deleteById(alarmId)
    }

    override suspend fun deleteAlarmsForTask(taskId: Long): List<Long> {
        return db.withTransaction {
            val ids = dao.getForTask(taskId).map { it.id }
            ids.forEach { dao.deleteById(it) }
            ids
        }
    }

    override suspend fun setAlarmEnabled(alarmId: Long, enabled: Boolean) {
        dao.setEnabled(alarmId, enabled)
    }

    override suspend fun recordResponse(alarmId: Long, response: AlarmResponse, dateKey: String) {
        db.withTransaction {
            val alarm = dao.getById(alarmId) ?: return@withTransaction
            val existing = dao.getLog(alarmId, dateKey)
            // A new ring resets "No"/"Posponer" to "sin responder", but never erases a "Sí".
            if (response == AlarmResponse.PENDING &&
                existing?.response == AlarmResponse.YES.name
            ) {
                return@withTransaction
            }
            val snoozeCount = (existing?.snoozeCount ?: 0) +
                if (response == AlarmResponse.SNOOZED) 1 else 0
            dao.upsertLog(
                TaskAlarmLogEntity(
                    alarmId = alarmId,
                    dateKey = dateKey,
                    taskId = alarm.taskId,
                    response = response.name,
                    respondedAtMillis = System.currentTimeMillis(),
                    snoozeCount = snoozeCount
                )
            )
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

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun observeLockedApps(dateKey: String?): Flow<List<LockedApp>> =
        if (dateKey != null) observeLockedAppsOn(dateKey)
        else DateUtils.todayFlow.flatMapLatest { observeLockedAppsOn(it) }

    private fun observeLockedAppsOn(dateKey: String): Flow<List<LockedApp>> {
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

    override suspend fun awardBonusXp(xp: Int): UserProgress {
        return applyProgressUpdate(addedXp = xp.coerceAtLeast(0))
    }

    override suspend fun deductXp(amount: Int): Int {
        val safe = amount.coerceAtLeast(0)
        if (safe == 0) return 0
        return db.withTransaction {
            val current = dao.getProgress()?.toDomain() ?: UserProgress()
            val removed = minOf(safe, current.xp)
            val newXp = current.xp - removed
            dao.upsertProgress(
                current.copy(xp = newXp, level = GamificationEngine.levelForXp(newXp)).toEntity()
            )
            removed
        }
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

    // Body composition is always recomputed from the stored raw weight + impedance, so every
    // screen uses the current (OKOK) formulas and the current profile.
    override fun observeWeightRecords(): Flow<List<WeightRecord>> {
        return combine(dao.observeWeightRecords(), observeProfile()) { list, profile ->
            list.map { BodyCompositionCalculator.recompute(it.toDomain(), profile) }
        }
    }

    override suspend fun getRecentWeightRecords(limit: Int): List<WeightRecord> {
        val profile = getProfile()
        return dao.getRecentWeightRecords(limit).map { BodyCompositionCalculator.recompute(it.toDomain(), profile) }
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
