package com.celllock.app.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.domain.model.IntakeLevel
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.domain.model.Meal
import com.celllock.app.domain.model.MealType
import com.celllock.app.domain.model.NutritionFacts
import com.celllock.app.domain.model.NutritionRules
import com.celllock.app.domain.model.NutritionTargets
import com.celllock.app.food.MealReminder
import com.celllock.app.ui.components.MascotSpeechBubble
import com.celllock.app.ui.components.QuietSectionLabel
import com.celllock.app.ui.theme.BrandVermilion
import com.celllock.app.ui.theme.Hairline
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
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun FoodScreen(
    openCaptureFor: MealType?,
    onCaptureOpened: () -> Unit,
    onOpenScale: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as CellLockAppProvider).appContainer }
    val food = container.foodManager
    val scope = rememberCoroutineScope()

    val today = remember { LocalDate.now() }
    var selected by remember { mutableStateOf(today) }
    val selectedKey = selected.toString()
    val isToday = selected == today

    val mealsFlow = remember(selectedKey) { food.observeMeals(selectedKey) }
    val meals by mealsFlow.collectAsState(initial = emptyList())
    val targetsFlow = remember { food.observeTargets() }
    val targets by targetsFlow.collectAsState(initial = null)
    val weekFlow = remember { food.observeWeekKcal(today.toString()) }
    val week by weekFlow.collectAsState(initial = emptyMap())
    val remindersFlow = remember { food.observeReminders() }
    val reminders by remindersFlow.collectAsState(initial = emptyList())

    var capture by remember { mutableStateOf<CaptureRequest?>(null) }
    var mealToDelete by remember { mutableStateOf<Meal?>(null) }

    LaunchedEffect(openCaptureFor) {
        if (openCaptureFor != null) {
            selected = today
            capture = CaptureRequest(openCaptureFor, autoListen = true)
            onCaptureOpened()
        }
    }

    val dayTotals = NutritionFacts.sum(meals.map { it.totals })
    val loggedTypes = meals.map { it.type }.toSet()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items((6 downTo 0).map { today.minusDays(it.toLong()) }) { date ->
                    val isSel = date == selected
                    val label = when (date) {
                        today -> "Hoy"
                        today.minusDays(1) -> "Ayer"
                        else -> date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale("es", "AR"))
                            .replaceFirstChar { it.uppercase() }.trimEnd('.') + " ${date.dayOfMonth}"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSel) PaperWhite else InkSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (isSel) InkPrimary else PaperSubtle)
                            .clickable { selected = date }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        targets?.let { t ->
            item {
                val text = if (isToday) NutritionRules.dayComment(dayTotals, t, loggedTypes)
                else if (meals.isEmpty()) "Ese día no me contaste ninguna comida."
                else "Ese día comiste ${dayTotals.kcal.roundToInt()} de ${t.kcal.roundToInt()} kcal y " +
                    "${dayTotals.protein.roundToInt()} g de proteína (meta ${t.protein.roundToInt()} g)."
                val mood = when {
                    loggedTypes.isEmpty() -> MascotMood.HAPPY
                    dayTotals.sugar > t.sugarMax || dayTotals.kcal > t.kcal * 1.15 -> MascotMood.STRICT
                    dayTotals.protein >= t.protein * 0.9 -> MascotMood.PROUD
                    else -> MascotMood.THINKING
                }
                MascotSpeechBubble(text = text, mood = mood, mascotSize = 96.dp, maxLines = 6)
            }

            item { NutritionDayCard(day = dayTotals, targets = t, onOpenScale = onOpenScale) }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(BrandVermilion)
                    .clickable {
                        val type = if (isToday) MealType.forHour(LocalTime.now().hour)
                        else MealType.entries.firstOrNull { it !in loggedTypes } ?: MealType.SNACK
                        capture = CaptureRequest(type, autoListen = true)
                    }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null, tint = PaperWhite, modifier = Modifier.size(28.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Contale a Meek qué comiste",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = PaperWhite
                    )
                    Text(
                        "\"Desayuné 3 huevos fritos, 2 tostadas y un café con 2 cucharadas de azúcar\"",
                        style = MaterialTheme.typography.labelSmall,
                        color = PaperWhite.copy(alpha = 0.85f),
                        maxLines = 2
                    )
                }
            }
        }

        MealType.entries.forEach { type ->
            item(key = "meal_${type.id}") {
                MealCard(
                    type = type,
                    meals = meals.filter { it.type == type },
                    target = targets?.forMeal(type),
                    reminder = reminders.find { it.type == type },
                    onAdd = { capture = CaptureRequest(type, autoListen = true) },
                    onDeleteMeal = { mealToDelete = it },
                    onToggleReminder = { r, on -> scope.launch { food.setReminder(type, on, r.hour, r.minute) } },
                    onPickTime = { r ->
                        TimePickerDialog(context, { _, h, m ->
                            scope.launch { food.setReminder(type, true, h, m) }
                        }, r.hour, r.minute, true).show()
                    }
                )
            }
        }

        targets?.let { t ->
            item {
                QuietSectionLabel("Calorías · últimos 7 días")
                WeekKcalChart(today = today, week = week, target = t.kcal, selected = selected, onSelect = { selected = it })
            }
        }
    }

    capture?.let { req ->
        MealCaptureDialog(
            initialType = req.type,
            dateKey = selectedKey,
            autoListen = req.autoListen,
            onDismiss = { capture = null }
        )
    }

    mealToDelete?.let { meal ->
        AlertDialog(
            onDismissRequest = { mealToDelete = null },
            containerColor = PaperWhite,
            title = { Text("¿Borrar este ${meal.type.label.lowercase()}?") },
            text = { Text(meal.items.joinToString(", ") { it.name }, color = InkSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { food.deleteMeal(meal.id) }
                    mealToDelete = null
                }) { Text("Borrar", color = StatusErrorRed) }
            },
            dismissButton = { TextButton(onClick = { mealToDelete = null }) { Text("Cancelar", color = InkSecondary) } }
        )
    }
}

private data class CaptureRequest(val type: MealType, val autoListen: Boolean)

@Composable
private fun NutritionDayCard(day: NutritionFacts, targets: NutritionTargets, onOpenScale: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(InkPrimary)
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                day.kcal.roundToInt().toString(),
                style = MaterialTheme.typography.displaySmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 42.sp),
                color = PaperWhite
            )
            Text(
                " / ${targets.kcal.roundToInt()} kcal",
                style = MaterialTheme.typography.titleMedium,
                color = PaperWhite.copy(alpha = 0.7f),
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        MacroBar("Calorías", day.kcal, targets.kcal, "kcal", isLimit = false, dark = true)
        Spacer(modifier = Modifier.height(10.dp))
        MacroBar("Proteína", day.protein, targets.protein, "g", isLimit = false, dark = true)
        MacroBar("Carbohidratos", day.carbs, targets.carbs, "g", isLimit = false, dark = true)
        MacroBar("Grasas", day.fat, targets.fat, "g", isLimit = false, dark = true)
        MacroBar("Azúcar (máx)", day.sugar, targets.sugarMax, "g", isLimit = true, dark = true)
        MacroBar("Fibra", day.fiber, targets.fiber, "g", isLimit = false, dark = true)
        Spacer(modifier = Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .clickable(onClick = onOpenScale)
                .padding(10.dp)
        ) {
            Text(
                "Perfil de la balanza: ${targets.profileLabel}",
                style = MaterialTheme.typography.labelMedium,
                color = PaperWhite
            )
            Text(
                "Basal ${targets.bmr.roundToInt()} kcal${if (targets.bmrFromScale) " (balanza)" else ""} · " +
                    "Gasto ~${targets.tdee.roundToInt()} kcal · Objetivo: ${targets.goal.label}",
                style = MaterialTheme.typography.labelSmall,
                color = PaperWhite.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
private fun MacroBar(label: String, value: Double, target: Double, unit: String, isLimit: Boolean, dark: Boolean) {
    val frac = if (target > 0) (value / target).toFloat() else 0f
    val color = when {
        isLimit && frac > 1f -> StatusErrorRed
        isLimit -> Color(0xFF9FE0B5)
        frac > 1.15f -> Color(0xFFFFB36B)
        frac >= 0.85f -> Color(0xFF6BE6A8)
        else -> if (dark) PaperWhite else InkPrimary
    }
    Column(modifier = Modifier.padding(vertical = 3.dp)) {
        Row {
            Text(label, style = MaterialTheme.typography.labelMedium, color = if (dark) PaperWhite.copy(alpha = 0.8f) else InkSecondary, modifier = Modifier.weight(1f))
            Text(
                "${value.roundToInt()} / ${target.roundToInt()} $unit",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont),
                color = if (dark) PaperWhite else InkPrimary
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (dark) Color.White.copy(alpha = 0.15f) else PaperHover)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(frac.coerceIn(0f, 1f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun MealCard(
    type: MealType,
    meals: List<Meal>,
    target: NutritionFacts?,
    reminder: MealReminder?,
    onAdd: () -> Unit,
    onDeleteMeal: (Meal) -> Unit,
    onToggleReminder: (MealReminder, Boolean) -> Unit,
    onPickTime: (MealReminder) -> Unit
) {
    val totals = NutritionFacts.sum(meals.map { it.totals })
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, Hairline, RoundedCornerShape(18.dp))
            .background(PaperWhite)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(type.emoji, fontSize = 24.sp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(type.label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = InkPrimary)
                if (target != null) {
                    val level = NutritionRules.level(totals.kcal, target.kcal, 0.25)
                    Text(
                        text = if (meals.isEmpty()) "Ideal ~${target.kcal.roundToInt()} kcal · ${target.protein.roundToInt()} g proteína"
                        else "${totals.kcal.roundToInt()} / ~${target.kcal.roundToInt()} kcal · P ${totals.protein.roundToInt()} g · C ${totals.carbs.roundToInt()} g · G ${totals.fat.roundToInt()} g",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                        color = when {
                            meals.isEmpty() -> InkMuted
                            level == IntakeLevel.HIGH -> StatusWarnAmber
                            level == IntakeLevel.OK -> StatusLiveGreen
                            else -> InkSecondary
                        }
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PaperSubtle)
                    .clickable(onClick = onAdd),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Contarle a Meek", tint = BrandVermilion, modifier = Modifier.size(22.dp))
            }
        }

        meals.forEach { meal ->
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PaperSubtle)
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${timeFormat.format(Date(meal.loggedAtMillis))}${if (meal.aiParsed) " · IA" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkMuted,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = "Borrar",
                        tint = InkMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onDeleteMeal(meal) }
                    )
                }
                meal.items.forEach { item ->
                    Row(modifier = Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${item.quantityLabel}  ${item.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (item.recognized) InkPrimary else InkMuted,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (item.recognized) "${item.facts.kcal.roundToInt()} kcal" else "?",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont),
                            color = InkSecondary
                        )
                    }
                }
                if (meal.comment.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Meek: ${meal.comment}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                }
            }
        }

        if (reminder != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "⏰ Recordatorio",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkSecondary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    reminder.timeLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = if (reminder.enabled) InkPrimary else InkMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onPickTime(reminder) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
                Switch(
                    checked = reminder.enabled,
                    onCheckedChange = { onToggleReminder(reminder, it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = PaperWhite,
                        checkedTrackColor = InkPrimary,
                        uncheckedThumbColor = InkSecondary,
                        uncheckedTrackColor = PaperHover
                    )
                )
            }
        }
    }
}

@Composable
private fun WeekKcalChart(
    today: LocalDate,
    week: Map<String, Double>,
    target: Double,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit
) {
    val days = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val max = maxOf(target * 1.2, week.values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(PaperSubtle)
            .padding(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            days.forEach { date ->
                val kcal = week[date.toString()] ?: 0.0
                val isSel = date == selected
                val level = NutritionRules.level(kcal, target, 0.12)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(date) }
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        if (kcal > 0) kcal.roundToInt().toString() else "",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontSize = 9.sp),
                        color = if (isSel) InkPrimary else InkMuted,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height((100 * kcal / max).toFloat().coerceAtLeast(3f).dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                when {
                                    kcal <= 0 -> Hairline
                                    level == IntakeLevel.OK -> StatusLiveGreen
                                    level == IntakeLevel.HIGH -> StatusWarnAmber
                                    else -> InkPrimary.copy(alpha = if (isSel) 0.9f else 0.35f)
                                }
                            )
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale("es", "AR")).uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSel) InkPrimary else InkMuted
                    )
                }
            }
        }
        Text(
            "Verde = cerca de tu objetivo (${target.roundToInt()} kcal) · Ámbar = te pasaste",
            style = MaterialTheme.typography.labelSmall,
            color = InkMuted,
            modifier = Modifier.padding(top = 6.dp, start = 4.dp)
        )
    }
}
