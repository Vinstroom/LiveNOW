package com.celllock.app.alarms

import android.content.Context
import com.celllock.app.domain.AppContainer
import com.celllock.app.domain.model.DailyTask
import com.celllock.app.domain.model.TaskAlarm
import kotlinx.coroutines.flow.first

/**
 * The owner's daily routine, installed once (2026-12-21):
 * - 3 L of water as 6 × 500 ml, one alarm per batch spread over the day.
 * - Creatine loading: 20 g as 4 × 5 g, with meals. Lower to maintenance later by editing the task.
 *
 * Reuses an existing "agua"/"creatina" goal task if there is one (its alarms are replaced),
 * otherwise creates it, so re-running never duplicates anything.
 */
object RoutinePreset {
    private const val PREFS = "live_now_presets"
    private const val KEY = "water_creatine_routine_v1"

    private data class Routine(
        val keyword: String,
        val title: String,
        val description: String,
        val target: Int,
        val step: Int,
        val unit: String,
        val xp: Int,
        val prompt: String,
        val times: List<Pair<Int, Int>>
    )

    private val ROUTINES = listOf(
        Routine(
            keyword = "agua",
            title = "Tomar 3 L de agua",
            description = "6 tandas de 500 ml repartidas en el día.",
            target = 3000,
            step = 500,
            unit = "ml",
            xp = 25,
            prompt = "¿Tomaste tus 500 ml de agua?",
            times = listOf(8 to 0, 10 to 30, 13 to 0, 15 to 30, 18 to 0, 20 to 30)
        ),
        Routine(
            keyword = "creatina",
            title = "Creatina · carga 20 g",
            description = "Fase de carga: 4 tomas de 5 g con las comidas.",
            target = 20,
            step = 5,
            unit = "g",
            xp = 20,
            prompt = "¿Tomaste tus 5 g de creatina?",
            times = listOf(8 to 30, 13 to 30, 17 to 30, 21 to 30)
        )
    )

    suspend fun applyOnce(context: Context, container: AppContainer) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY, false)) return
        runCatching {
            val tasks = container.taskRepository
            val alarms = container.taskAlarmRepository
            val existing = tasks.observeTasksForDate().first()
            var nextOrder = (existing.maxOfOrNull { it.orderIndex } ?: -1) + 1

            ROUTINES.forEach { r ->
                val match = existing.firstOrNull { it.isQuantified && it.title.contains(r.keyword, ignoreCase = true) }
                val base = match ?: DailyTask(title = r.title, orderIndex = nextOrder++)
                val taskId = tasks.upsertTask(
                    base.copy(
                        title = r.title,
                        description = r.description,
                        xpReward = r.xp,
                        isEnabled = true,
                        targetAmount = r.target,
                        stepAmount = r.step,
                        unit = r.unit
                    )
                )
                alarms.deleteAlarmsForTask(taskId).forEach { oldId ->
                    TaskAlarmScheduler.cancel(context, oldId)
                    TaskAlarmNotifier.dismiss(context, oldId)
                }
                r.times.forEach { (hour, minute) ->
                    val savedId = alarms.upsertAlarm(
                        TaskAlarm(
                            taskId = taskId,
                            hour = hour,
                            minute = minute,
                            promptText = r.prompt,
                            amount = r.step,
                            unit = r.unit,
                            soundUri = AlarmSounds.DEFAULT.uri,
                            soundTitle = AlarmSounds.DEFAULT.title
                        )
                    )
                    alarms.getAlarm(savedId)?.let { TaskAlarmScheduler.schedule(context, it) }
                }
            }
        }.onSuccess {
            prefs.edit().putBoolean(KEY, true).apply()
        }
    }
}
