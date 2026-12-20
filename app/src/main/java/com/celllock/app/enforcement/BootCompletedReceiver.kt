package com.celllock.app.enforcement

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        // Crash-safe wake-up hook so the package initializes and the
        // system AccessibilityService manager reconnects cleanly.
        runCatching {
            PermissionHelper.getPermissionStatus(context.applicationContext)
        }
    }
}
