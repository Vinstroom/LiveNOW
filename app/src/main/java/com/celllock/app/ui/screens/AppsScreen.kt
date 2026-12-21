package com.celllock.app.ui.screens

import com.celllock.app.ui.theme.StatusWarnAmber
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.lazy.itemsIndexed
import com.celllock.app.ui.components.MeadowHero
import com.celllock.app.ui.components.MeadowInk
import com.celllock.app.ui.components.SkyHeadline
import com.celllock.app.ui.components.SkyPill
import com.celllock.app.ui.components.PixelSectionTitle
import com.celllock.app.ui.components.PixelProgress
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.celllock.app.ui.components.AppIcon
import com.celllock.app.ui.components.CleanProgressTrack
import com.celllock.app.ui.components.GuardRequest
import com.celllock.app.ui.components.MeekPleas
import com.celllock.app.ui.components.ProtectionGuardDialog
import com.celllock.app.ui.components.HairlineDivider
import com.celllock.app.ui.components.QuietEmptyState
import com.celllock.app.ui.components.formatDuration
import com.celllock.app.ui.components.formatMinutesShort
import com.celllock.app.ui.theme.BrandVermilion
import com.celllock.app.ui.theme.Hairline
import com.celllock.app.ui.theme.HairlineStrong
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperHover
import com.celllock.app.ui.theme.PaperSubtle
import com.celllock.app.ui.theme.PaperWhite
import com.celllock.app.ui.theme.StatusErrorRed
import com.celllock.app.ui.viewmodel.AppsFilter
import com.celllock.app.ui.viewmodel.AppsViewModel
import com.celllock.app.ui.viewmodel.ManagedAppItem

@Composable
fun AppsScreen(
    viewModel: AppsViewModel,
    onOpenMenu: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val container = remember(context) {
        (context.applicationContext as com.celllock.app.domain.CellLockAppProvider).appContainer
    }
    val lockedFlow = remember(container) { container.lockedAppRepository.observeLockedApps() }
    val lockedApps by lockedFlow.collectAsState(initial = emptyList())
    var editingApp by remember { mutableStateOf<ManagedAppItem?>(null) }
    var pendingGuard by remember { mutableStateOf<GuardRequest?>(null) }

    LaunchedEffect(Unit) {
        viewModel.loadInstalledApps(context)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 14.dp)
    ) {
        item {
            val active = lockedApps.filter { it.isEnabled }
            val usedSeconds = active.sumOf { it.usedTodaySeconds }
            val atLimit = active.count { it.isDailyLimitReached }
            MeadowHero(
                title = "Apps protegidas",
                onOpenMenu = onOpenMenu,
                sky = {
                    Text(
                        text = "BAJO LLAVE · HOY",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                        color = PaperWhite.copy(alpha = 0.92f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        SkyHeadline(text = "${active.size}", fontSize = 44)
                        Text(
                            text = if (active.size == 1) " app protegida" else " apps protegidas",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                            color = PaperWhite,
                            modifier = Modifier.padding(bottom = 9.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SkyPill(text = "${formatDuration(usedSeconds)} usados hoy")
                        if (atLimit > 0) SkyPill(text = "$atLimit al límite", color = Color(0xFFFFC2B0))
                    }
                },
                ground = {
                    // Search on the meadow
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xF2FFFFFF))
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = InkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (uiState.searchQuery.isEmpty()) {
                                Text(
                                    text = "Buscar app instalada...",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFont),
                                    color = InkMuted
                                )
                            }
                            BasicTextField(
                                value = uiState.searchQuery,
                                onValueChange = viewModel::setSearchQuery,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary, fontFamily = MonoFont),
                                cursorBrush = SolidColor(InkPrimary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (uiState.searchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Limpiar",
                                tint = InkMuted,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { viewModel.setSearchQuery("") }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SegmentTab(
                            label = "Todas",
                            selected = uiState.filter == AppsFilter.ALL,
                            onClick = { viewModel.setFilter(AppsFilter.ALL) }
                        )
                        SegmentTab(
                            label = "Protegidas (${uiState.totalLockedCount})",
                            selected = uiState.filter == AppsFilter.LOCKED,
                            onClick = { viewModel.setFilter(AppsFilter.LOCKED) }
                        )
                    }
                }
            )
        }

        item {
            PixelSectionTitle(
                if (uiState.filter == AppsFilter.LOCKED) "Protegidas" else "Todas las apps",
                trailing = "${uiState.items.size} apps"
            )
        }

        if (uiState.isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = InkPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        } else if (uiState.items.isEmpty()) {
            item {
                QuietEmptyState(
                    title = if (uiState.filter == AppsFilter.LOCKED) {
                        "Sin apps protegidas"
                    } else {
                        "No se encontraron apps"
                    },
                    subtitle = if (uiState.filter == AppsFilter.LOCKED) {
                        "Cambiá a \"Todas\" para activar el bloqueo en Instagram u otras apps."
                    } else {
                        "Probá con otro nombre."
                    },
                    actionLabel = if (uiState.filter == AppsFilter.LOCKED) "Ver todas" else null,
                    onAction = if (uiState.filter == AppsFilter.LOCKED) {
                        { viewModel.setFilter(AppsFilter.ALL) }
                    } else null
                )
            }
        } else {
            itemsIndexed(
                items = uiState.items,
                key = { _, it -> it.appInfo.packageName }
            ) { index, item ->
                val first = index == 0
                val last = index == uiState.items.lastIndex
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(
                            RoundedCornerShape(
                                topStart = if (first) 20.dp else 0.dp,
                                topEnd = if (first) 20.dp else 0.dp,
                                bottomStart = if (last) 20.dp else 0.dp,
                                bottomEnd = if (last) 20.dp else 0.dp
                            )
                        )
                        .background(PaperSubtle)
                        .padding(start = 14.dp, end = 8.dp, top = if (first) 4.dp else 0.dp, bottom = if (last) 4.dp else 0.dp)
                ) {
                FlatManagedAppRow(
                    item = item,
                    onToggleLocked = {
                        if (item.isLocked) {
                            // Turning protection off is a loosening: Meek + password first.
                            pendingGuard = GuardRequest(
                                pleas = MeekPleas.pauseApp(item.appInfo.appName),
                                confirmLabel = "Desproteger ${item.appInfo.appName}",
                                onConfirmed = { viewModel.toggleAppLocked(item.appInfo, true) }
                            )
                        } else {
                            viewModel.toggleAppLocked(item.appInfo, false)
                        }
                    },
                    onEditLimits = { editingApp = item }
                )
                if (!last) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 6.dp)
                            .height(1.dp)
                            .background(Hairline)
                    )
                }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    editingApp?.let { item ->
        EditAppLimitsDialog(
            appName = item.appInfo.appName,
            initialSessionMinutes = item.lockedApp?.sessionLimitMinutes ?: 10,
            initialDailyMinutes = item.lockedApp?.dailyLimitMinutes ?: 60,
            onDismiss = { editingApp = null },
            onRemove = {
                editingApp = null
                pendingGuard = GuardRequest(
                    pleas = MeekPleas.removeApp(item.appInfo.appName),
                    confirmLabel = "Quitar protección",
                    onConfirmed = { viewModel.removeLockedApp(item.appInfo.packageName) }
                )
            },
            onSave = { sessionMinutes, dailyMinutes ->
                editingApp = null
                val save = {
                    viewModel.updateAppLimits(
                        packageName = item.appInfo.packageName,
                        sessionMinutes = sessionMinutes,
                        dailyMinutes = dailyMinutes
                    )
                }
                val current = item.lockedApp
                val raisesSession = current != null && sessionMinutes > current.sessionLimitMinutes
                val raisesDaily = current != null && dailyMinutes > current.dailyLimitMinutes
                if (current != null && current.isEnabled && (raisesSession || raisesDaily)) {
                    val change = buildList {
                        if (raisesDaily) add(
                            "De ${formatMinutesShort(current.dailyLimitMinutes)} a ${formatMinutesShort(dailyMinutes)} por día"
                        )
                        if (raisesSession) add(
                            "${if (raisesDaily) "y de" else "De"} ${formatMinutesShort(current.sessionLimitMinutes)} a ${formatMinutesShort(sessionMinutes)} por sesión"
                        )
                    }.joinToString(" ")
                    pendingGuard = GuardRequest(
                        pleas = MeekPleas.raiseLimits(item.appInfo.appName, change),
                        confirmLabel = "Subir los límites",
                        onConfirmed = save
                    )
                } else {
                    save()
                }
            }
        )
    }

    pendingGuard?.let { request ->
        ProtectionGuardDialog(
            request = request,
            onDismiss = { pendingGuard = null }
        )
    }
}

@Composable
private fun SegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
        color = if (selected) PaperWhite else MeadowInk,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MeadowInk else Color(0xD9FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp)
    )
}

@Composable
private fun FlatManagedAppRow(
    item: ManagedAppItem,
    onToggleLocked: () -> Unit,
    onEditLimits: () -> Unit
) {
    val locked = item.lockedApp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = item.isLocked, onClick = onEditLimits)
            .padding(vertical = 11.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(
                packageName = item.appInfo.packageName,
                appName = item.appInfo.appName,
                size = 38.dp,
                modifier = Modifier.alpha(if (item.isLocked) 1f else 0.55f)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.appInfo.appName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.isLocked && locked != null) {
                        "${formatMinutesShort(locked.sessionLimitMinutes)} sesión · ${formatMinutesShort(locked.dailyLimitMinutes)} diario"
                    } else {
                        item.appInfo.packageName
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                    color = if (item.isLocked) InkSecondary else InkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (item.isLocked && locked != null) {
                Text(
                    text = "Límites ›",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = BrandVermilion,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onEditLimits)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }

            Switch(
                checked = item.isLocked,
                onCheckedChange = { onToggleLocked() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PaperWhite,
                    checkedTrackColor = InkPrimary,
                    uncheckedThumbColor = InkSecondary,
                    uncheckedTrackColor = PaperHover,
                    uncheckedBorderColor = HairlineStrong
                )
            )
        }

        if (item.isLocked && locked != null) {
            val ratio = if (locked.dailyLimitSeconds > 0L) {
                (locked.usedTodaySeconds.toFloat() / locked.dailyLimitSeconds.toFloat()).coerceIn(0f, 1f)
            } else 0f
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PixelProgress(
                    fraction = ratio,
                    color = when {
                        locked.isDailyLimitReached -> StatusErrorRed
                        ratio >= 0.8f -> StatusWarnAmber
                        else -> InkPrimary
                    },
                    trackColor = Hairline,
                    segments = 20,
                    height = 6.dp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${formatDuration(locked.usedTodaySeconds)} / ${formatMinutesShort(locked.dailyLimitMinutes)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                    color = if (locked.isDailyLimitReached) StatusErrorRed else InkMuted
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditAppLimitsDialog(
    appName: String,
    initialSessionMinutes: Int,
    initialDailyMinutes: Int,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
    onSave: (sessionMinutes: Int, dailyMinutes: Int) -> Unit
) {
    var sessionMinutes by remember { mutableIntStateOf(initialSessionMinutes.coerceIn(1, 180)) }
    var dailyMinutes by remember {
        mutableIntStateOf(initialDailyMinutes.coerceAtLeast(sessionMinutes).coerceIn(5, 600))
    }

    val sessionChips = listOf(5, 10, 15, 20, 30)
    val dailyChips = listOf(15, 30, 60, 120, 180)

    fun updateSession(newVal: Int) {
        val clamped = newVal.coerceIn(1, 180)
        sessionMinutes = clamped
        if (dailyMinutes < clamped) dailyMinutes = clamped
    }

    fun updateDaily(newVal: Int) {
        dailyMinutes = newVal.coerceIn(maxOf(5, sessionMinutes), 600)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperWhite,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = "Límites · $appName",
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Por sesión",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary
                    )
                    CleanMinutesStepper(
                        valueMinutes = sessionMinutes,
                        onDecrement = { updateSession(sessionMinutes - 5) },
                        onIncrement = { updateSession(sessionMinutes + 5) },
                        canDecrement = sessionMinutes > 1,
                        canIncrement = sessionMinutes < 180
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        sessionChips.forEach { min ->
                            val selected = sessionMinutes == min
                            FilterChip(
                                selected = selected,
                                onClick = { updateSession(min) },
                                label = { Text("${min}m") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = InkPrimary,
                                    selectedLabelColor = PaperWhite,
                                    containerColor = PaperSubtle,
                                    labelColor = InkSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = Hairline,
                                    selectedBorderColor = InkPrimary
                                )
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Total diario",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary
                    )
                    CleanMinutesStepper(
                        valueMinutes = dailyMinutes,
                        onDecrement = { updateDaily(dailyMinutes - 15) },
                        onIncrement = { updateDaily(dailyMinutes + 15) },
                        canDecrement = dailyMinutes > maxOf(5, sessionMinutes),
                        canIncrement = dailyMinutes < 600
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        dailyChips.forEach { min ->
                            val selected = dailyMinutes == min
                            FilterChip(
                                selected = selected,
                                onClick = { updateDaily(min) },
                                label = { Text(formatMinutesShort(min)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = InkPrimary,
                                    selectedLabelColor = PaperWhite,
                                    containerColor = PaperSubtle,
                                    labelColor = InkSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = Hairline,
                                    selectedBorderColor = InkPrimary
                                )
                            )
                        }
                    }
                }

                TextButton(
                    onClick = onRemove,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Text("Quitar protección", color = StatusErrorRed)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(sessionMinutes, dailyMinutes) },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = InkPrimary,
                    contentColor = PaperWhite
                )
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = InkSecondary)
            }
        }
    )
}

@Composable
private fun CleanMinutesStepper(
    valueMinutes: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    canDecrement: Boolean,
    canIncrement: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(PaperSubtle)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onDecrement, enabled = canDecrement) {
            Icon(
                imageVector = Icons.Rounded.Remove,
                contentDescription = "Reducir",
                tint = if (canDecrement) InkPrimary else InkMuted
            )
        }
        Text(
            text = formatMinutesShort(valueMinutes),
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = MonoFont,
                fontWeight = FontWeight.SemiBold
            ),
            color = InkPrimary
        )
        IconButton(onClick = onIncrement, enabled = canIncrement) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Aumentar",
                tint = if (canIncrement) InkPrimary else InkMuted
            )
        }
    }
}
