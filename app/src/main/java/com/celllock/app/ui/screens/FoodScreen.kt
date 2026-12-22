package com.celllock.app.ui.screens

import com.celllock.app.ui.components.MeadowHero
import com.celllock.app.ui.components.MeadowSpeech
import com.celllock.app.ui.components.MeadowDayPicker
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
import androidx.compose.material.icons.rounded.Keyboard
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
import com.celllock.app.food.QuickMeal
import com.celllock.app.food.QuickMeals
import com.celllock.app.domain.model.NutritionFacts
import com.celllock.app.domain.model.NutritionRules
import com.celllock.app.domain.model.NutritionTargets
import com.celllock.app.food.MealReminder
import com.celllock.app.ui.components.CellLockMascot
import com.celllock.app.ui.components.MascotSpeechBubble
import com.celllock.app.ui.components.PixelColumnLabels
import com.celllock.app.ui.components.PixelColumns
import com.celllock.app.ui.components.PixelProgress
import com.celllock.app.ui.components.PixelSectionTitle
import com.celllock.app.ui.components.MicronutrientPanel
import com.celllock.app.ui.components.PixelSkyCard
import com.celllock.app.ui.components.SkyHeadline
import com.celllock.app.ui.components.SkyHeadlineShadow
import com.celllock.app.ui.components.SkyPill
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
    onOpenMenu: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as CellLockAppProvider).appContainer }
    val food = container.foodManager
    val scope = rememberCoroutineScope()

    val liveTodayKey by com.celllock.app.domain.model.DateUtils.todayFlow
        .collectAsState(initial = com.celllock.app.domain.model.DateUtils.todayKey())
    val today = remember(liveTodayKey) { LocalDate.parse(liveTodayKey) }
    var selected by remember(today) { mutableStateOf(today) }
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
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            // Picker shows Hoy at the right, Ayer next to it; scroll left for the full history.
            val days = remember(today) { (FOOD_HISTORY_DAYS - 1 downTo 0).map { today.minusDays(it.toLong()) } }
            val t = targets
            if (t != null) {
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
                NutritionDayCard(
                    day = dayTotals,
                    targets = t,
                    onOpenScale = onOpenScale,
                    onOpenMenu = onOpenMenu,
                    days = days,
                    selected = selected,
                    onSelect = { selected = it },
                    speech = MeadowSpeech(message = text, mood = mood)
                )
            } else {
                MeadowHero(
                    title = "Alimentación",
                    onOpenMenu = onOpenMenu,
                    sky = {
                        MeadowDayPicker(days = days, selected = selected, onSelect = { selected = it })
                    },
                    ground = {
                        Text(
                            "Cargá tu altura, edad y peso en la Balanza para calcular tus metas.",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                            color = InkPrimary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xEBFFFFFF))
                                .clickable(onClick = onOpenScale)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                )
            }
        }



        item(key = "quick_meals") {
            PixelSectionTitle("Atajos", trailing = "1 toque")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickMeals.ALL.forEach { q ->
                    QuickMealRow(
                        quickMeal = q,
                        actionLabel = "Cargar",
                        onClick = {
                            capture = CaptureRequest(QuickMeals.suggestedType(), autoListen = false, preset = q)
                        }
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
                    onWrite = { capture = CaptureRequest(type, autoListen = false) },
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
            item(key = "micros") {
                val allItems = meals.flatMap { it.items }
                MicronutrientPanel(
                    facts = dayTotals,
                    targets = t,
                    itemsWithData = allItems.count { it.facts.hasMicros },
                    itemsTotal = allItems.size,
                    caption = if (isToday) "hoy" else "ese día"
                )
            }
        }

        targets?.let { t ->
            item {
                PixelSectionTitle("Calorías · 7 días")
                WeekKcalChart(today = today, week = week, target = t.kcal, selected = selected, onSelect = { selected = it })
            }
        }
    }

    capture?.let { req ->
        MealCaptureDialog(
            initialType = req.type,
            dateKey = selectedKey,
            autoListen = req.autoListen,
            onDismiss = { capture = null },
            preset = req.preset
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

private data class CaptureRequest(val type: MealType, val autoListen: Boolean, val preset: QuickMeal? = null)

@Composable
private fun NutritionDayCard(
    day: NutritionFacts,
    targets: NutritionTargets,
    onOpenScale: () -> Unit,
    onOpenMenu: () -> Unit,
    days: List<LocalDate>,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    speech: MeadowSpeech
) {
    val left = (targets.kcal - day.kcal).roundToInt()
    MeadowHero(
        title = "Alimentación",
        onOpenMenu = onOpenMenu,
        mascotSize = 92.dp,
        speech = speech,
        sky = {
        MeadowDayPicker(days = days, selected = selected, onSelect = onSelect)
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            "CALORÍAS · HOY",
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = MonoFont, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, shadow = SkyHeadlineShadow
            ),
            color = PaperWhite
        )
        Row(verticalAlignment = Alignment.Bottom) {
            SkyHeadline(day.kcal.roundToInt().toString(), fontSize = 44)
            Text(
                " / ${targets.kcal.roundToInt()} kcal",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, shadow = SkyHeadlineShadow),
                color = PaperWhite,
                modifier = Modifier.padding(bottom = 7.dp)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SkyPill(
                if (left >= 0) "faltan $left kcal" else "te pasaste ${-left} kcal",
                color = if (left < -150) Color(0xFFFFC2B8) else PaperWhite
            )
            SkyPill(targets.goal.label.lowercase())
        }
        Spacer(modifier = Modifier.height(12.dp))
        PixelProgress(
            fraction = (day.kcal / targets.kcal).toFloat(),
            color = PaperWhite,
            trackColor = Color.White.copy(alpha = 0.22f),
            overColor = Color(0xFFFFC2B8),
            segments = 30,
            height = 10.dp
        )
        },
        ground = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MacroChip("Proteína", day.protein, targets.protein, false, Modifier.weight(1f))
            MacroChip("Carbos", day.carbs, targets.carbs, false, Modifier.weight(1f))
            MacroChip("Grasas", day.fat, targets.fat, false, Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MacroChip("Azúcar máx", day.sugar, targets.sugarMax, true, Modifier.weight(1f))
            MacroChip("Fibra", day.fiber, targets.fiber, false, Modifier.weight(1f))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xEBFFFFFF))
                    .clickable(onClick = onOpenScale)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    "${targets.bmr.roundToInt()}",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.SemiBold),
                    color = InkPrimary,
                    maxLines = 1
                )
                Text("Basal kcal ›", style = MaterialTheme.typography.labelSmall, color = InkSecondary, maxLines = 1)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Balanza: ${targets.profileLabel}",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, shadow = SkyHeadlineShadow),
            color = PaperWhite,
            modifier = Modifier.clickable(onClick = onOpenScale)
        )
            }
    )
}

@Composable
private fun MacroChip(label: String, value: Double, target: Double, isLimit: Boolean, modifier: Modifier) {
    val frac = if (target > 0) (value / target).toFloat() else 0f
    val color = when {
        isLimit && frac > 1f -> StatusErrorRed
        isLimit -> StatusLiveGreen
        frac > 1.15f -> StatusWarnAmber
        frac >= 0.85f -> StatusLiveGreen
        else -> InkPrimary
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xEBFFFFFF))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value.roundToInt().toString(),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.SemiBold),
                color = if (isLimit && frac > 1f) StatusErrorRed else InkPrimary,
                maxLines = 1
            )
            Text(
                "/${target.roundToInt()}g",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = InkMuted,
                maxLines = 1,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkSecondary, maxLines = 1)
        Spacer(modifier = Modifier.height(4.dp))
        PixelProgress(fraction = frac, color = color, trackColor = PaperHover, segments = 10, height = 4.dp)
    }
}

@Composable
private fun MealCard(
    type: MealType,
    meals: List<Meal>,
    target: NutritionFacts?,
    reminder: MealReminder?,
    onAdd: () -> Unit,
    onWrite: () -> Unit,
    onDeleteMeal: (Meal) -> Unit,
    onToggleReminder: (MealReminder, Boolean) -> Unit,
    onPickTime: (MealReminder) -> Unit
) {
    val totals = NutritionFacts.sum(meals.map { it.totals })
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val level = target?.let { NutritionRules.level(totals.kcal, it.kcal, 0.25) }
    val barColor = when {
        meals.isEmpty() -> InkMuted
        level == IntakeLevel.HIGH -> StatusWarnAmber
        level == IntakeLevel.OK -> StatusLiveGreen
        else -> InkPrimary
    }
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
            ) { Text(type.emoji, fontSize = 20.sp) }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(type.label, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = InkPrimary)
                if (target != null) {
                    Text(
                        text = if (meals.isEmpty()) "ideal ~${target.kcal.roundToInt()} kcal"
                        else "${totals.kcal.roundToInt()} / ${target.kcal.roundToInt()} kcal",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont),
                        color = if (meals.isEmpty()) InkMuted else barColor
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PaperWhite)
                    .clickable(onClick = onWrite),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Keyboard, contentDescription = "Escribirle a Meek", tint = InkPrimary, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(InkPrimary)
                    .clickable(onClick = onAdd),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Contarle a Meek", tint = PaperWhite, modifier = Modifier.size(20.dp))
            }
        }

        if (target != null) {
            Spacer(modifier = Modifier.height(10.dp))
            PixelProgress(
                fraction = (totals.kcal / target.kcal).toFloat(),
                color = barColor,
                trackColor = Hairline,
                overColor = StatusWarnAmber,
                segments = 24,
                height = 6.dp
            )
            if (meals.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "P ${totals.protein.roundToInt()}/${target.protein.roundToInt()}g · C ${totals.carbs.roundToInt()}g · " +
                        "G ${totals.fat.roundToInt()}g · Az ${totals.sugar.roundToInt()}g",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                    color = InkSecondary
                )
            }
        }

        meals.forEach { meal ->
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${timeFormat.format(Date(meal.loggedAtMillis))}${if (meal.aiParsed) " · IA" else ""}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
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
                Row(modifier = Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(if (item.recognized) InkPrimary else InkMuted)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "${item.quantityLabel} ${item.name}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (item.recognized) InkPrimary else InkMuted,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (item.recognized) "${item.facts.kcal.roundToInt()}" else "?",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont),
                        color = InkSecondary
                    )
                }
            }
            if (meal.comment.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row {
                    CellLockMascot(mood = MascotMood.HAPPY, size = 22.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(meal.comment, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                }
            }
        }

        if (reminder != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PaperWhite)
                    .padding(start = 12.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
    val values = days.map { week[it.toString()] ?: 0.0 }
    val max = maxOf(target * 1.25, values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    val selectedIndex = days.indexOf(selected).takeIf { it >= 0 }
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            values.forEachIndexed { i, v ->
                Text(
                    if (v > 0) v.roundToInt().toString() else "",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontSize = 9.sp),
                    color = if (i == selectedIndex) InkPrimary else InkMuted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        KcalTowers(values = values, target = target, max = max, selectedIndex = selectedIndex)
        Spacer(modifier = Modifier.height(4.dp))
        PixelColumnLabels(
            labels = days.map { it.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale("es", "AR")).uppercase() },
            selectedIndex = selectedIndex,
            onSelect = { onSelect(days[it]) }
        )
        Spacer(modifier = Modifier.height(10.dp))
        // Legend: the scale every tower is painted with (share of the daily target)
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            KcalScale.forEach { (_, color) ->
                Box(modifier = Modifier.weight(1f).height(8.dp).background(color))
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 3.dp)) {
            listOf("poco", "cerca", "meta", "de más").forEachIndexed { i, label ->
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontSize = 9.sp),
                    color = InkMuted,
                    textAlign = when (i) {
                        0 -> androidx.compose.ui.text.style.TextAlign.Start
                        3 -> androidx.compose.ui.text.style.TextAlign.End
                        else -> androidx.compose.ui.text.style.TextAlign.Center
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Text(
            "▬ línea = tu meta de ${target.roundToInt()} kcal",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
            color = InkMuted,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/** (share of daily target, colour) bands, cold → hot. Each tower cell takes the band of its height. */
private val KcalScale = listOf(
    0.25 to Color(0xFF9AD4F5),
    0.50 to Color(0xFF5DB7E8),
    0.75 to Color(0xFF4DB6A0),
    0.92 to Color(0xFF63BE5A),
    1.08 to Color(0xFF3E9E44),
    1.18 to Color(0xFFF2C14E),
    1.30 to Color(0xFFF08C3A),
    Double.MAX_VALUE to Color(0xFFE5533D)
)

private fun kcalColor(shareOfTarget: Double): Color =
    KcalScale.first { shareOfTarget <= it.first }.second

/** Pixel towers whose cells are coloured by how far up the daily target they reach, with a target line. */
@Composable
private fun KcalTowers(values: List<Double>, target: Double, max: Double, selectedIndex: Int?) {
    androidx.compose.foundation.Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(110.dp)
    ) {
        if (values.isEmpty()) return@Canvas
        val gap = 10.dp.toPx()
        val colW = (size.width - gap * (values.size - 1)) / values.size
        val cellGap = 1.5.dp.toPx()
        val cell = colW.coerceAtMost(14.dp.toPx())
        val rows = kotlin.math.floor((size.height + cellGap) / (cell + cellGap)).toInt().coerceAtLeast(1)
        val xPad = (colW - cell) / 2f
        values.forEachIndexed { i, v ->
            val lit = if (v <= 0.0) 0 else kotlin.math.ceil((v / max).coerceIn(0.0, 1.0) * rows).toInt().coerceAtLeast(1)
            val dim = selectedIndex != null && i != selectedIndex
            for (r in 0 until rows) {
                val y = size.height - (r + 1) * cell - r * cellGap
                val cellKcal = (r + 0.5) / rows * max
                val color = if (r < lit) kcalColor(cellKcal / target) else PaperHover
                drawRect(
                    color = color,
                    alpha = if (r < lit && dim) 0.55f else 1f,
                    topLeft = androidx.compose.ui.geometry.Offset(i * (colW + gap) + xPad, y),
                    size = androidx.compose.ui.geometry.Size(cell, cell)
                )
            }
        }
        // Target line, drawn as pixel dashes
        val ty = size.height - (target / max).toFloat() * size.height
        val dash = 6.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawRect(
                color = InkPrimary,
                topLeft = androidx.compose.ui.geometry.Offset(x, ty - 1.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(dash, 2.dp.toPx())
            )
            x += dash * 2
        }
    }
}

private const val FOOD_HISTORY_DAYS = 90
