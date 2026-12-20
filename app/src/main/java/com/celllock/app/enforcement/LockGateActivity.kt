package com.celllock.app.enforcement

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.domain.model.GateTriggerReason
import com.celllock.app.ui.theme.CellLockTheme

internal data class GateLaunchRequest(
    val packageName: String,
    val appName: String,
    val reason: GateTriggerReason,
    val requestNonce: Long = System.nanoTime()
)

class LockGateActivity : ComponentActivity() {

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_TRIGGER_REASON = "extra_trigger_reason"

        private const val DEMO_PACKAGE_NAME = "com.instagram.android"
        private const val DEMO_APP_NAME = "Instagram (Demo)"

        fun createIntent(
            context: Context,
            packageName: String,
            appName: String,
            reason: GateTriggerReason
        ): Intent {
            return Intent(context, LockGateActivity::class.java).apply {
                putExtra(EXTRA_PACKAGE_NAME, packageName)
                putExtra(EXTRA_APP_NAME, appName)
                putExtra(EXTRA_TRIGGER_REASON, reason.name)
            }
        }

        fun createDemoIntent(context: Context): Intent {
            return createIntent(
                context = context,
                packageName = DEMO_PACKAGE_NAME,
                appName = DEMO_APP_NAME,
                reason = GateTriggerReason.DEMO_PREVIEW
            )
        }
    }

    private var currentRequest by mutableStateOf(
        GateLaunchRequest(
            packageName = DEMO_PACKAGE_NAME,
            appName = DEMO_APP_NAME,
            reason = GateTriggerReason.DEMO_PREVIEW
        )
    )

    private var wasUnlockedOrClosed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        updateRequestFromIntent(intent)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (currentRequest.reason == GateTriggerReason.DEMO_PREVIEW) {
                        wasUnlockedOrClosed = true
                        finishAndRemoveTask()
                    } else {
                        goHomeAndFinish()
                    }
                }
            }
        )

        val container = (application as? CellLockAppProvider)?.appContainer

        setContent {
            CellLockTheme {
                if (container == null) {
                    finishAndRemoveTask()
                } else {
                    LockGateScreen(
                        request = currentRequest,
                        appContainer = container,
                        onResistAndGoHome = { isDemo ->
                            if (isDemo) {
                                Toast.makeText(
                                    this@LockGateActivity,
                                    "En modo real cerrás la app y sumás +25 XP (con cooldown anti-spam).",
                                    Toast.LENGTH_SHORT
                                ).show()
                                wasUnlockedOrClosed = true
                                finishAndRemoveTask()
                            } else {
                                container.sessionCoordinator.markAppResisted(
                                    currentRequest.packageName
                                )
                                goHomeAndFinish()
                            }
                        },
                        onUnlockCompleted = {
                            wasUnlockedOrClosed = true
                            sessionCoordinator()?.isGateActivityVisible = false
                            finishAndRemoveTask()
                        },
                        onCloseDemo = {
                            wasUnlockedOrClosed = true
                            finishAndRemoveTask()
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val incomingPkg = intent.getStringExtra(EXTRA_PACKAGE_NAME)?.takeIf { it.isNotBlank() }
        val incomingReason = intent.getStringExtra(EXTRA_TRIGGER_REASON)?.let {
            runCatching { GateTriggerReason.valueOf(it) }.getOrNull()
        } ?: GateTriggerReason.APP_OPEN

        // If we are already actively gating this exact package with the same trigger reason,
        // ignore duplicate re-launches so we never reset the pipeline or cancel DB loading.
        if (!wasUnlockedOrClosed &&
            incomingPkg == currentRequest.packageName &&
            incomingReason == currentRequest.reason
        ) {
            return
        }

        wasUnlockedOrClosed = false
        updateRequestFromIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        sessionCoordinator()?.isGateActivityVisible = true
    }

    override fun onPause() {
        sessionCoordinator()?.isGateActivityVisible = false
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        // If user leaves the gate without unlocking (Home / Recents / screen off),
        // destroy the gate task cleanly so reopening the locked app ALWAYS re-triggers the gate fresh.
        if (!isChangingConfigurations &&
            !wasUnlockedOrClosed &&
            currentRequest.reason != GateTriggerReason.DEMO_PREVIEW
        ) {
            sessionCoordinator()?.onGateClosedWithoutUnlock(currentRequest.packageName)
            finishAndRemoveTask()
        }
    }

    override fun onDestroy() {
        sessionCoordinator()?.isGateActivityVisible = false
        super.onDestroy()
    }

    private fun updateRequestFromIntent(intent: Intent?) {
        val pkg = intent?.getStringExtra(EXTRA_PACKAGE_NAME)
            ?.takeIf { it.isNotBlank() }
            ?: DEMO_PACKAGE_NAME
        val appName = intent?.getStringExtra(EXTRA_APP_NAME)
            ?.takeIf { it.isNotBlank() }
            ?: pkg
        val reasonName = intent?.getStringExtra(EXTRA_TRIGGER_REASON)
        val reason = reasonName?.let {
            runCatching { GateTriggerReason.valueOf(it) }.getOrNull()
        } ?: GateTriggerReason.APP_OPEN

        wasUnlockedOrClosed = false
        currentRequest = GateLaunchRequest(
            packageName = pkg,
            appName = appName,
            reason = reason,
            requestNonce = System.nanoTime()
        )
    }

    private fun goHomeAndFinish() {
        wasUnlockedOrClosed = true
        sessionCoordinator()?.onGateClosedWithoutUnlock(currentRequest.packageName)
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { startActivity(homeIntent) }
        finishAndRemoveTask()
    }

    private fun sessionCoordinator(): SessionCoordinator? {
        val container = (application as? CellLockAppProvider)?.appContainer ?: return null
        return container.sessionCoordinator as? SessionCoordinator
    }
}
