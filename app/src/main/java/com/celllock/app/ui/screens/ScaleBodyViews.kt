package com.celllock.app.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.celllock.app.domain.model.BodyProfile
import com.celllock.app.domain.model.WeightRecord
import com.celllock.app.scale.BodyMetric
import com.celllock.app.scale.BodyMetricKey
import com.celllock.app.scale.BodyReport
import com.celllock.app.scale.BodyReportCalculator
import com.celllock.app.scale.formatValue
import com.celllock.app.ui.components.MeadowInk
import com.celllock.app.ui.components.PixelCard
import com.celllock.app.ui.components.PixelProgress
import com.celllock.app.ui.theme.Hairline
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperWhite
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

private val GoodGreen = Color(0xFF3E9E44)
private val LowBlue = Color(0xFF5DB7E8)
private val HighAmber = Color(0xFFF2C14E)
private val HighOrange = Color(0xFFF08C3A)
private val HighRed = Color(0xFFE5533D)
private val DarkGreen = Color(0xFF1E3A2E)

/** Colour of a level, relative to where the healthy levels are. */
private fun levelColor(metric: BodyMetric, index: Int): Color {
    if (index in metric.goodLevels) return GoodGreen
    val firstGood = metric.goodLevels.minOrNull() ?: 0
    val lastGood = metric.goodLevels.maxOrNull() ?: 0
    return when {
        index < firstGood -> LowBlue
        index - lastGood == 1 -> HighAmber
        index - lastGood == 2 -> HighOrange
        else -> HighRed
    }
}

private fun signed(key: BodyMetricKey, delta: Double): String {
    val sign = if (delta > 0) "+" else if (delta < 0) "−" else "±"
    return sign + formatValue(key, abs(delta))
}

/** Green when the change goes the healthy way, red otherwise, grey when neutral. */
private fun deltaColor(key: BodyMetricKey, delta: Double): Color = when {
    abs(delta) < 0.05 || key.higherIsBetter == null -> InkSecondary
    (delta > 0) == key.higherIsBetter -> GoodGreen
    else -> HighRed
}

// ---------------------------------------------------------------------------
// Summary: score, body type, ideal weight
// ---------------------------------------------------------------------------

@Composable
fun BodySummaryCard(report: BodyReport, profile: BodyProfile) {
    val score = report[BodyMetricKey.BODY_SCORE]
    val metaAge = report[BodyMetricKey.METABOLIC_AGE]
    PixelCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScoreTile(score)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "TIPO DE CUERPO",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = InkMuted
                )
                Text(
                    text = report.bodyType,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary
                )
                Text(
                    text = report.bodyTypeNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryChip(
                label = "Peso ideal",
                value = formatValue(BodyMetricKey.WEIGHT, report.idealWeightKg) + " kg",
                modifier = Modifier.weight(1f)
            )
            SummaryChip(
                label = "Control de peso",
                value = signed(BodyMetricKey.WEIGHT, report.weightControlKg) + " kg",
                valueColor = if (abs(report.weightControlKg) < 2) GoodGreen else InkPrimary,
                modifier = Modifier.weight(1f)
            )
            SummaryChip(
                label = "Edad metab.",
                value = (metaAge?.formatted() ?: "--") + " años",
                valueColor = if (metaAge != null && metaAge.value <= profile.age) GoodGreen else HighOrange,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryChip(label = "Obesidad", value = report.obesityLevel, modifier = Modifier.weight(1f))
            SummaryChip(
                label = "Control grasa",
                value = if (report.fatControlKg < 0) signed(BodyMetricKey.FAT_MASS, report.fatControlKg) + " kg" else "OK",
                valueColor = if (report.fatControlKg < 0) HighOrange else GoodGreen,
                modifier = Modifier.weight(1f)
            )
            SummaryChip(
                label = "Control músculo",
                value = if (report.muscleControlKg > 0) signed(BodyMetricKey.MUSCLE_MASS, report.muscleControlKg) + " kg" else "OK",
                valueColor = if (report.muscleControlKg > 0) HighOrange else GoodGreen,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** White tile with the 0–100 score, coloured by its level, and a pixel bar. */
@Composable
private fun ScoreTile(score: BodyMetric?) {
    val color = score?.let { levelColor(it, it.levelIndex) } ?: InkMuted
    Column(
        modifier = Modifier
            .width(92.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(PaperWhite)
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(
            text = "PUNTAJE",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
            color = InkMuted
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = score?.formatted() ?: "--",
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = InkPrimary
            )
            Text(
                text = "/100",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = InkMuted,
                modifier = Modifier.padding(bottom = 4.dp, start = 2.dp)
            )
        }
        PixelProgress(
            fraction = ((score?.value ?: 0.0) / 100.0).toFloat(),
            color = color,
            trackColor = Hairline,
            segments = 10,
            height = 6.dp
        )
        score?.levelLabel?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = color,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
    }
}

@Composable
private fun SummaryChip(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = InkPrimary) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .background(PaperWhite)
            .padding(horizontal = 8.dp, vertical = 7.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
            color = valueColor,
            maxLines = 1
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = InkSecondary, maxLines = 1)
    }
}

// ---------------------------------------------------------------------------
// Full metric list with OKOK-style range bars
// ---------------------------------------------------------------------------

@Composable
fun BodyMetricRow(metric: BodyMetric, previous: BodyMetric?, onChart: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val key = metric.key
    val delta = previous?.let { metric.value - it.value }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .animateContentSize()
            .padding(vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = key.label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary
                )
                if (delta != null && abs(delta) >= 0.05) {
                    Text(
                        text = signed(key, delta) + (if (key.unit.isNotEmpty()) " ${key.unit}" else "") + " vs anterior",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                        color = deltaColor(key, delta)
                    )
                }
            }
            Text(
                text = metric.formatted(),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = InkPrimary
            )
            if (key.unit.isNotEmpty()) {
                Text(
                    text = " " + key.unit,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                    color = InkMuted
                )
            }
            metric.levelLabel?.let { level ->
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = level,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(levelColor(metric, metric.levelIndex))
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
        if (metric.hasScale) {
            Spacer(modifier = Modifier.height(8.dp))
            PixelRangeBar(metric)
        }
        if (expanded) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = key.description, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            if (metric.hasScale) {
                Text(
                    text = metric.levels.mapIndexed { i, name ->
                        val lo = metric.thresholds.getOrNull(i - 1)
                        val hi = metric.thresholds.getOrNull(i)
                        val range = when {
                            lo == null && hi != null -> "< ${formatValue(key, hi)}"
                            hi == null && lo != null -> "≥ ${formatValue(key, lo)}"
                            lo != null && hi != null -> "${formatValue(key, lo)}–${formatValue(key, hi)}"
                            else -> ""
                        }
                        "$name $range"
                    }.joinToString("  ·  "),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                    color = InkMuted,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Text(
                text = "Ver evolución ›",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = DarkGreen,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onChart)
                    .padding(vertical = 3.dp)
            )
        }
    }
}

/** Segmented bar made of pixel cells, one colour per level, with a pixel arrow on the value. */
@Composable
private fun PixelRangeBar(metric: BodyMetric) {
    val segments = metric.levels.size
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(18.dp)
    ) {
        val px = 3.dp.toPx()
        val gap = 3.dp.toPx()
        val barTop = 8.dp.toPx()
        val barH = 7.dp.toPx()
        val segW = (size.width - gap * (segments - 1)) / segments
        for (i in 0 until segments) {
            val left = i * (segW + gap)
            val c = levelColor(metric, i)
            val active = i == metric.levelIndex
            drawRect(c.copy(alpha = if (active) 1f else 0.35f), Offset(left, barTop), Size(segW, barH))
            // pixel texture: a lighter top row
            drawRect(Color.White.copy(alpha = 0.25f), Offset(left, barTop), Size(segW, px * 0.7f))
        }
        // Position of the value inside its segment
        val idx = metric.levelIndex
        val lo = metric.thresholds.getOrNull(idx - 1)
        val hi = metric.thresholds.getOrNull(idx)
        val frac = when {
            lo != null && hi != null -> ((metric.value - lo) / (hi - lo)).toFloat()
            hi != null -> {
                val span = (metric.thresholds.getOrNull(1)?.let { it - hi } ?: (hi * 0.2)).coerceAtLeast(0.01)
                (1f - ((hi - metric.value) / span).toFloat()).coerceIn(0.1f, 0.95f)
            }
            lo != null -> {
                val prev = metric.thresholds.getOrNull(metric.thresholds.size - 2)
                val span = (prev?.let { lo - it } ?: (lo * 0.2)).coerceAtLeast(0.01)
                ((metric.value - lo) / span).toFloat().coerceIn(0.05f, 0.9f)
            }
            else -> 0.5f
        }.coerceIn(0.04f, 0.96f)
        val x = idx * (segW + gap) + segW * frac
        val snapped = floor(x / px) * px
        // Pixel arrow (3 rows) pointing down at the bar
        drawRect(MeadowInk, Offset(snapped - px * 2, 0f), Size(px * 5, px))
        drawRect(MeadowInk, Offset(snapped - px, px), Size(px * 3, px))
        drawRect(MeadowInk, Offset(snapped, px * 2), Size(px, px))
    }
}

// ---------------------------------------------------------------------------
// Trend chart
// ---------------------------------------------------------------------------

private enum class TrendRange(val label: String, val days: Long?) {
    WEEK("7D", 7), MONTH("30D", 30), QUARTER("3M", 90), YEAR("1A", 365), ALL("Todo", null)
}

val ChartableMetrics = listOf(
    BodyMetricKey.WEIGHT, BodyMetricKey.BODY_FAT, BodyMetricKey.MUSCLE_MASS, BodyMetricKey.BMI,
    BodyMetricKey.FAT_MASS, BodyMetricKey.WATER, BodyMetricKey.SKELETAL_MUSCLE, BodyMetricKey.VISCERAL_FAT,
    BodyMetricKey.SUBCUTANEOUS_FAT, BodyMetricKey.PROTEIN, BodyMetricKey.BONE_MASS, BodyMetricKey.LEAN_MASS,
    BodyMetricKey.BMR, BodyMetricKey.METABOLIC_AGE, BodyMetricKey.BODY_SCORE
)

private fun metricColor(key: BodyMetricKey): Color = when (key) {
    BodyMetricKey.WEIGHT, BodyMetricKey.BMI, BodyMetricKey.LEAN_MASS -> MeadowInk
    BodyMetricKey.BODY_FAT, BodyMetricKey.FAT_MASS, BodyMetricKey.SUBCUTANEOUS_FAT, BodyMetricKey.VISCERAL_FAT -> HighRed
    BodyMetricKey.WATER, BodyMetricKey.WATER_MASS -> Color(0xFF2F8FD0)
    BodyMetricKey.BMR, BodyMetricKey.METABOLIC_AGE -> HighOrange
    else -> GoodGreen
}

private data class TrendPoint(val millis: Long, val value: Double)

@Composable
fun BodyTrendChart(
    records: List<WeightRecord>,
    profile: BodyProfile,
    metric: BodyMetricKey,
    onMetricChange: (BodyMetricKey) -> Unit
) {
    var range by remember { mutableStateOf(TrendRange.MONTH) }
    var selectedIndex by remember(metric, range) { mutableStateOf<Int?>(null) }
    val accent = metricColor(metric)

    // One point per day (the latest weigh-in of that day), oldest → newest.
    val allPoints = remember(records, profile, metric) {
        records.groupBy { it.dateKey }.values
            .map { day -> day.maxBy { it.timestampMillis } }
            .sortedBy { it.timestampMillis }
            .mapNotNull { rec ->
                BodyReportCalculator.build(rec, profile).valueOf(metric)?.let { TrendPoint(rec.timestampMillis, it) }
            }
    }
    val points = remember(allPoints, range) {
        val days = range.days ?: return@remember allPoints
        val from = System.currentTimeMillis() - days * 86_400_000L
        allPoints.filter { it.millis >= from }
    }
    // Healthy band from the latest weigh-in's ranges.
    val band = remember(records, profile, metric) {
        val latest = records.maxByOrNull { it.timestampMillis } ?: return@remember null
        val m = BodyReportCalculator.build(latest, profile)[metric] ?: return@remember null
        if (!m.hasScale || m.goodLevels.isEmpty()) null
        else m.thresholds.getOrNull(m.goodLevels.min() - 1) to m.thresholds.getOrNull(m.goodLevels.max())
    }

    PixelCard {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ChartableMetrics) { key ->
                val sel = key == metric
                Text(
                    text = key.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = if (sel) PaperWhite else InkSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) DarkGreen else PaperWhite)
                        .clickable { onMetricChange(key) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TrendRange.entries.forEach { r ->
                val sel = r == range
                Text(
                    text = r.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = if (sel) MeadowInk else InkMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sel) Color(0xFFDDEFF9) else Color.Transparent)
                        .clickable { range = r }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (points.size < 2) {
            Text(
                text = "Necesitás al menos 2 pesajes en este rango para ver la curva.",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
                modifier = Modifier.padding(vertical = 24.dp)
            )
            return@PixelCard
        }

        val shown = selectedIndex?.let { points.getOrNull(it) } ?: points.last()
        val first = points.first()
        val delta = points.last().value - first.value
        val unit = metric.unit
        val dateFmt = remember { DateTimeFormatter.ofPattern("d MMM", Locale("es", "AR")) }
        fun dateOf(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFmt)

        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = formatValue(metric, shown.value),
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = InkPrimary
            )
            Text(
                text = (if (unit.isNotEmpty()) " $unit" else "") + " · " + dateOf(shown.millis),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont),
                color = InkMuted,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = signed(metric, delta) + (if (unit.isNotEmpty()) " $unit" else ""),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = PaperWhite,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(deltaColor(metric, delta).let { if (it == InkSecondary) MeadowInk else it })
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        PixelLineChart(
            points = points,
            accent = accent,
            band = band,
            metric = metric,
            selectedIndex = selectedIndex,
            onSelect = { selectedIndex = it }
        )

        Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text(dateOf(first.millis), style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont), color = InkMuted)
            Spacer(modifier = Modifier.weight(1f))
            if (points.size > 2) {
                Text(dateOf(points[points.size / 2].millis), style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont), color = InkMuted)
                Spacer(modifier = Modifier.weight(1f))
            }
            Text(dateOf(points.last().millis), style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont), color = InkMuted)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val values = points.map { it.value }
            SummaryChip("Mín", formatValue(metric, values.min()), Modifier.weight(1f))
            SummaryChip("Máx", formatValue(metric, values.max()), Modifier.weight(1f))
            SummaryChip("Promedio", formatValue(metric, values.average()), Modifier.weight(1f))
            SummaryChip("Pesajes", points.size.toString(), Modifier.weight(1f))
        }
        if (band != null) {
            Text(
                text = "▒ franja verde = rango saludable",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                color = InkMuted,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun PixelLineChart(
    points: List<TrendPoint>,
    accent: Color,
    band: Pair<Double?, Double?>?,
    metric: BodyMetricKey,
    selectedIndex: Int?,
    onSelect: (Int?) -> Unit
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontFamily = MonoFont, fontSize = 10.sp, color = InkMuted)
    val values = points.map { it.value }
    var minV = values.min()
    var maxV = values.max()
    // Include the healthy band edges when they are close, so the band is visible.
    band?.first?.let { if (it < minV && minV - it < (maxV - minV + 1) * 1.5) minV = it }
    band?.second?.let { if (it > maxV && it - maxV < (maxV - minV + 1) * 1.5) maxV = it }
    val pad = ((maxV - minV) * 0.15).coerceAtLeast(if (metric.decimals == 0) 1.0 else 0.3)
    val lo = minV - pad
    val hi = maxV + pad
    val t0 = points.first().millis
    val t1 = points.last().millis
    val tSpan = (t1 - t0).coerceAtLeast(1L).toDouble()

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(PaperWhite)
            .pointerInput(points) {
                detectTapGestures { tap ->
                    val leftPad = 34.dp.toPx()
                    val w = size.width - leftPad - 10.dp.toPx()
                    val nearest = points.indices.minByOrNull { i ->
                        abs(leftPad + ((points[i].millis - t0) / tSpan * w).toFloat() - tap.x)
                    }
                    onSelect(if (nearest == selectedIndex) null else nearest)
                }
            }
    ) {
        val px = 3.dp.toPx()
        val leftPad = 34.dp.toPx()
        val rightPad = 10.dp.toPx()
        val topPad = 12.dp.toPx()
        val bottomPad = 12.dp.toPx()
        val w = size.width - leftPad - rightPad
        val h = size.height - topPad - bottomPad
        fun xOf(ms: Long) = leftPad + ((ms - t0) / tSpan * w).toFloat()
        fun yOf(v: Double) = topPad + ((hi - v) / (hi - lo) * h).toFloat()
        fun snap(v: Float) = floor(v / px) * px

        // Healthy band: dithered green
        if (band != null) {
            val bandTop = yOf(band.second ?: hi).coerceIn(topPad, topPad + h)
            val bandBottom = yOf(band.first ?: lo).coerceIn(topPad, topPad + h)
            var yy = snap(bandTop)
            var row = 0
            while (yy < bandBottom) {
                var xx = snap(leftPad) + if (row % 2 == 0) 0f else px
                while (xx < leftPad + w) {
                    drawRect(GoodGreen.copy(alpha = 0.16f), Offset(xx, yy), Size(px, px))
                    xx += px * 2
                }
                yy += px
                row++
            }
        }

        // Horizontal grid (dotted pixels) + y labels
        for (i in 0..3) {
            val v = lo + (hi - lo) * i / 3.0
            val y = snap(yOf(v))
            var xx = leftPad
            while (xx < leftPad + w) {
                drawRect(Hairline, Offset(xx, y), Size(px, px * 0.6f))
                xx += px * 3
            }
            val label = measurer.measure(formatValue(metric, v), labelStyle)
            drawText(label, topLeft = Offset(leftPad - label.size.width - 4.dp.toPx(), y - label.size.height / 2f))
        }

        // Dithered fill under the line + pixel-stepped line
        val coords = points.map { Offset(xOf(it.millis), yOf(it.value)) }
        for (i in 0 until coords.size - 1) {
            val a = coords[i]
            val b = coords[i + 1]
            val steps = (abs(b.x - a.x).coerceAtLeast(abs(b.y - a.y)) / px).roundToInt().coerceAtLeast(1)
            for (s in 0..steps) {
                val t = s / steps.toFloat()
                val x = snap(a.x + (b.x - a.x) * t)
                val y = snap(a.y + (b.y - a.y) * t)
                // fill column every other pixel for a dither look
                if ((x / px).roundToInt() % 2 == 0) {
                    var fy = y + px * 2
                    while (fy < topPad + h) {
                        if (((fy / px).roundToInt() % 2) == 0) drawRect(accent.copy(alpha = 0.12f), Offset(x, fy), Size(px, px))
                        fy += px
                    }
                }
                drawRect(accent, Offset(x, y), Size(px, px))
                drawRect(accent, Offset(x, y + px * 0.5f), Size(px, px))
            }
        }

        // Points
        coords.forEachIndexed { i, c ->
            val isLast = i == coords.lastIndex
            val isSel = i == selectedIndex
            val big = isLast || isSel
            val s = if (big) px * 3 else px * 2
            val x = snap(c.x) - s / 2f + px / 2f
            val y = snap(c.y) - s / 2f + px / 2f
            drawRect(accent, Offset(x - px * 0.5f, y - px * 0.5f), Size(s + px, s + px))
            drawRect(if (big) Color.White else accent, Offset(x + px * 0.5f, y + px * 0.5f), Size(s - px, s - px))
        }

        // Selection guide
        selectedIndex?.let { i ->
            val c = coords.getOrNull(i) ?: return@let
            var yy = topPad
            while (yy < topPad + h) {
                drawRect(MeadowInk.copy(alpha = 0.5f), Offset(snap(c.x), yy), Size(px * 0.6f, px))
                yy += px * 2
            }
        }
    }
}

/** Every OKOK metric with its range bar, change vs the previous weigh-in and a link to its chart. */
@Composable
fun BodyMetricsCard(report: BodyReport, previous: BodyReport?, onChart: (BodyMetricKey) -> Unit) {
    PixelCard {
        report.metrics.forEachIndexed { i, metric ->
            if (i > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Hairline)
                )
            }
            BodyMetricRow(
                metric = metric,
                previous = previous?.get(metric.key),
                onChart = { onChart(metric.key) }
            )
        }
    }
}
