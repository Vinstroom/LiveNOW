package com.celllock.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import com.celllock.app.focus.FocusModeScreen
import kotlinx.coroutines.launch
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.enforcement.PermissionHelper
import com.celllock.app.ui.navigation.CellLockAppScaffold
import com.celllock.app.ui.theme.CellLockTheme
import com.celllock.app.ui.viewmodel.AlarmsViewModel
import com.celllock.app.ui.viewmodel.AppsViewModel
import com.celllock.app.ui.viewmodel.CellLockViewModelFactory
import com.celllock.app.ui.viewmodel.CoachViewModel
import com.celllock.app.ui.viewmodel.HomeViewModel
import com.celllock.app.ui.viewmodel.MessagesViewModel
import com.celllock.app.ui.viewmodel.ScaleViewModel
import com.celllock.app.ui.viewmodel.SettingsViewModel
import com.celllock.app.ui.viewmodel.TasksViewModel

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_MEAL = "com.celllock.app.OPEN_MEAL"

        /** Opens Alimentación with Meek's voice capture for [mealType] (MealType id). */
        fun mealIntent(context: android.content.Context, mealType: String): android.content.Intent =
            android.content.Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_MEAL, mealType)
                .addFlags(
                    android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                        android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
    }

    private val openMealRequest = androidx.compose.runtime.mutableStateOf<String?>(null)

    private lateinit var homeViewModel: HomeViewModel
    private lateinit var tasksViewModel: TasksViewModel
    private lateinit var messagesViewModel: MessagesViewModel
    private lateinit var appsViewModel: AppsViewModel
    private lateinit var scaleViewModel: ScaleViewModel
    private lateinit var coachViewModel: CoachViewModel
    private lateinit var settingsViewModel: SettingsViewModel
    private lateinit var alarmsViewModel: AlarmsViewModel

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        homeViewModel.refreshPermissions(this)
        settingsViewModel.refreshPermissions(this)
        if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val shouldShowRationale = shouldShowRequestPermissionRationale(
                Manifest.permission.POST_NOTIFICATIONS
            )
            if (!shouldShowRationale) {
                PermissionHelper.openNotificationSettings(this)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openMealRequest.value = intent?.getStringExtra(EXTRA_OPEN_MEAL)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        val appContainer = (application as CellLockAppProvider).appContainer
        val factory = CellLockViewModelFactory(applicationContext, appContainer)
        val provider = ViewModelProvider(this, factory)

        homeViewModel = provider[HomeViewModel::class.java]
        tasksViewModel = provider[TasksViewModel::class.java]
        messagesViewModel = provider[MessagesViewModel::class.java]
        appsViewModel = provider[AppsViewModel::class.java]
        scaleViewModel = provider[ScaleViewModel::class.java]
        coachViewModel = provider[CoachViewModel::class.java]
        settingsViewModel = provider[SettingsViewModel::class.java]
        alarmsViewModel = provider[AlarmsViewModel::class.java]

        setContent {
            CellLockTheme {
                val lifecycleOwner = LocalLifecycleOwner.current

                LaunchedEffect(Unit) {
                    homeViewModel.refreshPermissions(this@MainActivity)
                    settingsViewModel.refreshPermissions(this@MainActivity)
                    requestNotificationsIfNeeded(openSettingsFallback = false)
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            homeViewModel.refreshPermissions(this@MainActivity)
                            settingsViewModel.refreshPermissions(this@MainActivity)
                            alarmsViewModel.refreshPermissions()
                            appContainer.usageTracker.syncAsync(days = 2)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                val focusManager = appContainer.focusModeManager
                val focusSession by focusManager.active.collectAsState()
                val focusResult by focusManager.lastResult.collectAsState()
                val scope = rememberCoroutineScope()

                Box(modifier = Modifier.fillMaxSize()) {
                CellLockAppScaffold(
                    homeViewModel = homeViewModel,
                    tasksViewModel = tasksViewModel,
                    messagesViewModel = messagesViewModel,
                    appsViewModel = appsViewModel,
                    scaleViewModel = scaleViewModel,
                    coachViewModel = coachViewModel,
                    settingsViewModel = settingsViewModel,
                    alarmsViewModel = alarmsViewModel,
                    onRequestNotificationPermission = {
                        requestNotificationsIfNeeded(openSettingsFallback = true)
                    },
                    openMealRequest = openMealRequest.value,
                    onMealRequestHandled = { openMealRequest.value = null }
                )

                // During Focus Mode Live NOW itself is blocked too: only the forest wall shows.
                if (focusSession != null || focusResult != null) {
                    BackHandler(enabled = focusSession != null) { moveTaskToBack(true) }
                    FocusModeScreen(
                        session = focusSession,
                        result = focusResult,
                        blockedAppName = null,
                        attemptKey = 0,
                        onSessionExpired = { scope.launch { focusManager.finalizeIfExpired() } },
                        onAbortConfirmed = { scope.launch { focusManager.abort() } },
                        onLeave = { focusManager.clearResult() },
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) { /* swallow touches to the app underneath */ }
                    )
                }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_OPEN_MEAL)?.let { openMealRequest.value = it }
    }

    private fun requestNotificationsIfNeeded(openSettingsFallback: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val isGranted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!isGranted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else if (openSettingsFallback) {
                PermissionHelper.openNotificationSettings(this)
            }
        } else if (openSettingsFallback) {
            PermissionHelper.openNotificationSettings(this)
        }
    }
}
