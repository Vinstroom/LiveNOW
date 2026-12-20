package com.celllock.app.focus

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.celllock.app.MainActivity
import com.celllock.app.R
import com.celllock.app.data.local.CellLockDatabase
import com.celllock.app.data.local.FocusSessionEntity
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.domain.model.FocusHistoryEntry
import com.celllock.app.domain.model.FocusResult
import com.celllock.app.domain.model.FocusRules
import com.celllock.app.domain.model.FocusSession
import com.celllock.app.domain.model.FocusStats
import com.celllock.app.domain.repository.GamificationRepository
import com.celllock.app.domain.model.DateUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Focus Mode: for 15–60 minutes every app is off-limits (the accessibility service shows the
 * forest screen instead). The running block lives in SharedPreferences so it survives the app
 * being killed or the phone rebooting.
 */
class FocusModeManager(
    context: Context,
    db: CellLockDatabase,
    private val gamificationRepository: GamificationRepository
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val focusDao = db.focusDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    private val _active = MutableStateFlow(readSession())
    val active: StateFlow<FocusSession?> = _active.asStateFlow()

    private val _lastResult = MutableStateFlow<FocusResult?>(null)
    /** How the last block ended, until a screen shows it and calls [clearResult]. */
    val lastResult: StateFlow<FocusResult?> = _lastResult.asStateFlow()

    /** Cheap, synchronous check for the accessibility service. */
    fun isBlocking(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val session = _active.value ?: return false
        if (session.isOver(nowMillis)) {
            scope.launch { finalizeIfExpired() }
            return false
        }
        return true
    }

    suspend fun start(minutes: Int): FocusSession = mutex.withLock {
        _active.value?.takeIf { !it.isOver() }?.let { return@withLock it }
        val now = System.currentTimeMillis()
        val session = FocusSession(
            startedAtMillis = now,
            endsAtMillis = now + minutes.coerceIn(1, 180) * 60_000L,
            minutes = minutes
        )
        writeSession(session)
        _active.value = session
        _lastResult.value = null
        FocusAlarm.schedule(appContext, session.endsAtMillis)
        FocusNotifier.showRunning(appContext, session)
        session
    }

    /** Pays out a block whose time is up. No-op while it is still running. */
    suspend fun finalizeIfExpired(): FocusResult? = mutex.withLock {
        val session = _active.value ?: return@withLock null
        if (!session.isOver()) return@withLock null
        clearSession()
        val xp = FocusRules.rewardXp(session.minutes)
        focusDao.insert(
            FocusSessionEntity(
                startedAtMillis = session.startedAtMillis,
                endedAtMillis = session.endsAtMillis,
                plannedMinutes = session.minutes,
                completed = true,
                xpDelta = xp,
                dateKey = DateUtils.todayKey()
            )
        )
        gamificationRepository.awardBonusXp(xp)
        val result = FocusResult.Completed(minutes = session.minutes, xpEarned = xp)
        _lastResult.value = result
        FocusNotifier.showCompleted(appContext, result)
        result
    }

    /** Quit early (already password-checked by the UI). Costs [FocusRules.penaltyXp]. */
    suspend fun abort(): FocusResult? {
        val session = _active.value ?: return null
        if (session.isOver()) return finalizeIfExpired()
        return mutex.withLock {
            val current = _active.value ?: return@withLock null
            clearSession()
            val now = System.currentTimeMillis()
            val removed = gamificationRepository.deductXp(FocusRules.penaltyXp(current.minutes))
            focusDao.insert(
                FocusSessionEntity(
                    startedAtMillis = current.startedAtMillis,
                    endedAtMillis = now,
                    plannedMinutes = current.minutes,
                    completed = false,
                    xpDelta = -removed,
                    dateKey = DateUtils.todayKey()
                )
            )
            val result = FocusResult.Aborted(
                minutes = current.minutes,
                xpLost = removed,
                minutesDone = ((now - current.startedAtMillis) / 60_000L).toInt()
            )
            _lastResult.value = result
            FocusNotifier.cancel(appContext)
            result
        }
    }

    fun clearResult() {
        _lastResult.value = null
    }

    /** App start / reboot: re-arm the end alarm or pay out a block that ended meanwhile. */
    fun restore() {
        val session = _active.value ?: return
        if (session.isOver()) {
            scope.launch { finalizeIfExpired() }
        } else {
            FocusAlarm.schedule(appContext, session.endsAtMillis)
            FocusNotifier.showRunning(appContext, session)
        }
    }

    fun observeStats(limit: Int = 8): Flow<FocusStats> = combine(
        focusDao.observeCompletedCount(),
        focusDao.observeCompletedMinutes(),
        focusDao.observeAbortedCount(),
        focusDao.observeRecent(limit)
    ) { completed, minutes, aborted, recent ->
        FocusStats(
            completedSessions = completed,
            completedMinutes = minutes,
            abortedSessions = aborted,
            recent = recent.map {
                FocusHistoryEntry(
                    id = it.id,
                    startedAtMillis = it.startedAtMillis,
                    plannedMinutes = it.plannedMinutes,
                    completed = it.completed,
                    xpDelta = it.xpDelta
                )
            }
        )
    }

    private fun readSession(): FocusSession? {
        val endsAt = prefs.getLong(KEY_ENDS_AT, 0L)
        if (endsAt <= 0L) return null
        return FocusSession(
            startedAtMillis = prefs.getLong(KEY_STARTED_AT, endsAt),
            endsAtMillis = endsAt,
            minutes = prefs.getInt(KEY_MINUTES, 0)
        )
    }

    private fun writeSession(session: FocusSession) {
        prefs.edit()
            .putLong(KEY_STARTED_AT, session.startedAtMillis)
            .putLong(KEY_ENDS_AT, session.endsAtMillis)
            .putInt(KEY_MINUTES, session.minutes)
            .commit()
    }

    private fun clearSession() {
        prefs.edit().clear().commit()
        _active.value = null
        FocusAlarm.cancel(appContext)
    }

    private companion object {
        const val PREFS = "live_now_focus"
        const val KEY_STARTED_AT = "started_at"
        const val KEY_ENDS_AT = "ends_at"
        const val KEY_MINUTES = "minutes"
    }
}

/** Wakes the app when a block ends so the XP and the "done" notification arrive on time. */
object FocusAlarm {
    private const val REQUEST_CODE = 9100

    fun schedule(context: Context, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = pendingIntent(context)
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        }
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent(context))
    }

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, FocusEndReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

class FocusEndReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val manager = (context.applicationContext as? CellLockAppProvider)
            ?.appContainer?.focusModeManager ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (manager.finalizeIfExpired() == null) {
                    // Fired a little early (inexact alarm): try again at the real end.
                    manager.active.value?.let { FocusAlarm.schedule(context.applicationContext, it.endsAtMillis) }
                }
            } finally {
                pending.finish()
            }
        }
    }
}

object FocusNotifier {
    private const val CHANNEL_ID = "live_now_focus"
    private const val NOTIFICATION_ID = 9101

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Focus Mode", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Cuenta regresiva y fin de Focus Mode"
                setShowBadge(false)
            }
        )
    }

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        NOTIFICATION_ID,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun showRunning(context: Context, session: FocusSession) {
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mascot)
            .setContentTitle("Focus Mode · ${session.minutes} min")
            .setContentText("Meek cuida tu teléfono. Volvé a lo tuyo 🌲")
            .setWhen(session.endsAtMillis)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(openApp(context))
            .build()
        notify(context, notification)
    }

    fun showCompleted(context: Context, result: FocusResult.Completed) {
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mascot)
            .setContentTitle("¡Focus Mode completado! +${result.xpEarned} XP")
            .setContentText("${result.minutes} minutos de foco puro. Meek está orgulloso.")
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .build()
        notify(context, notification)
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
    }

    private fun notify(context: Context, notification: android.app.Notification) {
        runCatching {
            val manager = NotificationManagerCompat.from(context)
            if (manager.areNotificationsEnabled()) manager.notify(NOTIFICATION_ID, notification)
        }
    }
}
