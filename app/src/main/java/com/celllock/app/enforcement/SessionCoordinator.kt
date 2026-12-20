package com.celllock.app.enforcement

import android.content.Context
import android.os.SystemClock
import com.celllock.app.domain.SessionStateProvider
import com.celllock.app.domain.model.ActiveSessionState
import com.celllock.app.domain.model.AppSessionLog
import com.celllock.app.domain.model.DateUtils
import com.celllock.app.domain.model.GateTriggerReason
import com.celllock.app.domain.model.LockedApp
import com.celllock.app.domain.repository.GamificationRepository
import com.celllock.app.domain.repository.LockedAppRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SessionCoordinator(
    private val context: Context,
    private val lockedAppRepository: LockedAppRepository,
    private val gamificationRepository: GamificationRepository
) : SessionStateProvider {

    companion object {
        private const val FLUSH_INTERVAL_SECONDS = 5L
        private const val AWAY_END_GRACE_MS = 5_000L
        private const val GATE_LAUNCH_COOLDOWN_MS = 650L
        private const val GATE_SETTLE_WINDOW_MS = 900L
        private const val RESISTED_SUPPRESSION_MS = 450L
    }

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateLock = Any()

    private val _activeSession = MutableStateFlow<ActiveSessionState?>(null)
    override val activeSession: StateFlow<ActiveSessionState?> = _activeSession.asStateFlow()

    @Volatile
    var isGateActivityVisible: Boolean = false

    @Volatile
    private var lastGateLaunchGlobalElapsedMs: Long = 0L

    private var activeSessionDateKey: String = DateUtils.todayKey()
    private var activeSessionStartedAtMillis: Long = 0L
    private var activeSessionElapsedSeconds: Long = 0L
    private var unsavedUsageSeconds: Long = 0L
    private var activeHasDailyLimit: Boolean = false

    private var currentForegroundPackage: String? = null
    private var awayFromTargetSinceElapsedMs: Long? = null

    private val lastGateLaunchElapsedByPkg = mutableMapOf<String, Long>()
    private val resistedSuppressionUntilElapsedByPkg = mutableMapOf<String, Long>()

    override fun startUnlockedSession(app: LockedApp) {
        startUnlockedSessionInternal(app = app, allowOverDailyLimit = false)
    }

    internal fun startUnlockedSessionInternal(
        app: LockedApp,
        allowOverDailyLimit: Boolean
    ) {
        val nowMillis = System.currentTimeMillis()

        val hasDailyLimit = app.dailyLimitMinutes > 0
        val hasSessionLimit = app.sessionLimitMinutes > 0
        val dailyRemaining = if (hasDailyLimit) app.remainingTodaySeconds else 0L

        val effectiveSessionSeconds = when {
            hasDailyLimit && dailyRemaining > 0L && hasSessionLimit ->
                minOf(app.sessionLimitSeconds, dailyRemaining)
            hasDailyLimit && dailyRemaining > 0L -> dailyRemaining
            hasDailyLimit && allowOverDailyLimit && hasSessionLimit -> app.sessionLimitSeconds
            hasDailyLimit && allowOverDailyLimit -> 10L * 60L
            !hasDailyLimit && hasSessionLimit -> app.sessionLimitSeconds
            !hasDailyLimit -> 10L * 60L
            else -> 0L
        }

        if (hasDailyLimit && dailyRemaining <= 0L && !allowOverDailyLimit) return
        if (effectiveSessionSeconds <= 0L) return

        val trackDailyCutoff = hasDailyLimit && !allowOverDailyLimit

        val flushPayload = synchronized(stateLock) {
            val previousFlush = captureFlushLocked(recordLog = true)

            activeSessionDateKey = DateUtils.todayKey()
            activeSessionStartedAtMillis = nowMillis
            activeSessionElapsedSeconds = 0L
            unsavedUsageSeconds = 0L
            activeHasDailyLimit = trackDailyCutoff
            currentForegroundPackage = app.packageName
            awayFromTargetSinceElapsedMs = null
            resistedSuppressionUntilElapsedByPkg.remove(app.packageName)

            _activeSession.value = ActiveSessionState(
                packageName = app.packageName,
                appName = app.appName,
                sessionRemainingSeconds = effectiveSessionSeconds,
                sessionTotalSeconds = effectiveSessionSeconds,
                dailyRemainingSeconds = dailyRemaining,
                dailyTotalSeconds = if (hasDailyLimit) app.dailyLimitSeconds else 0L,
                isExpired = false
            )
            previousFlush
        }

        if (flushPayload != null) {
            scope.launch { persistFlush(flushPayload) }
        }

        SessionMonitorService.start(appContext)
    }

    override fun endActiveSession() {
        val flushPayload = synchronized(stateLock) {
            val payload = captureFlushLocked(recordLog = true)
            clearSessionStateLocked()
            payload
        }

        if (flushPayload != null) {
            scope.launch { persistFlush(flushPayload) }
        }

        SessionMonitorService.stop(appContext)
    }

    override fun markAppResisted(packageName: String) {
        val nowElapsed = SystemClock.elapsedRealtime()
        val endActiveFirst: Boolean

        synchronized(stateLock) {
            resistedSuppressionUntilElapsedByPkg[packageName] = nowElapsed + RESISTED_SUPPRESSION_MS
            endActiveFirst = _activeSession.value?.packageName == packageName
        }

        if (endActiveFirst) {
            endActiveSession()
        }

        scope.launch {
            runCatching {
                // GamificationRepository.recordResistedOpen atomically records the resisted
                // AppSessionLog entry alongside XP, streak, and achievement updates.
                gamificationRepository.recordResistedOpen(packageName)
            }
        }
    }

    override fun isAppCurrentlyUnlocked(packageName: String): Boolean {
        val session = _activeSession.value ?: return false
        return session.packageName == packageName &&
            !session.isExpired &&
            session.sessionRemainingSeconds > 0L
    }

    fun onForegroundAppChanged(packageName: String) {
        val nowElapsed = SystemClock.elapsedRealtime()
        var shouldEndSession = false

        synchronized(stateLock) {
            currentForegroundPackage = packageName
            val session = _activeSession.value ?: return
            if (session.isExpired) return

            if (packageName == session.packageName) {
                awayFromTargetSinceElapsedMs = null
            } else {
                val awaySince = awayFromTargetSinceElapsedMs
                if (awaySince == null) {
                    awayFromTargetSinceElapsedMs = nowElapsed
                } else if (nowElapsed - awaySince > AWAY_END_GRACE_MS) {
                    shouldEndSession = true
                }
            }
        }

        if (shouldEndSession) {
            endActiveSession()
        }
    }

    suspend fun onSessionTickSecond(): GateTriggerReason? {
        val nowElapsed = SystemClock.elapsedRealtime()
        var flushPayload: FlushPayload? = null
        var shouldEndBecauseAway = false
        var triggerReason: GateTriggerReason? = null

        synchronized(stateLock) {
            val session = _activeSession.value ?: return null
            if (session.isExpired) {
                return if (activeHasDailyLimit && session.dailyRemainingSeconds <= 0L) {
                    GateTriggerReason.DAILY_LIMIT_REACHED
                } else {
                    GateTriggerReason.SESSION_EXPIRED
                }
            }

            // If user left the unlocked app for more than 5 seconds, end cleanly
            val awaySince = awayFromTargetSinceElapsedMs
            if (awaySince != null && nowElapsed - awaySince > AWAY_END_GRACE_MS) {
                shouldEndBecauseAway = true
                flushPayload = captureFlushLocked(recordLog = true)
                clearSessionStateLocked()
                return@synchronized
            }

            // Pause ticking while user is temporarily outside (within the 5s grace window)
            // so daily time isn't wasted during brief switches or notification shade glances.
            val isTargetActive = currentForegroundPackage == null ||
                currentForegroundPackage == session.packageName
            if (!isTargetActive && awaySince != null) {
                return null
            }

            val nextSessionRemaining = (session.sessionRemainingSeconds - 1L).coerceAtLeast(0L)
            val nextDailyRemaining = if (activeHasDailyLimit) {
                (session.dailyRemainingSeconds - 1L).coerceAtLeast(0L)
            } else {
                0L
            }

            activeSessionElapsedSeconds += 1L
            unsavedUsageSeconds += 1L

            val dailyReached = activeHasDailyLimit && nextDailyRemaining <= 0L
            val sessionExpired = nextSessionRemaining <= 0L

            if (dailyReached || sessionExpired) {
                _activeSession.value = session.copy(
                    sessionRemainingSeconds = nextSessionRemaining,
                    dailyRemainingSeconds = nextDailyRemaining,
                    isExpired = true
                )
                triggerReason = if (dailyReached) {
                    GateTriggerReason.DAILY_LIMIT_REACHED
                } else {
                    GateTriggerReason.SESSION_EXPIRED
                }
                flushPayload = captureFlushLocked(recordLog = true)
            } else {
                _activeSession.value = session.copy(
                    sessionRemainingSeconds = nextSessionRemaining,
                    dailyRemainingSeconds = nextDailyRemaining,
                    isExpired = false
                )
                if (unsavedUsageSeconds >= FLUSH_INTERVAL_SECONDS) {
                    flushPayload = captureFlushLocked(recordLog = false)
                }
            }
        }

        if (flushPayload != null) {
            persistFlush(flushPayload)
        }

        if (shouldEndBecauseAway) {
            SessionMonitorService.stop(appContext)
            return null
        }

        return triggerReason
    }

    fun isGateRecentlyLaunchedFor(packageName: String): Boolean {
        val nowElapsed = SystemClock.elapsedRealtime()
        synchronized(stateLock) {
            val suppressedUntil = resistedSuppressionUntilElapsedByPkg[packageName] ?: 0L
            if (nowElapsed < suppressedUntil) return true

            val lastLaunch = lastGateLaunchElapsedByPkg[packageName] ?: 0L
            return lastLaunch > 0L && (nowElapsed - lastLaunch) < GATE_LAUNCH_COOLDOWN_MS
        }
    }

    fun isWithinGateSettleWindow(): Boolean {
        val elapsed = SystemClock.elapsedRealtime() - lastGateLaunchGlobalElapsedMs
        return lastGateLaunchGlobalElapsedMs > 0L && elapsed < GATE_SETTLE_WINDOW_MS
    }

    fun onReturnedToSafePackage(packageName: String) {
        synchronized(stateLock) {
            resistedSuppressionUntilElapsedByPkg.clear()
            lastGateLaunchElapsedByPkg.clear()
            lastGateLaunchGlobalElapsedMs = 0L
        }
    }

    fun onGateClosedWithoutUnlock(packageName: String) {
        synchronized(stateLock) {
            isGateActivityVisible = false
            lastGateLaunchElapsedByPkg.remove(packageName)
            lastGateLaunchGlobalElapsedMs = 0L
        }
    }

    fun markGateLaunched(packageName: String) {
        val nowElapsed = SystemClock.elapsedRealtime()
        synchronized(stateLock) {
            lastGateLaunchElapsedByPkg[packageName] = nowElapsed
            lastGateLaunchGlobalElapsedMs = nowElapsed
        }
    }

    internal fun tryClaimGateLaunch(packageName: String): Boolean {
        val nowElapsed = SystemClock.elapsedRealtime()
        synchronized(stateLock) {
            if (isGateActivityVisible) return false
            val suppressedUntil = resistedSuppressionUntilElapsedByPkg[packageName] ?: 0L
            if (nowElapsed < suppressedUntil) return false
            val lastLaunch = lastGateLaunchElapsedByPkg[packageName] ?: 0L
            if (lastLaunch > 0L && (nowElapsed - lastLaunch) < GATE_LAUNCH_COOLDOWN_MS) {
                return false
            }
            lastGateLaunchElapsedByPkg[packageName] = nowElapsed
            lastGateLaunchGlobalElapsedMs = nowElapsed
            return true
        }
    }

    private fun captureFlushLocked(recordLog: Boolean): FlushPayload? {
        val session = _activeSession.value ?: return null
        val delta = unsavedUsageSeconds
        val totalElapsed = activeSessionElapsedSeconds
        val shouldRecordLog = recordLog && totalElapsed > 0L

        if (delta <= 0L && !shouldRecordLog) return null

        unsavedUsageSeconds = 0L
        return FlushPayload(
            packageName = session.packageName,
            dateKey = activeSessionDateKey,
            deltaSeconds = delta,
            log = if (shouldRecordLog) {
                AppSessionLog(
                    packageName = session.packageName,
                    dateKey = activeSessionDateKey,
                    startedAtMillis = activeSessionStartedAtMillis,
                    durationSeconds = totalElapsed,
                    resisted = false
                )
            } else {
                null
            }
        )
    }

    private fun clearSessionStateLocked() {
        _activeSession.value = null
        activeSessionStartedAtMillis = 0L
        activeSessionElapsedSeconds = 0L
        unsavedUsageSeconds = 0L
        activeHasDailyLimit = false
        awayFromTargetSinceElapsedMs = null
    }

    private suspend fun persistFlush(payload: FlushPayload) {
        if (payload.deltaSeconds > 0L) {
            runCatching {
                lockedAppRepository.addUsageSeconds(
                    packageName = payload.packageName,
                    deltaSeconds = payload.deltaSeconds,
                    dateKey = payload.dateKey
                )
            }
        }
        if (payload.log != null) {
            runCatching {
                lockedAppRepository.recordSessionLog(payload.log)
            }
        }
    }

    private data class FlushPayload(
        val packageName: String,
        val dateKey: String,
        val deltaSeconds: Long,
        val log: AppSessionLog?
    )
}
