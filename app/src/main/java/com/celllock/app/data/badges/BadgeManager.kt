package com.celllock.app.data.badges

import com.celllock.app.data.local.BadgeUnlockEntity
import com.celllock.app.data.local.CellLockDatabase
import com.celllock.app.domain.model.BadgeCategory
import com.celllock.app.domain.model.BadgeMetrics
import com.celllock.app.domain.model.BadgeRules
import com.celllock.app.domain.model.BadgeStatus
import com.celllock.app.domain.model.BadgeTier
import com.celllock.app.domain.model.BadgeUnlock
import com.celllock.app.domain.repository.GamificationRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * League-style badge ladder. Watches every metric (XP, focus minutes, reminders, weigh-ins…)
 * and unlocks ranks on its own, so no screen has to remember to "check achievements".
 */
class BadgeManager(
    db: CellLockDatabase,
    private val gamificationRepository: GamificationRepository
) {
    private val badgeDao = db.badgeDao()
    private val focusDao = db.focusDao()
    private val mutex = Mutex()

    fun observeMetrics(): Flow<BadgeMetrics> = combine(
        gamificationRepository.observeProgress(),
        focusDao.observeCompletedMinutes(),
        badgeDao.observeRemindersDone(),
        badgeDao.observeWeighIns(),
        badgeDao.observeMealsLogged()
    ) { progress, focusMinutes, reminders, weighIns, meals ->
        BadgeMetrics(
            focusMinutes = focusMinutes,
            resistedOpens = progress.totalResistedOpens,
            bestStreakDays = progress.bestStreakDays,
            tasksCompleted = progress.totalTasksCompleted,
            remindersDone = reminders,
            weighIns = weighIns,
            sessionsCompleted = progress.totalSessionsCompleted,
            level = progress.level,
            mealsLogged = meals
        )
    }.distinctUntilChanged()

    fun observeStatuses(): Flow<List<BadgeStatus>> = combine(
        observeMetrics(),
        observeUnlocks()
    ) { metrics, unlocks ->
        val byCategory = unlocks.groupBy { it.category }
        BadgeCategory.entries.map { category ->
            val value = metrics.valueFor(category)
            val earned = byCategory[category].orEmpty().sortedBy { it.tier.ordinal }
            BadgeStatus(
                category = category,
                value = value,
                // Ranks are kept once earned (e.g. XP lost by quitting Focus Mode).
                level = maxOf(category.levelFor(value), earned.maxOfOrNull { it.tier.level } ?: 0),
                unlocks = earned
            )
        }
    }

    fun observeUnlocks(): Flow<List<BadgeUnlock>> =
        badgeDao.observeUnlocks().map { list -> list.mapNotNull { it.toDomain() } }

    fun observeUnseen(): Flow<List<BadgeUnlock>> =
        observeUnlocks().map { list -> list.filterNot { it.seen } }

    suspend fun markAllSeen() = badgeDao.markAllSeen()

    /** Stores every newly reached rank and pays its XP. Safe to call any number of times. */
    suspend fun evaluate(metrics: BadgeMetrics): List<BadgeUnlock> = mutex.withLock {
        val already = badgeDao.getUnlocks()
            .mapNotNull { entity -> BadgeCategory.fromId(entity.categoryId)?.let { it to entity.level } }
            .toSet()
        val reached = BadgeRules.newlyReached(metrics, already)
        if (reached.isEmpty()) return@withLock emptyList()

        val now = System.currentTimeMillis()
        val entities = reached.mapIndexed { index, (category, tier) ->
            BadgeUnlockEntity(
                categoryId = category.id,
                level = tier.level,
                unlockedAtMillis = now + index,
                xpAwarded = tier.xpReward,
                seen = false
            )
        }
        val inserted = badgeDao.insertIgnore(entities)
        val fresh = entities.filterIndexed { index, _ -> inserted.getOrNull(index)?.let { it != -1L } ?: false }
        val bonus = fresh.sumOf { it.xpAwarded }
        if (bonus > 0) gamificationRepository.awardBonusXp(bonus)
        fresh.mapNotNull { it.toDomain() }
    }

    @OptIn(FlowPreview::class)
    fun startAutoEvaluation(scope: CoroutineScope) {
        scope.launch {
            observeMetrics()
                .debounce(700L)
                .collect { metrics -> runCatching { evaluate(metrics) } }
        }
    }

    private fun BadgeUnlockEntity.toDomain(): BadgeUnlock? {
        val category = BadgeCategory.fromId(categoryId) ?: return null
        val tier = BadgeTier.forLevel(level) ?: return null
        return BadgeUnlock(
            category = category,
            tier = tier,
            unlockedAtMillis = unlockedAtMillis,
            xpAwarded = xpAwarded,
            seen = seen
        )
    }
}
