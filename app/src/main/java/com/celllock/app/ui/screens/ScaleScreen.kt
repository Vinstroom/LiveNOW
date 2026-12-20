package com.celllock.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BluetoothSearching
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.celllock.app.domain.model.BodyProfile
import com.celllock.app.domain.model.WeightRecord
import com.celllock.app.ui.components.CelebrationSoundPlayer
import com.celllock.app.ui.components.ConfettiBurstOverlay
import com.celllock.app.ui.components.HairlineDivider
import com.celllock.app.ui.components.QuietEmptyState
import com.celllock.app.ui.components.QuietSectionLabel
import com.celllock.app.ui.components.SlashTag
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
import com.celllock.app.ui.theme.SkyTop
import com.celllock.app.ui.theme.StatusErrorRed
import com.celllock.app.ui.theme.StatusLiveGreen
import com.celllock.app.ui.viewmodel.ScaleViewModel
import java.util.Locale

private enum class TrendMetric(val label: String) {
    WEIGHT("Peso"),
    MUSCLE("Músculo"),
    FAT("Grasa %")
}

@Composable
fun ScaleScreen(
    viewModel: ScaleViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showManualDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var selectedMetric by remember { mutableStateOf(TrendMetric.WEIGHT) }
    var confettiKey by remember { mutableIntStateOf(0) }
    var lastSavedBanner by remember { mutableStateOf<String?>(null) }

    val btPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    val startScanWithFeedback = {
        lastSavedBanner = null
        viewModel.startBleScan { record, xpEarned ->
            confettiKey += 1
            CelebrationSoundPlayer.playAllTasksCompleteFanfare(context)
            lastSavedBanner = if (xpEarned > 0) {
                "Guardado: ${record.weightKg} kg · Tarea diaria completada (+$xpEarned XP)"
            } else {
                "Guardado: ${record.weightKg} kg · Músculo ${record.muscleMassKg} kg"
            }
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        viewModel.refreshBluetoothPermissions()
        if (results.values.all { it }) {
            startScanWithFeedback()
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.stopBleScan() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Live OKOK BLE Readout Header — flat, crisp, zero neon boxes
            item {
                val displayWeight = uiState.scanState.liveWeightKg ?: uiState.latestRecord?.weightKg
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (uiState.scanState.isScanning) {
                                "Escaneando balanza OKOK..."
                            } else if (uiState.profile.pairedScaleName.isNotBlank()) {
                                uiState.profile.pairedScaleName
                            } else {
                                "Balanza Bluetooth OKOK / Chipsea"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                        if (uiState.weighedInToday) {
                            SlashTag(text = "/PESADO HOY", color = StatusLiveGreen)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = displayWeight?.let { String.format(Locale.US, "%.1f", it) } ?: "—.—",
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = MonoFont,
                                fontSize = 44.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = InkPrimary
                        )
                        Text(
                            text = "kg",
                            style = MaterialTheme.typography.titleLarge,
                            color = InkMuted,
                            modifier = Modifier.padding(bottom = 7.dp)
                        )
                        if (uiState.scanState.liveImpedanceOhm > 0.0) {
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = "${uiState.scanState.liveImpedanceOhm.toInt()} Ω",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                                color = StatusLiveGreen,
                                modifier = Modifier.padding(bottom = 9.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = uiState.scanState.errorMessage
                            ?: lastSavedBanner
                            ?: uiState.scanState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = when {
                            uiState.scanState.errorMessage != null -> StatusErrorRed
                            lastSavedBanner != null -> StatusLiveGreen
                            else -> InkSecondary
                        }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Action row: Scan BLE + Manual + Profile
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                if (uiState.scanState.isScanning) {
                                    viewModel.stopBleScan()
                                } else if (uiState.hasBluetoothPermissions) {
                                    startScanWithFeedback()
                                } else {
                                    btPermissionLauncher.launch(btPermissions)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.scanState.isScanning) BrandVermilion else InkPrimary,
                                contentColor = PaperWhite
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.BluetoothSearching,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (uiState.scanState.isScanning) "Detener" else "Escanear OKOK",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        OutlinedButton(
                            onClick = { showManualDialog = true },
                            modifier = Modifier.height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp)
                        ) {
                            Text("Manual", color = InkPrimary, style = MaterialTheme.typography.labelLarge)
                        }

                        IconButton(
                            onClick = { showProfileDialog = true },
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(PaperSubtle)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PersonOutline,
                                contentDescription = "Perfil corporal",
                                tint = InkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Perfil: ${uiState.profile.heightCm.toInt()} cm · ${uiState.profile.age} años · " +
                            "${if (uiState.profile.isMale) "Hombre" else "Mujer"}" +
                            if (uiState.profile.isAthlete) " · Atleta" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkMuted
                    )
                }
            }

            // Latest Body Composition Breakdown
            uiState.latestRecord?.let { latest ->
                item {
                    QuietSectionLabel(title = "Composición corporal (${latest.dateKey})")
                    HairlineDivider()

                    CompositionPairRow(
                        leftLabel = "Masa muscular",
                        leftValue = "${latest.muscleMassKg} kg (${latest.musclePercent}%)",
                        leftColor = StatusLiveGreen,
                        rightLabel = "Grasa corporal",
                        rightValue = "${latest.bodyFatPercent}%",
                        rightColor = InkPrimary
                    )
                    HairlineDivider()
                    CompositionPairRow(
                        leftLabel = "Agua corporal",
                        leftValue = "${latest.waterPercent}%",
                        leftColor = SkyTop,
                        rightLabel = "Masa ósea",
                        rightValue = "${latest.boneMassKg} kg",
                        rightColor = InkPrimary
                    )
                    HairlineDivider()
                    CompositionPairRow(
                        leftLabel = "IMC",
                        leftValue = "${latest.bmi}",
                        leftColor = InkPrimary,
                        rightLabel = "Grasa visceral",
                        rightValue = "Niv. ${latest.visceralFat}",
                        rightColor = InkPrimary
                    )
                    HairlineDivider()
                    CompositionPairRow(
                        leftLabel = "Metabolismo basal",
                        leftValue = "${latest.bmrKcal} kcal",
                        leftColor = InkPrimary,
                        rightLabel = "Impedancia",
                        rightValue = if (latest.impedanceOhm > 0) "${latest.impedanceOhm.toInt()} Ω" else "Estimada",
                        rightColor = InkSecondary
                    )
                    HairlineDivider()
                }
            }

            // Trend Sparkline Chart
            if (uiState.records.size >= 2) {
                item {
                    QuietSectionLabel(
                        title = "Evolución",
                        trailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TrendMetric.entries.forEach { metric ->
                                    val selected = metric == selectedMetric
                                    Text(
                                        text = metric.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) PaperWhite else InkSecondary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (selected) InkPrimary else PaperSubtle)
                                            .clickable { selectedMetric = metric }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    )
                    HairlineDivider()
                    Spacer(modifier = Modifier.height(12.dp))

                    val ordered = uiState.records.take(20).reversed()
                    val values = ordered.map {
                        when (selectedMetric) {
                            TrendMetric.WEIGHT -> it.weightKg
                            TrendMetric.MUSCLE -> it.muscleMassKg
                            TrendMetric.FAT -> it.bodyFatPercent
                        }
                    }
                    val lineColor = when (selectedMetric) {
                        TrendMetric.WEIGHT -> InkPrimary
                        TrendMetric.MUSCLE -> StatusLiveGreen
                        TrendMetric.FAT -> BrandVermilion
                    }
                    val unit = when (selectedMetric) {
                        TrendMetric.WEIGHT -> "kg"
                        TrendMetric.MUSCLE -> "kg"
                        TrendMetric.FAT -> "%"
                    }

                    CleanTrendChart(
                        values = values,
                        lineColor = lineColor,
                        unit = unit
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            // History list
            item {
                QuietSectionLabel(title = "Historial (${uiState.records.size})")
                HairlineDivider()
            }

            if (uiState.records.isEmpty()) {
                item {
                    QuietEmptyState(
                        title = "Sin pesajes registrados",
                        subtitle = "Tocá \"Escanear OKOK\" y subite descalzo a tu balanza, o cargá tu primer pesaje manual.",
                        actionLabel = "Registrar pesaje manual",
                        onAction = { showManualDialog = true }
                    )
                }
            } else {
                items(
                    items = uiState.records,
                    key = { it.id }
                ) { rec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${rec.weightKg} kg",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = MonoFont,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = InkPrimary
                                )
                                Text(
                                    text = "Músculo ${rec.muscleMassKg} kg · Grasa ${rec.bodyFatPercent}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                            Text(
                                text = "${rec.dateKey} · ${rec.source}",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted
                            )
                        }
                        IconButton(
                            onClick = { viewModel.deleteRecord(rec.id) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Eliminar",
                                tint = InkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    HairlineDivider()
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }

        ConfettiBurstOverlay(burstKey = confettiKey)
    }

    if (showManualDialog) {
        ManualWeighInDialog(
            defaultWeight = uiState.latestRecord?.weightKg,
            onDismiss = { showManualDialog = false },
            onSave = { w, imp ->
                viewModel.saveManualWeighIn(w, imp) { record, xpEarned ->
                    confettiKey += 1
                    CelebrationSoundPlayer.playAllTasksCompleteFanfare(context)
                    lastSavedBanner = if (xpEarned > 0) {
                        "Registrado: ${record.weightKg} kg · Tarea completada (+$xpEarned XP)"
                    } else {
                        "Registrado: ${record.weightKg} kg · Músculo ${record.muscleMassKg} kg"
                    }
                }
                showManualDialog = false
            }
        )
    }

    if (showProfileDialog) {
        BodyProfileDialog(
            initial = uiState.profile,
            onDismiss = { showProfileDialog = false },
            onSave = { updated ->
                viewModel.updateProfile(updated)
                showProfileDialog = false
            }
        )
    }
}

@Composable
private fun CompositionPairRow(
    leftLabel: String,
    leftValue: String,
    leftColor: Color,
    rightLabel: String,
    rightValue: String,
    rightColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = leftLabel, style = MaterialTheme.typography.bodySmall, color = InkMuted)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = leftValue,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = MonoFont,
                    fontWeight = FontWeight.SemiBold
                ),
                color = leftColor
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = rightLabel, style = MaterialTheme.typography.bodySmall, color = InkMuted)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = rightValue,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = MonoFont,
                    fontWeight = FontWeight.SemiBold
                ),
                color = rightColor
            )
        }
    }
}

@Composable
fun CleanTrendChart(
    values: List<Double>,
    lineColor: Color,
    unit: String,
    modifier: Modifier = Modifier
) {
    if (values.size < 2) return
    val minVal = values.min()
    val maxVal = values.max()
    val span = (maxVal - minVal).coerceAtLeast(0.4)
    val delta = values.last() - values.first()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Min ${String.format(Locale.US, "%.1f", minVal)} · Max ${String.format(Locale.US, "%.1f", maxVal)} $unit",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = InkMuted
            )
            Text(
                text = String.format(Locale.US, "%+.1f %s", delta, unit),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFont,
                    fontWeight = FontWeight.SemiBold
                ),
                color = lineColor
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {
            val padX = 8.dp.toPx()
            val padY = 10.dp.toPx()
            val drawW = (size.width - padX * 2f).coerceAtLeast(1f)
            val drawH = (size.height - padY * 2f).coerceAtLeast(1f)

            // Subtle horizontal guide lines
            drawLine(
                color = Hairline,
                start = Offset(0f, padY),
                end = Offset(size.width, padY),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = Hairline,
                start = Offset(0f, size.height - padY),
                end = Offset(size.width, size.height - padY),
                strokeWidth = 1.dp.toPx()
            )

            val path = Path()
            val points = values.mapIndexed { idx, v ->
                val x = padX + (idx.toFloat() / (values.size - 1).toFloat()) * drawW
                val norm = ((v - minVal) / span).toFloat().coerceIn(0f, 1f)
                val y = padY + (1f - norm) * drawH
                Offset(x, y)
            }

            points.forEachIndexed { i, pt ->
                if (i == 0) path.moveTo(pt.x, pt.y) else path.lineTo(pt.x, pt.y)
            }

            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            points.forEachIndexed { idx, pt ->
                val isLast = idx == points.lastIndex
                drawCircle(
                    color = PaperWhite,
                    radius = if (isLast) 4.5.dp.toPx() else 3.dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = lineColor,
                    radius = if (isLast) 3.5.dp.toPx() else 2.2.dp.toPx(),
                    center = pt
                )
            }
        }
    }
}

@Composable
private fun ManualWeighInDialog(
    defaultWeight: Double?,
    onDismiss: () -> Unit,
    onSave: (weightKg: Double, impedanceOhm: Double) -> Unit
) {
    var weightText by remember { mutableStateOf(defaultWeight?.toString() ?: "") }
    var impedanceText by remember { mutableStateOf("") }
    val parsedWeight = weightText.replace(',', '.').toDoubleOrNull()
    val parsedImp = impedanceText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val isValid = parsedWeight != null && parsedWeight in 20.0..260.0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperWhite,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Registrar pesaje", style = MaterialTheme.typography.titleLarge, color = InkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it },
                    label = { Text("Peso (kg)") },
                    placeholder = { Text("Ej: 76.4") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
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
                    value = impedanceText,
                    onValueChange = { impedanceText = it },
                    label = { Text("Impedancia Ω (opcional)") },
                    placeholder = { Text("Dejá vacío para cálculo estándar") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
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
                onClick = { parsedWeight?.let { onSave(it, parsedImp) } },
                enabled = isValid,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PaperWhite)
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
private fun BodyProfileDialog(
    initial: BodyProfile,
    onDismiss: () -> Unit,
    onSave: (BodyProfile) -> Unit
) {
    var heightText by remember { mutableStateOf(initial.heightCm.toInt().toString()) }
    var ageText by remember { mutableStateOf(initial.age.toString()) }
    var birthText by remember {
        mutableStateOf(
            runCatching { java.time.LocalDate.parse(initial.birthDate) }.getOrNull()
                ?.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) ?: ""
        )
    }
    var targetText by remember { mutableStateOf(initial.targetWeightKg?.toString() ?: "") }
    var isMale by remember { mutableStateOf(initial.isMale) }
    var isAthlete by remember { mutableStateOf(initial.isAthlete) }

    val heightVal = heightText.toFloatOrNull()
    val birthDate = runCatching {
        java.time.LocalDate.parse(birthText.trim(), java.time.format.DateTimeFormatter.ofPattern("d/M/yyyy"))
    }.getOrNull()
    val birthAge = birthDate?.let { com.celllock.app.domain.model.NutritionRules.ageFrom(it.toString()) }
    val ageVal = birthAge ?: ageText.toIntOrNull()
    val canSave = heightVal != null && heightVal in 100f..230f && ageVal != null && ageVal in 12..99

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperWhite,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Perfil corporal (BIA)", style = MaterialTheme.typography.titleLarge, color = InkPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = heightText,
                    onValueChange = { heightText = it },
                    label = { Text("Altura (cm)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = birthText,
                    onValueChange = { birthText = it },
                    label = { Text("Fecha de nacimiento (dd/mm/aaaa)") },
                    supportingText = { if (birthAge != null) Text("$birthAge años") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (birthAge == null) OutlinedTextField(
                    value = ageText,
                    onValueChange = { ageText = it },
                    label = { Text("Edad") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text("Peso objetivo en kg (opcional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Hombre",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isMale) PaperWhite else InkSecondary,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isMale) InkPrimary else PaperSubtle)
                            .clickable { isMale = true }
                            .padding(vertical = 10.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Text(
                        text = "Mujer",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (!isMale) PaperWhite else InkSecondary,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (!isMale) InkPrimary else PaperSubtle)
                            .clickable { isMale = false }
                            .padding(vertical = 10.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Modo atleta (entrenás +4 veces/sem)",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = isAthlete,
                        onCheckedChange = { isAthlete = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PaperWhite,
                            checkedTrackColor = InkPrimary,
                            uncheckedThumbColor = InkSecondary,
                            uncheckedTrackColor = PaperHover
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (canSave) {
                        onSave(
                            initial.copy(
                                heightCm = heightVal!!,
                                age = ageVal!!,
                                birthDate = birthDate?.toString() ?: "",
                                isMale = isMale,
                                isAthlete = isAthlete,
                                targetWeightKg = targetText.replace(',', '.').toFloatOrNull()
                            )
                        )
                    }
                },
                enabled = canSave,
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
