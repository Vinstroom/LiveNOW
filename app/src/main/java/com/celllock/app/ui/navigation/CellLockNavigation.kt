package com.celllock.app.ui.navigation

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.QueryStats
import com.celllock.app.ui.screens.FoodScreen
import com.celllock.app.ui.screens.UsageScreen
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.domain.model.BadgeRules
import com.celllock.app.domain.model.BadgeTier
import com.celllock.app.ui.components.BadgeUnlockCelebration
import com.celllock.app.ui.screens.AchievementsScreen
import com.celllock.app.ui.screens.FocusScreen
import androidx.compose.material.icons.automirrored.outlined.ViewSidebar
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.celllock.app.domain.model.LockedApp
import com.celllock.app.enforcement.LockGateActivity
import com.celllock.app.ui.components.AppIcon
import com.celllock.app.ui.components.BrandPill
import com.celllock.app.ui.components.CellLockMascot
import com.celllock.app.ui.components.HairlineDivider
import com.celllock.app.ui.components.MiniProgressRing
import com.celllock.app.ui.components.SlashTag
import com.celllock.app.ui.components.formatMinutesShort
import com.celllock.app.ui.screens.AlarmsScreen
import com.celllock.app.ui.screens.AppsScreen
import com.celllock.app.ui.screens.CoachScreen
import com.celllock.app.ui.screens.HomeScreen
import com.celllock.app.ui.screens.MessagesScreen
import com.celllock.app.ui.screens.ScaleScreen
import com.celllock.app.ui.screens.SettingsScreen
import com.celllock.app.ui.screens.TasksScreen
import com.celllock.app.ui.theme.BrandVermilion
import com.celllock.app.ui.theme.Hairline
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperHover
import com.celllock.app.ui.theme.PaperSubtle
import com.celllock.app.ui.theme.PaperWhite
import com.celllock.app.ui.theme.StatusLiveGreen
import com.celllock.app.ui.viewmodel.AlarmsViewModel
import com.celllock.app.ui.viewmodel.AppsViewModel
import com.celllock.app.ui.viewmodel.CoachViewModel
import com.celllock.app.ui.viewmodel.HomeViewModel
import com.celllock.app.ui.viewmodel.MessagesViewModel
import com.celllock.app.ui.viewmodel.ScaleViewModel
import com.celllock.app.ui.viewmodel.SettingsViewModel
import com.celllock.app.ui.viewmodel.TasksViewModel
import kotlinx.coroutines.launch

enum class CellLockDestination(
    val route: String,
    val title: String
) {
    HOME(route = "home", title = "Inicio"),
    FOCUS(route = "focus", title = "Focus Mode"),
    ACHIEVEMENTS(route = "achievements", title = "Logros"),
    FOOD(route = "food", title = "Alimentación"),
    USAGE(route = "usage", title = "Uso del teléfono"),
    COACH(route = "coach", title = "Coach IA"),
    SCALE(route = "scale", title = "Balanza OKOK"),
    TASKS(route = "tasks", title = "Tareas diarias"),
    ALARMS(route = "alarms", title = "Alarmas"),
    MESSAGES(route = "messages", title = "Mensajes"),
    APPS(route = "apps", title = "Apps protegidas"),
    SETTINGS(route = "settings", title = "Seguridad y acceso")
}

@Composable
fun CellLockAppScaffold(
    homeViewModel: HomeViewModel,
    tasksViewModel: TasksViewModel,
    messagesViewModel: MessagesViewModel,
    appsViewModel: AppsViewModel,
    scaleViewModel: ScaleViewModel,
    coachViewModel: CoachViewModel,
    settingsViewModel: SettingsViewModel,
    alarmsViewModel: AlarmsViewModel,
    onRequestNotificationPermission: () -> Unit,
    openMealRequest: String? = null,
    onMealRequestHandled: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: CellLockDestination.HOME.route
    val currentDestination = CellLockDestination.entries.find { it.route == currentRoute }
        ?: CellLockDestination.HOME

    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val messagesState by messagesViewModel.uiState.collectAsStateWithLifecycle()
    val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val alarmsState by alarmsViewModel.uiState.collectAsStateWithLifecycle()

    val appContainer = remember(context) { (context.applicationContext as CellLockAppProvider).appContainer }
    val badgeStatusesFlow = remember(appContainer) { appContainer.badgeManager.observeStatuses() }
    val badgeStatuses by badgeStatusesFlow.collectAsState(initial = emptyList())
    val unseenBadgesFlow = remember(appContainer) { appContainer.badgeManager.observeUnseen() }
    val unseenBadges by unseenBadgesFlow.collectAsState(initial = emptyList())
    val navTodayKey by com.celllock.app.domain.model.DateUtils.todayFlow
        .collectAsState(initial = com.celllock.app.domain.model.DateUtils.todayKey())
    val usageTodayFlow = remember(appContainer, navTodayKey) { appContainer.usageTracker.observeDay(navTodayKey) }
    val usageToday by usageTodayFlow.collectAsState(initial = null)
    val overallTierName = BadgeTier.forLevel(BadgeRules.overallLevel(badgeStatuses))?.displayName

    var addTaskTrigger by remember { mutableIntStateOf(0) }
    var addMessageTrigger by remember { mutableIntStateOf(0) }
    var addAlarmTrigger by remember { mutableIntStateOf(0) }

    fun navigateTo(destination: CellLockDestination) {
        scope.launch { drawerState.close() }
        // Read the route at click time. `currentRoute` is a composition snapshot and this
        // function is handed out as a callback (`::navigateTo`) that can be memoized from
        // the first frame — it would still say "home" and silently swallow the tap.
        val liveRoute = navController.currentBackStackEntry?.destination?.route
        if (liveRoute == destination.route) return
        if (destination == CellLockDestination.HOME) {
            // Going "home" never uses restoreState: just drop everything above Home.
            val poppedToHome = navController.popBackStack(CellLockDestination.HOME.route, inclusive = false)
            if (!poppedToHome) {
                navController.navigate(CellLockDestination.HOME.route) {
                    popUpTo(navController.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
            }
            return
        }
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Meal alarm → "Contarle a Meek": jump to Alimentación with the mic open.
    var pendingMealCapture by remember { mutableStateOf<com.celllock.app.domain.model.MealType?>(null) }
    LaunchedEffect(openMealRequest) {
        val type = com.celllock.app.domain.model.MealType.fromId(openMealRequest) ?: return@LaunchedEffect
        pendingMealCapture = type
        navigateTo(CellLockDestination.FOOD)
        onMealRequestHandled()
    }

    fun launchDemoGate() {
        scope.launch { drawerState.close() }
        context.startActivity(LockGateActivity.createDemoIntent(context))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite)
    ) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            scrimColor = Color(0x280F172A),
            drawerContent = {
                GroveSideMenu(
                    currentDestination = currentDestination,
                    completedTasks = homeState.completedTasksTodayCount,
                    totalEnabledTasks = homeState.enabledTasks.size,
                    activeMessagesCount = messagesState.messages.count { it.isEnabled },
                    activeAlarmsCount = alarmsState.activeCount,
                    protectedApps = homeState.lockedApps.filter { it.isEnabled },
                    latestWeightKg = homeState.latestWeight?.weightKg,
                    hasPassword = settingsState.hasPasswordConfigured && settingsState.config.isPasswordEnabled,
                    passwordRepeats = settingsState.config.passwordRepeatCount,
                    permissionsMissing = !homeState.permissionStatus.allCorePermissionsGranted,
                    level = homeState.progress.level,
                    xp = homeState.progress.xp,
                    xpNextLevel = homeState.xpNextLevelTarget,
                    xpFraction = homeState.xpProgressFraction,
                    streakDays = homeState.progress.currentStreakDays,
                    mascotName = homeState.aiConfig.mascotName.ifBlank { "Meek" },
                    overallRankName = overallTierName,
                    phoneUsageToday = usageToday?.totalMs?.takeIf { it > 0 }?.let { com.celllock.app.usage.UsageTracker.formatMs(it) },
                    onNavigate = ::navigateTo,
                    onCloseDrawer = { scope.launch { drawerState.close() } }
                )
            }
        ) {
            // Full-bleed white app surface (edge to edge, no floating card / backdrop)
            // Pixel-meadow screens are full-bleed: their hero reaches the status bar and draws the menu button
            val isHome = currentDestination in setOf(
                CellLockDestination.HOME,
                CellLockDestination.USAGE,
                CellLockDestination.FOOD,
                CellLockDestination.FOCUS,
                CellLockDestination.TASKS,
                CellLockDestination.ALARMS,
                CellLockDestination.MESSAGES,
                CellLockDestination.SCALE,
                CellLockDestination.APPS,
                CellLockDestination.ACHIEVEMENTS,
                CellLockDestination.COACH,
                CellLockDestination.SETTINGS
            )
            val openMenu: () -> Unit = { scope.launch { drawerState.open() } }
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                color = PaperWhite
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Home is full-bleed: its pixel meadow reaches the status bar and draws the menu button
                    if (!isHome) {
                    Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Menu,
                                contentDescription = "Abrir menú",
                                tint = InkPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        Text(
                            text = currentDestination.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = InkPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        when (currentDestination) {
                            CellLockDestination.TASKS -> {
                                TopBarPillAction(
                                    label = "+ Nueva",
                                    icon = null,
                                    onClick = { addTaskTrigger += 1 }
                                )
                            }

                            CellLockDestination.MESSAGES -> {
                                TopBarPillAction(
                                    label = "+ Nuevo",
                                    icon = null,
                                    onClick = { addMessageTrigger += 1 }
                                )
                            }

                            CellLockDestination.ALARMS -> {
                                TopBarPillAction(
                                    label = "+ Nueva",
                                    icon = null,
                                    onClick = { addAlarmTrigger += 1 }
                                )
                            }

                            else -> Unit
                        }
                    }

                    HairlineDivider()
                    }

                    NavHost(
                        navController = navController,
                        startDestination = CellLockDestination.HOME.route,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        composable(CellLockDestination.HOME.route) {
                            HomeScreen(
                                viewModel = homeViewModel,
                                onNavigateToTasks = { navigateTo(CellLockDestination.TASKS) },
                                onNavigateToApps = { navigateTo(CellLockDestination.APPS) },
                                onNavigateToScale = { navigateTo(CellLockDestination.SCALE) },
                                onNavigateToCoach = { navigateTo(CellLockDestination.COACH) },
                                onNavigateToSettings = { navigateTo(CellLockDestination.SETTINGS) },
                                onNavigateToFocus = { navigateTo(CellLockDestination.FOCUS) },
                                onNavigateToAchievements = { navigateTo(CellLockDestination.ACHIEVEMENTS) },
                                onNavigateToFood = { navigateTo(CellLockDestination.FOOD) },
                                onNavigateToUsage = { navigateTo(CellLockDestination.USAGE) },
                                onOpenMenu = openMenu
                            )
                        }
                        composable(CellLockDestination.FOOD.route) {
                            FoodScreen(
                                openCaptureFor = pendingMealCapture,
                                onCaptureOpened = { pendingMealCapture = null },
                                onOpenScale = { navigateTo(CellLockDestination.SCALE) },
                                onOpenMenu = openMenu
                            )
                        }
                        composable(CellLockDestination.USAGE.route) {
                            UsageScreen(onOpenApps = { navigateTo(CellLockDestination.APPS) }, onOpenMenu = openMenu)
                        }
                        composable(CellLockDestination.FOCUS.route) {
                            FocusScreen(onOpenAchievements = { navigateTo(CellLockDestination.ACHIEVEMENTS) }, onOpenMenu = openMenu)
                        }
                        composable(CellLockDestination.ACHIEVEMENTS.route) {
                            AchievementsScreen(onOpenMenu = openMenu)
                        }
                        composable(CellLockDestination.COACH.route) {
                            CoachScreen(viewModel = coachViewModel, onOpenMenu = openMenu)
                        }
                        composable(CellLockDestination.SCALE.route) {
                            ScaleScreen(viewModel = scaleViewModel, onOpenMenu = openMenu)
                        }
                        composable(CellLockDestination.TASKS.route) {
                            TasksScreen(
                                viewModel = tasksViewModel,
                                addTrigger = addTaskTrigger,
                                onOpenAlarms = { navigateTo(CellLockDestination.ALARMS) },
                                onOpenMenu = openMenu
                            )
                        }
                        composable(CellLockDestination.ALARMS.route) {
                            AlarmsScreen(
                                viewModel = alarmsViewModel,
                                addTrigger = addAlarmTrigger,
                                onOpenMenu = openMenu
                            )
                        }
                        composable(CellLockDestination.MESSAGES.route) {
                            MessagesScreen(
                                viewModel = messagesViewModel,
                                addTrigger = addMessageTrigger,
                                onOpenMenu = openMenu
                            )
                        }
                        composable(CellLockDestination.APPS.route) {
                            AppsScreen(viewModel = appsViewModel, onOpenMenu = openMenu)
                        }
                        composable(CellLockDestination.SETTINGS.route) {
                            SettingsScreen(
                                onOpenMenu = openMenu,
                                viewModel = settingsViewModel,
                                onRequestNotificationPermission = onRequestNotificationPermission
                            )
                        }
                    }
                }
            }
        }

        if (unseenBadges.isNotEmpty()) {
            BadgeUnlockCelebration(
                unlocks = unseenBadges,
                onDismiss = { scope.launch { appContainer.badgeManager.markAllSeen() } }
            )
        }
    }
}

@Composable
private fun TopBarPillAction(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(PaperSubtle)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = InkPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = InkPrimary
        )
    }
}

@Composable
private fun GroveSideMenu(
    currentDestination: CellLockDestination,
    completedTasks: Int,
    totalEnabledTasks: Int,
    activeMessagesCount: Int,
    activeAlarmsCount: Int,
    protectedApps: List<LockedApp>,
    latestWeightKg: Double?,
    hasPassword: Boolean,
    passwordRepeats: Int,
    permissionsMissing: Boolean,
    level: Int,
    xp: Int,
    xpNextLevel: Int,
    xpFraction: Float,
    streakDays: Int,
    mascotName: String,
    overallRankName: String?,
    phoneUsageToday: String?,
    onNavigate: (CellLockDestination) -> Unit,
    onCloseDrawer: () -> Unit
) {

    Surface(
        modifier = Modifier
            .width(312.dp)
            .fillMaxHeight(),
        shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
        color = PaperWhite,
        shadowElevation = 16.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CellLockMascot(size = 48.dp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Live NOW",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onNavigate(CellLockDestination.SETTINGS) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = "Permisos",
                        tint = InkSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                    if (permissionsMissing) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(BrandVermilion)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onCloseDrawer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ViewSidebar,
                        contentDescription = "Cerrar menú",
                        tint = InkSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Top quick pair: [ Inicio ] | Ask Meek (mirrors "Home" | "Ask Grove")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val homeSelected = currentDestination == CellLockDestination.HOME
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (homeSelected) PaperHover else Color.Transparent)
                        .clickable { onNavigate(CellLockDestination.HOME) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Home,
                        contentDescription = null,
                        tint = if (homeSelected) InkPrimary else InkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Inicio",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (homeSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (homeSelected) InkPrimary else InkSecondary
                    )
                }

                val coachSelected = currentDestination == CellLockDestination.COACH
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (coachSelected) PaperHover else Color.Transparent)
                        .clickable { onNavigate(CellLockDestination.COACH) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = if (coachSelected) InkPrimary else InkSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Coach $mascotName",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (coachSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (coachSelected) InkPrimary else InkSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                DrawerSectionLabel("Día a día")
                DrawerNavRow(
                    icon = Icons.Outlined.CheckCircle,
                    label = "Tareas diarias",
                    selected = currentDestination == CellLockDestination.TASKS,
                    trailingText = if (totalEnabledTasks > 0) "$completedTasks/$totalEnabledTasks" else "0",
                    trailingColor = if (totalEnabledTasks > 0 && completedTasks == totalEnabledTasks) StatusLiveGreen else InkMuted,
                    onClick = { onNavigate(CellLockDestination.TASKS) }
                )
                DrawerNavRow(
                    icon = Icons.Outlined.Alarm,
                    label = "Alarmas",
                    selected = currentDestination == CellLockDestination.ALARMS,
                    trailingText = activeAlarmsCount.toString(),
                    onClick = { onNavigate(CellLockDestination.ALARMS) }
                )
                DrawerNavRow(
                    icon = Icons.Outlined.Restaurant,
                    label = "Alimentación",
                    selected = currentDestination == CellLockDestination.FOOD,
                    trailingPill = "NUEVO",
                    onClick = { onNavigate(CellLockDestination.FOOD) }
                )
                DrawerNavRow(
                    icon = Icons.Outlined.MonitorWeight,
                    label = "Balanza OKOK",
                    selected = currentDestination == CellLockDestination.SCALE,
                    trailingText = latestWeightKg?.let { String.format(java.util.Locale.US, "%.1fkg", it) },
                    trailingPill = if (latestWeightKg == null) "BLE" else null,
                    onClick = { onNavigate(CellLockDestination.SCALE) }
                )

                DrawerSectionLabel("Bloqueo")
                DrawerNavRow(
                    icon = Icons.Outlined.Apps,
                    label = "Apps protegidas",
                    selected = currentDestination == CellLockDestination.APPS,
                    trailingText = protectedApps.size.toString(),
                    onClick = { onNavigate(CellLockDestination.APPS) }
                )
                DrawerNavRow(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    label = "Mensajes",
                    selected = currentDestination == CellLockDestination.MESSAGES,
                    trailingText = activeMessagesCount.toString(),
                    onClick = { onNavigate(CellLockDestination.MESSAGES) }
                )
                DrawerNavRow(
                    icon = Icons.Outlined.QueryStats,
                    label = "Uso del teléfono",
                    selected = currentDestination == CellLockDestination.USAGE,
                    trailingText = phoneUsageToday,
                    onClick = { onNavigate(CellLockDestination.USAGE) }
                )

                DrawerSectionLabel("Progreso")
                DrawerNavRow(
                    icon = Icons.Outlined.SelfImprovement,
                    label = "Focus Mode",
                    selected = currentDestination == CellLockDestination.FOCUS,
                    onClick = { onNavigate(CellLockDestination.FOCUS) }
                )
                DrawerNavRow(
                    icon = Icons.Outlined.EmojiEvents,
                    label = "Logros",
                    selected = currentDestination == CellLockDestination.ACHIEVEMENTS,
                    trailingText = overallRankName ?: "—",
                    onClick = { onNavigate(CellLockDestination.ACHIEVEMENTS) }
                )

                DrawerSectionLabel("Ajustes")
                DrawerNavRow(
                    icon = Icons.Outlined.Shield,
                    label = "Seguridad y permisos",
                    selected = currentDestination == CellLockDestination.SETTINGS,
                    trailingText = if (permissionsMissing) "Pendiente" else null,
                    trailingColor = if (permissionsMissing) BrandVermilion else InkMuted,
                    trailingPill = if (!permissionsMissing && hasPassword) "PIN ${passwordRepeats}x" else null,
                    onClick = { onNavigate(CellLockDestination.SETTINGS) }
                )
                Spacer(modifier = Modifier.height(18.dp))

                DrawerSectionLabel("Apps activas")

                if (protectedApps.isEmpty()) {
                    Text(
                        text = "Sin apps configuradas",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onNavigate(CellLockDestination.APPS) }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                } else {
                    protectedApps.take(4).forEachIndexed { idx, app ->
                        DrawerAppRow(
                            app = app,
                            tintIndex = idx,
                            onClick = { onNavigate(CellLockDestination.APPS) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Level card: a tiny pixel meadow, same language as Home's level hero
            var levelHorizonPx by remember { mutableFloatStateOf(-1f) }
            val levelCardCoords = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .onGloballyPositioned { levelCardCoords[0] = it }
                    .clickable { onNavigate(CellLockDestination.HOME) }
            ) {
                // Same animated pixel meadow as Home's level hero
                com.celllock.app.ui.components.PixelMeadowScene(
                    modifier = Modifier.matchParentSize(),
                    horizonPx = levelHorizonPx
                )
                Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color(0xFF1E3A2E)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "N$level",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFF9FE0B5)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Nivel $level",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    shadow = androidx.compose.ui.graphics.Shadow(
                                        color = Color(0x66FFFFFF),
                                        offset = androidx.compose.ui.geometry.Offset(0f, 2f),
                                        blurRadius = 0f
                                    )
                                ),
                                color = com.celllock.app.ui.components.MeadowInk,
                                maxLines = 1
                            )
                            Text(
                                text = "$xp / $xpNextLevel XP",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = com.celllock.app.ui.components.MeadowInk,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "🔥 ${streakDays}d",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xEBFFFFFF))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    // The meadow starts right under the title row; the XP bar sits on the grass
                    Spacer(
                        modifier = Modifier
                            .height(14.dp)
                            .onGloballyPositioned { c ->
                                val card = levelCardCoords[0]
                                if (card != null && card.isAttached && c.isAttached) {
                                    val y = card.localPositionOf(c, androidx.compose.ui.geometry.Offset.Zero).y + c.size.height - 10f
                                    if (kotlin.math.abs(y - levelHorizonPx) > 0.5f) levelHorizonPx = y
                                }
                            }
                    )
                    com.celllock.app.ui.components.PixelProgress(
                        fraction = xpFraction,
                        color = Color(0xFF1E3A2E),
                        trackColor = Color(0x99FFFFFF),
                        segments = 20,
                        height = 6.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerSectionLabel(title: String) {
    Text(
        text = "▚ " + title.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = MonoFont,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        ),
        color = InkMuted,
        modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 14.dp, bottom = 4.dp)
    )
}

@Composable
private fun DrawerNavRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    trailingText: String? = null,
    trailingColor: Color = InkMuted,
    trailingPill: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) PaperHover else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) InkPrimary else InkSecondary,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (selected) InkPrimary else InkPrimary.copy(alpha = 0.85f),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (trailingPill != null) {
            BrandPill(
                text = trailingPill,
                containerColor = PaperSubtle,
                contentColor = InkPrimary
            )
        } else if (trailingText != null) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFont),
                color = trailingColor
            )
        }
    }
}

@Composable
private fun DrawerAppRow(
    app: LockedApp,
    tintIndex: Int,
    onClick: () -> Unit
) {
    val swatches = listOf(
        Color(0xFFF04425),
        Color(0xFF3B82F6),
        Color(0xFF16A34A),
        Color(0xFF8B5CF6)
    )
    val swatch = swatches[tintIndex % swatches.size]

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(
            packageName = app.packageName,
            appName = app.appName,
            size = 24.dp,
            fallbackBackground = swatch.copy(alpha = 0.14f),
            fallbackColor = swatch
        )
        Spacer(modifier = Modifier.width(11.dp))
        Text(
            text = app.appName,
            style = MaterialTheme.typography.bodyMedium,
            color = InkPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        SlashTag(
            text = if (app.isDailyLimitReached) "/TOPE" else formatMinutesShort(app.sessionLimitMinutes),
            color = if (app.isDailyLimitReached) BrandVermilion else StatusLiveGreen
        )
    }
}
