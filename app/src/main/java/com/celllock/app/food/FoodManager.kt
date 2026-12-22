package com.celllock.app.food

import android.content.Context
import com.celllock.app.alarms.TaskAlarmNotifier
import com.celllock.app.alarms.TaskAlarmScheduler
import com.celllock.app.data.local.CellLockDatabase
import com.celllock.app.data.local.MealEntity
import com.celllock.app.data.local.MealItemEntity
import com.celllock.app.data.local.MealItemRow
import com.celllock.app.domain.model.AlarmResponse
import com.celllock.app.domain.model.DailyTask
import com.celllock.app.domain.model.DateUtils
import com.celllock.app.domain.model.Meal
import com.celllock.app.domain.model.MealDraft
import com.celllock.app.domain.model.MealItem
import com.celllock.app.domain.model.MealType
import com.celllock.app.domain.model.Micronutrient
import com.celllock.app.domain.model.NutritionFacts
import com.celllock.app.domain.model.NutritionRules
import com.celllock.app.domain.model.NutritionTargets
import com.celllock.app.domain.model.TaskAlarm
import com.celllock.app.domain.repository.AiCoachRepository
import com.celllock.app.domain.repository.DailyTaskRepository
import com.celllock.app.domain.repository.GamificationRepository
import com.celllock.app.domain.repository.ScaleRepository
import com.celllock.app.domain.repository.TaskAlarmRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import kotlin.math.roundToInt

/** One meal's reminder (backed by a hidden-from-the-gate daily task + its alarm). */
data class MealReminder(
    val type: MealType,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean,
    val alarmId: Long?
) {
    val timeLabel: String get() = String.format(java.util.Locale.US, "%02d:%02d", hour, minute)
}

class FoodManager(
    context: Context,
    db: CellLockDatabase,
    private val taskRepository: DailyTaskRepository,
    private val alarmRepository: TaskAlarmRepository,
    private val gamificationRepository: GamificationRepository,
    private val scaleRepository: ScaleRepository,
    private val aiCoachRepository: AiCoachRepository
) {
    private val appContext = context.applicationContext
    private val dao = db.foodDao()

    fun observeMeals(dateKey: String): Flow<List<Meal>> = combine(
        dao.observeMealsForDate(dateKey),
        dao.observeItemsForDate(dateKey)
    ) { meals, items -> assemble(meals, items) }

    suspend fun getMeals(dateKey: String): List<Meal> =
        assemble(dao.getMealsForDate(dateKey), dao.getItemsForDate(dateKey))

    fun observeTargets(): Flow<NutritionTargets> = combine(
        scaleRepository.observeProfile(),
        scaleRepository.observeWeightRecords().map { it.firstOrNull() }
    ) { profile, latest -> NutritionRules.targets(profile, latest) }

    suspend fun getTargets(): NutritionTargets =
        NutritionRules.targets(scaleRepository.getProfile(), scaleRepository.getRecentWeightRecords(1).firstOrNull())

    /** kcal per day for the 7 days ending at [endKey]. */
    fun observeWeekKcal(endKey: String): Flow<Map<String, Double>> {
        val end = LocalDate.parse(endKey)
        return dao.observeDailyKcal(end.minusDays(6).toString(), endKey)
            .map { rows -> rows.associate { it.dateKey to it.kcal } }
    }

    fun observeReminders(): Flow<List<MealReminder>> = combine(
        dao.observeMealTasks(),
        alarmRepository.observeAlarms()
    ) { tasks, alarms ->
        MealType.entries.map { type ->
            val task = tasks.find { it.mealType == type.id }
            val alarm = task?.let { t -> alarms.firstOrNull { it.taskId == t.id } }
            MealReminder(
                type = type,
                hour = alarm?.hour ?: type.defaultHour,
                minute = alarm?.minute ?: type.defaultMinute,
                enabled = alarm?.isEnabled == true && task.isEnabled,
                alarmId = alarm?.id
            )
        }
    }

    suspend fun analyze(text: String, type: MealType, dateKey: String): MealDraft {
        val eaten = NutritionFacts.sum(getMeals(dateKey).map { it.totals })
        return MealAnalyzer.analyze(
            text = text,
            type = type,
            config = aiCoachRepository.getConfig(),
            targets = getTargets(),
            eatenToday = eaten
        )
    }

    /** Saves the meal; returns the XP earned. Ticks the meal task and silences its alarm. */
    suspend fun saveMeal(type: MealType, dateKey: String, rawText: String, draft: MealDraft): Int {
        if (draft.items.isEmpty()) return 0
        val firstOfType = dao.countMeals(dateKey, type.id) == 0
        val mealId = dao.insertMeal(
            MealEntity(
                dateKey = dateKey,
                mealType = type.id,
                loggedAtMillis = System.currentTimeMillis(),
                rawText = rawText.trim(),
                comment = draft.comment,
                aiParsed = draft.aiParsed
            )
        )
        dao.insertItems(draft.items.map { it.toEntity(mealId) })

        if (dateKey != DateUtils.todayKey()) return 0
        var xp = 0
        val task = dao.getMealTask(type.id)
        if (task != null && task.isEnabled) {
            if (taskRepository.markTaskCompleted(task.id, dateKey)) {
                xp += gamificationRepository.awardTaskXpOnce(task.id, task.xpReward, dateKey)
            }
            alarmRepository.getAlarms(dateKey).filter { it.taskId == task.id }.forEach { alarm ->
                if (alarm.todayResponse != AlarmResponse.YES) {
                    alarmRepository.recordResponse(alarm.id, AlarmResponse.YES, dateKey)
                }
                TaskAlarmNotifier.dismiss(appContext, alarm.id)
            }
        } else if (firstOfType) {
            gamificationRepository.awardBonusXp(MEAL_XP)
            xp += MEAL_XP
        }
        return xp
    }

    suspend fun deleteMeal(mealId: Long) = dao.deleteMeal(mealId)

    suspend fun deleteItem(itemId: Long) = dao.deleteItem(itemId)

    /** Turns a meal reminder on/off or moves it. Creates the meal task + alarm the first time. */
    suspend fun setReminder(type: MealType, enabled: Boolean, hour: Int, minute: Int) {
        val task = ensureMealTask(type, enabled)
        val existing = alarmRepository.getAlarms().firstOrNull { it.taskId == task.id }
        val id = alarmRepository.upsertAlarm(
            (existing ?: TaskAlarm(
                taskId = task.id,
                hour = hour,
                minute = minute,
                promptText = type.question,
                snoozeMinutes = 15
            )).copy(hour = hour, minute = minute, isEnabled = enabled)
        )
        alarmRepository.getAlarm(id)?.let { TaskAlarmScheduler.schedule(appContext, it) }
    }

    private suspend fun ensureMealTask(type: MealType, enabled: Boolean): DailyTask {
        val existing = dao.getMealTask(type.id)
        if (existing != null) {
            val task = taskRepository.getTask(existing.id)!!
            if (task.isEnabled != enabled) taskRepository.upsertTask(task.copy(isEnabled = enabled))
            return task.copy(isEnabled = enabled)
        }
        val id = taskRepository.upsertTask(
            DailyTask(
                title = type.label,
                description = "Contale a Meek qué comiste en el ${type.label.lowercase()}",
                xpReward = MEAL_XP,
                orderIndex = 100 + type.ordinal,
                isEnabled = enabled,
                mealType = type.id
            )
        )
        return taskRepository.getTask(id)!!
    }

    /** One paragraph for Meek's coach prompt. */
    suspend fun coachContext(): String {
        val today = DateUtils.todayKey()
        val meals = getMeals(today)
        val targets = getTargets()
        val day = NutritionFacts.sum(meals.map { it.totals })
        val list = if (meals.isEmpty()) "todavía no registró comidas hoy" else meals.joinToString("; ") { meal ->
            "${meal.type.label}: ${meal.items.joinToString(", ") { it.name }} (${meal.totals.kcal.roundToInt()} kcal)"
        }
        return "- Alimentación hoy: $list. Total ${day.kcal.roundToInt()}/${targets.kcal.roundToInt()} kcal, " +
            "proteína ${day.protein.roundToInt()}/${targets.protein.roundToInt()} g, azúcar ${day.sugar.roundToInt()}/${targets.sugarMax.roundToInt()} g " +
            "(objetivo ${targets.goal.label.lowercase()}, ${targets.profileLabel})."
    }

    private fun assemble(meals: List<MealEntity>, items: List<MealItemRow>): List<Meal> {
        val byMeal = items.groupBy { it.mealId }
        return meals.mapNotNull { meal ->
            val type = MealType.fromId(meal.mealType) ?: return@mapNotNull null
            Meal(
                id = meal.id,
                dateKey = meal.dateKey,
                type = type,
                loggedAtMillis = meal.loggedAtMillis,
                rawText = meal.rawText,
                comment = meal.comment,
                aiParsed = meal.aiParsed,
                items = byMeal[meal.id].orEmpty().map { row ->
                    MealItem(
                        id = row.id,
                        name = row.name,
                        quantity = row.quantity,
                        unit = row.unit,
                        grams = row.grams,
                        facts = NutritionFacts(
                            row.kcal, row.protein, row.carbs, row.fat, row.sugar, row.fiber,
                            Micronutrient.decode(row.micros)
                        ),
                        recognized = row.recognized
                    )
                }
            )
        }
    }

    private fun MealItem.toEntity(mealId: Long) = MealItemEntity(
        mealId = mealId,
        name = name,
        quantity = quantity,
        unit = unit,
        grams = grams,
        kcal = facts.kcal,
        protein = facts.protein,
        carbs = facts.carbs,
        fat = facts.fat,
        sugar = facts.sugar,
        fiber = facts.fiber,
        recognized = recognized,
        micros = Micronutrient.encode(facts.micros)
    )

    companion object {
        const val MEAL_XP = 10
    }
}
