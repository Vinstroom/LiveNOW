package com.celllock.app.enforcement

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.celllock.app.alarms.TaskAlarmScheduler
import com.celllock.app.domain.CellLockAppProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {

    private val handledActions = setOf(
        Intent.ACTION_BOOT_COMPLETED,
        Intent.ACTION_MY_PACKAGE_REPLACED,
        Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED,
        AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
    )

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action !in handledActions) return
        val appContext = context.applicationContext
        // Crash-safe wake-up hook so the package initializes and the
        // system AccessibilityService manager reconnects cleanly.
        runCatching { PermissionHelper.getPermissionStatus(appContext) }

        // Alarms set with AlarmManager are wiped on reboot / clock changes → re-arm them.
        val container = (appContext as? CellLockAppProvider)?.appContainer ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                TaskAlarmScheduler.rescheduleAll(appContext, container.taskAlarmRepository)
                container.focusModeManager.restore()
            } finally {
                pending.finish()
            }
        }
    }
}
