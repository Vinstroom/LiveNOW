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
import com.celllock.app.ui.components.PixelSectionTitle
import com.celllock.app.ui.components.PixelSkyCard
import com.celllock.app.ui.components.PixelStepSlider
import com.celllock.app.ui.components.SkyActionBlock
import com.celllock.app.ui.components.SkyHeadline
import com.celllock.app.ui.components.SkyPill
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.fillMaxHeight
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
    onOpenMenu: () -> Unit = {},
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
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 14.dp)
    ) {
        // Hero: the gate sequence on the pixel sky
        item {
            MeadowHero(
                title = "Mensajes",
                onOpenMenu = onOpenMenu,
                action = {
                    MeadowTopAction("+ Nuevo") {
                        editingMessage = null
                        showDialog = true
                    }
                },
                sky = {
                Text(
                    text = "MENSAJES · ANTES DE ENTRAR",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = PaperWhite.copy(alpha = 0.9f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    SkyHeadline(text = "$totalWaitSeconds", fontSize = 44)
                    Text(
                        text = " s de pausa",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                        color = PaperWhite,
                        modifier = Modifier.padding(bottom = 9.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkyPill(text = "${enabledMessages.size} activos en secuencia")
                    val paused = uiState.messages.size - enabledMessages.size
                    if (paused > 0) SkyPill(text = "$paused pausados", color = Color(0xFFFFE08A))
                }
                // Sequence strip: one pixel block per active message, width ∝ wait
                if (enabledMessages.isNotEmpty() && totalWaitSeconds > 0) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        enabledMessages.forEachIndexed { i, msg ->
                            Box(
                                modifier = Modifier
                                    .weight(msg.waitSeconds.coerceAtLeast(1).toFloat())
                                    .fillMaxHeight()
                                    .background(if (i % 2 == 0) PaperWhite else PaperWhite.copy(alpha = 0.6f))
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x40000000))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "ESPERA POR DEFECTO · NUEVOS",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                        color = PaperWhite
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    PixelStepSlider(
                        options = (quickDefaults + uiState.defaultWaitSeconds).distinct().sorted(),
                        selected = uiState.defaultWaitSeconds,
                        onSelect = viewModel::setDefaultWaitSeconds,
                        labelFor = { "${it}s" }
                    )
                }
                },
                ground = {
                SkyActionBlock(
                    title = "Nuevo mensaje",
                    subtitle = "se lee y se espera antes de abrir",
                    glyph = "+",
                    onClick = {
                        editingMessage = null
                        showDialog = true
                    }
                )
                            }
            )
        }

        if (uiState.messages.isEmpty()) {
            item {
                Spacer(modifier = Modifier.height(12.dp))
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
            item(key = "sequence_header") {
                PixelSectionTitle("Secuencia", trailing = "${uiState.messages.size} mensajes")
            }
            itemsIndexed(
                items = uiState.messages,
                key = { _, msg -> msg.id }
            ) { index, message ->
                val first = index == 0
                val last = index == uiState.messages.lastIndex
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
                        .padding(
                            start = 14.dp,
                            end = 6.dp,
                            top = if (first) 6.dp else 0.dp,
                            bottom = if (last) 6.dp else 0.dp
                        )
                ) {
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
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (message.isEnabled) InkPrimary else PaperWhite),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = String.format(Locale.getDefault(), "%02d", indexNumber),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = if (message.isEnabled) Color(0xFF9FE0B5) else InkMuted
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = InkPrimary
            )
            if (!message.isEnabled) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "pausado",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                    color = InkMuted
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = "${message.waitSeconds}s",
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
            color = InkPrimary,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(PaperWhite)
                .padding(horizontal = 8.dp, vertical = 4.dp)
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
