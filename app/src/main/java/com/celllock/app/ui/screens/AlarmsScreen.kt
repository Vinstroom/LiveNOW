package com.celllock.app.ui.screens

import com.celllock.app.ui.components.MeadowHero
import com.celllock.app.ui.components.MeadowTopAction
import com.celllock.app.ui.components.MeadowSpeech
import com.celllock.app.alarms.AlarmSound
import com.celllock.app.alarms.AlarmSounds
import com.celllock.app.alarms.sound

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.celllock.app.domain.model.AlarmResponse
import com.celllock.app.domain.model.DailyTask
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.domain.model.TaskAlarm
import com.celllock.app.domain.model.formatQuantity
import com.celllock.app.ui.components.PixelProgress
import com.celllock.app.ui.components.PixelSectionTitle
import com.celllock.app.ui.components.PixelSkyCard
import com.celllock.app.ui.components.SkyActionBlock
import com.celllock.app.ui.components.SkyChip
import com.celllock.app.ui.components.SkyHeadline
import com.celllock.app.ui.components.SkyPill
import com.celllock.app.ui.components.MascotSpeechBubble
import com.celllock.app.ui.components.QuietEmptyState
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
import com.celllock.app.ui.theme.StatusErrorRed
import com.celllock.app.ui.theme.StatusLiveGreen
import com.celllock.app.ui.theme.StatusWarnAmber
import com.celllock.app.ui.theme.StatusWarnBg
import com.celllock.app.ui.viewmodel.AlarmsViewModel
import com.celllock.app.ui.viewmodel.ReminderPlan
import java.time.LocalTime
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

private val DayShortNames = listOf("L", "M", "X", "J", "V", "S", "D")
private val DayMediumNames = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")

fun alarmDaysLabel(mask: Int): String = when (mask and TaskAlarm.EVERY_DAY_MASK) {
    TaskAlarm.EVERY_DAY_MASK -> "Todos los días"
    TaskAlarm.WEEKDAYS_MASK -> "Lunes a viernes"
    TaskAlarm.WEEKEND_MASK -> "Fines de semana"
    0 -> "Sin días"
    else -> DayMediumNames.filterIndexed { index, _ -> mask and (1 shl index) != 0 }.joinToString(" ")
}

/** Small status tag for today's answer, or null if the alarm hasn't rung today. */
fun alarmResponseTag(response: AlarmResponse?): Pair<String, Color>? = when (response) {
    AlarmResponse.YES -> "/SÍ ✓" to StatusLiveGreen
    AlarmResponse.NO -> "/NO" to StatusErrorRed
    AlarmResponse.SNOOZED -> "/POSPUESTA" to StatusWarnAmber
    AlarmResponse.PENDING -> "/SIN RESPONDER" to StatusWarnAmber
    null -> null
}

private fun timeLabel(hour: Int, minute: Int) = String.format(Locale.US, "%02d:%02d", hour, minute)

/** Initial values for the plan editor. */
private data class PlanDraft(
    val taskId: Long?,
    val newTaskTitle: String = "",
    val quantified: Boolean = false,
    val target: Int = 0,
    val perReminder: Int = 0,
    val unit: String = "",
    val times: List<Pair<Int, Int>> = emptyList(),
    val daysMask: Int = TaskAlarm.EVERY_DAY_MASK,
    val prompt: String = "",
    val snooze: Int = 10,
    val sound: AlarmSound = AlarmSounds.DEFAULT
)

private data class PlanTemplate(
    val label: String,
    val title: String,
    val target: Int,
    val perReminder: Int,
    val unit: String,
    val times: List<Pair<Int, Int>>,
    val prompt: String
)

private val PlanTemplates = listOf(
    PlanTemplate(
        label = "💧 Agua 2.5 L",
        title = "Tomar agua",
        target = 2500,
        perReminder = 500,
        unit = "ml",
        times = listOf(9 to 0, 12 to 0, 15 to 0, 18 to 0, 21 to 0),
        prompt = "¿Tomaste tus 500 ml de agua?"
    ),
    PlanTemplate(
        label = "💊 Pastilla",
        title = "Tomar la pastilla",
        target = 0,
        perReminder = 0,
        unit = "",
        times = listOf(9 to 0),
        prompt = "¿Te tomaste la pastilla?"
    ),
    PlanTemplate(
        label = "🧘 Pausas activas",
        title = "Pausa activa / estirar",
        target = 4,
        perReminder = 1,
        unit = "pausas",
        times = listOf(10 to 0, 12 to 30, 15 to 0, 17 to 30),
        prompt = "¿Te levantaste a estirar un poco?"
    ),
    PlanTemplate(
        label = "📖 Leer",
        title = "Leer",
        target = 30,
        perReminder = 15,
        unit = "min",
        times = listOf(13 to 30, 22 to 0),
        prompt = "¿Leíste tus 15 minutos?"
    )
)

@Composable
fun AlarmsScreen(
    viewModel: AlarmsViewModel,
    addTrigger: Int = 0,
    onOpenMenu: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var planDraft by remember { mutableStateOf<PlanDraft?>(null) }
    var editingAlarm by remember { mutableStateOf<TaskAlarm?>(null) }
    var addingForTask by remember { mutableStateOf<DailyTask?>(null) }

    LaunchedEffect(addTrigger) {
        if (addTrigger > 0) planDraft = PlanDraft(taskId = null)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermissions()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val tasksById = uiState.tasks.associateBy { it.id }
    val groups = uiState.alarms
        .groupBy { it.taskId }
        .mapNotNull { (taskId, alarms) -> tasksById[taskId]?.let { it to alarms } }
        .sortedBy { it.first.orderIndex }

    fun openPlanFor(task: DailyTask, alarms: List<TaskAlarm>) {
        val first = alarms.firstOrNull()
        planDraft = PlanDraft(
            taskId = task.id,
            quantified = task.isQuantified,
            target = task.targetAmount,
            perReminder = task.effectiveStep,
            unit = task.unit,
            times = alarms.map { it.hour to it.minute },
            daysMask = first?.daysMask ?: TaskAlarm.EVERY_DAY_MASK,
            prompt = first?.promptText.orEmpty(),
            snooze = first?.snoozeMinutes ?: 10,
            sound = first?.sound ?: AlarmSounds.DEFAULT
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            val active = uiState.alarms.filter { it.isEnabled }
            val now = LocalTime.now()
            val next = active
                .filter { it.todayResponse == null && LocalTime.of(it.hour, it.minute).isAfter(now) }
                .minByOrNull { it.hour * 60 + it.minute }
            val yesToday = uiState.alarms.count { it.todayResponse == AlarmResponse.YES }
            val answered = uiState.alarms.count { it.todayResponse != null }
            val pending = active.count { it.todayResponse == null && LocalTime.of(it.hour, it.minute).isAfter(now) }
            MeadowHero(
                title = "Alarmas",
                onOpenMenu = onOpenMenu,
                sidePadding = 18.dp,
                action = { MeadowTopAction("+ Nueva") { planDraft = PlanDraft(taskId = null) } },
                speech = MeadowSpeech(
                    message = alarmsMascotLine(uiState.alarms, groups.map { it.first }),
                    mood = MascotMood.HAPPY
                ),
                sky = {
                Text(
                    text = if (next != null) "PRÓXIMO RECORDATORIO" else "RECORDATORIOS · HOY",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = PaperWhite.copy(alpha = 0.9f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                SkyHeadline(text = next?.timeLabel ?: if (active.isEmpty()) "--:--" else "listo", fontSize = 44)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (next != null) {
                        SkyPill(
                            text = next.taskTitle.ifBlank { "Tarea" } + if (next.amount > 0) " · +${next.amountLabel}" else "",
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    } else {
                        SkyPill(text = if (active.isEmpty()) "sin alarmas activas" else "no quedan por hoy")
                    }
                }
                },
                ground = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkyChip("Activas", "${active.size}", Modifier.weight(1f))
                    SkyChip("Sí hoy", "$yesToday/${answered.coerceAtLeast(yesToday)}", Modifier.weight(1f), valueColor = StatusLiveGreen)
                    SkyChip("Pendientes", "$pending", Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
                SkyActionBlock(
                    title = "Nuevo plan",
                    subtitle = "meta + horarios + pregunta",
                    glyph = "+",
                    onClick = { planDraft = PlanDraft(taskId = null) }
                )
                            }
            )
        }


        if (!uiState.notificationsEnabled) {
            item {
                WarningRow(
                    text = "Las notificaciones están desactivadas: las alarmas no van a sonar.",
                    action = "Activar →",
                    onClick = {
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(intent) }
                    }
                )
            }
        }

        if (!uiState.canScheduleExactAlarms && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            item {
                WarningRow(
                    text = "Permití \"Alarmas y recordatorios\" para que suenen a la hora exacta.",
                    action = "Permitir →",
                    onClick = {
                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                            data = android.net.Uri.parse("package:${context.packageName}")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(intent) }
                    }
                )
            }
        }

        if (!uiState.canShowFullScreen) {
            item {
                WarningRow(
                    text = "Activá \"Mostrar sobre otras apps\" para que la alarma ocupe toda la pantalla.",
                    action = "Activar →",
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            android.net.Uri.parse("package:${context.packageName}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                    }
                )
            }
        }


        if (groups.isEmpty()) {
            item {
                QuietEmptyState(
                    title = "Sin recordatorios todavía",
                    subtitle = "Ejemplo: 2.5 L de agua por día = 5 recordatorios de 500 ml entre las 9 y las 21. Cada \"Sí\" suma a la meta.",
                    actionLabel = "💧 Crear plan de agua 2.5 L",
                    onAction = viewModel::createWaterExample
                )
            }
        } else {
            item(key = "plans_header") {
                PixelSectionTitle("Planes", trailing = "${groups.size} · ${uiState.alarms.size} horarios")
            }
            items(items = groups, key = { it.first.id }) { (task, alarms) ->
                TaskAlarmGroupCard(
                    task = task,
                    alarms = alarms,
                    onEditPlan = { openPlanFor(task, alarms) },
                    onAddTime = { addingForTask = task },
                    onToggle = viewModel::toggleEnabled,
                    onEdit = { editingAlarm = it },
                    onTest = viewModel::testAlarm,
                    onDelete = viewModel::deleteAlarm
                )
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    planDraft?.let { draft ->
        ReminderPlanEditor(
            initial = draft,
            tasks = uiState.tasks,
            existingAlarmCount = { taskId -> uiState.alarms.count { it.taskId == taskId } },
            onDismiss = { planDraft = null },
            onSave = { plan ->
                viewModel.savePlan(plan)
                planDraft = null
            }
        )
    }

    val singleTask = editingAlarm?.let { tasksById[it.taskId] } ?: addingForTask
    if (singleTask != null && (editingAlarm != null || addingForTask != null)) {
        SingleAlarmDialog(
            task = singleTask,
            initialAlarm = editingAlarm,
            siblingAlarm = uiState.alarms.firstOrNull { it.taskId == singleTask.id },
            onDismiss = {
                editingAlarm = null
                addingForTask = null
            },
            onSave = { hour, minute, daysMask, prompt, snooze, amount, sound ->
                viewModel.saveAlarm(
                    alarmId = editingAlarm?.id ?: 0L,
                    taskId = singleTask.id,
                    hour = hour,
                    minute = minute,
                    daysMask = daysMask,
                    promptText = prompt,
                    snoozeMinutes = snooze,
                    amount = amount,
                    sound = sound
                )
                editingAlarm = null
                addingForTask = null
            }
        )
    }
}

private fun alarmsMascotLine(alarms: List<TaskAlarm>, tasks: List<DailyTask>): String {
    val active = alarms.filter { it.isEnabled }
    if (active.isEmpty()) {
        return "¡Armemos tus recordatorios! Elegí una tarea, ponele una meta (como 2.5 L de agua) y yo te pregunto a cada hora."
    }
    val now = LocalTime.now()
    val next = active
        .filter { it.todayResponse == null && LocalTime.of(it.hour, it.minute).isAfter(now) }
        .minByOrNull { it.hour * 60 + it.minute }
    val goals = tasks.filter { it.isQuantified }
        .joinToString(" · ") { "${it.title}: ${it.progressLabel}" }
    val nextLine = next?.let { "La próxima es a las ${it.timeLabel}: ${it.taskTitle}${if (it.amount > 0) " (${it.amountLabel})" else ""}." }
        ?: "No quedan más alarmas por hoy."
    return listOf(nextLine, goals.takeIf { it.isNotBlank() }?.let { "Hoy vas: $it." })
        .filterNotNull()
        .joinToString(" ")
}

@Composable
private fun WarningRow(text: String, action: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StatusWarnBg)
            .clickable(onClick = onClick)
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
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = StatusWarnAmber,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = action,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = InkPrimary
        )
    }
}

// ---------------------------------------------------------------------------
// Task group card
// ---------------------------------------------------------------------------

@Composable
private fun TaskAlarmGroupCard(
    task: DailyTask,
    alarms: List<TaskAlarm>,
    onEditPlan: () -> Unit,
    onAddTime: () -> Unit,
    onToggle: (TaskAlarm) -> Unit,
    onEdit: (TaskAlarm) -> Unit,
    onTest: (TaskAlarm) -> Unit,
    onDelete: (TaskAlarm) -> Unit
) {
    val yesCount = alarms.count { it.todayResponse == AlarmResponse.YES }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(PaperSubtle)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PaperWhite),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (task.isCompletedToday) "✓" else "⏰",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = StatusLiveGreen
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (task.isQuantified) "$yesCount/${alarms.size} tomas · meta diaria"
                    else if (task.isCompletedToday) "hecha hoy ✓" else "\"Sí\" marca la tarea como hecha",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                    color = if (task.isCompletedToday) StatusLiveGreen else InkMuted,
                    maxLines = 1
                )
            }
            Text(
                text = "Editar ›",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = BrandVermilion,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onEditPlan)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }

        if (task.isQuantified) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = task.progressLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = if (task.isCompletedToday) StatusLiveGreen else InkPrimary
                )
                Spacer(modifier = Modifier.width(10.dp))
                PixelProgress(
                    fraction = task.progressFraction,
                    color = if (task.isCompletedToday) StatusLiveGreen else InkPrimary,
                    trackColor = Hairline,
                    segments = 20,
                    height = 6.dp,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(PaperWhite)
        ) {
            alarms.forEachIndexed { index, alarm ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .height(1.dp)
                            .background(Hairline)
                    )
                }
                AlarmTimeRow(
                    alarm = alarm,
                    onToggle = { onToggle(alarm) },
                    onEdit = { onEdit(alarm) },
                    onTest = { onTest(alarm) },
                    onDelete = { onDelete(alarm) }
                )
            }
        }

        Text(
            text = "+ Agregar horario",
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
            color = InkPrimary,
            modifier = Modifier
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onAddTime)
                .padding(horizontal = 4.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun AlarmTimeRow(
    alarm: TaskAlarm,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(start = 12.dp, end = 2.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .alpha(if (alarm.isEnabled) 1f else 0.45f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = alarm.timeLabel,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    ),
                    color = InkPrimary
                )
                if (alarm.amount > 0) {
                    Text(
                        text = "+${alarm.amountLabel}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.SemiBold),
                        color = InkPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(PaperSubtle)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                alarmResponseTag(alarm.todayResponse)?.let { (label, color) ->
                    SlashTag(text = label, color = color)
                }
            }
            Text(
                text = "${alarmDaysLabel(alarm.daysMask)} · ${alarm.question}" +
                    (if (!alarm.sound.isDefault) "\n♪ ${alarm.sound.displayTitle}" else ""),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = InkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Switch(
            checked = alarm.isEnabled,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = PaperWhite,
                checkedTrackColor = InkPrimary,
                uncheckedThumbColor = InkSecondary,
                uncheckedTrackColor = PaperHover,
                uncheckedBorderColor = HairlineStrong
            )
        )

        Box {
            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(36.dp)) {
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
                    text = { Text("Probar ahora 🔔", color = InkPrimary) },
                    onClick = {
                        menuExpanded = false
                        onTest()
                    }
                )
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

// ---------------------------------------------------------------------------
// Shared form bits
// ---------------------------------------------------------------------------

@Composable
private fun fieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = InkPrimary,
    unfocusedBorderColor = HairlineStrong,
    focusedLabelColor = InkPrimary,
    unfocusedLabelColor = InkSecondary,
    focusedTextColor = InkPrimary,
    unfocusedTextColor = InkPrimary,
    cursorColor = InkPrimary
)

@Composable
private fun SectionTitle(text: String, hint: String? = null) {
    Column {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = InkPrimary
        )
        if (hint != null) {
            Text(text = hint, style = MaterialTheme.typography.bodySmall, color = InkMuted)
        }
    }
}

@Composable
private fun DaysSelector(daysMask: Int, onChange: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            DayShortNames.forEachIndexed { index, label ->
                val bit = 1 shl index
                val selected = daysMask and bit != 0
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (selected) InkPrimary else PaperSubtle)
                        .clickable { onChange(daysMask xor bit) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) PaperWhite else InkSecondary
                    )
                }
            }
        }
        Text(
            text = alarmDaysLabel(daysMask),
            style = MaterialTheme.typography.bodySmall,
            color = if (daysMask == 0) StatusErrorRed else InkMuted
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceChips(
    options: List<Int>,
    selected: Int,
    label: (Int) -> String,
    onSelect: (Int) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { option ->
            val isSelected = selected == option
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(option) },
                label = { Text(label(option), fontWeight = FontWeight.Medium) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = InkPrimary,
                    selectedLabelColor = PaperWhite,
                    containerColor = PaperSubtle,
                    labelColor = InkSecondary
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = Hairline,
                    selectedBorderColor = InkPrimary
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onPick: (Int, Int) -> Unit
) {
    val state = rememberTimePickerState(initialHour, initialMinute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperWhite,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Elegí la hora", color = InkPrimary) },
        text = {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimeInput(state = state, colors = timeColors())
            }
        },
        confirmButton = {
            Button(
                onClick = { onPick(state.hour, state.minute) },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PaperWhite)
            ) { Text("Agregar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = InkSecondary) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun timeColors() = TimePickerDefaults.colors(
    timeSelectorSelectedContainerColor = PaperSubtle,
    timeSelectorSelectedContentColor = InkPrimary,
    timeSelectorUnselectedContainerColor = PaperSubtle,
    timeSelectorUnselectedContentColor = InkPrimary
)

/** "− 09:00 +" in 30-minute steps. */
@Composable
private fun HalfHourStepper(label: String, minutes: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = InkSecondary)
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(PaperSubtle),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { onChange((minutes - 30).coerceAtLeast(0)) }) {
                Text("−", color = InkPrimary, fontSize = 20.sp)
            }
            Text(
                text = timeLabel(minutes / 60, minutes % 60),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.SemiBold),
                color = InkPrimary
            )
            TextButton(onClick = { onChange((minutes + 30).coerceAtMost(23 * 60 + 30)) }) {
                Text("+", color = InkPrimary, fontSize = 20.sp)
            }
        }
    }
}

/** Evenly spread [count] times between [fromMin] and [toMin] (inclusive), rounded to 5 min. */
private fun spreadTimes(fromMin: Int, toMin: Int, count: Int): List<Pair<Int, Int>> {
    if (count <= 0) return emptyList()
    if (count == 1 || toMin <= fromMin) return listOf(fromMin / 60 to fromMin % 60)
    val step = (toMin - fromMin).toFloat() / (count - 1)
    return (0 until count).map { i ->
        val raw = fromMin + step * i
        val rounded = ((raw / 5f).roundToInt() * 5).coerceIn(0, 23 * 60 + 55)
        rounded / 60 to rounded % 60
    }.distinct()
}

// ---------------------------------------------------------------------------
// Full-screen plan editor
// ---------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReminderPlanEditor(
    initial: PlanDraft,
    tasks: List<DailyTask>,
    existingAlarmCount: (Long) -> Int,
    onDismiss: () -> Unit,
    onSave: (ReminderPlan) -> Unit
) {
    var taskId by remember { mutableStateOf(initial.taskId) }
    var newTaskTitle by remember { mutableStateOf(initial.newTaskTitle) }
    var quantified by remember { mutableStateOf(initial.quantified) }
    var targetText by remember { mutableStateOf(initial.target.takeIf { it > 0 }?.toString().orEmpty()) }
    var perText by remember { mutableStateOf(initial.perReminder.takeIf { it > 0 }?.toString().orEmpty()) }
    var unit by remember { mutableStateOf(initial.unit) }
    val times = remember { mutableStateListOf<Pair<Int, Int>>().apply { addAll(initial.times) } }
    var daysMask by remember { mutableIntStateOf(initial.daysMask) }
    var prompt by remember { mutableStateOf(initial.prompt) }
    var snooze by remember { mutableIntStateOf(initial.snooze) }
    var sound by remember { mutableStateOf(initial.sound) }
    var fromMin by remember { mutableIntStateOf(9 * 60) }
    var toMin by remember { mutableIntStateOf(21 * 60) }
    var everyHours by remember { mutableIntStateOf(3) }
    var replaceExisting by remember { mutableStateOf(true) }
    var taskMenuExpanded by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val selectedTask = tasks.find { it.id == taskId }
    val target = targetText.toIntOrNull() ?: 0
    val perReminder = perText.toIntOrNull() ?: 0
    val existingCount = taskId?.let(existingAlarmCount) ?: 0
    val sortedTimes = times.sortedBy { it.first * 60 + it.second }
    val neededReminders = if (quantified && target > 0 && perReminder > 0) {
        ceil(target.toFloat() / perReminder).toInt()
    } else 0
    val plannedTotal = perReminder * times.size

    val canSave = times.isNotEmpty() && daysMask != 0 &&
        (selectedTask != null || newTaskTitle.isNotBlank()) &&
        (!quantified || (target > 0 && perReminder > 0))

    fun applyTemplate(t: PlanTemplate) {
        val match = tasks.firstOrNull { it.title.equals(t.title, ignoreCase = true) }
        taskId = match?.id
        newTaskTitle = if (match == null) t.title else ""
        quantified = t.target > 0
        targetText = t.target.takeIf { it > 0 }?.toString().orEmpty()
        perText = t.perReminder.takeIf { it > 0 }?.toString().orEmpty()
        unit = t.unit
        times.clear()
        times.addAll(t.times)
        prompt = t.prompt
    }

    fun autoFill() {
        val generated = if (neededReminders > 0) {
            spreadTimes(fromMin, toMin, neededReminders)
        } else {
            val step = everyHours * 60
            generateSequence(fromMin) { it + step }.takeWhile { it <= toMin }
                .map { it / 60 to it % 60 }.toList()
        }
        times.clear()
        times.addAll(generated)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = PaperWhite
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                // Top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = InkPrimary)
                    }
                    Text(
                        text = if (initial.taskId == null) "Nuevo plan" else "Editar plan",
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onSave(
                                ReminderPlan(
                                    taskId = taskId,
                                    newTaskTitle = if (selectedTask == null) newTaskTitle else "",
                                    targetAmount = if (quantified) target else 0,
                                    amountPerReminder = if (quantified) perReminder else 0,
                                    unit = if (quantified) unit else "",
                                    times = sortedTimes,
                                    daysMask = daysMask,
                                    promptText = prompt,
                                    snoozeMinutes = snooze,
                                    replaceExisting = replaceExisting,
                                    sound = sound
                                )
                            )
                        },
                        enabled = canSave,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PaperWhite)
                    ) {
                        Text("Guardar")
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Hairline)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Templates
                    if (initial.taskId == null) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionTitle("Plantillas rápidas")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PlanTemplates.forEach { t ->
                                    Text(
                                        text = t.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = InkPrimary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(PaperSubtle)
                                            .clickable { applyTemplate(t) }
                                            .padding(horizontal = 14.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }

                    // 1. Task
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle("1 · Tarea", "Lo que se marca cuando respondés \"Sí\".")
                        Box {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(PaperSubtle)
                                    .clickable(enabled = initial.taskId == null) { taskMenuExpanded = true }
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedTask?.title ?: "+ Nueva tarea",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = InkPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (initial.taskId == null) {
                                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = InkSecondary)
                                }
                            }
                            DropdownMenu(
                                expanded = taskMenuExpanded,
                                onDismissRequest = { taskMenuExpanded = false },
                                containerColor = PaperWhite
                            ) {
                                DropdownMenuItem(
                                    text = { Text("+ Nueva tarea", color = BrandVermilion) },
                                    onClick = {
                                        taskId = null
                                        taskMenuExpanded = false
                                    }
                                )
                                tasks.forEach { task ->
                                    DropdownMenuItem(
                                        text = { Text(task.title, color = InkPrimary) },
                                        onClick = {
                                            taskId = task.id
                                            if (task.isQuantified) {
                                                quantified = true
                                                targetText = task.targetAmount.toString()
                                                perText = task.effectiveStep.toString()
                                                unit = task.unit
                                            }
                                            taskMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        if (selectedTask == null) {
                            OutlinedTextField(
                                value = newTaskTitle,
                                onValueChange = { newTaskTitle = it },
                                label = { Text("Nombre de la tarea") },
                                placeholder = { Text("Ej: Tomar agua") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors()
                            )
                        }
                    }

                    // 2. Goal
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.weight(1f)) {
                                SectionTitle("2 · Meta diaria", "Ej: 2500 ml de agua, de a 500 ml por vez.")
                            }
                            Switch(
                                checked = quantified,
                                onCheckedChange = { quantified = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = PaperWhite,
                                    checkedTrackColor = InkPrimary,
                                    uncheckedThumbColor = InkSecondary,
                                    uncheckedTrackColor = PaperHover,
                                    uncheckedBorderColor = HairlineStrong
                                )
                            )
                        }
                        if (quantified) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = targetText,
                                    onValueChange = { v -> targetText = v.filter { it.isDigit() }.take(6) },
                                    label = { Text("Meta por día") },
                                    placeholder = { Text("2500") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors()
                                )
                                OutlinedTextField(
                                    value = perText,
                                    onValueChange = { v -> perText = v.filter { it.isDigit() }.take(6) },
                                    label = { Text("Por aviso") },
                                    placeholder = { Text("500") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors()
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = unit,
                                    onValueChange = { unit = it.take(12) },
                                    label = { Text("Unidad") },
                                    placeholder = { Text("ml") },
                                    singleLine = true,
                                    modifier = Modifier.width(110.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors()
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("ml", "vasos", "min", "páginas").forEach { u ->
                                        Text(
                                            text = u,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (unit == u) PaperWhite else InkSecondary,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(if (unit == u) InkPrimary else PaperSubtle)
                                                .clickable { unit = u }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. Times
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionTitle(
                            "3 · Horarios",
                            if (neededReminders > 0) {
                                "Para ${formatQuantity(target, unit)} de a ${formatQuantity(perReminder, unit)} necesitás $neededReminders avisos."
                            } else {
                                "Repartilos solos o agregalos uno por uno."
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            HalfHourStepper("Desde", fromMin, { fromMin = it })
                            HalfHourStepper("Hasta", toMin, { toMin = it })
                        }
                        if (neededReminders == 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Cada", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                                Spacer(modifier = Modifier.width(8.dp))
                                ChoiceChips(listOf(1, 2, 3, 4), everyHours, { "${it} h" }) { everyHours = it }
                            }
                        }
                        Button(
                            onClick = ::autoFill,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PaperSubtle, contentColor = InkPrimary)
                        ) {
                            Text(
                                if (neededReminders > 0) "Repartir $neededReminders avisos automáticamente"
                                else "Repartir cada $everyHours h"
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            sortedTimes.forEach { time ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(InkPrimary)
                                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = timeLabel(time.first, time.second) +
                                            if (quantified && perReminder > 0) " · ${formatQuantity(perReminder, unit)}" else "",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont),
                                        color = PaperWhite
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .clickable { times.remove(time) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Quitar",
                                            tint = PaperWhite,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "+ Hora",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = InkPrimary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .border(1.dp, HairlineStrong, RoundedCornerShape(50))
                                    .clickable { showTimePicker = true }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }

                        // Summary vs goal
                        if (quantified && target > 0 && perReminder > 0 && times.isNotEmpty()) {
                            val ok = plannedTotal >= target
                            Text(
                                text = if (ok) {
                                    "${times.size} × ${formatQuantity(perReminder, unit)} = ${formatQuantity(plannedTotal, unit)} ✓ cumple la meta"
                                } else {
                                    "${times.size} × ${formatQuantity(perReminder, unit)} = ${formatQuantity(plannedTotal, unit)} · faltan ${formatQuantity(target - plannedTotal, unit)}"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (ok) StatusLiveGreen else StatusWarnAmber,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (ok) Color(0xFFECFDF3) else StatusWarnBg)
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }

                    // 4. Days
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle("4 · Días")
                        DaysSelector(daysMask) { daysMask = it }
                    }

                    // 5. Question & snooze
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle("5 · Qué te pregunto", "Lo que dice la mascota cuando suena.")
                        OutlinedTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            placeholder = {
                                Text(
                                    if (quantified && perReminder > 0) "¿Tomaste tus ${formatQuantity(perReminder, unit)}?"
                                    else "¿Ya lo hiciste?"
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors()
                        )
                        Text("Posponer", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                        ChoiceChips(listOf(5, 10, 15, 30), snooze, { "$it min" }) { snooze = it }
                    }

                    // 6. Sound
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionTitle("6 · Sonido", "Wind, Fighting Spirit, tonos del sistema, tus canciones o Spotify.")
                        AlarmSoundRow(sound = sound, onChange = { sound = it })
                    }

                    if (existingCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { replaceExisting = !replaceExisting }
                                .padding(vertical = 4.dp)
                        ) {
                            Checkbox(
                                checked = replaceExisting,
                                onCheckedChange = { replaceExisting = it },
                                colors = CheckboxDefaults.colors(checkedColor = InkPrimary)
                            )
                            Text(
                                text = "Reemplazar los $existingCount recordatorios actuales de esta tarea",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkPrimary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }

    if (showTimePicker) {
        val last = sortedTimes.lastOrNull()
        TimePickDialog(
            initialHour = last?.let { (it.first + 2).coerceAtMost(23) } ?: 13,
            initialMinute = last?.second ?: 0,
            onDismiss = { showTimePicker = false },
            onPick = { h, m ->
                if ((h to m) !in times) times.add(h to m)
                showTimePicker = false
            }
        )
    }
}

// ---------------------------------------------------------------------------
// Single reminder (edit one time / add one time to a task)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SingleAlarmDialog(
    task: DailyTask,
    initialAlarm: TaskAlarm?,
    siblingAlarm: TaskAlarm?,
    onDismiss: () -> Unit,
    onSave: (hour: Int, minute: Int, daysMask: Int, prompt: String, snooze: Int, amount: Int, sound: AlarmSound) -> Unit
) {
    val template = initialAlarm ?: siblingAlarm
    var daysMask by remember { mutableIntStateOf(template?.daysMask ?: TaskAlarm.EVERY_DAY_MASK) }
    var prompt by remember { mutableStateOf(template?.promptText ?: "") }
    var snooze by remember { mutableIntStateOf(template?.snoozeMinutes ?: 10) }
    var sound by remember { mutableStateOf(template?.sound ?: AlarmSounds.DEFAULT) }
    var amountText by remember {
        mutableStateOf(
            (initialAlarm?.amount?.takeIf { it > 0 } ?: task.effectiveStep.takeIf { task.isQuantified })
                ?.toString().orEmpty()
        )
    }
    val timeState = rememberTimePickerState(
        initialHour = initialAlarm?.hour ?: siblingAlarm?.let { (it.hour + 2).coerceAtMost(23) } ?: 13,
        initialMinute = initialAlarm?.minute ?: 0,
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperWhite,
        shape = RoundedCornerShape(20.dp),
        title = {
            Column {
                Text(
                    text = if (initialAlarm == null) "Nuevo horario" else "Editar horario",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary
                )
                Text(text = task.title, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimeInput(state = timeState, colors = timeColors())
                }
                if (task.isQuantified) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { v -> amountText = v.filter { it.isDigit() }.take(6) },
                        label = { Text("Suma al responder Sí (${task.unit.ifBlank { "cantidad" }})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors()
                    )
                }
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Pregunta (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors()
                )
                DaysSelector(daysMask) { daysMask = it }
                Text("Posponer", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                ChoiceChips(listOf(5, 10, 15, 30), snooze, { "$it min" }) { snooze = it }
                AlarmSoundRow(sound = sound, onChange = { sound = it })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        timeState.hour,
                        timeState.minute,
                        daysMask,
                        prompt,
                        snooze,
                        if (task.isQuantified) amountText.toIntOrNull() ?: 0 else 0,
                        sound
                    )
                },
                enabled = daysMask != 0,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PaperWhite)
            ) {
                Text(if (initialAlarm == null) "Agregar" else "Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar", color = InkSecondary) }
        }
    )
}
