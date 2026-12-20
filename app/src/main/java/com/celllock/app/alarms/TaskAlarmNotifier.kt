package com.celllock.app.alarms

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import com.celllock.app.R
import com.celllock.app.domain.model.AlarmResponse
import com.celllock.app.domain.model.TaskAlarm

object TaskAlarmNotifier {

    const val CHANNEL_ID = "live_now_task_alarms"
    /** Used while the full-screen ring screen is playing the sound itself. */
    const val QUIET_CHANNEL_ID = "live_now_task_alarms_quiet"
    private const val RING_TIMEOUT_MILLIS = 10 * 60_000L

    fun notificationId(alarmId: Long): Int = 40_000 + (alarmId % 1_000_000L).toInt()

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_alarms_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_alarms_desc)
            setSound(
                sound,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 600L, 400L, 600L, 400L, 600L)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    private fun ensureQuietChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(QUIET_CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            QUIET_CHANNEL_ID,
            context.getString(R.string.notification_channel_alarms_quiet_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notification_channel_alarms_desc)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(channel)
    }

    fun showRinging(context: Context, alarm: TaskAlarm, mascotName: String, silent: Boolean = false) {
        ensureChannel(context)
        ensureQuietChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val ringIntent = AlarmRingActivity.createIntent(context, alarm.id)
        val ringPendingIntent = PendingIntent.getActivity(
            context,
            TaskAlarmScheduler.requestCode(alarm.id, 2),
            ringIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val channelId = if (silent) QUIET_CHANNEL_ID else AlarmSounds.channelFor(context, alarm.sound)
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_mascot)
            .setContentTitle("EY! 👋 $mascotName te pregunta")
            .setContentText(alarm.question)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("${alarm.question}\n${alarm.taskTitle} · ${alarm.timeLabel}")
            )
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .apply { if (!silent) setFullScreenIntent(ringPendingIntent, true) }
            .setContentIntent(ringPendingIntent)
            .setOngoing(silent)
            .setAutoCancel(false)
            .setTimeoutAfter(RING_TIMEOUT_MILLIS)
            .addAction(0, "Sí ✓", answerPendingIntent(context, alarm.id, AlarmResponse.YES))
            .addAction(0, "No", answerPendingIntent(context, alarm.id, AlarmResponse.NO))
            .addAction(
                0,
                "Posponer ${alarm.snoozeMinutes} min",
                answerPendingIntent(context, alarm.id, AlarmResponse.SNOOZED)
            )
            .build()
            .apply {
                // Keep ringing until the user answers (or the timeout hits).
                if (!silent) flags = flags or Notification.FLAG_INSISTENT
            }

        try {
            manager.notify(notificationId(alarm.id), notification)
        } catch (_: SecurityException) {
            // Notifications not allowed; nothing else we can do from the background.
        }
    }

    fun dismiss(context: Context, alarmId: Long) {
        context.getSystemService(NotificationManager::class.java)?.cancel(notificationId(alarmId))
    }

    private fun answerPendingIntent(
        context: Context,
        alarmId: Long,
        response: AlarmResponse
    ): PendingIntent {
        val intent = Intent(context, TaskAlarmReceiver::class.java).apply {
            action = TaskAlarmReceiver.ACTION_ANSWER
            data = Uri.parse("livenow://alarm/$alarmId/answer/${response.name}")
            putExtra(TaskAlarmScheduler.EXTRA_ALARM_ID, alarmId)
            putExtra(TaskAlarmReceiver.EXTRA_RESPONSE, response.name)
        }
        val slot = when (response) {
            AlarmResponse.YES -> 3
            AlarmResponse.NO -> 4
            AlarmResponse.SNOOZED -> 5
            AlarmResponse.PENDING -> 6
        }
        return PendingIntent.getBroadcast(
            context,
            TaskAlarmScheduler.requestCode(alarmId, slot),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}
