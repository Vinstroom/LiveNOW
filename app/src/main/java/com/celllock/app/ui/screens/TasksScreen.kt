package com.celllock.app.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MoreVert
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.celllock.app.domain.model.DailyTask
import com.celllock.app.ui.components.CelebrationSoundPlayer
import com.celllock.app.ui.components.ConfettiBurstOverlay
import com.celllock.app.ui.components.HairlineDivider
import com.celllock.app.ui.components.QuietEmptyState
import com.celllock.app.ui.components.QuietXpTag
import com.celllock.app.ui.theme.Hairline
import com.celllock.app.ui.theme.HairlineStrong
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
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
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
        ) {
        // Flat toggle row — no card wrapper
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Exigir todas antes de continuar",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = if (uiState.requireAllTasksToContinue) {
                            "Obligatorio completar todas las tareas activas"
                        } else {
                            "Podés repasarlas y continuar cuando quieras"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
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
            Spacer(modifier = Modifier.height(6.dp))
            HairlineDivider()
        }

        if (uiState.tasks.isEmpty()) {
            item {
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
            itemsIndexed(
                items = uiState.tasks,
                key = { _, task -> task.id }
            ) { index, task ->
                FlatTaskRow(
                    task = task,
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
                    onToggleEnabled = { viewModel.toggleTaskEnabled(task) },
                    onMoveUp = { viewModel.moveTaskUp(index) },
                    onMoveDown = { viewModel.moveTaskDown(index) },
                    onEdit = {
                        editingTask = task
                        showDialog = true
                    },
                    onDelete = { viewModel.deleteTask(task.id) }
                )
                HairlineDivider()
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
            onSave = { title, description, xp ->
                viewModel.addOrUpdateTask(
                    id = editingTask?.id ?: 0L,
                    title = title,
                    description = description,
                    xpReward = xp
                )
                showDialog = false
            }
        )
    }
}

@Composable
private fun FlatTaskRow(
    task: DailyTask,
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
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Minimal circular check
        Box(
            modifier = Modifier
                .size(21.dp)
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
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(PaperWhite)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (task.isCompletedToday) InkMuted else InkPrimary,
                textDecoration = if (task.isCompletedToday) TextDecoration.LineThrough else TextDecoration.None
            )
            if (task.description.isNotBlank() || !task.isEnabled) {
                Text(
                    text = if (!task.isEnabled) "Pausada" else task.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        QuietXpTag(
            xp = task.xpReward,
            color = if (task.isCompletedToday) StatusLiveGreen else InkMuted
        )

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskEditorDialog(
    initialTask: DailyTask?,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, xpReward: Int) -> Unit
) {
    var title by remember { mutableStateOf(initialTask?.title ?: "") }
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
                onClick = { onSave(title, description, xpReward) },
                enabled = title.trim().isNotEmpty(),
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
