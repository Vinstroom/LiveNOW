package com.celllock.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.getValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperWhite
import kotlin.math.ceil
import kotlin.math.floor

/** Same dithered ASCII sky & meadow card as the Home level card. */
@Composable
fun PixelSkyCard(
    modifier: Modifier = Modifier,
    horizon: Float = 0.7f,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
    ) {
        AsciiSkyBackdrop(modifier = Modifier.matchParentSize(), horizon = horizon)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            content = content
        )
    }
}

val SkyHeadlineShadow = Shadow(color = Color(0x55000000), offset = Offset(0f, 2f), blurRadius = 6f)

/** Big white number with the Home card's soft drop shadow. */
@Composable
fun SkyHeadline(text: String, fontSize: Int = 40, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = MonoFont,
            fontWeight = FontWeight.Bold,
            fontSize = fontSize.sp,
            shadow = SkyHeadlineShadow
        ),
        color = PaperWhite,
        modifier = modifier
    )
}

/** Dark translucent pill used over the sky ("1240 / 2221 XP"). */
@Composable
fun SkyPill(text: String, modifier: Modifier = Modifier, color: Color = PaperWhite) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.SemiBold),
        color = color,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x40000000))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

/** White chip sitting on the meadow (same as Home's "Racha / Resistidas / Uso hoy"). */
@Composable
fun SkyChip(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = InkPrimary) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xEBFFFFFF))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.SemiBold),
            color = valueColor,
            maxLines = 1
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = InkSecondary, maxLines = 1)
    }
}

/**
 * Progress bar made of square pixels: [fraction] of [segments] cells lit.
 * Values above 1 light every cell in [overColor].
 */
@Composable
fun PixelProgress(
    fraction: Float,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    segments: Int = 24,
    height: Dp = 8.dp,
    overColor: Color = color
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val gap = 2.dp.toPx()
        val cell = (size.width - gap * (segments - 1)) / segments
        val lit = fraction.coerceAtLeast(0f) * segments
        val fill = if (fraction > 1f) overColor else color
        for (i in 0 until segments) {
            val x = i * (cell + gap)
            val partial = (lit - i).coerceIn(0f, 1f)
            drawRect(trackColor, topLeft = Offset(x, 0f), size = Size(cell, size.height))
            if (partial > 0f) {
                drawRect(
                    fill.copy(alpha = fill.alpha * (0.45f + 0.55f * partial)),
                    topLeft = Offset(x, 0f),
                    size = Size(cell, size.height)
                )
            }
        }
    }
}

/**
 * Column chart made of stacked pixel blocks. [values] are 0..1 heights.
 * [colorFor] picks the lit color per column; unlit cells use [trackColor].
 */
@Composable
fun PixelColumns(
    values: List<Float>,
    modifier: Modifier = Modifier,
    height: Dp = 96.dp,
    trackColor: Color = Color(0x14111827),
    columnGap: Dp = 3.dp,
    colorFor: (Int) -> Color
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        if (values.isEmpty()) return@Canvas
        val gap = columnGap.toPx()
        val colW = (size.width - gap * (values.size - 1)) / values.size
        val cellGap = 1.5.dp.toPx()
        val cell = colW.coerceAtMost(14.dp.toPx())
        val rows = floor((size.height + cellGap) / (cell + cellGap)).toInt().coerceAtLeast(1)
        val xPad = (colW - cell) / 2f
        values.forEachIndexed { i, v ->
            val litRows = if (v <= 0f) 0 else ceil(v.coerceIn(0f, 1f) * rows).toInt().coerceAtLeast(1)
            val color = colorFor(i)
            for (r in 0 until rows) {
                val y = size.height - (r + 1) * cell - r * cellGap
                drawRect(
                    color = if (r < litRows) color else trackColor,
                    topLeft = Offset(i * (colW + gap) + xPad, y),
                    size = Size(cell, cell)
                )
            }
        }
    }
}

/** Day labels under a [PixelColumns] chart; tapping selects the column. */
@Composable
fun PixelColumnLabels(
    labels: List<String>,
    selectedIndex: Int?,
    modifier: Modifier = Modifier,
    selectedColor: Color = InkPrimary,
    color: Color = Color(0xFF98A0AC),
    onSelect: ((Int) -> Unit)? = null
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        labels.forEachIndexed { i, label ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFont,
                    fontWeight = if (i == selectedIndex) FontWeight.Bold else FontWeight.Normal
                ),
                color = if (i == selectedIndex) selectedColor else color,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .then(if (onSelect != null) Modifier.clickable { onSelect(i) } else Modifier)
                    .padding(vertical = 2.dp)
            )
        }
    }
}

/** Small uppercase mono section title, like the Home section labels but pixel-flavoured. */
@Composable
fun PixelSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    trailingColor: Color = InkSecondary,
    onTrailingClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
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
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFont,
                    fontWeight = if (onTrailingClick != null) FontWeight.Bold else FontWeight.Normal
                ),
                color = trailingColor,
                modifier = if (onTrailingClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onTrailingClick)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                } else Modifier
            )
        }
    }
    Spacer(modifier = Modifier.height(0.dp))
}

/** Subtle rounded card (the Alimentación meal-card container). */
@Composable
fun PixelCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(com.celllock.app.ui.theme.PaperSubtle)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp),
        content = content
    )
}

/** White stat chip that sits inside a [PixelCard]. */
@Composable
fun PaperStatChip(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = InkPrimary) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(PaperWhite)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.SemiBold),
            color = valueColor,
            maxLines = 1
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = InkSecondary, maxLines = 1)
    }
}

/**
 * Pixel slider with discrete stops, drawn for the sky card: segmented white track,
 * square thumb, labels under each stop. Tap or drag to pick.
 */
@Composable
fun PixelStepSlider(
    options: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    labelFor: (Int) -> String = { it.toString() },
    showLabel: (Int) -> Boolean = { true }
) {
    if (options.size < 2) return
    val labeled = options.withIndex().filter { showLabel(it.value) }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val index = options.indexOf(selected).coerceAtLeast(0)
    val fraction by androidx.compose.animation.core.animateFloatAsState(
        targetValue = index.toFloat() / options.lastIndex,
        label = "pixelSliderThumb"
    )
    val latestSelected by androidx.compose.runtime.rememberUpdatedState(selected)
    val latestOnSelect by androidx.compose.runtime.rememberUpdatedState(onSelect)
    val thumbDp = 26.dp

    fun pick(x: Float, width: Int, thumbPx: Float) {
        val usable = width - thumbPx
        if (usable <= 0f) return
        val i = (((x - thumbPx / 2f) / usable) * options.lastIndex).let { kotlin.math.round(it).toInt() }
            .coerceIn(0, options.lastIndex)
        if (options[i] != latestSelected) {
            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
            latestOnSelect(options[i])
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .pixelSliderInput(options) { x, w, t -> pick(x, w, t) }
        ) {
            val thumb = thumbDp.toPx()
            val usable = size.width - thumb
            val cells = 30
            val gap = 2.dp.toPx()
            val cellW = (usable - gap * (cells - 1)) / cells
            val trackH = 8.dp.toPx()
            val top = (size.height - trackH) / 2f
            for (c in 0 until cells) {
                val x = thumb / 2f + c * (cellW + gap)
                val filled = (c + 0.5f) / cells <= fraction
                drawRect(
                    color = if (filled) Color.White else Color(0x4DFFFFFF),
                    topLeft = Offset(x, top),
                    size = Size(cellW, trackH)
                )
            }
            // stop ticks
            for ((i, _) in labeled) {
                val cx = thumb / 2f + usable * i / options.lastIndex
                drawRect(Color(0x99FFFFFF), Offset(cx - 1.5.dp.toPx(), top - 5.dp.toPx()), Size(3.dp.toPx(), 3.dp.toPx()))
            }
            val cx = thumb / 2f + usable * fraction
            val ty = size.height / 2f - thumb / 2f
            drawRect(Color(0x40000000), Offset(cx - thumb / 2f + 3f, ty + 4f), Size(thumb, thumb))
            drawRect(Color.White, Offset(cx - thumb / 2f, ty), Size(thumb, thumb))
            val inner = thumb * 0.36f
            drawRect(InkPrimary, Offset(cx - inner / 2f, size.height / 2f - inner / 2f), Size(inner, inner))
        }
        androidx.compose.ui.layout.Layout(
            content = {
                labeled.forEach { (i, option) ->
                    Text(
                        text = labelFor(option),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFont,
                            fontWeight = if (i == index) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (i == index) PaperWhite else PaperWhite.copy(alpha = 0.7f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { if (option != selected) latestOnSelect(option) }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { measurables, constraints ->
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            val placeables = measurables.map { it.measure(loose) }
            val width = constraints.maxWidth
            val thumb = thumbDp.roundToPx()
            val usable = width - thumb
            val height = placeables.maxOfOrNull { it.height } ?: 0
            layout(width, height) {
                placeables.forEachIndexed { k, p ->
                    val cx = thumb / 2 + usable * labeled[k].index / options.lastIndex
                    p.placeRelative((cx - p.width / 2).coerceIn(0, (width - p.width).coerceAtLeast(0)), 0)
                }
            }
        }
    }
}

private fun Modifier.pixelSliderInput(
    key: Any,
    onPick: (x: Float, width: Int, thumbPx: Float) -> Unit
): Modifier = this
    .pointerInput(key) {
        detectTapGestures { onPick(it.x, size.width, 26.dp.toPx()) }
    }
    .pointerInput(key) {
        detectHorizontalDragGestures { change, _ ->
            change.consume()
            onPick(change.position.x, size.width, 26.dp.toPx())
        }
    }

/** White action block that sits on the sky meadow: dark pixel tile + mono label + chevron. */
@Composable
fun SkyActionBlock(
    title: String,
    subtitle: String?,
    glyph: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(if (enabled) 0xF2FFFFFF else 0x99FFFFFF))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(InkPrimary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = glyph,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFF9FE0B5)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                color = InkPrimary,
                maxLines = 1
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                    color = com.celllock.app.ui.theme.InkMuted,
                    maxLines = 1
                )
            }
        }
        Text(text = "›", style = MaterialTheme.typography.titleLarge, color = com.celllock.app.ui.theme.InkMuted)
    }
}
