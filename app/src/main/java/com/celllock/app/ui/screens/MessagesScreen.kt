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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.celllock.app.domain.model.GateMessage
import com.celllock.app.ui.components.BrandPill
import com.celllock.app.ui.components.HairlineDivider
import com.celllock.app.ui.components.QuietEmptyState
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
import com.celllock.app.ui.viewmodel.MessagesViewModel
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MessagesScreen(
    viewModel: MessagesViewModel,
    addTrigger: Int = 0,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showDialog by remember { mutableStateOf(false) }
    var editingMessage by remember { mutableStateOf<GateMessage?>(null) }

    LaunchedEffect(addTrigger) {
        if (addTrigger > 0) {
            editingMessage = null
            showDialog = true
        }
    }

    val enabledMessages = uiState.messages.filter { it.isEnabled }
    val totalWaitSeconds = enabledMessages.sumOf { it.waitSeconds }
    val quickDefaults = listOf(3, 5, 10, 15, 30)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)
    ) {
        // Quiet summary & default wait strip — no boxed card
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${enabledMessages.size} activos en secuencia",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = "Total ${totalWaitSeconds}s",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                        color = InkSecondary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Espera por defecto para nuevos mensajes",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickDefaults.forEach { sec ->
                        val selected = uiState.defaultWaitSeconds == sec
                        Text(
                            text = "${sec}s",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFont,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) PaperWhite else InkSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) InkPrimary else PaperSubtle)
                                .clickable { viewModel.setDefaultWaitSeconds(sec) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            HairlineDivider()
        }

        if (uiState.messages.isEmpty()) {
            item {
                QuietEmptyState(
                    title = "Sin mensajes configurados",
                    subtitle = "Agregá los mensajes que querés leer y esperar antes de entrar a una app.",
                    actionLabel = "+ Nuevo mensaje",
                    onAction = {
                        editingMessage = null
                        showDialog = true
                    }
                )
            }
        } else {
            itemsIndexed(
                items = uiState.messages,
                key = { _, msg -> msg.id }
            ) { index, message ->
                FlatMessageRow(
                    indexNumber = index + 1,
                    message = message,
                    canMoveUp = index > 0,
                    canMoveDown = index < uiState.messages.lastIndex,
                    onToggleEnabled = { viewModel.toggleMessageEnabled(message) },
                    onMoveUp = { viewModel.moveMessageUp(index) },
                    onMoveDown = { viewModel.moveMessageDown(index) },
                    onEdit = {
                        editingMessage = message
                        showDialog = true
                    },
                    onDelete = { viewModel.deleteMessage(message.id) }
                )
                HairlineDivider()
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showDialog) {
        MessageEditorDialog(
            initialMessage = editingMessage,
            defaultWaitSeconds = uiState.defaultWaitSeconds,
            onDismiss = { showDialog = false },
            onSave = { text, waitSeconds ->
                viewModel.addOrUpdateMessage(
                    id = editingMessage?.id ?: 0L,
                    text = text,
                    waitSeconds = waitSeconds
                )
                showDialog = false
            }
        )
    }
}

@Composable
private fun FlatMessageRow(
    indexNumber: Int,
    message: GateMessage,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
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
            .alpha(if (message.isEnabled) 1f else 0.48f)
            .clickable(onClick = onEdit)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = String.format(Locale.getDefault(), "%02d", indexNumber),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
            color = InkMuted,
            modifier = Modifier.padding(top = 3.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                color = InkPrimary
            )
            if (!message.isEnabled) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Pausado",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        BrandPill(
            text = "${message.waitSeconds}s",
            containerColor = PaperSubtle,
            contentColor = InkPrimary
        )

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.size(32.dp)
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
                    text = { Text(if (message.isEnabled) "Pausar" else "Activar", color = InkPrimary) },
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
private fun MessageEditorDialog(
    initialMessage: GateMessage?,
    defaultWaitSeconds: Int,
    onDismiss: () -> Unit,
    onSave: (text: String, waitSeconds: Int) -> Unit
) {
    var text by remember { mutableStateOf(initialMessage?.text ?: "") }
    var waitSlider by remember {
        mutableFloatStateOf((initialMessage?.waitSeconds ?: defaultWaitSeconds).coerceIn(1, 60).toFloat())
    }
    val waitSeconds = waitSlider.roundToInt().coerceIn(1, 60)
    val quickOptions = listOf(3, 5, 10, 15, 30, 60)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperWhite,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = if (initialMessage == null) "Nuevo mensaje" else "Editar mensaje",
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Mensaje") },
                    placeholder = { Text("¿De verdad necesitás abrir esta app ahora?") },
                    minLines = 2,
                    maxLines = 4,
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

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Tiempo de espera",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary
                        )
                        Text(
                            text = "${waitSeconds}s",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = InkPrimary
                        )
                    }
                    Slider(
                        value = waitSlider,
                        onValueChange = { waitSlider = it },
                        valueRange = 1f..60f,
                        colors = SliderDefaults.colors(
                            thumbColor = InkPrimary,
                            activeTrackColor = InkPrimary,
                            inactiveTrackColor = PaperHover
                        )
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        quickOptions.forEach { sec ->
                            val selected = waitSeconds == sec
                            FilterChip(
                                selected = selected,
                                onClick = { waitSlider = sec.toFloat() },
                                label = { Text("${sec}s", fontWeight = FontWeight.Medium) },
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
                onClick = { onSave(text, waitSeconds) },
                enabled = text.trim().isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = InkPrimary,
                    contentColor = PaperWhite
                )
            ) {
                Text(if (initialMessage == null) "Guardar" else "Actualizar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = InkSecondary)
            }
        }
    )
}
