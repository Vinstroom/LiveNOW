package com.celllock.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.MonitorWeight
import com.celllock.app.ui.components.PixelColumns
import com.celllock.app.ui.components.PixelProgress
import com.celllock.app.ui.components.PixelSectionTitle
import com.celllock.app.ui.components.SkyChip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.layout.layout
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import com.celllock.app.ui.components.PixelMeadowScene
import com.celllock.app.ui.components.SpeechText
import com.celllock.app.ui.components.rememberMascotSpeech
import com.celllock.app.ui.components.CellLockMascot
import com.celllock.app.ui.theme.Hairline
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.celllock.app.domain.model.ActiveSessionState
import com.celllock.app.domain.model.DailyTask
import com.celllock.app.domain.model.LockedApp
import com.celllock.app.domain.model.MascotMood
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import com.celllock.app.ui.components.AppIcon
import com.celllock.app.ui.components.icon
import androidx.compose.material.icons.rounded.EmojiEvents
import com.celllock.app.ui.components.AsciiSkyBackdrop
import com.celllock.app.ui.components.MascotSpeechBubble
import com.celllock.app.ui.components.CelebrationSoundPlayer
import com.celllock.app.ui.components.CleanProgressTrack
import com.celllock.app.ui.components.ConfettiBurstOverlay
import com.celllock.app.ui.components.HairlineDivider
import com.celllock.app.ui.components.QuietEmptyState
import com.celllock.app.ui.components.QuietSectionLabel
import com.celllock.app.ui.components.QuietXpTag
import com.celllock.app.ui.components.SlashTag
import com.celllock.app.ui.components.formatDuration
import com.celllock.app.ui.components.formatMinutesShort
import com.celllock.app.ui.theme.BrandVermilion
import com.celllock.app.ui.theme.HairlineStrong
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperSubtle
import com.celllock.app.ui.theme.PaperWhite
import com.celllock.app.ui.theme.StatusErrorRed
import com.celllock.app.ui.theme.StatusLiveGreen
import com.celllock.app.ui.theme.StatusWarnAmber
import com.celllock.app.ui.theme.StatusWarnBg
import com.celllock.app.ui.viewmodel.HomeViewModel
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateToTasks: () -> Unit,
    onNavigateToApps: () -> Unit,
    onNavigateToScale: () -> Unit,
    onNavigateToCoach: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToFocus: () -> Unit = {},
    onNavigateToAchievements: () -> Unit = {},
    onNavigateToFood: () -> Unit = {},
    onNavigateToUsage: () -> Unit = {},
    onOpenMenu: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val container = remember(context) {
        (context.applicationContext as com.celllock.app.domain.CellLockAppProvider).appContainer
    }
    val todayKey = remember { com.celllock.app.domain.model.DateUtils.todayKey() }
    val usageFlow = remember(container) { container.usageTracker.observeDay(todayKey) }
    val usageToday by usageFlow.collectAsState(initial = null)
    val mealsFlow = remember(container) { container.foodManager.observeMeals(todayKey) }
    val mealsToday by mealsFlow.collectAsState(initial = emptyList())
    val targetsFlow = remember(container) { container.foodManager.observeTargets() }
    val nutritionTargets by targetsFlow.collectAsState(initial = null)
    val usageRecentFlow = remember(container) { container.usageTracker.observeRecentDays(8) }
    val usageRecent by usageRecentFlow.collectAsState(initial = emptyList())
    val badgesFlow = remember(container) { container.badgeManager.observeStatuses() }
    val badgeStatuses by badgesFlow.collectAsState(initial = emptyList())
    val focusStatsFlow = remember(container) { container.focusModeManager.observeStats() }
    val focusStats by focusStatsFlow.collectAsState(initial = com.celllock.app.domain.model.FocusStats())
    val activeApps = uiState.lockedApps.filter { it.isEnabled }
    var confettiBurstKey by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp)
        ) {
            // Hero: pixel-art meadow scene — level on top, Meek standing on the grass, stats on the meadow
            item {
                val mood = if (uiState.isRefreshingInsight) {
                    MascotMood.THINKING
                } else {
                    uiState.latestInsight?.mood ?: MascotMood.HAPPY
                }
                val hasAi = uiState.aiConfig.mistralApiKey.isNotBlank()
                HomeMeadowHero(
                    onOpenMenu = onOpenMenu,
                    level = uiState.progress.level,
                    xp = uiState.progress.xp,
                    xpTarget = uiState.xpNextLevelTarget,
                    xpFraction = uiState.xpProgressFraction,
                    mascotName = uiState.aiConfig.mascotName.ifBlank { "Meek" },
                    hasAi = hasAi,
                    message = uiState.insightError
                        ?: uiState.latestInsight?.message
                        ?: "¡Hola! Tocame para hablar con tu coach.",
                    mood = mood,
                    refreshing = uiState.isRefreshingInsight,
                    onRefresh = viewModel::refreshAiInsight,
                    onOpenCoach = onNavigateToCoach,
                    streak = "${uiState.progress.currentStreakDays}d",
                    resisted = "${uiState.progress.totalResistedOpens}",
                    usageToday = usageToday?.totalMs?.takeIf { it > 0 }?.let { com.celllock.app.usage.UsageTracker.formatMs(it) }
                        ?: formatDuration(uiState.totalUsageTodaySeconds)
                )
            }

            // Body & muscle (OKOK scale)
            item {
                PixelSectionTitle(
                    "Cuerpo y masa muscular",
                    trailing = if (uiState.weighedInToday) "Balanza ›" else "Pesarme ›",
                    trailingColor = BrandVermilion,
                    onTrailingClick = onNavigateToScale
                )
                val latest = uiState.latestWeight
                HomeCard(onClick = onNavigateToScale) {
                    if (latest == null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconTile(androidx.compose.material.icons.Icons.Rounded.MonitorWeight, BrandVermilion)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Conectá tu balanza OKOK", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = InkPrimary)
                                Text(
                                    "Peso, masa muscular y grasa directo en Live NOW.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            WhiteStatChip(
                                label = "Peso",
                                value = String.format(Locale.US, "%.1f", latest.weightKg),
                                unit = "kg",
                                delta = uiState.weightDeltaKg?.let { String.format(Locale.US, "%+.1f", it) },
                                modifier = Modifier.weight(1f)
                            )
                            WhiteStatChip(
                                label = "Músculo",
                                value = String.format(Locale.US, "%.1f", latest.muscleMassKg),
                                unit = "kg",
                                delta = uiState.muscleDeltaKg?.let { String.format(Locale.US, "%+.1f", it) },
                                deltaColor = StatusLiveGreen,
                                modifier = Modifier.weight(1f)
                            )
                            WhiteStatChip(
                                label = "Grasa",
                                value = String.format(Locale.US, "%.1f", latest.bodyFatPercent),
                                unit = "%",
                                delta = "IMC " + String.format(Locale.US, "%.1f", latest.bmi),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        val trend = uiState.weightRecords.take(14).reversed().map { it.muscleMassKg }
                        if (trend.size >= 2) {
                            val min = trend.min()
                            val max = trend.max()
                            val span = (max - min).takeIf { it > 0.05 } ?: 1.0
                            Spacer(modifier = Modifier.height(10.dp))
                            PixelColumns(
                                values = trend.map { (0.25 + 0.75 * (it - min) / span).toFloat() },
                                height = 34.dp,
                                columnGap = 4.dp,
                                trackColor = Hairline
                            ) { i -> if (i == trend.lastIndex) StatusLiveGreen else InkPrimary.copy(alpha = 0.55f) }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "músculo · últimos ${trend.size} pesajes",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                                color = InkMuted
                            )
                        }
                    }
                }
            }

            // Shortcut grid: same card language as Alimentación (subtle card, white icon tile, pixel bar)
            item {
                Spacer(modifier = Modifier.height(12.dp))
                val focusBadge = badgeStatuses.find { it.category == com.celllock.app.domain.model.BadgeCategory.FOCUS }
                val overall = com.celllock.app.domain.model.BadgeRules.overallLevel(badgeStatuses)
                val overallTier = com.celllock.app.domain.model.BadgeTier.forLevel(overall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val kcal = mealsToday.sumOf { it.totals.kcal }
                    val kcalTarget = nutritionTargets?.kcal
                    HomeShortcutTile(
                        title = "Alimentación",
                        value = "${kcal.toInt()} kcal",
                        caption = kcalTarget?.let { "de ${it.toInt()}" } ?: "Contale a Meek",
                        icon = androidx.compose.material.icons.Icons.Rounded.Restaurant,
                        accent = BrandVermilion,
                        progress = kcalTarget?.let { (kcal / it).toFloat() } ?: 0f,
                        overColor = StatusWarnAmber,
                        onClick = onNavigateToFood,
                        modifier = Modifier.weight(1f)
                    )
                    val usageMs = usageToday?.totalMs ?: 0L
                    val pastUsage = usageRecent.filter { it.dateKey != todayKey && it.totalMs > 0 }
                    val avgUsage = if (pastUsage.isNotEmpty()) pastUsage.sumOf { it.totalMs } / pastUsage.size else 0L
                    HomeShortcutTile(
                        title = "Uso del teléfono",
                        value = if (usageMs > 0) com.celllock.app.usage.UsageTracker.formatMs(usageMs) else "—",
                        caption = if (avgUsage > 0) "prom ${com.celllock.app.usage.UsageTracker.formatMs(avgUsage)}" else "${usageToday?.unlocks ?: 0} desbloq.",
                        icon = androidx.compose.material.icons.Icons.Rounded.QueryStats,
                        accent = Color(0xFF3552B8),
                        progress = if (avgUsage > 0) usageMs.toFloat() / avgUsage else 0f,
                        overColor = StatusErrorRed,
                        onClick = onNavigateToUsage,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeShortcutTile(
                        title = "Focus Mode",
                        value = "${focusStats.completedMinutes} min",
                        caption = focusBadge?.nextTier?.let { "→ ${it.displayName}" } ?: "15–60 min sin celular",
                        icon = com.celllock.app.domain.model.BadgeCategory.FOCUS.icon,
                        accent = Color(0xFF1E7A4C),
                        progress = focusBadge?.progressToNext ?: 0f,
                        onClick = onNavigateToFocus,
                        modifier = Modifier.weight(1f)
                    )
                    HomeShortcutTile(
                        title = "Logros",
                        value = overallTier?.displayName ?: "Sin rango",
                        caption = "$overall / 10",
                        icon = androidx.compose.material.icons.Icons.Rounded.EmojiEvents,
                        accent = overallTier?.let { Color(it.darkColor) } ?: StatusWarnAmber,
                        progress = overall / 10f,
                        onClick = onNavigateToAchievements,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Active Session Banner (when unlocked)
            item {
                AnimatedVisibility(
                    visible = uiState.activeSession != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    uiState.activeSession?.let { session ->
                        Column {
                            Spacer(modifier = Modifier.height(12.dp))
                            ActiveSessionStrip(
                                session = session,
                                onEndSession = viewModel::endActiveSession
                            )
                        }
                    }
                }
            }

            // Permissions inline warning if missing
            if (!uiState.permissionStatus.allCorePermissionsGranted) {
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(StatusWarnBg)
                            .clickable(onClick = onNavigateToSettings)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(BrandVermilion)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Falta activar Accesibilidad o superposición",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusWarnAmber,
                            modifier = Modifier.weight(1f),
                            maxLines = 2
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Activar ›",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = InkPrimary
                        )
                    }
                }
            }

            // Today's tasks
            item {
                PixelSectionTitle(
                    "Tareas de hoy",
                    trailing = "${uiState.completedTasksTodayCount}/${uiState.enabledTasks.size} · Editar ›",
                    onTrailingClick = onNavigateToTasks
                )
                if (uiState.enabledTasks.isEmpty()) {
                    QuietEmptyState(
                        title = "Sin tareas activas",
                        subtitle = "Agregá hábitos diarios para repasar antes de abrir apps protegidas.",
                        actionLabel = "Crear tarea",
                        onAction = onNavigateToTasks
                    )
                } else {
                    val done = uiState.completedTasksTodayCount.toFloat() / uiState.enabledTasks.size
                    HomeCard {
                        PixelProgress(
                            fraction = done,
                            color = if (done >= 1f) StatusLiveGreen else InkPrimary,
                            trackColor = Hairline,
                            segments = uiState.enabledTasks.size.coerceIn(4, 24),
                            height = 6.dp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        uiState.enabledTasks.take(6).forEach { task ->
                            HomeFlatTaskRow(
                                task = task,
                                onAddDose = {
                                    CelebrationSoundPlayer.playTaskCompleteChime(context)
                                    if (task.progressToday + task.effectiveStep >= task.targetAmount && !task.isCompletedToday) {
                                        confettiBurstKey += 1
                                    }
                                    viewModel.addDose(task)
                                },
                                onToggle = {
                                    if (task.isWeighInTask && !task.isCompletedToday) {
                                        onNavigateToScale()
                                    } else {
                                        if (!task.isCompletedToday) {
                                            confettiBurstKey += 1
                                            val willCompleteAll = uiState.enabledTasks.all {
                                                it.id == task.id || it.isCompletedToday
                                            }
                                            if (willCompleteAll) {
                                                CelebrationSoundPlayer.playAllTasksCompleteFanfare(context)
                                            } else {
                                                CelebrationSoundPlayer.playTaskCompleteChime(context)
                                            }
                                        }
                                        viewModel.toggleTask(task)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Protected apps: time used vs daily limit
            item {
                PixelSectionTitle(
                    "Apps protegidas hoy",
                    trailing = "Gestionar ›",
                    onTrailingClick = onNavigateToApps
                )
                if (activeApps.isEmpty()) {
                    QuietEmptyState(
                        title = "Sin apps protegidas",
                        subtitle = "Elegí Instagram u otras apps y definí tus límites de sesión y uso diario.",
                        actionLabel = "Elegir apps",
                        onAction = onNavigateToApps
                    )
                } else {
                    HomeCard(onClick = onNavigateToApps) {
                        activeApps.take(6).forEachIndexed { index, app ->
                            if (index > 0) Spacer(modifier = Modifier.height(12.dp))
                            HomeFlatAppRow(app = app)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }

        ConfettiBurstOverlay(burstKey = confettiBurstKey)
    }
}

@Composable
private fun HomeMeadowHero(
    onOpenMenu: () -> Unit,
    level: Int,
    xp: Int,
    xpTarget: Int,
    xpFraction: Float,
    mascotName: String,
    hasAi: Boolean,
    message: String,
    mood: MascotMood,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenCoach: () -> Unit,
    streak: String,
    resisted: String,
    usageToday: String
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    var horizonPx by remember { mutableFloatStateOf(-1f) }
    val coordsHolder = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(2) }
    val feetSinkPx = with(density) { 14.dp.toPx() }
    fun updateHorizon() {
        val hero = coordsHolder[0] ?: return
        val meek = coordsHolder[1] ?: return
        if (!hero.isAttached || !meek.isAttached) return
        val y = hero.localPositionOf(meek, Offset.Zero).y + meek.size.height - feetSinkPx
        if (kotlin.math.abs(y - horizonPx) > 0.5f) horizonPx = y
    }
    val speech = rememberMascotSpeech(message)
    var expanded by remember(message) { mutableStateOf(false) }
    var overflowing by remember(message) { mutableStateOf(false) }
    val ink = Color(0xFF12324A)

    Box(
        modifier = Modifier
            // Full-bleed: break out of the list's 20dp side padding
            .layout { measurable, constraints ->
                val extra = 40.dp.roundToPx()
                val width = constraints.maxWidth + extra
                val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
            }
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .onGloballyPositioned { coordsHolder[0] = it; updateHorizon() }
    ) {
        PixelMeadowScene(modifier = Modifier.matchParentSize(), horizonPx = horizonPx)

        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 16.dp)
        ) {
            // Menu button + screen title, drawn on the sky
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .offset(x = (-8).dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenMenu),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Menu,
                        contentDescription = "Abrir menú",
                        tint = ink,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Inicio",
                    style = MaterialTheme.typography.titleLarge,
                    color = ink
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            // Level — top of the sky
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "NIVEL $level",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        shadow = Shadow(color = Color(0x66FFFFFF), offset = Offset(0f, 3f), blurRadius = 0f)
                    ),
                    color = ink,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "$xp / $xpTarget XP",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = ink,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xD9FFFFFF))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            PixelProgress(
                fraction = xpFraction,
                color = Color(0xFF1E3A2E),
                trackColor = Color(0x80FFFFFF),
                segments = 30,
                height = 8.dp
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Middle band — Meek stands on the meadow, speech bubble floats in the sky
            Row(verticalAlignment = Alignment.Bottom) {
                Box(
                    // Meek's feet define where the meadow starts (they sink a bit into the grass)
                    modifier = Modifier.onGloballyPositioned { coordsHolder[1] = it; updateHorizon() }
                ) {
                    CellLockMascot(
                        mood = mood,
                        size = 104.dp,
                        talking = speech.isTalking,
                        modifier = Modifier.clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null
                        ) { if (speech.isTalking) speech.skip() else onOpenCoach() }
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = 30.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xF2FFFFFF))
                        .clickable { if (speech.isTalking) speech.skip() else onOpenCoach() }
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = mascotName.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                            color = ink
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        SlashTag(
                            text = if (hasAi) "/IA" else "/LOCAL",
                            color = if (hasAi) StatusLiveGreen else InkMuted
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = !refreshing, onClick = onRefresh),
                            contentAlignment = Alignment.Center
                        ) {
                            if (refreshing) {
                                CircularProgressIndicator(color = ink, strokeWidth = 2.dp, modifier = Modifier.size(13.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Actualizar análisis",
                                    tint = InkMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    SpeechText(
                        speech = speech,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkPrimary,
                        maxLines = if (expanded) Int.MAX_VALUE else 4,
                        onOverflowChange = { if (!expanded) overflowing = it }
                    )
                    if (overflowing || expanded) {
                        Text(
                            text = if (expanded) "ver menos ▴" else "ver más ▾",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                            color = InkSecondary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    speech.skip()
                                    expanded = !expanded
                                }
                                .padding(vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Stats on the meadow
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkyChip("Racha", streak, Modifier.weight(1f))
                SkyChip("Resistidas", resisted, Modifier.weight(1f))
                SkyChip("Uso hoy", usageToday, Modifier.weight(1f))
            }
        }
    }
}

/** Subtle rounded card used across Home (same as the Alimentación meal cards). */
@Composable
private fun HomeCard(onClick: (() -> Unit)? = null, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(PaperSubtle)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp),
        content = content
    )
}

@Composable
private fun IconTile(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, size: androidx.compose.ui.unit.Dp = 40.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(PaperWhite),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
private fun WhiteStatChip(
    label: String,
    value: String,
    unit: String,
    delta: String?,
    modifier: Modifier = Modifier,
    deltaColor: Color = InkMuted
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(14.dp))
            .background(PaperWhite)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontSize = 10.sp), color = InkMuted, maxLines = 1)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 17.sp),
                color = InkPrimary,
                maxLines = 1,
                softWrap = false
            )
            Text(
                unit,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = InkMuted,
                modifier = Modifier.padding(start = 2.dp, bottom = 2.dp),
                maxLines = 1,
                softWrap = false
            )
        }
        if (delta != null) {
            Text(
                delta,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontSize = 10.sp),
                color = deltaColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SkyStatChip(label: String, value: String, modifier: Modifier = Modifier) {
    SkyChip(label = label, value = value, modifier = modifier)
}

@Composable
private fun ActiveSessionStrip(
    session: ActiveSessionState,
    onEndSession: () -> Unit
) {
    val progress = if (session.sessionTotalSeconds > 0L) {
        (session.sessionRemainingSeconds.toFloat() / session.sessionTotalSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f

    HomeCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(packageName = session.packageName, appName = session.appName, size = 36.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.appName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "EN SESIÓN · quedan ${formatDuration(session.sessionRemainingSeconds)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                    color = StatusLiveGreen
                )
            }
            Text(
                text = "Terminar",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = PaperWhite,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(StatusErrorRed)
                    .clickable(onClick = onEndSession)
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        PixelProgress(fraction = progress, color = StatusLiveGreen, trackColor = Hairline, segments = 24, height = 6.dp)
    }
}

@Composable
private fun HomeFlatTaskRow(
    task: DailyTask,
    onAddDose: () -> Unit,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Square pixel checkbox
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (task.isCompletedToday) StatusLiveGreen else PaperWhite),
            contentAlignment = Alignment.Center
        ) {
            if (task.isCompletedToday) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Completada",
                    tint = PaperWhite,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (task.isCompletedToday) InkMuted else InkPrimary,
                    textDecoration = if (task.isCompletedToday) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (task.isWeighInTask && !task.isCompletedToday) {
                    SlashTag(text = "/OKOK", color = BrandVermilion)
                }
            }
            if (task.isQuantified) {
                Spacer(modifier = Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = task.progressLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = MonoFont,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (task.isCompletedToday) StatusLiveGreen else InkPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    PixelProgress(
                        fraction = task.progressFraction,
                        color = if (task.isCompletedToday) StatusLiveGreen else InkPrimary,
                        trackColor = Hairline,
                        segments = 12,
                        height = 5.dp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        if (task.isQuantified && !task.isCompletedToday) {
            Text(
                text = "+${task.formatAmount(task.effectiveStep)}",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = PaperWhite,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(InkPrimary)
                    .clickable(onClick = onAddDose)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            )
        } else {
            Text(
                text = "+${task.xpReward} XP",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = if (task.isCompletedToday) StatusLiveGreen else InkMuted
            )
        }
    }
}

@Composable
private fun HomeFlatAppRow(app: LockedApp) {
    val ratio = if (app.dailyLimitSeconds > 0L) app.usedTodaySeconds.toFloat() / app.dailyLimitSeconds.toFloat() else 0f
    val color = when {
        app.isDailyLimitReached -> StatusErrorRed
        ratio >= 0.8f -> StatusWarnAmber
        else -> InkPrimary
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        AppIcon(packageName = app.packageName, appName = app.appName, size = 36.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${formatMinutesShort((app.usedTodaySeconds / 60L).toInt())} / ${formatMinutesShort(app.dailyLimitMinutes)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.SemiBold),
                    color = color
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            PixelProgress(
                fraction = ratio,
                color = color,
                trackColor = Hairline,
                overColor = StatusErrorRed,
                segments = 20,
                height = 6.dp
            )
            Text(
                text = "sesión ${formatMinutesShort(app.sessionLimitMinutes)} · quedan ${formatMinutesShort((app.remainingTodaySeconds / 60L).toInt())}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = InkMuted,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
    }
}

@Composable
private fun HomeShortcutTile(
    title: String,
    value: String,
    caption: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    progress: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    overColor: Color = accent
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(PaperSubtle)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, accent, size = 36.dp)
            Spacer(modifier = Modifier.weight(1f))
            Text("›", style = MaterialTheme.typography.titleLarge, color = InkMuted)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = InkPrimary,
            maxLines = 1
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = InkPrimary,
                maxLines = 1
            )
            Text(
                text = " $caption",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        PixelProgress(
            fraction = progress,
            color = accent,
            trackColor = Hairline,
            overColor = overColor,
            segments = 12,
            height = 5.dp
        )
    }
}
