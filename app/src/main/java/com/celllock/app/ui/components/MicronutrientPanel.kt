package com.celllock.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.celllock.app.domain.model.MicroGroup
import com.celllock.app.domain.model.Micronutrient
import com.celllock.app.domain.model.NutritionFacts
import com.celllock.app.domain.model.NutritionTargets
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperSubtle
import com.celllock.app.ui.theme.PaperWhite
import com.celllock.app.ui.theme.StatusErrorRed
import com.celllock.app.ui.theme.StatusLiveGreen
import com.celllock.app.ui.theme.StatusWarnAmber
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Vitamins, minerals and fat breakdown of [facts] against the daily references for the profile.
 * Collapsed it shows what's low / over the limit; expanded, every nutrient by group.
 * [itemsWithData] / [itemsTotal] tell how many foods actually carried micronutrient data.
 */
@Composable
fun MicronutrientPanel(
    facts: NutritionFacts,
    targets: NutritionTargets,
    itemsWithData: Int,
    itemsTotal: Int,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false,
    caption: String = "del día"
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val rows = Micronutrient.entries.map { m ->
        val target = m.dailyTarget(targets)
        val value = facts.micro(m)
        MicroRow(m, value, target, if (value != null && target > 0) value / target else null)
    }
    val goals = rows.filter { !it.nutrient.isLimit && it.fraction != null }
    val reached = goals.count { (it.fraction ?: 0.0) >= 1.0 }
    val low = goals.filter { (it.fraction ?: 0.0) < 0.5 }.sortedBy { it.fraction }.take(4)
    val over = rows.filter { it.nutrient.isLimit && (it.fraction ?: 0.0) > 1.0 }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(PaperSubtle)
            .clickable { expanded = !expanded }
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "▚ VITAMINAS Y MINERALES",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = InkPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                if (expanded) "Ocultar ▴" else "Ver todo ▾",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = InkSecondary
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            when {
                itemsTotal == 0 -> "Todavía no cargaste comidas $caption."
                itemsWithData == 0 -> "Ninguno de estos alimentos tiene datos de vitaminas y minerales."
                else -> "$reached de ${goals.size} metas cubiertas $caption · datos de $itemsWithData de $itemsTotal alimentos"
            },
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
            color = InkSecondary
        )

        if (!expanded) {
            if (low.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Bajos: " + low.joinToString(", ") { "${it.nutrient.label} ${percent(it.fraction)}" },
                    style = MaterialTheme.typography.labelMedium,
                    color = InkPrimary
                )
            }
            if (over.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Te pasaste: " + over.joinToString(", ") { "${it.nutrient.label} ${percent(it.fraction)}" },
                    style = MaterialTheme.typography.labelMedium,
                    color = StatusErrorRed
                )
            }
            return@Column
        }

        MicroGroup.entries.forEach { group ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                group.label.uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = InkMuted
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                rows.filter { it.nutrient.group == group }.forEach { MicroRowView(it) }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            "Referencias: ingesta diaria recomendada para tu sexo y edad (NIH). Los marcados \"máx\" son límites.",
            style = MaterialTheme.typography.labelSmall,
            color = InkMuted
        )
    }
}

private data class MicroRow(val nutrient: Micronutrient, val value: Double?, val target: Double, val fraction: Double?)

@Composable
private fun MicroRowView(row: MicroRow) {
    val m = row.nutrient
    val f = row.fraction
    val color = when {
        f == null -> InkMuted
        m.isLimit && f > 1.0 -> StatusErrorRed
        m.isLimit -> StatusLiveGreen
        f >= 1.0 -> StatusLiveGreen
        f >= 0.5 -> InkPrimary
        else -> StatusWarnAmber
    }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(m.label, style = MaterialTheme.typography.labelMedium, color = InkSecondary, modifier = Modifier.weight(1f))
            Text(
                if (row.value == null) "sin datos"
                else "${amount(row.value)} / ${if (m.isLimit) "máx " else ""}${amount(row.target)} ${m.unit} · ${percent(f)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.SemiBold),
                color = if (row.value == null) InkMuted else color
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        PixelProgress(
            fraction = (f ?: 0.0).toFloat().coerceAtMost(1.5f),
            color = color,
            trackColor = PaperWhite,
            segments = 30,
            height = 6.dp
        )
    }
}

private fun percent(f: Double?): String = if (f == null) "—" else "${(f * 100).roundToInt()}%"

private fun amount(v: Double): String = when {
    v >= 100 -> v.roundToInt().toString()
    v >= 10 -> String.format(Locale.US, "%.1f", v).removeSuffix(".0")
    else -> String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
}
