package com.celllock.app.ui.screens

import com.celllock.app.ui.components.MeadowHero
import com.celllock.app.ui.components.MeadowTopAction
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.celllock.app.domain.model.DailyTask
import com.celllock.app.domain.model.TaskAlarm
import com.celllock.app.ui.components.CelebrationSoundPlayer
import com.celllock.app.ui.components.PixelProgress
import com.celllock.app.ui.components.PixelSectionTitle
import com.celllock.app.ui.components.PixelSkyCard
import com.celllock.app.ui.components.SkyHeadline
import com.celllock.app.ui.components.SkyPill
import com.celllock.app.ui.theme.BrandVermilion
import androidx.compose.ui.graphics.Color
import com.celllock.app.ui.components.ConfettiBurstOverlay
import com.celllock.app.ui.components.QuietEmptyState
import com.celllock.app.ui.components.SlashTag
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
import com.celllock.app.ui.theme.StatusLiveGreen
import com.celllock.app.ui.viewmodel.TasksViewModel

@Composable
fun TasksScreen(
    viewModel: TasksViewModel,
    addTrigger: Int = 0,
    onOpenAlarms: () -> Unit = {},
    onOpenMenu: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<DailyTask?>(null) }
    var confettiBurstKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(addTrigger) {
        if (addTrigger > 0) {
            editingTask = null
            showDialog = true
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 14.dp)
        ) {
        // Hero: today's progress on the pixel sky + the "require all" switch on the meadow
        item {
            val enabled = uiState.tasks.filter { it.isEnabled }
            val done = enabled.count { it.isCompletedToday }
            val xpEarned = enabled.filter { it.isCompletedToday }.sumOf { it.xpReward }
            val xpTotal = enabled.sumOf { it.xpReward }
            MeadowHero(
                title = "Tareas diarias",
                onOpenMenu = onOpenMenu,
                action = {
                    MeadowTopAction("+ Nueva") {
                        editingTask = null
                        showDialog = true
                    }
                },
                sky = {
                Text(
                    text = "TAREAS · HOY",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = PaperWhite.copy(alpha = 0.9f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    SkyHeadline(text = "$done", fontSize = 44)
                    Text(
                        text = " / ${enabled.size}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                        color = PaperWhite,
                        modifier = Modifier.padding(bottom = 9.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkyPill(text = "+$xpEarned / $xpTotal XP", color = Color(0xFF9FE0B5))
                    if (enabled.isNotEmpty() && done == enabled.size) SkyPill(text = "¡día completo!")
                }
                Spacer(modifier = Modifier.height(12.dp))
                PixelProgress(
                    fraction = if (enabled.isEmpty()) 0f else done.toFloat() / enabled.size,
                    color = PaperWhite,
                    trackColor = Color(0x4DFFFFFF),
                    segments = 30,
                    height = 8.dp
                )
                },
                ground = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xEBFFFFFF))
                        .clickable { viewModel.setRequireAllTasks(!uiState.requireAllTasksToContinue) }
                        .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Exigir todas antes de continuar",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary
                        )
                        Text(
                            text = if (uiState.requireAllTasksToContinue) "obligatorio completar todas" else "podés repasarlas y seguir",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                            color = InkMuted
                        )
                    }
                    Switch(
                        checked = uiState.requireAllTasksToContinue,
                        onCheckedChange = viewModel::setRequireAllTasks,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PaperWhite,
                            checkedTrackColor = InkPrimary,
                            uncheckedThumbColor = InkSecondary,
                            uncheckedTrackColor = PaperHover,
                            uncheckedBorderColor = HairlineStrong
                        )
                    )
                }
                            }
            )
        }

        if (uiState.tasks.isEmpty()) {
            item {
                Spacer(modifier = Modifier.height(12.dp))
                QuietEmptyState(
                    title = "No hay tareas diarias",
                    subtitle = "Agregá hábitos para mostrar al abrir tus apps protegidas.",
                    actionLabel = "+ Nueva tarea",
                    onAction = {
                        editingTask = null
                        showDialog = true
                    }
                )
            }
        } else {
            val groups = listOf(
                "Activas" to uiState.tasks.filter { it.isEnabled },
                "Pausadas" to uiState.tasks.filter { !it.isEnabled }
            ).filter { it.second.isNotEmpty() }
            groups.forEachIndexed { groupIndex, (groupTitle, groupTasks) ->
                item(key = "header_$groupTitle") {
                    PixelSectionTitle(
                        groupTitle,
                        trailing = if (groupIndex == 0) "+ Nueva" else "${groupTasks.size}",
                        trailingColor = if (groupIndex == 0) BrandVermilion else InkSecondary,
                        onTrailingClick = if (groupIndex == 0) {
                            {
                                editingTask = null
                                showDialog = true
                            }
                        } else null
                    )
                }
                itemsIndexed(
                    items = groupTasks,
                    key = { _, task -> task.id }
                ) { indexInGroup, task ->
                    val index = uiState.tasks.indexOf(task)
                    val first = indexInGroup == 0
                    val last = indexInGroup == groupTasks.lastIndex
                    // One continuous subtle card built from per-row slices (keeps lazy rows)
                    Box(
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
                            .padding(
                                start = 14.dp,
                                end = 6.dp,
                                top = if (first) 6.dp else 0.dp,
                                bottom = if (last) 6.dp else 0.dp
                            )
                    ) {
                        Column {
                            FlatTaskRow(
                                task = task,
                                alarms = uiState.alarmsByTask[task.id].orEmpty(),
                                onOpenAlarms = onOpenAlarms,
                                canMoveUp = index > 0,
                                canMoveDown = index < uiState.tasks.lastIndex,
                                onToggleCompleted = {
                                    if (!task.isCompletedToday) {
                                        confettiBurstKey += 1
                                        val enabledTasks = uiState.tasks.filter { it.isEnabled }
                                        val willCompleteAll = enabledTasks.isNotEmpty() && enabledTasks.all {
                                            it.id == task.id || it.isCompletedToday
                                        }
                                        if (willCompleteAll) {
                                            CelebrationSoundPlayer.playAllTasksCompleteFanfare(context)
                                        } else {
                                            CelebrationSoundPlayer.playTaskCompleteChime(context)
                                        }
                                    }
                                    viewModel.toggleTaskCompletion(task)
                                },
                                onAddDose = {
                                    CelebrationSoundPlayer.playTaskCompleteChime(context)
                                    if (task.progressToday + task.effectiveStep >= task.targetAmount && !task.isCompletedToday) {
                                        confettiBurstKey += 1
                                    }
                                    viewModel.addDose(task)
                                },
                                onUndoDose = { viewModel.undoDose(task) },
                                onToggleEnabled = { viewModel.toggleTaskEnabled(task) },
                                onMoveUp = { viewModel.moveTaskUp(index) },
                                onMoveDown = { viewModel.moveTaskDown(index) },
                                onEdit = {
                                    editingTask = task
                                    showDialog = true
                                },
                                onDelete = { viewModel.deleteTask(task.id) }
                            )
                            if (!last) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(end = 8.dp)
                                        .height(1.dp)
                                        .background(Hairline)
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
        }

        ConfettiBurstOverlay(burstKey = confettiBurstKey)
    }

    if (showDialog) {
        TaskEditorDialog(
            initialTask = editingTask,
            onDismiss = { showDialog = false },
            onSave = { title, description, xp, target, step, unit ->
                viewModel.addOrUpdateTask(
                    id = editingTask?.id ?: 0L,
                    title = title,
                    description = description,
                    xpReward = xp,
                    targetAmount = target,
                    stepAmount = step,
                    unit = unit
                )
                showDialog = false
            }
        )
    }
}

@Composable
private fun FlatTaskRow(
    task: DailyTask,
    alarms: List<TaskAlarm>,
    onOpenAlarms: () -> Unit,
    onAddDose: () -> Unit,
    onUndoDose: () -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleCompleted: () -> Unit,
    onToggleEnabled: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (task.isEnabled) 1f else 0.48f)
            .clickable(onClick = onToggleCompleted)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Square pixel checkbox (same as Home)
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(if (task.isCompletedToday) StatusLiveGreen else PaperWhite),
            contentAlignment = Alignment.Center
        ) {
            if (task.isCompletedToday) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Completada",
                    tint = PaperWhite,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (task.isCompletedToday) InkMuted else InkPrimary,
                textDecoration = if (task.isCompletedToday) TextDecoration.LineThrough else TextDecoration.None
            )
            if (task.description.isNotBlank() || !task.isEnabled) {
                Text(
                    text = if (!task.isEnabled) "Pausada" else task.description,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                    color = InkMuted
                )
            }
            if (task.isQuantified) {
                Spacer(modifier = Modifier.height(6.dp))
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
                        segments = 14,
                        height = 6.dp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (alarms.isNotEmpty()) {
                TaskAlarmChips(alarms = alarms, onClick = onOpenAlarms)
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        if (task.isQuantified && task.isEnabled) {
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

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Opciones",
                    tint = InkMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = PaperWhite
            ) {
                DropdownMenuItem(
                    text = { Text("Editar", color = InkPrimary) },
                    onClick = {
                        menuExpanded = false
                        onEdit()
                    }
                )
                if (task.isQuantified && task.progressToday > 0) {
                    DropdownMenuItem(
                        text = { Text("Deshacer última toma", color = InkPrimary) },
                        onClick = {
                            menuExpanded = false
                            onUndoDose()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(if (alarms.isEmpty()) "Agregar recordatorios ⏰" else "Recordatorios ⏰", color = InkPrimary) },
                    onClick = {
                        menuExpanded = false
                        onOpenAlarms()
                    }
                )
                DropdownMenuItem(
                    text = { Text(if (task.isEnabled) "Pausar" else "Activar", color = InkPrimary) },
                    onClick = {
                        menuExpanded = false
                        onToggleEnabled()
                    }
                )
                if (canMoveUp) {
                    DropdownMenuItem(
                        text = { Text("Subir", color = InkPrimary) },
                        onClick = {
                            menuExpanded = false
                            onMoveUp()
                        }
                    )
                }
                if (canMoveDown) {
                    DropdownMenuItem(
                        text = { Text("Bajar", color = InkPrimary) },
                        onClick = {
                            menuExpanded = false
                            onMoveDown()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Eliminar", color = StatusErrorRed) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}

/** "⏰ 13:00 /SÍ ✓" — each alarm of the task with today's answer. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskAlarmChips(alarms: List<TaskAlarm>, onClick: () -> Unit) {
    FlowRow(
        modifier = Modifier
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        alarms.forEach { alarm ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .alpha(if (alarm.isEnabled) 1f else 0.45f)
                    .clip(RoundedCornerShape(50))
                    .background(PaperWhite)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "⏰ ${alarm.timeLabel}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                    color = InkSecondary
                )
                alarmResponseTag(alarm.todayResponse)?.let { (label, color) ->
                    SlashTag(text = label, color = color)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskEditorDialog(
    initialTask: DailyTask?,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, xpReward: Int, target: Int, step: Int, unit: String) -> Unit
) {
    var title by remember { mutableStateOf(initialTask?.title ?: "") }
    var hasGoal by remember { mutableStateOf(initialTask?.isQuantified == true) }
    var targetText by remember { mutableStateOf(initialTask?.targetAmount?.takeIf { it > 0 }?.toString().orEmpty()) }
    var stepText by remember { mutableStateOf(initialTask?.stepAmount?.takeIf { it > 0 }?.toString().orEmpty()) }
    var unit by remember { mutableStateOf(initialTask?.unit.orEmpty()) }
    var description by remember { mutableStateOf(initialTask?.description ?: "") }
    var xpReward by remember { mutableIntStateOf(initialTask?.xpReward ?: 15) }
    val xpOptions = listOf(10, 15, 25, 50)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperWhite,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = if (initialTask == null) "Nueva tarea" else "Editar tarea",
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título") },
                    placeholder = { Text("Ej: Estudiar 30 minutos") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = InkPrimary,
                        unfocusedBorderColor = HairlineStrong,
                        focusedLabelColor = InkPrimary,
                        unfocusedLabelColor = InkSecondary,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary,
                        cursorColor = InkPrimary
                    )
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Nota (opcional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = InkPrimary,
                        unfocusedBorderColor = HairlineStrong,
                        focusedLabelColor = InkPrimary,
                        unfocusedLabelColor = InkSecondary,
                        focusedTextColor = InkPrimary,
                        unfocusedTextColor = InkPrimary,
                        cursorColor = InkPrimary
                    )
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Meta diaria con cantidad", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                        Text("Ej: 2500 ml de agua de a 500 ml", style = MaterialTheme.typography.bodySmall, color = InkMuted)
                    }
                    Switch(
                        checked = hasGoal,
                        onCheckedChange = { hasGoal = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PaperWhite,
                            checkedTrackColor = InkPrimary,
                            uncheckedThumbColor = InkSecondary,
                            uncheckedTrackColor = PaperHover,
                            uncheckedBorderColor = HairlineStrong
                        )
                    )
                }
                if (hasGoal) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = targetText,
                            onValueChange = { v -> targetText = v.filter { it.isDigit() }.take(6) },
                            label = { Text("Meta") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = stepText,
                            onValueChange = { v -> stepText = v.filter { it.isDigit() }.take(6) },
                            label = { Text("Por vez") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = unit,
                            onValueChange = { unit = it.take(12) },
                            label = { Text("Unidad") },
                            placeholder = { Text("ml") },
                            singleLine = true,
                            modifier = Modifier.weight(0.9f),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Recompensa",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        xpOptions.forEach { option ->
                            val selected = xpReward == option
                            FilterChip(
                                selected = selected,
                                onClick = { xpReward = option },
                                label = { Text("+$option XP", fontWeight = FontWeight.Medium) },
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = if (hasGoal) targetText.toIntOrNull() ?: 0 else 0
                    onSave(
                        title,
                        description,
                        xpReward,
                        target,
                        if (target > 0) stepText.toIntOrNull() ?: 0 else 0,
                        if (target > 0) unit else ""
                    )
                },
                enabled = title.trim().isNotEmpty() && (!hasGoal || (targetText.toIntOrNull() ?: 0) > 0),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = InkPrimary,
                    contentColor = PaperWhite
                )
            ) {
                Text(if (initialTask == null) "Guardar" else "Actualizar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = InkSecondary)
            }
        }
    )
}
