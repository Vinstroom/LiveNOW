package com.celllock.app.enforcement

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.celllock.app.R
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.domain.model.ActiveSessionState
import com.celllock.app.domain.model.GateTriggerReason
import com.celllock.app.ui.components.formatDuration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SessionMonitorService : Service() {

    companion object {
        const val CHANNEL_ID = "cell_lock_session_channel"
        const val NOTIFICATION_ID = 4101
        const val ACTION_START = "com.celllock.app.enforcement.ACTION_START"
        const val ACTION_END_SESSION = "com.celllock.app.enforcement.ACTION_END_SESSION"

        private const val REQUEST_CODE_OPEN_APP = 101
        private const val REQUEST_CODE_END_SESSION = 102

        fun start(context: Context) {
            val intent = Intent(context, SessionMonitorService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, SessionMonitorService::class.java)
            runCatching {
                context.stopService(intent)
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var monitorJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as? CellLockAppProvider)?.appContainer
        val coordinator = container?.sessionCoordinator as? SessionCoordinator

        if (intent?.action == ACTION_END_SESSION) {
            coordinator?.endActiveSession()
            navigateHome()
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        val currentSession = coordinator?.activeSession?.value
        startForegroundCompat(buildSessionNotification(currentSession))

        if (container == null || coordinator == null || currentSession == null) {
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        startMonitoringLoop(container, coordinator)
        return START_NOT_STICKY
    }

    private fun startMonitoringLoop(
        container: com.celllock.app.domain.AppContainer,
        coordinator: SessionCoordinator
    ) {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            while (isActive) {
                delay(1_000L)

                val beforeTick = coordinator.activeSession.value
                if (beforeTick == null) {
                    stopForegroundCompat()
                    stopSelf()
                    break
                }

                val triggerReason = coordinator.onSessionTickSecond()
                if (triggerReason == GateTriggerReason.SESSION_EXPIRED ||
                    triggerReason == GateTriggerReason.DAILY_LIMIT_REACHED
                ) {
                    handleSessionExpired(container, coordinator, beforeTick, triggerReason)
                    break
                }

                val updated = coordinator.activeSession.value
                if (updated == null) {
                    stopForegroundCompat()
                    stopSelf()
                    break
                }

                updateNotification(updated)
            }
        }
    }

    private suspend fun handleSessionExpired(
        container: com.celllock.app.domain.AppContainer,
        coordinator: SessionCoordinator,
        session: ActiveSessionState,
        reason: GateTriggerReason
    ) {
        runCatching {
            container.gamificationRepository.recordSessionCompleted()
        }

        coordinator.markGateLaunched(session.packageName)

        val gateIntent = LockGateActivity.createIntent(
            context = this,
            packageName = session.packageName,
            appName = session.appName,
            reason = reason
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        runCatching { startActivity(gateIntent) }

        coordinator.endActiveSession()
        stopForegroundCompat()
        stopSelf()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_session_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_session_desc)
            setShowBadge(false)
            enableVibration(false)
            enableLights(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun updateNotification(session: ActiveSessionState) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        manager.notify(NOTIFICATION_ID, buildSessionNotification(session))
    }

    private fun buildSessionNotification(session: ActiveSessionState?): Notification {
        val openAppIntent = packageManager.getLaunchIntentForPackage(packageName)
        val contentPendingIntent = openAppIntent?.let {
            PendingIntent.getActivity(
                this,
                REQUEST_CODE_OPEN_APP,
                it,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }

        val endSessionIntent = Intent(this, SessionMonitorService::class.java).apply {
            action = ACTION_END_SESSION
        }
        val endPendingIntent = PendingIntent.getService(
            this,
            REQUEST_CODE_END_SESSION,
            endSessionIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val title = if (session != null) {
            "${session.appName} • ${formatDuration(session.sessionRemainingSeconds)}"
        } else {
            "Sesión activa en Cell Lock"
        }

        val subtitle = when {
            session == null -> "Monitoreando tu tiempo de enfoque"
            session.dailyTotalSeconds > 0L ->
                "Restan ${formatDuration(session.dailyRemainingSeconds)} hoy"
            else -> "Sin límite diario configurado"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_lock)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPendingIntent)
            .addAction(
                R.drawable.ic_shield_lock,
                "Terminar sesión",
                endPendingIntent
            )
            .build()
    }

    private fun navigateHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { startActivity(homeIntent) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        monitorJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
