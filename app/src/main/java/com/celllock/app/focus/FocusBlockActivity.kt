package com.celllock.app.focus

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.ui.theme.CellLockTheme
import kotlinx.coroutines.launch

/**
 * Full-screen wall shown when any app is opened during Focus Mode. Leaving always goes to
 * the home screen, never back to the blocked app.
 */
class FocusBlockActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_PACKAGE = "extra_blocked_package"

        fun createIntent(context: Context, blockedPackage: String?): Intent =
            Intent(context, FocusBlockActivity::class.java)
                .putExtra(EXTRA_PACKAGE, blockedPackage)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
    }

    private var blockedAppName by mutableStateOf<String?>(null)
    private var attemptKey by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        readIntent(intent)
        goImmersive()

        val manager = (application as CellLockAppProvider).appContainer.focusModeManager
        if (manager.active.value == null && manager.lastResult.value == null) {
            finish()
            return
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = leaveToHome()
        })

        setContent {
            CellLockTheme {
                val session by manager.active.collectAsState()
                val result by manager.lastResult.collectAsState()
                FocusModeScreen(
                    session = session,
                    result = result,
                    blockedAppName = blockedAppName,
                    attemptKey = attemptKey,
                    onSessionExpired = { lifecycleScope.launch { manager.finalizeIfExpired() } },
                    onAbortConfirmed = { lifecycleScope.launch { manager.abort() } },
                    onLeave = {
                        manager.clearResult()
                        leaveToHome()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) goImmersive()
    }

    private fun readIntent(intent: Intent?) {
        val pkg = intent?.getStringExtra(EXTRA_PACKAGE)
        blockedAppName = pkg?.let { name ->
            runCatching {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(name, 0)).toString()
            }.getOrNull()
        }
        attemptKey += 1
    }

    private fun leaveToHome() {
        runCatching {
            startActivity(
                Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        finish()
    }

    private fun goImmersive() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
