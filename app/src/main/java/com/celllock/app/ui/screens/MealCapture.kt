package com.celllock.app.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.domain.model.MealDraft
import com.celllock.app.domain.model.MealType
import com.celllock.app.domain.model.NutritionTargets
import com.celllock.app.food.QuickMeal
import com.celllock.app.food.QuickMeals
import com.celllock.app.ui.components.MascotSpeechBubble
import com.celllock.app.ui.theme.BrandVermilion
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
import kotlin.math.roundToInt

private enum class CapturePhase { INPUT, ANALYZING, RESULT }

/**
 * "Contale a Meek": voice (Google speech, es-AR) or typing → Meek extracts every food with
 * its nutrition, compares it with the scale profile and saves it.
 */
@Composable
fun MealCaptureDialog(
    initialType: MealType,
    dateKey: String,
    autoListen: Boolean,
    onDismiss: () -> Unit,
    preset: QuickMeal? = null
) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as CellLockAppProvider).appContainer }
    val food = container.foodManager
    val scope = rememberCoroutineScope()
    val targetsFlow = remember { food.observeTargets() }
    val targets by targetsFlow.collectAsState(initial = null)
    val mascotName = "Meek"

    var type by remember { mutableStateOf(initialType) }
    var text by remember { mutableStateOf(preset?.rawText.orEmpty()) }
    var phase by remember { mutableStateOf(if (preset != null) CapturePhase.RESULT else CapturePhase.INPUT) }
    var draft by remember { mutableStateOf(preset?.draft()) }
    /** Set while the draft comes from a saved quick meal: its values are fixed, no AI re-analysis. */
    var quick by remember { mutableStateOf(preset) }

    fun applyQuick(q: QuickMeal) {
        quick = q
        text = q.rawText
        draft = q.draft()
        phase = CapturePhase.RESULT
    }
    var saving by remember { mutableStateOf(false) }

    fun analyze() {
        val input = text.trim()
        if (input.isBlank()) return
        phase = CapturePhase.ANALYZING
        scope.launch {
            val result = runCatching { food.analyze(input, type, dateKey) }.getOrNull()
            draft = result
            phase = if (result != null) CapturePhase.RESULT else CapturePhase.INPUT
            if (result == null) Toast.makeText(context, "No pude analizarlo, probá de nuevo", Toast.LENGTH_SHORT).show()
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                text = if (text.isBlank()) spoken else "${text.trimEnd().trimEnd(',')}, $spoken"
                analyze()
            }
        }
    }

    fun listen() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-AR")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Contale a $mascotName qué ${type.pastVerb}")
        try {
            speechLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "No hay reconocimiento de voz: escribilo o usá el micrófono del teclado", Toast.LENGTH_LONG).show()
        }
    }

    val textFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) {
        if (preset != null) return@LaunchedEffect
        if (autoListen) listen() else runCatching {
            kotlinx.coroutines.delay(250)
            textFocus.requestFocus()
        }
    }

    Dialog(
        onDismissRequest = { if (!saving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PaperWhite)
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${type.emoji} ${type.label}",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Cerrar",
                    tint = InkSecondary,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(enabled = !saving, onClick = onDismiss)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MealType.entries.forEach { t ->
                    val sel = t == type
                    Text(
                        t.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (sel) PaperWhite else InkSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (sel) InkPrimary else PaperSubtle)
                            .clickable(enabled = phase != CapturePhase.ANALYZING) {
                                type = t
                                if (phase == CapturePhase.RESULT && quick == null) analyze()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                when (phase) {
                    CapturePhase.INPUT -> {
                        MascotSpeechBubble(
                            text = "${type.question}. Decime todo junto, por ejemplo: \"3 huevos fritos, 2 tostadas, " +
                                "un jugo de naranja y un café con 2 cucharadas de azúcar\".",
                            mood = MascotMood.HAPPY,
                            mascotSize = 96.dp,
                            maxLines = 6
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(CircleShape)
                                    .background(BrandVermilion)
                                    .clickable { listen() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Mic, contentDescription = "Hablar", tint = PaperWhite, modifier = Modifier.size(44.dp))
                            }
                        }
                        Text(
                            "Tocá para hablar",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            label = { Text(if (autoListen) "…o escribilo acá" else "Escribí qué ${type.pastVerb}") },
                            minLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(textFocus)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            "⚡ ATAJOS",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                            color = InkPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        QuickMeals.ALL.forEach { q ->
                            QuickMealRow(quickMeal = q, onClick = { applyQuick(q) })
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }

                    CapturePhase.ANALYZING -> {
                        MascotSpeechBubble(
                            text = "Dame un segundo, estoy calculando calorías, proteínas y azúcar…",
                            mood = MascotMood.THINKING,
                            mascotSize = 110.dp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("\"$text\"", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                    }

                    CapturePhase.RESULT -> {
                        val d = draft
                        if (d != null) {
                            DraftResult(
                                draft = d,
                                type = type,
                                targets = targets,
                                rawText = text,
                                onRemoveItem = { index ->
                                    draft = d.copy(items = d.items.filterIndexed { i, _ -> i != index })
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            when (phase) {
                CapturePhase.INPUT -> Button(
                    onClick = { analyze() },
                    enabled = text.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PaperWhite)
                ) { Text("Analizar con $mascotName", style = MaterialTheme.typography.titleMedium) }

                CapturePhase.ANALYZING -> Unit

                CapturePhase.RESULT -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            quick = null
                            phase = CapturePhase.INPUT
                        },
                        enabled = !saving,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) { Text("Corregir", color = InkPrimary) }
                    Button(
                        onClick = {
                            val d = draft ?: return@Button
                            saving = true
                            scope.launch {
                                val xp = food.saveMeal(type, dateKey, text, d)
                                Toast.makeText(
                                    context,
                                    "${type.label} guardado${if (xp > 0) " · +$xp XP" else ""}",
                                    Toast.LENGTH_SHORT
                                ).show()
                                saving = false
                                onDismiss()
                            }
                        },
                        enabled = !saving && draft?.items?.isNotEmpty() == true,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StatusLiveGreen, contentColor = PaperWhite)
                    ) { Text("Guardar ✓", style = MaterialTheme.typography.titleMedium) }
                }
            }
        }
    }
}

@Composable
private fun DraftResult(
    draft: MealDraft,
    type: MealType,
    targets: NutritionTargets?,
    rawText: String,
    onRemoveItem: (Int) -> Unit
) {
    val totals = draft.totals
    val mealTarget = targets?.forMeal(type)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (draft.comment.isNotBlank()) {
            val mood = when {
                mealTarget == null -> MascotMood.HAPPY
                totals.sugar > mealTarget.sugar * 1.3 || totals.kcal > mealTarget.kcal * 1.3 -> MascotMood.STRICT
                totals.protein >= mealTarget.protein -> MascotMood.PROUD
                else -> MascotMood.THINKING
            }
            MascotSpeechBubble(text = draft.comment, mood = mood, mascotSize = 88.dp, maxLines = 6)
        }
        Text("\"$rawText\"", style = MaterialTheme.typography.bodySmall, color = InkMuted)
        if (draft.note.isNotBlank()) {
            Text(draft.note, style = MaterialTheme.typography.labelMedium, color = StatusWarnAmber)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(PaperSubtle)
                .padding(12.dp)
        ) {
            draft.items.forEachIndexed { index, item ->
                Row(modifier = Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "${item.quantityLabel}  ${item.name}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (item.recognized) InkPrimary else StatusErrorRed
                        )
                        Text(
                            if (item.recognized) {
                                (if (item.grams > 0) "${item.grams.roundToInt()} g · " else "") +
                                    "P ${fmt(item.facts.protein)} · C ${fmt(item.facts.carbs)} · G ${fmt(item.facts.fat)} · Az ${fmt(item.facts.sugar)}"
                            } else "No lo conozco: no suma nutrientes",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                            color = InkMuted
                        )
                    }
                    Text(
                        "${item.facts.kcal.roundToInt()} kcal",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Quitar",
                        tint = InkMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { onRemoveItem(index) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row {
                Text("Total", style = MaterialTheme.typography.titleSmall, color = InkPrimary, modifier = Modifier.weight(1f))
                Text(
                    "${totals.kcal.roundToInt()} kcal",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = BrandVermilion
                )
            }
        }

        if (mealTarget != null && targets != null) {
            Text(
                "Comparado con lo que te toca en el ${type.label.lowercase()} (${targets.profileLabel})",
                style = MaterialTheme.typography.labelMedium,
                color = InkSecondary
            )
            CompareRow("Calorías", totals.kcal, mealTarget.kcal, "kcal", false)
            CompareRow("Proteína", totals.protein, mealTarget.protein, "g", false)
            CompareRow("Carbohidratos", totals.carbs, mealTarget.carbs, "g", false)
            CompareRow("Grasas", totals.fat, mealTarget.fat, "g", false)
            CompareRow("Azúcar", totals.sugar, mealTarget.sugar, "g", true)
            CompareRow("Fibra", totals.fiber, mealTarget.fiber, "g", false)
            com.celllock.app.ui.components.MicronutrientPanel(
                facts = totals,
                targets = targets,
                itemsWithData = draft.items.count { it.facts.hasMicros },
                itemsTotal = draft.items.size,
                caption = "con esta comida"
            )
        }
    }
}

@Composable
private fun CompareRow(label: String, value: Double, target: Double, unit: String, isLimit: Boolean) {
    val frac = if (target > 0) (value / target).toFloat() else 0f
    val color = when {
        isLimit && frac > 1f -> StatusErrorRed
        isLimit -> StatusLiveGreen
        frac > 1.25f -> StatusWarnAmber
        frac >= 0.75f -> StatusLiveGreen
        else -> InkPrimary
    }
    Column {
        Row {
            Text(label, style = MaterialTheme.typography.labelMedium, color = InkSecondary, modifier = Modifier.weight(1f))
            Text(
                "${value.roundToInt()} / ${target.roundToInt()} $unit (${(frac * 100).roundToInt()}%)",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont),
                color = color
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(PaperHover)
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

private fun fmt(v: Double): String = if (v >= 10) v.roundToInt().toString() else String.format(java.util.Locale.US, "%.1f", v)

/** Compact pick row for a saved quick meal (shake, etc.): one tap fills the whole meal. */
@Composable
fun QuickMealRow(quickMeal: QuickMeal, onClick: () -> Unit, modifier: Modifier = Modifier, actionLabel: String = "Usar") {
    val t = quickMeal.totals
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(PaperSubtle)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(PaperWhite),
            contentAlignment = Alignment.Center
        ) { Text(quickMeal.emoji, fontSize = 20.sp) }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                quickMeal.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary,
                maxLines = 1
            )
            Text(
                "${t.kcal.roundToInt()} kcal · P ${fmt(t.protein)} · C ${fmt(t.carbs)} · G ${fmt(t.fat)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = InkSecondary,
                maxLines = 1
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            "+ $actionLabel",
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
            color = PaperWhite,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(InkPrimary)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}
