package com.celllock.app.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.celllock.app.domain.model.AlarmResponse
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TaskAlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_FIRE = "com.celllock.app.alarms.FIRE"
        const val ACTION_ANSWER = "com.celllock.app.alarms.ANSWER"
        const val EXTRA_RESPONSE = "extra_response"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        intent ?: return
        val alarmId = intent.getLongExtra(TaskAlarmScheduler.EXTRA_ALARM_ID, -1L)
        if (alarmId <= 0L) return
        val appContext = context.applicationContext
        val pending = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_FIRE -> TaskAlarmEngine.onAlarmFired(
                        context = appContext,
                        alarmId = alarmId,
                        isSnooze = intent.getBooleanExtra(TaskAlarmScheduler.EXTRA_IS_SNOOZE, false),
                        isTest = intent.getBooleanExtra(TaskAlarmScheduler.EXTRA_IS_TEST, false)
                    )

                    ACTION_ANSWER -> {
                        val response = intent.getStringExtra(EXTRA_RESPONSE)
                            ?.let { raw -> AlarmResponse.entries.firstOrNull { it.name == raw } }
                        if (response != null) {
                            TaskAlarmEngine.answer(appContext, alarmId, response)
                        }
                    }
                }
            } catch (_: Exception) {
                // Never crash the process from a background alarm.
            } finally {
                pending.finish()
            }
        }
    }
}
