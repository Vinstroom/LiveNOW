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
import com.celllock.app.ui.components.CelebrationSoundPlayer
import com.celllock.app.ui.components.CellLockMascot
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
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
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
            // 1. Companion Mascot ("Bit") + AI Coach Live Insight Strip
            item {
                val mood = if (uiState.isRefreshingInsight) {
                    MascotMood.THINKING
                } else {
                    uiState.latestInsight?.mood ?: MascotMood.HAPPY
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(PaperSubtle)
                        .clickable(onClick = onNavigateToCoach)
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CellLockMascot(mood = mood, size = 44.dp)
                    Spacer(modifier = Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = uiState.aiConfig.mascotName.ifBlank { "Bit" },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = InkPrimary
                            )
                            SlashTag(
                                text = if (uiState.aiConfig.mistralApiKey.isNotBlank()) "/IA" else "/LOCAL",
                                color = if (uiState.aiConfig.mistralApiKey.isNotBlank()) StatusLiveGreen else InkMuted
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = uiState.insightError
                                ?: uiState.latestInsight?.message
                                ?: "Tocá para hablar con tu coach.",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uiState.insightError != null) StatusErrorRed else InkSecondary,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = viewModel::refreshAiInsight,
                        enabled = !uiState.isRefreshingInsight,
                        modifier = Modifier.size(34.dp)
                    ) {
                        if (uiState.isRefreshingInsight) {
                            CircularProgressIndicator(
                                color = InkPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Actualizar análisis",
                                tint = InkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // 2. Performance Overview Header (Level, XP, Streak, Usage today)
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = "Nivel ${uiState.progress.level}",
                            style = MaterialTheme.typography.headlineLarge,
                            color = InkPrimary
                        )
                        Text(
                            text = "${uiState.progress.xp} / ${uiState.xpNextLevelTarget} XP",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                            color = InkSecondary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    CleanProgressTrack(
                        progress = uiState.xpProgressFraction,
                        color = InkPrimary,
                        height = 4.dp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        InlineStat("Racha", "${uiState.progress.currentStreakDays}d")
                        InlineStat("Resistidas", "${uiState.progress.totalResistedOpens}")
                        InlineStat("Uso hoy", formatDuration(uiState.totalUsageTodaySeconds))
                    }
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
                                text = "Medí tu peso, masa muscular y grasa corporal directo desde Cell Lock.",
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
private fun InlineStat(label: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = MonoFont,
                fontWeight = FontWeight.SemiBold
            ),
            color = InkPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = InkMuted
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
            if (task.description.isNotBlank()) {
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

        QuietXpTag(
            xp = task.xpReward,
            color = if (task.isCompletedToday) StatusLiveGreen else InkMuted
        )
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
