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
    val activeApps = uiState.lockedApps.filter { it.isEnabled }
    var confettiBurstKey by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // 1. Big talking companion mascot with its live insight in a speech bubble
            item {
                val mood = if (uiState.isRefreshingInsight) {
                    MascotMood.THINKING
                } else {
                    uiState.latestInsight?.mood ?: MascotMood.HAPPY
                }
                val hasAi = uiState.aiConfig.mistralApiKey.isNotBlank()
                MascotSpeechBubble(
                    text = uiState.insightError
                        ?: uiState.latestInsight?.message
                        ?: "¡Hola! Tocame para hablar con tu coach.",
                    mood = mood,
                    mascotSize = 118.dp,
                    maxLines = 7,
                    onClick = onNavigateToCoach,
                    header = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = uiState.aiConfig.mascotName.ifBlank { "Meek" },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary
                            )
                            SlashTag(
                                text = if (hasAi) "/IA" else "/LOCAL",
                                color = if (hasAi) StatusLiveGreen else InkMuted
                            )
                        }
                    },
                    trailing = {
                        IconButton(
                            onClick = viewModel::refreshAiInsight,
                            enabled = !uiState.isRefreshingInsight,
                            modifier = Modifier.size(30.dp)
                        ) {
                            if (uiState.isRefreshingInsight) {
                                CircularProgressIndicator(
                                    color = InkPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(15.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Actualizar análisis",
                                    tint = InkMuted,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                )
            }

            // 2. Level card on the ASCII sky & meadow landscape
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    AsciiSkyBackdrop(
                        modifier = Modifier.matchParentSize(),
                        horizon = 0.66f
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Nivel ${uiState.progress.level}",
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    shadow = Shadow(
                                        color = Color(0x55000000),
                                        offset = Offset(0f, 2f),
                                        blurRadius = 6f
                                    )
                                ),
                                color = PaperWhite
                            )
                            Text(
                                text = "${uiState.progress.xp} / ${uiState.xpNextLevelTarget} XP",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = PaperWhite,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0x40000000))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        CleanProgressTrack(
                            progress = uiState.xpProgressFraction,
                            color = PaperWhite,
                            trackColor = Color(0x4DFFFFFF),
                            height = 6.dp
                        )

                        Spacer(modifier = Modifier.height(34.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SkyStatChip("Racha", "${uiState.progress.currentStreakDays}d", Modifier.weight(1f))
                            SkyStatChip("Resistidas", "${uiState.progress.totalResistedOpens}", Modifier.weight(1f))
                            SkyStatChip(
                                "Uso hoy",
                                usageToday?.totalMs?.takeIf { it > 0 }?.let { com.celllock.app.usage.UsageTracker.formatMs(it) }
                                    ?: formatDuration(uiState.totalUsageTodaySeconds),
                                Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Focus Mode + rank shortcuts
            item {
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomeShortcutTile(
                        title = "Focus Mode",
                        subtitle = "15–60 min sin celular",
                        icon = com.celllock.app.domain.model.BadgeCategory.FOCUS.icon,
                        dark = true,
                        onClick = onNavigateToFocus,
                        modifier = Modifier.weight(1f)
                    )
                    HomeShortcutTile(
                        title = "Logros",
                        subtitle = "Insignias y rangos",
                        icon = androidx.compose.material.icons.Icons.Rounded.EmojiEvents,
                        dark = false,
                        onClick = onNavigateToAchievements,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val kcal = mealsToday.sumOf { it.totals.kcal }.toInt()
                    val kcalTarget = nutritionTargets?.kcal?.toInt()
                    HomeShortcutTile(
                        title = "Alimentación",
                        subtitle = if (kcalTarget != null) "$kcal / $kcalTarget kcal" else "Contale a Meek qué comiste",
                        icon = androidx.compose.material.icons.Icons.Rounded.Restaurant,
                        dark = false,
                        onClick = onNavigateToFood,
                        modifier = Modifier.weight(1f)
                    )
                    HomeShortcutTile(
                        title = "Uso del teléfono",
                        subtitle = usageToday?.let {
                            "${com.celllock.app.usage.UsageTracker.formatMs(it.totalMs)} · ${it.unlocks} desbloq."
                        } ?: "Todas tus apps",
                        icon = androidx.compose.material.icons.Icons.Rounded.QueryStats,
                        dark = false,
                        onClick = onNavigateToUsage,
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
                        Spacer(modifier = Modifier.height(14.dp))
                        ActiveSessionStrip(
                            session = session,
                            onEndSession = viewModel::endActiveSession
                        )
                    }
                }
            }

            // Permissions inline warning if missing
            if (!uiState.permissionStatus.allCorePermissionsGranted) {
                item {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(StatusWarnBg)
                            .clickable(onClick = onNavigateToSettings)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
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
                            text = "Activar →",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = InkPrimary
                        )
                    }
                }
            }

            // 3. Body & Muscle Progress Dashboard Section (OKOK Scale Integration)
            item {
                QuietSectionLabel(
                    title = "Cuerpo y masa muscular",
                    trailing = {
                        Text(
                            text = if (uiState.weighedInToday) "Balanza →" else "Pesarme →",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = BrandVermilion,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onNavigateToScale)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                )
                HairlineDivider()

                val latest = uiState.latestWeight
                if (latest == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onNavigateToScale)
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Conectá tu balanza OKOK",
                                style = MaterialTheme.typography.titleSmall,
                                color = InkPrimary
                            )
                            Text(
                                text = "Medí tu peso, masa muscular y grasa corporal directo desde Live NOW.",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        SlashTag(text = "/BLE", color = StatusLiveGreen)
                    }
                    HairlineDivider()
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onNavigateToScale)
                            .padding(vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            BodyMetricColumn(
                                label = "Peso",
                                value = "${latest.weightKg} kg",
                                delta = uiState.weightDeltaKg?.let {
                                    String.format(Locale.US, "%+.1f kg", it)
                                },
                                deltaColor = InkSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            BodyMetricColumn(
                                label = "Masa muscular",
                                value = "${latest.muscleMassKg} kg",
                                delta = uiState.muscleDeltaKg?.let {
                                    String.format(Locale.US, "%+.1f kg", it)
                                } ?: "${latest.musclePercent}%",
                                deltaColor = StatusLiveGreen,
                                modifier = Modifier.weight(1f)
                            )
                            BodyMetricColumn(
                                label = "Grasa",
                                value = "${latest.bodyFatPercent}%",
                                delta = "IMC ${latest.bmi}",
                                deltaColor = InkMuted,
                                modifier = Modifier.weight(0.85f)
                            )
                        }

                        if (uiState.weightRecords.size >= 2) {
                            Spacer(modifier = Modifier.height(12.dp))
                            CleanTrendChart(
                                values = uiState.weightRecords.take(14).reversed().map { it.muscleMassKg },
                                lineColor = StatusLiveGreen,
                                unit = "kg músculo"
                            )
                        }
                    }
                    HairlineDivider()
                }
            }

            // 4. Daily Tasks Section (with auto-linked Weigh-In task)
            item {
                QuietSectionLabel(
                    title = "Tareas de hoy (${uiState.completedTasksTodayCount}/${uiState.enabledTasks.size})",
                    trailing = {
                        Text(
                            text = "Editar",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = InkSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onNavigateToTasks)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                )
                HairlineDivider()
            }

            if (uiState.enabledTasks.isEmpty()) {
                item {
                    QuietEmptyState(
                        title = "Sin tareas activas",
                        subtitle = "Agregá hábitos diarios para repasar antes de abrir apps protegidas.",
                        actionLabel = "Crear tarea",
                        onAction = onNavigateToTasks
                    )
                }
            } else {
                val preview = uiState.enabledTasks.take(6)
                items(preview.size) { index ->
                    val task = preview[index]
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
                    HairlineDivider()
                }
            }

            // 5. Protected Apps Usage Section
            item {
                QuietSectionLabel(
                    title = "Uso de apps hoy",
                    trailing = {
                        Text(
                            text = "Gestionar",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = InkSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onNavigateToApps)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                )
                HairlineDivider()
            }

            if (activeApps.isEmpty()) {
                item {
                    QuietEmptyState(
                        title = "Sin apps protegidas",
                        subtitle = "Elegí Instagram u otras apps y definí tus límites de sesión y uso diario.",
                        actionLabel = "Elegir apps",
                        onAction = onNavigateToApps
                    )
                }
            } else {
                val previewApps = activeApps.take(6)
                items(previewApps.size) { index ->
                    HomeFlatAppRow(
                        app = previewApps[index],
                        onClick = onNavigateToApps
                    )
                    HairlineDivider()
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }

        ConfettiBurstOverlay(burstKey = confettiBurstKey)
    }
}

@Composable
private fun BodyMetricColumn(
    label: String,
    value: String,
    delta: String?,
    deltaColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = InkMuted,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = MonoFont,
                fontWeight = FontWeight.SemiBold
            ),
            color = InkPrimary,
            maxLines = 1
        )
        if (delta != null) {
            Text(
                text = delta,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = deltaColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SkyStatChip(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xEBFFFFFF))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = MonoFont,
                fontWeight = FontWeight.SemiBold
            ),
            color = InkPrimary,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun ActiveSessionStrip(
    session: ActiveSessionState,
    onEndSession: () -> Unit
) {
    val progress = if (session.sessionTotalSeconds > 0L) {
        (session.sessionRemainingSeconds.toFloat() / session.sessionTotalSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(PaperSubtle)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SlashTag(text = "/EN SESIÓN", color = StatusLiveGreen)
            Spacer(modifier = Modifier.width(8.dp))
            AppIcon(packageName = session.packageName, appName = session.appName, size = 22.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = session.appName,
                style = MaterialTheme.typography.titleSmall,
                color = InkPrimary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatDuration(session.sessionRemainingSeconds),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = MonoFont,
                    fontWeight = FontWeight.SemiBold
                ),
                color = InkPrimary
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Terminar",
                style = MaterialTheme.typography.labelMedium,
                color = StatusErrorRed,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onEndSession)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        CleanProgressTrack(progress = progress, color = StatusLiveGreen, height = 3.dp)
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
            .clickable(onClick = onToggle)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (task.isCompletedToday) InkPrimary else HairlineStrong),
            contentAlignment = Alignment.Center
        ) {
            if (task.isCompletedToday) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Completada",
                    tint = PaperWhite,
                    modifier = Modifier.size(13.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(17.dp)
                        .clip(CircleShape)
                        .background(PaperWhite)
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
                    CleanProgressTrack(
                        progress = task.progressFraction,
                        color = if (task.isCompletedToday) StatusLiveGreen else InkPrimary,
                        height = 5.dp,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else if (task.description.isNotBlank()) {
                Text(
                    text = task.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        if (task.isQuantified && !task.isCompletedToday) {
            Text(
                text = "+${task.formatAmount(task.effectiveStep)}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = PaperWhite,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(InkPrimary)
                    .clickable(onClick = onAddDose)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            )
        } else {
            QuietXpTag(
                xp = task.xpReward,
                color = if (task.isCompletedToday) StatusLiveGreen else InkMuted
            )
        }
    }
}

@Composable
private fun HomeFlatAppRow(
    app: LockedApp,
    onClick: () -> Unit
) {
    val ratio = if (app.dailyLimitSeconds > 0L) {
        (app.usedTodaySeconds.toFloat() / app.dailyLimitSeconds.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(packageName = app.packageName, appName = app.appName, size = 34.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${formatMinutesShort(app.sessionLimitMinutes)} sesión · ${formatMinutesShort(app.dailyLimitMinutes)} diario",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted
                )
            }
            Text(
                text = "${formatDuration(app.usedTodaySeconds)} / ${formatMinutesShort(app.dailyLimitMinutes)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = if (app.isDailyLimitReached) StatusErrorRed else InkSecondary
            )
        }
        Spacer(modifier = Modifier.height(7.dp))
        CleanProgressTrack(
            progress = ratio,
            color = if (app.isDailyLimitReached) StatusErrorRed else InkPrimary,
            height = 3.dp
        )
    }
}


@Composable
private fun HomeShortcutTile(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    dark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (dark) Color(0xFF1E3A2E) else PaperSubtle)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (dark) Color(0xFF9FE0B5) else BrandVermilion,
            modifier = Modifier.size(26.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = if (dark) Color.White else InkPrimary,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (dark) Color.White.copy(alpha = 0.7f) else InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
