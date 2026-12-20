package com.celllock.app.alarms

import android.content.Context
import android.provider.Settings
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.domain.model.AlarmResponse
import com.celllock.app.domain.model.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

/** What happens when an alarm rings and when the user answers Sí / No / Posponer. */
object TaskAlarmEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun onAlarmFired(
        context: Context,
        alarmId: Long,
        isSnooze: Boolean,
        isTest: Boolean
    ) {
        val appContext = context.applicationContext
        val container = (appContext as? CellLockAppProvider)?.appContainer ?: return
        val repository = container.taskAlarmRepository
        val alarm = repository.getAlarm(alarmId)
        if (alarm == null) {
            TaskAlarmScheduler.cancel(appContext, alarmId)
            return
        }

        if (!isSnooze && !isTest) {
            // Arm the next occurrence first, so a crash below never breaks the recurrence.
            TaskAlarmScheduler.schedule(appContext, alarm)
        }

        if (!isTest) {
            if (!alarm.isEnabled) return
            if (!isSnooze && !alarm.isScheduledOn(LocalDate.now().dayOfWeek)) return
            // Already answered "Sí" today → nothing to remind.
            if (alarm.todayResponse == AlarmResponse.YES) return
            val task = container.taskRepository.getTask(alarm.taskId)
            // Postponed, but the task was ticked off by hand in the meantime.
            if (isSnooze && task?.isCompletedToday == true) return
            // Daily goal (e.g. 2.5 L of water) already reached → no more reminders today.
            if (task != null && task.isQuantified && task.isCompletedToday) return
            // Meal already told to Meek → no "¿Ya desayunaste?".
            if (task != null && task.isMealTask && task.isCompletedToday) return
        }

        repository.recordResponse(alarmId, AlarmResponse.PENDING)
        val mascotName = runCatching { container.aiCoachRepository.getConfig().mascotName }
            .getOrNull()
            ?.ifBlank { null }
            ?: "Meek"
        // Take over the whole screen when we're allowed to start activities from the
        // background ("Mostrar sobre otras apps"); the ring screen then plays the alarm itself
        // and the notification stays silent. Otherwise fall back to a loud full-screen-intent
        // notification (Android shows only a heads-up pop-up while the phone is in use).
        val launchedFullScreen = Settings.canDrawOverlays(appContext) && runCatching {
            appContext.startActivity(AlarmRingActivity.createIntent(appContext, alarm.id, ringInApp = true))
        }.isSuccess
        TaskAlarmNotifier.showRinging(appContext, alarm, mascotName, silent = launchedFullScreen)
    }

    suspend fun answer(context: Context, alarmId: Long, response: AlarmResponse) {
        val appContext = context.applicationContext
        TaskAlarmNotifier.dismiss(appContext, alarmId)
        val container = (appContext as? CellLockAppProvider)?.appContainer ?: return
        val alarm = container.taskAlarmRepository.getAlarm(alarmId) ?: return
        val today = DateUtils.todayKey()
        // Answered "Sí" already (e.g. from the notification AND the full-screen prompt).
        if (alarm.todayResponse == AlarmResponse.YES) return

        container.taskAlarmRepository.recordResponse(alarmId, response, today)

        when (response) {
            AlarmResponse.YES -> {
                val task = container.taskRepository.getTask(alarm.taskId, today) ?: return
                val dose = alarm.amount.takeIf { it > 0 } ?: task.effectiveStep
                val newlyCompleted = if (task.isQuantified && dose > 0) {
                    container.taskRepository
                        .addProgress(task.id, dose, today, alarmId = alarm.id)
                        ?.newlyCompleted == true
                } else {
                    container.taskRepository.markTaskCompleted(task.id, today)
                }
                if (newlyCompleted) {
                    container.gamificationRepository.awardTaskXpOnce(task.id, task.xpReward, today)
                }
            }

            AlarmResponse.SNOOZED -> TaskAlarmScheduler.scheduleSnooze(
                appContext,
                alarmId,
                alarm.snoozeMinutes
            )

            AlarmResponse.NO, AlarmResponse.PENDING -> Unit
        }
    }

    /** Fire-and-forget answer that survives the calling Activity finishing. */
    fun answerAsync(context: Context, alarmId: Long, response: AlarmResponse) {
        val appContext = context.applicationContext
        scope.launch { runCatching { answer(appContext, alarmId, response) } }
    }
}
