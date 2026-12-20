package com.celllock.app.enforcement

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.domain.model.GateTriggerReason
import com.celllock.app.domain.model.LockedApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class AppInterceptorAccessibilityService : AccessibilityService() {

    companion object {
        private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
        private const val IGNORED_CACHE_TTL_MS = 30_000L
        private const val CONTENT_CHECK_THROTTLE_MS = 180L
        private const val FOCUS_RELAUNCH_THROTTLE_MS = 900L

        /** Calls must keep working during Focus Mode (emergencies). */
        private val FOCUS_ALWAYS_ALLOWED = setOf(
            "android", // power menu and system dialogs
            "com.android.server.telecom",
            "com.android.phone",
            "com.android.emergency",
            "com.android.incallui",
            "com.google.android.dialer",
            "com.android.dialer",
            "com.oplus.dialer",
            "com.android.contacts"
        )
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lockedAppsObserverJob: Job? = null

    @Volatile
    private var enabledLockedApps: Map<String, LockedApp> = emptyMap()

    @Volatile
    private var hasLoadedLockedAppsCache: Boolean = false

    @Volatile
    private var cachedLauncherPackages: Set<String> = emptySet()

    @Volatile
    private var cachedImePackages: Set<String> = emptySet()

    @Volatile
    private var lastCacheRefreshElapsedMs: Long = 0L

    @Volatile
    private var lastContentCheckElapsedMs: Long = 0L

    @Volatile
    private var lastFocusLaunchElapsedMs: Long = 0L

    @Volatile
    private var lastFocusBlockedPkg: String? = null

    @Volatile
    private var cachedDialerPackage: String? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        refreshIgnoredPackagesCache()
        startObservingLockedApps()
    }

    private fun startObservingLockedApps() {
        lockedAppsObserverJob?.cancel()
        val container = (application as? CellLockAppProvider)?.appContainer ?: return
        lockedAppsObserverJob = serviceScope.launch {
            container.lockedAppRepository.observeLockedApps().collectLatest { apps ->
                enabledLockedApps = apps.filter { it.isEnabled }.associateBy { it.packageName }
                hasLoadedLockedAppsCache = true
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val eventType = event?.eventType ?: return
        val isWindowTransition = eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED
        val isContentChange = eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        if (!isWindowTransition && !isContentChange) return

        // Prefer the real active interactive window package so Recents/background events
        // cannot spoof or hide a locked app that is actually visible on screen.
        val rootPkg = runCatching { rootInActiveWindow?.packageName?.toString() }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
        val eventPkg = event.packageName?.toString()?.takeIf { it.isNotBlank() }
        val activePkg = rootPkg ?: eventPkg ?: return

        // Ignore transient overlays (SystemUI, keyboards) before touching session foreground state
        if (isTransientOverlayPackage(activePkg)) return

        val container = (application as? CellLockAppProvider)?.appContainer ?: return

        // Focus Mode: the whole phone is off-limits except home, Live NOW and calls.
        if (container.focusModeManager.isBlocking()) {
            if (isSelfOrLauncherPackage(activePkg) || isFocusAllowedPackage(activePkg)) return
            val now = SystemClock.elapsedRealtime()
            if (activePkg == lastFocusBlockedPkg && now - lastFocusLaunchElapsedMs < FOCUS_RELAUNCH_THROTTLE_MS) return
            lastFocusBlockedPkg = activePkg
            lastFocusLaunchElapsedMs = now
            runCatching {
                startActivity(com.celllock.app.focus.FocusBlockActivity.createIntent(this, activePkg))
            }
            return
        }
        if (lockedAppsObserverJob == null || lockedAppsObserverJob?.isActive != true) {
            startObservingLockedApps()
        }
        val coordinator = container.sessionCoordinator as? SessionCoordinator

        if (isSelfOrLauncherPackage(activePkg)) {
            coordinator?.onForegroundAppChanged(activePkg)
            // Immediately clear any resist transition / launch cooldown once back on Home or Cell Lock
            // so reopening a locked app 0.2s later is ALWAYS caught!
            if (activePkg != this.packageName) {
                coordinator?.onReturnedToSafePackage(activePkg)
            }
            return
        }

        // Notify coordinator of foreground app
        coordinator?.onForegroundAppChanged(activePkg)

        // Fast-path: if already unlocked for an active session, allow
        if (coordinator != null && coordinator.isAppCurrentlyUnlocked(activePkg)) return

        // On high-frequency content events, only proceed for known locked apps and throttle slightly
        if (isContentChange) {
            if (hasLoadedLockedAppsCache && activePkg !in enabledLockedApps) return
            val now = SystemClock.elapsedRealtime()
            if (now - lastContentCheckElapsedMs < CONTENT_CHECK_THROTTLE_MS) return
            lastContentCheckElapsedMs = now
        } else if (hasLoadedLockedAppsCache && activePkg !in enabledLockedApps) {
            return
        }

        // If the gate flag thinks it's visible, verify our own window is actually on top.
        // Allow a short settle window right after launching so window animation doesn't double-fire.
        if (coordinator != null && coordinator.isGateActivityVisible) {
            if (rootPkg == this.packageName || coordinator.isWithinGateSettleWindow()) return
            if (rootPkg == activePkg) {
                coordinator.onGateClosedWithoutUnlock(activePkg)
            } else {
                return
            }
        }

        if (coordinator != null && coordinator.isGateRecentlyLaunchedFor(activePkg)) return

        serviceScope.launch {
            val lockedApp = runCatching {
                container.lockedAppRepository.getLockedApp(activePkg)
            }.getOrNull() ?: return@launch

            if (!lockedApp.isEnabled) return@launch

            if (coordinator != null) {
                if (coordinator.isAppCurrentlyUnlocked(activePkg)) return@launch
                if (!coordinator.tryClaimGateLaunch(activePkg)) return@launch
            }

            val reason = if (lockedApp.isDailyLimitReached) {
                GateTriggerReason.DAILY_LIMIT_REACHED
            } else {
                GateTriggerReason.APP_OPEN
            }

            val gateIntent = LockGateActivity.createIntent(
                context = this@AppInterceptorAccessibilityService,
                packageName = activePkg,
                appName = lockedApp.appName,
                reason = reason
            ).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
            }
            runCatching { startActivity(gateIntent) }
        }
    }

    override fun onInterrupt() {
        // No continuous feedback active.
    }

    override fun onDestroy() {
        lockedAppsObserverJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun isTransientOverlayPackage(packageName: String): Boolean {
        if (packageName == SYSTEM_UI_PACKAGE) return true
        ensurePackageCachesFresh()
        return packageName in cachedImePackages
    }

    private fun isFocusAllowedPackage(packageName: String): Boolean {
        if (packageName in FOCUS_ALWAYS_ALLOWED) return true
        ensurePackageCachesFresh()
        return packageName == cachedDialerPackage
    }

    private fun isSelfOrLauncherPackage(packageName: String): Boolean {
        if (packageName == this.packageName) return true
        ensurePackageCachesFresh()
        return packageName in cachedLauncherPackages
    }

    private fun ensurePackageCachesFresh() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastCacheRefreshElapsedMs > IGNORED_CACHE_TTL_MS ||
            (cachedLauncherPackages.isEmpty() && cachedImePackages.isEmpty())
        ) {
            refreshIgnoredPackagesCache()
        }
    }

    @Suppress("DEPRECATION")
    private fun refreshIgnoredPackagesCache() {
        val launcherSet = mutableSetOf<String>()
        val imeSet = mutableSetOf<String>()

        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launchers = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.queryIntentActivities(
                    homeIntent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                packageManager.queryIntentActivities(homeIntent, 0)
            }
        }.getOrDefault(emptyList())

        launchers.forEach { info ->
            info.activityInfo?.packageName?.let { launcherSet.add(it) }
        }

        runCatching {
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.resolveActivity(
                    homeIntent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
                )
            } else {
                packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            resolved?.activityInfo?.packageName?.let { launcherSet.add(it) }
        }

        runCatching {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.enabledInputMethodList?.forEach { imi ->
                imi.packageName?.let { imeSet.add(it) }
            }
        }

        cachedDialerPackage = runCatching {
            (getSystemService(TELECOM_SERVICE) as? android.telecom.TelecomManager)?.defaultDialerPackage
        }.getOrNull()

        cachedLauncherPackages = launcherSet
        cachedImePackages = imeSet
        lastCacheRefreshElapsedMs = SystemClock.elapsedRealtime()
    }
}
