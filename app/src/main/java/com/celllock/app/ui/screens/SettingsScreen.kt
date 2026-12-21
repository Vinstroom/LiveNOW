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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import com.celllock.app.ui.components.GuardRequest
import com.celllock.app.ui.components.MascotVoice
import com.celllock.app.ui.components.MeekPleas
import com.celllock.app.ui.components.ProtectionGuardDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.celllock.app.domain.model.Achievement
import com.celllock.app.enforcement.PermissionHelper
import com.celllock.app.ui.components.HairlineDivider
import com.celllock.app.ui.components.MeadowHero
import com.celllock.app.ui.components.MeadowInk
import com.celllock.app.ui.components.MeadowSpeech
import com.celllock.app.ui.components.PixelCard
import com.celllock.app.ui.components.PixelProgress
import com.celllock.app.ui.components.SkyChip
import com.celllock.app.domain.model.MascotMood
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.sp
import com.celllock.app.ui.components.QuietXpTag
import com.celllock.app.ui.components.SlashTag
import com.celllock.app.ui.theme.BrandVermilion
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
import com.celllock.app.ui.viewmodel.SettingsViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onRequestNotificationPermission: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenMenu: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showPasswordDialog by remember { mutableStateOf(false) }
    var showAiConfigDialog by remember { mutableStateOf(false) }
    var pendingGuard by remember { mutableStateOf<GuardRequest?>(null) }

    /** Lowering the repeat count weakens the gate, so it goes through Meek + password. */
    fun requestRepeatCount(newCount: Int) {
        val target = newCount.coerceIn(1, 10)
        val current = uiState.config.passwordRepeatCount
        if (target < current && uiState.hasPasswordConfigured) {
            pendingGuard = GuardRequest(
                pleas = MeekPleas.fewerRepeats(current, target),
                confirmLabel = "Bajar a ${target}x",
                onConfirmed = { viewModel.setPasswordRepeatCount(target) }
            )
        } else {
            viewModel.setPasswordRepeatCount(target)
        }
    }

    val quickRepeatCounts = listOf(1, 2, 3, 5, 10)
    val repeats = uiState.config.passwordRepeatCount
    val perms = uiState.permissionStatus
    val permissionsGranted = listOf(
        perms.isAccessibilityEnabled,
        perms.hasOverlayPermission,
        perms.hasUsageStatsPermission,
        perms.hasNotificationPermission
    ).count { it }
    val passwordOn = uiState.hasPasswordConfigured && uiState.config.isPasswordEnabled

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp)
    ) {
        item {
            SecurityHero(
                onOpenMenu = onOpenMenu,
                permissionsGranted = permissionsGranted,
                passwordOn = passwordOn,
                strict = uiState.config.strictDailyLimit,
                repeats = repeats,
                mascotName = uiState.aiConfig.mascotName.ifBlank { "Meek" }
            )
        }

        // Password section — completely flat, hairline-divided
        item {
            SettingsHeader(
                title = "Contraseña del bloqueo",
                trailing = {
                    SlashTag(
                        text = if (uiState.hasPasswordConfigured && uiState.config.isPasswordEnabled) "/ACTIVA" else "/INACTIVA",
                        color = if (uiState.hasPasswordConfigured && uiState.config.isPasswordEnabled) StatusLiveGreen else InkMuted
                    )
                }
            )
            PixelCard {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pedir contraseña al desbloquear",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = if (uiState.hasPasswordConfigured) "Contraseña configurada" else "Sin contraseña definida",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted
                    )
                }
                Switch(
                    checked = uiState.config.isPasswordEnabled && uiState.hasPasswordConfigured,
                    onCheckedChange = { enabled ->
                        if (enabled && !uiState.hasPasswordConfigured) {
                            showPasswordDialog = true
                        } else if (!enabled) {
                            pendingGuard = GuardRequest(
                                pleas = MeekPleas.passwordOff(),
                                confirmLabel = "Desactivar la contraseña",
                                onConfirmed = { viewModel.setPasswordEnabled(false) }
                            )
                        } else {
                            viewModel.setPasswordEnabled(true)
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = PaperWhite,
                        checkedTrackColor = SecurityGreen,
                        uncheckedThumbColor = InkSecondary,
                        uncheckedTrackColor = PaperWhite,
                        uncheckedBorderColor = HairlineStrong
                    )
                )
            }

            HairlineDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (uiState.hasPasswordConfigured) {
                            pendingGuard = GuardRequest(
                                pleas = MeekPleas.passwordChange(),
                                confirmLabel = "Cambiar la contraseña",
                                onConfirmed = { showPasswordDialog = true }
                            )
                        } else {
                            showPasswordDialog = true
                        }
                    }
                    .padding(vertical = 13.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (uiState.hasPasswordConfigured) "Cambiar contraseña" else "Configurar contraseña",
                    style = MaterialTheme.typography.bodyLarge,
                    color = InkPrimary
                )
                if (uiState.hasPasswordConfigured) {
                    Text(
                        text = "Quitar",
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusErrorRed,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                pendingGuard = GuardRequest(
                                    pleas = MeekPleas.passwordRemove(),
                                    confirmLabel = "Borrar la contraseña",
                                    onConfirmed = viewModel::clearPassword
                                )
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            HairlineDivider()

            // Repetitions control
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Repeticiones requeridas",
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary
                        )
                        Text(
                            text = if (repeats == 1) "Ingresar 1 vez" else "Ingresar $repeats veces seguidas",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = { requestRepeatCount(repeats - 1) },
                            enabled = repeats > 1,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Menos",
                                tint = if (repeats > 1) InkPrimary else InkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "${repeats}x",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = MonoFont,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = InkPrimary
                        )
                        IconButton(
                            onClick = { requestRepeatCount(repeats + 1) },
                            enabled = repeats < 10,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Más",
                                tint = if (repeats < 10) InkPrimary else InkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    quickRepeatCounts.forEach { count ->
                        val selected = repeats == count
                        Text(
                            text = "${count}x",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFont,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) PaperWhite else InkSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) SecurityGreen else PaperWhite)
                                .clickable { requestRepeatCount(count) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            HairlineDivider()

            // Strict daily limit toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bloqueo estricto al límite diario",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = "Impide nuevas sesiones hasta el día siguiente",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted
                    )
                }
                Switch(
                    checked = uiState.config.strictDailyLimit,
                    onCheckedChange = { strict ->
                        if (strict) {
                            viewModel.setStrictDailyLimit(true)
                        } else {
                            pendingGuard = GuardRequest(
                                pleas = MeekPleas.strictOff(),
                                confirmLabel = "Apagar el bloqueo estricto",
                                onConfirmed = { viewModel.setStrictDailyLimit(false) }
                            )
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = PaperWhite,
                        checkedTrackColor = SecurityGreen,
                        uncheckedThumbColor = InkSecondary,
                        uncheckedTrackColor = PaperWhite,
                        uncheckedBorderColor = HairlineStrong
                    )
                )
            }
            }
        }

        // Mistral AI Coach section
        item {
            SettingsHeader(
                title = "Coach IA · Mistral",
                trailing = {
                    SlashTag(
                        text = if (uiState.aiConfig.mistralApiKey.isNotBlank()) "/CONECTADO" else "/SIN KEY",
                        color = if (uiState.aiConfig.mistralApiKey.isNotBlank()) StatusLiveGreen else InkMuted
                    )
                }
            )
            PixelCard {

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAiConfigDialog = true }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "API Key y modelo (${uiState.aiConfig.mascotName})",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = uiState.aiConfig.modelId,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                        color = InkMuted
                    )
                }
                Text(
                    text = if (uiState.aiConfig.mistralApiKey.isNotBlank()) "Editar" else "Configurar",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = BrandVermilion
                )
            }

            HairlineDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mostrar mascota en el bloqueo",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = "Aparece en la pantalla de bloqueo con tu resumen del día",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted
                    )
                }
                Switch(
                    checked = uiState.aiConfig.showMascotOnGate,
                    onCheckedChange = viewModel::setShowMascotOnGate,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = PaperWhite,
                        checkedTrackColor = SecurityGreen,
                        uncheckedThumbColor = InkSecondary,
                        uncheckedTrackColor = PaperWhite,
                        uncheckedBorderColor = HairlineStrong
                    )
                )
            }
            HairlineDivider()

            val voiceContext = androidx.compose.ui.platform.LocalContext.current
            var voiceEnabled by remember { mutableStateOf(MascotVoice.isEnabled(voiceContext)) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Voz de ${uiState.aiConfig.mascotName.ifBlank { "Meek" }}",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary
                    )
                    Text(
                        text = "Balbuceo al hablar (usa el volumen multimedia)",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted
                    )
                }
                Switch(
                    checked = voiceEnabled,
                    onCheckedChange = {
                        voiceEnabled = it
                        MascotVoice.setEnabled(voiceContext, it)
                        if (it) MascotVoice.babble(voiceContext, 'a')
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = PaperWhite,
                        checkedTrackColor = SecurityGreen,
                        uncheckedThumbColor = InkSecondary,
                        uncheckedTrackColor = PaperWhite,
                        uncheckedBorderColor = HairlineStrong
                    )
                )
            }
            }
        }

        // Android Permissions flat list
        item {
            SettingsHeader(title = "Permisos de Android", trailing = {
                SlashTag(
                    text = "/$permissionsGranted DE 4",
                    color = if (permissionsGranted == 4) StatusLiveGreen else BrandVermilion
                )
            })
            HairlineDivider()

            FlatPermissionRow(
                title = "Servicio de Accesibilidad",
                subtitle = "Detecta cuando abrís una app protegida",
                granted = uiState.permissionStatus.isAccessibilityEnabled,
                onClick = { PermissionHelper.openAccessibilitySettings(context) }
            )
            PixelCard {
            FlatPermissionRow(
                title = "Mostrar sobre otras apps",
                subtitle = "Despliega la compuerta de bloqueo al instante",
                granted = uiState.permissionStatus.hasOverlayPermission,
                onClick = { PermissionHelper.openOverlaySettings(context) }
            )
            HairlineDivider()
            FlatPermissionRow(
                title = "Acceso de uso",
                subtitle = "Mide el consumo diario por aplicación",
                granted = uiState.permissionStatus.hasUsageStatsPermission,
                onClick = { PermissionHelper.openUsageAccessSettings(context) }
            )
            HairlineDivider()
            FlatPermissionRow(
                title = "Notificaciones",
                subtitle = "Muestra el temporizador de sesión activa",
                granted = uiState.permissionStatus.hasNotificationPermission,
                onClick = onRequestNotificationPermission
            )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showPasswordDialog) {
        PasswordSetupDialog(
            hasExisting = uiState.hasPasswordConfigured,
            onDismiss = { showPasswordDialog = false },
            onSave = { newPassword ->
                viewModel.setPassword(newPassword)
                showPasswordDialog = false
            }
        )
    }

    pendingGuard?.let { request ->
        ProtectionGuardDialog(
            request = request,
            onDismiss = { pendingGuard = null }
        )
    }

    if (showAiConfigDialog) {
        AiCoachConfigDialog(
            initialApiKey = uiState.aiConfig.mistralApiKey,
            initialModelId = uiState.aiConfig.modelId,
            initialMascotName = uiState.aiConfig.mascotName,
            initialShowOnGate = uiState.aiConfig.showMascotOnGate,
            onDismiss = { showAiConfigDialog = false },
            onSave = { key, model, name, show ->
                viewModel.updateAiConfig(key, model, name, show)
                showAiConfigDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiCoachConfigDialog(
    initialApiKey: String,
    initialModelId: String,
    initialMascotName: String,
    initialShowOnGate: Boolean,
    onDismiss: () -> Unit,
    onSave: (apiKey: String, modelId: String, mascotName: String, showOnGate: Boolean) -> Unit
) {
    var apiKey by remember { mutableStateOf(initialApiKey) }
    var modelId by remember { mutableStateOf(initialModelId) }
    var mascotName by remember { mutableStateOf(initialMascotName) }
    var showKey by remember { mutableStateOf(false) }

    val modelPresets = com.celllock.app.ai.MistralModels.PRESETS

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperWhite,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Coach IA · Mistral", style = MaterialTheme.typography.titleLarge, color = InkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Mistral API Key") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Mostrar",
                                tint = InkMuted
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = modelId,
                    onValueChange = { modelId = it },
                    label = { Text("Model ID") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    modelPresets.forEach { preset ->
                        val selected = modelId == preset
                        Text(
                            text = preset,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                            color = if (selected) PaperWhite else InkSecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) InkPrimary else PaperSubtle)
                                .clickable { modelId = preset }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = mascotName,
                    onValueChange = { mascotName = it },
                    label = { Text("Nombre de la mascota") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(apiKey, modelId, mascotName, initialShowOnGate) },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PaperWhite)
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = InkSecondary) }
        }
    )
}

@Composable
private fun FlatPermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (granted) StatusLiveGreen else BrandVermilion)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = InkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (granted) {
            SlashTag(text = "/ACTIVO", color = StatusLiveGreen)
        } else {
            Text(
                text = "Activar",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = BrandVermilion
            )
        }
    }
}

@Composable
private fun FlatAchievementRow(achievement: Achievement) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (achievement.isUnlocked) 1f else 0.5f)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = achievement.title,
                style = MaterialTheme.typography.titleSmall,
                color = InkPrimary
            )
            Text(
                text = achievement.description,
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        if (achievement.isUnlocked) {
            SlashTag(text = "/LISTO", color = StatusLiveGreen)
        } else {
            QuietXpTag(xp = achievement.xpBonus)
        }
    }
}

@Composable
private fun PasswordSetupDialog(
    hasExisting: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val tooShort = password.isNotEmpty() && password.length < 4
    val mismatch = confirmPassword.isNotEmpty() && password != confirmPassword
    val canSave = password.length >= 4 && password == confirmPassword

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperWhite,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = if (hasExisting) "Cambiar contraseña" else "Configurar contraseña",
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Usá al menos 4 caracteres que te frenen el impulso automático.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Contraseña") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Mostrar",
                                tint = InkMuted
                            )
                        }
                    },
                    isError = tooShort,
                    modifier = Modifier.fillMaxWidth(),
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
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("Confirmar") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    isError = mismatch,
                    supportingText = {
                        when {
                            tooShort -> Text("Mínimo 4 caracteres.", color = StatusErrorRed)
                            mismatch -> Text("No coinciden.", color = StatusErrorRed)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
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
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(password) },
                enabled = canSave,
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

private val SecurityGreen = Color(0xFF1E3A2E)

/** Pixel-style section header ("▚ CONTRASEÑA DEL BLOQUEO" + tag). */
@Composable
private fun SettingsHeader(title: String, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "▚ " + title.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
            color = InkPrimary,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}

/** Meadow hero: how protected you are (permissions, password, strict limit) + Meek's advice. */
@Composable
private fun SecurityHero(
    onOpenMenu: () -> Unit,
    permissionsGranted: Int,
    passwordOn: Boolean,
    strict: Boolean,
    repeats: Int,
    mascotName: String
) {
    val score = permissionsGranted + (if (passwordOn) 1 else 0) + (if (strict) 1 else 0)
    val maxScore = 6
    val missing = 4 - permissionsGranted
    val line = when {
        permissionsGranted == 0 -> "Todavía no tengo ningún permiso. Activalos abajo y empiezo a cuidarte."
        missing > 0 -> "Me ${if (missing == 1) "falta 1 permiso" else "faltan $missing permisos"} para cuidarte al 100%. Tocá los que dicen Activar."
        !passwordOn -> "Todo conectado. Poné una contraseña así no me apagás en un momento de debilidad."
        !strict -> "Estás bien protegido. Si querés ir en serio, prendé el bloqueo estricto."
        else -> "Fortaleza total: permisos, contraseña y bloqueo estricto. Acá no pasa nadie."
    }
    val label = when {
        score >= maxScore -> "BLINDADO"
        score >= 4 -> "BIEN"
        else -> "A MEDIAS"
    }
    MeadowHero(
        title = "Seguridad",
        onOpenMenu = onOpenMenu,
        speech = MeadowSpeech(
            message = line,
            mood = if (score >= maxScore) MascotMood.PROUD else MascotMood.STRICT,
            name = mascotName
        ),
        sky = {
            Text(
                text = "NIVEL DE PROTECCIÓN",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = MeadowInk.copy(alpha = 0.85f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "$score/$maxScore",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        shadow = Shadow(color = Color(0x66FFFFFF), offset = Offset(0f, 3f), blurRadius = 0f)
                    ),
                    color = MeadowInk,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = MeadowInk,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xD9FFFFFF))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            PixelProgress(
                fraction = score / maxScore.toFloat(),
                color = SecurityGreen,
                trackColor = Color(0x80FFFFFF),
                segments = 30,
                height = 8.dp
            )
        },
        ground = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkyChip("Permisos", "$permissionsGranted/4", Modifier.weight(1f))
                SkyChip("Contraseña", if (passwordOn) "ON" else "OFF", Modifier.weight(1f))
                SkyChip("Repeticiones", "${repeats}x", Modifier.weight(1f))
            }
        }
    )
}
