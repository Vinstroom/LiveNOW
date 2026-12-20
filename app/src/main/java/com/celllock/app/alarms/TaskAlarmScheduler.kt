package com.celllock.app.alarms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.celllock.app.domain.model.TaskAlarm
import com.celllock.app.domain.repository.TaskAlarmRepository
import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Arms recurring task alarms with [AlarmManager]. Each alarm has two independent slots:
 * the recurring "main" trigger and a one-shot "snooze" trigger, so postponing never
 * cancels tomorrow's regular reminder.
 */
object TaskAlarmScheduler {

    const val EXTRA_ALARM_ID = "extra_alarm_id"
    const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    const val EXTRA_IS_TEST = "extra_is_test"

    /** Next moment (strictly after [now]) this alarm should ring, or null if it has no days. */
    fun nextTriggerAfter(alarm: TaskAlarm, now: ZonedDateTime): ZonedDateTime? {
        if (alarm.daysMask and TaskAlarm.EVERY_DAY_MASK == 0) return null
        val time = LocalTime.of(alarm.hour.coerceIn(0, 23), alarm.minute.coerceIn(0, 59))
        for (offset in 0L..7L) {
            val date = now.toLocalDate().plusDays(offset)
            if (!alarm.isScheduledOn(date.dayOfWeek)) continue
            val candidate = ZonedDateTime.of(date, time, now.zone)
            if (candidate.isAfter(now)) return candidate
        }
        return null
    }

    fun schedule(context: Context, alarm: TaskAlarm) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pendingIntent = firePendingIntent(context, alarm.id, isSnooze = false)
        if (!alarm.isEnabled) {
            alarmManager.cancel(pendingIntent)
            cancelSnooze(context, alarm.id)
            return
        }
        val next = nextTriggerAfter(alarm, ZonedDateTime.now())
        if (next == null) {
            alarmManager.cancel(pendingIntent)
            return
        }
        setWakeUpAlarm(context, alarmManager, next.toInstant().toEpochMilli(), pendingIntent)
    }

    fun scheduleSnooze(context: Context, alarmId: Long, minutes: Int) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val triggerAt = System.currentTimeMillis() + minutes.coerceIn(1, 120) * 60_000L
        setWakeUpAlarm(
            context,
            alarmManager,
            triggerAt,
            firePendingIntent(context, alarmId, isSnooze = true)
        )
    }

    fun cancel(context: Context, alarmId: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(firePendingIntent(context, alarmId, isSnooze = false))
        cancelSnooze(context, alarmId)
    }

    private fun cancelSnooze(context: Context, alarmId: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        alarmManager.cancel(firePendingIntent(context, alarmId, isSnooze = true))
    }

    suspend fun rescheduleAll(context: Context, repository: TaskAlarmRepository) {
        runCatching {
            repository.getAlarms().forEach { schedule(context, it) }
        }
    }

    /** Rings the alarm right now (used by "Probar ahora"). Does not touch the schedule. */
    fun fireNowForTest(context: Context, alarmId: Long) {
        val intent = Intent(context, TaskAlarmReceiver::class.java).apply {
            action = TaskAlarmReceiver.ACTION_FIRE
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_IS_TEST, true)
        }
        context.sendBroadcast(intent)
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
        return alarmManager.canScheduleExactAlarms()
    }

    private fun setWakeUpAlarm(
        context: Context,
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        try {
            if (canScheduleExactAlarms(context)) {
                // setAlarmClock = a real user-facing alarm: never batched or deferred by
                // Doze or OEM battery managers (ColorOS otherwise adds up to a 1h window).
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerAtMillis, openAlarmsPendingIntent(context)),
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    /** Where the system sends the user when they tap the alarm icon in the status bar. */
    private fun openAlarmsPendingIntent(context: Context): PendingIntent {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(context, com.celllock.app.MainActivity::class.java)
        return PendingIntent.getActivity(
            context,
            7_777,
            launch,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun firePendingIntent(context: Context, alarmId: Long, isSnooze: Boolean): PendingIntent {
        val slot = if (isSnooze) "snooze" else "main"
        val intent = Intent(context, TaskAlarmReceiver::class.java).apply {
            action = TaskAlarmReceiver.ACTION_FIRE
            data = Uri.parse("livenow://alarm/$alarmId/$slot")
            putExtra(EXTRA_ALARM_ID, alarmId)
            putExtra(EXTRA_IS_SNOOZE, isSnooze)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode(alarmId, if (isSnooze) 1 else 0),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    /** Stable, distinct request codes per alarm & slot (0 = main, 1 = snooze, 2.. = answers). */
    internal fun requestCode(alarmId: Long, slot: Int): Int =
        ((alarmId % 50_000_000L).toInt() * 8) + slot
}
