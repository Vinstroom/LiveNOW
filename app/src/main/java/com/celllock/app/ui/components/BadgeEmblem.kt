package com.celllock.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.celllock.app.domain.model.BadgeCategory
import com.celllock.app.domain.model.BadgeTier
import kotlin.math.PI
import kotlin.math.sin

val BadgeCategory.icon: ImageVector
    get() = when (this) {
        BadgeCategory.FOCUS -> Icons.Rounded.SelfImprovement
        BadgeCategory.RESIST -> Icons.Rounded.Shield
        BadgeCategory.STREAK -> Icons.Rounded.LocalFireDepartment
        BadgeCategory.TASKS -> Icons.Rounded.TaskAlt
        BadgeCategory.REMINDERS -> Icons.Rounded.Alarm
        BadgeCategory.BODY -> Icons.Rounded.MonitorWeight
        BadgeCategory.MINDFUL -> Icons.Rounded.Spa
        BadgeCategory.NUTRITION -> Icons.Rounded.Restaurant
        BadgeCategory.LEVEL -> Icons.Rounded.Star
    }

val BadgeTier.dark: Color get() = Color(darkColor)
val BadgeTier.light: Color get() = Color(lightColor)

/** Trim / highlight metal of each rank (Retador gets gold on blue, Gran Maestro fire…). */
val BadgeTier.accent: Color
    get() = when (this) {
        BadgeTier.IRON -> Color(0xFFCFC4BD)
        BadgeTier.BRONZE -> Color(0xFFFFD2A8)
        BadgeTier.SILVER -> Color(0xFFFFFFFF)
        BadgeTier.GOLD -> Color(0xFFFFF4C2)
        BadgeTier.PLATINUM -> Color(0xFFDDFFF8)
        BadgeTier.EMERALD -> Color(0xFFD4FFE9)
        BadgeTier.DIAMOND -> Color(0xFFEFF5FF)
        BadgeTier.MASTER -> Color(0xFFF6D9FF)
        BadgeTier.GRANDMASTER -> Color(0xFFFFC46B)
        BadgeTier.CHALLENGER -> Color(0xFFFFD86B)
    }

private val ChallengerGold = Color(0xFFF2C14E)
private val ChallengerGoldDark = Color(0xFF8A5A0B)
private val LockedDark = Color(0xFFA9ADB3)
private val LockedLight = Color(0xFFE9EBEE)

/**
 * League-style rank crest. Every rank has its own silhouette and ornaments:
 *  Hierro riveted plate · Bronce studded shield · Plata small wings · Oro wings + crown ·
 *  Platino blade wings · Esmeralda leaf wings + emerald · Diamante crystal shards + sparkles ·
 *  Maestro aura · Gran Maestro flames · Retador golden sunburst.
 * Unlocked crests get a metallic shine that sweeps across ([animated]).
 *
 * @param tier null draws a grey, locked crest.
 */
@Composable
fun BadgeEmblem(
    tier: BadgeTier?,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    icon: ImageVector? = null,
    showNumeral: Boolean = true,
    animated: Boolean = true
) {
    val level = tier?.level ?: 0
    val time = if (animated && tier != null) {
        val transition = rememberInfiniteTransition(label = "badge")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(4_000, easing = LinearEasing), RepeatMode.Restart),
            label = "badge_time"
        ).value
    } else 0.18f

    val dark = tier?.dark ?: LockedDark
    val light = tier?.light ?: LockedLight
    val accent = tier?.accent ?: Color.White

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCrest(level, dark, light, accent, time, shimmer = animated && tier != null)
        }
        if (icon != null) {
            Icon(
                imageVector = if (tier == null) Icons.Rounded.Lock else icon,
                contentDescription = null,
                tint = if (tier == null) Color.White.copy(alpha = 0.95f) else Color.White,
                modifier = Modifier
                    .size(size * if (tier == null) 0.22f else 0.27f)
                    .offset(y = size * 0.035f)
            )
        }
        if (showNumeral && tier != null) {
            val fontSize = with(LocalDensity.current) { (size * 0.105f).toSp() }
            Text(
                text = tier.roman,
                textAlign = TextAlign.Center,
                style = TextStyle(fontWeight = FontWeight.Black, fontSize = fontSize, lineHeight = fontSize),
                color = dark,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = -size * 0.075f)
            )
        }
    }
}

// --------------------------------------------------------------------------------------------
// Drawing (unit space: s = size, everything expressed as fractions of it)
// --------------------------------------------------------------------------------------------

private fun DrawScope.drawCrest(level: Int, dark: Color, light: Color, accent: Color, time: Float, shimmer: Boolean) {
    val s = size.minDimension
    val center = Offset(0.5f * s, 0.52f * s)
    val wave = (time * 2f * PI).toFloat()

    // 1. Aura (Maestro+)
    if (level >= 8) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(light.copy(alpha = 0.85f), light.copy(alpha = 0.25f), light.copy(alpha = 0f)),
                center = center,
                radius = s * 0.5f
            ),
            radius = s * 0.5f,
            center = center
        )
        rotate(degrees = time * 360f / 3f, pivot = center) {
            val rays = if (level >= 10) 16 else 12
            for (i in 0 until rays) {
                rotate(degrees = i * 360f / rays, pivot = center) {
                    val ray = Path().apply {
                        moveTo(center.x - s * 0.018f, center.y - s * 0.3f)
                        lineTo(center.x, center.y - s * if (i % 2 == 0) 0.5f else 0.43f)
                        lineTo(center.x + s * 0.018f, center.y - s * 0.3f)
                        close()
                    }
                    drawPath(ray, accent.copy(alpha = 0.55f))
                }
            }
        }
    }

    // 2. Flames behind (Gran Maestro) / sunburst (Retador)
    if (level == 9) drawFlames(s, time, accent, dark)
    if (level >= 10) drawSunburst(s, accent)

    // 3. Wings
    if (level >= 3) drawWings(level, s, dark, light, accent, wave)

    // 4. Crown
    if (level >= 4) drawCrown(level, s, dark, light, accent)

    // 5. Body
    val body = shieldPath(level, s)
    drawPath(
        body,
        brush = Brush.linearGradient(
            0f to accent,
            0.35f to light,
            0.75f to dark,
            1f to dark.darken(0.25f),
            start = Offset(0.25f * s, 0.18f * s),
            end = Offset(0.75f * s, 0.95f * s)
        )
    )
    drawPath(body, color = dark.darken(0.35f), style = Stroke(width = s * 0.034f, join = StrokeJoin.Round))
    drawPath(body, color = accent.copy(alpha = 0.9f), style = Stroke(width = s * 0.012f, join = StrokeJoin.Round))

    // 6. Inner panel (depth for the icon)
    scale(scale = 0.68f, pivot = Offset(0.5f * s, 0.54f * s)) {
        val panel = shieldPath(level, s)
        drawPath(
            panel,
            brush = Brush.radialGradient(
                listOf(dark.darken(0.05f), dark.darken(0.45f)),
                center = Offset(0.5f * s, 0.45f * s),
                radius = s * 0.45f
            )
        )
        drawPath(panel, color = accent.copy(alpha = 0.55f), style = Stroke(width = s * 0.02f))
    }

    // 7. Rivets (Hierro) / studs (Bronce)
    if (level in 1..2) {
        val studs = if (level == 1) {
            listOf(0.33f to 0.31f, 0.67f to 0.31f, 0.3f to 0.66f, 0.7f to 0.66f)
        } else {
            listOf(0.5f to 0.24f, 0.29f to 0.45f, 0.71f to 0.45f)
        }
        studs.forEach { (x, y) ->
            drawCircle(dark.darken(0.4f), radius = s * 0.026f, center = Offset(x * s, y * s))
            drawCircle(accent, radius = s * 0.016f, center = Offset(x * s - s * 0.004f, y * s - s * 0.004f))
        }
    }

    // 8. Metallic shine
    clipPath(body) {
        val sweep = if (shimmer) -0.7f + 2.4f * time else 0.15f
        translate(left = sweep * s) {
            val band = Path().apply {
                moveTo(0.1f * s, 0f)
                lineTo(0.26f * s, 0f)
                lineTo(-0.04f * s, s)
                lineTo(-0.2f * s, s)
                close()
            }
            drawPath(
                band,
                brush = Brush.horizontalGradient(
                    listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0f)),
                    startX = -0.2f * s,
                    endX = 0.26f * s
                )
            )
        }
        // Soft top highlight
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0f)),
                center = Offset(0.38f * s, 0.26f * s),
                radius = s * 0.25f
            ),
            radius = s * 0.25f,
            center = Offset(0.38f * s, 0.26f * s)
        )
    }

    // 9. Gem (Esmeralda+)
    if (level >= 6) drawGem(level, s, dark, light, accent)

    // 10. Numeral ribbon
    if (level >= 1) drawRibbon(s, dark, accent)

    // 11. Sparkles (Diamante+)
    if (level >= 7) {
        val spots = listOf(
            Triple(0.14f, 0.2f, 0f), Triple(0.88f, 0.26f, 0.3f), Triple(0.1f, 0.7f, 0.55f),
            Triple(0.9f, 0.72f, 0.8f), Triple(0.5f, 0.04f, 0.15f), Triple(0.78f, 0.06f, 0.65f)
        )
        spots.forEach { (x, y, phase) ->
            val pulse = ((sin((time + phase) * 2f * PI) + 1f) / 2f).toFloat()
            drawSparkle(Offset(x * s, y * s), s * (0.025f + 0.035f * pulse), Color.White.copy(alpha = 0.35f + 0.65f * pulse))
        }
    }
}

/** Different silhouettes per rank group. */
private fun shieldPath(level: Int, s: Float): Path = Path().apply {
    when {
        level <= 1 -> { // Hierro: plain hex plate
            moveTo(0.3f * s, 0.24f * s)
            lineTo(0.7f * s, 0.24f * s)
            lineTo(0.76f * s, 0.4f * s)
            lineTo(0.7f * s, 0.74f * s)
            lineTo(0.5f * s, 0.9f * s)
            lineTo(0.3f * s, 0.74f * s)
            lineTo(0.24f * s, 0.4f * s)
            close()
        }
        level <= 4 -> { // Bronce–Oro: heater shield
            moveTo(0.25f * s, 0.24f * s)
            quadraticBezierTo(0.5f * s, 0.16f * s, 0.75f * s, 0.24f * s)
            lineTo(0.75f * s, 0.55f * s)
            quadraticBezierTo(0.73f * s, 0.78f * s, 0.5f * s, 0.92f * s)
            quadraticBezierTo(0.27f * s, 0.78f * s, 0.25f * s, 0.55f * s)
            close()
        }
        level <= 6 -> { // Platino–Esmeralda: crest with a raised center
            moveTo(0.25f * s, 0.27f * s)
            lineTo(0.42f * s, 0.22f * s)
            lineTo(0.5f * s, 0.14f * s)
            lineTo(0.58f * s, 0.22f * s)
            lineTo(0.75f * s, 0.27f * s)
            lineTo(0.74f * s, 0.58f * s)
            quadraticBezierTo(0.7f * s, 0.8f * s, 0.5f * s, 0.93f * s)
            quadraticBezierTo(0.3f * s, 0.8f * s, 0.26f * s, 0.58f * s)
            close()
        }
        else -> { // Diamante+: faceted, wide shoulders, long point
            moveTo(0.5f * s, 0.13f * s)
            lineTo(0.66f * s, 0.2f * s)
            lineTo(0.79f * s, 0.32f * s)
            lineTo(0.74f * s, 0.6f * s)
            lineTo(0.5f * s, 0.95f * s)
            lineTo(0.26f * s, 0.6f * s)
            lineTo(0.21f * s, 0.32f * s)
            lineTo(0.34f * s, 0.2f * s)
            close()
        }
    }
}

/** One wing (left side); mirrored for the right. Shape depends on the rank. */
private fun DrawScope.drawWings(level: Int, s: Float, bodyDark: Color, bodyLight: Color, accent: Color, wave: Float) {
    // Retador: golden wings over the blue crest.
    val dark = if (level >= 10) ChallengerGoldDark else bodyDark
    val light = if (level >= 10) ChallengerGold else bodyLight
    val pivot = Offset(0.29f * s, 0.44f * s)
    data class Feather(val angle: Float, val length: Float, val width: Float)
    val feathers = when (level) {
        3 -> listOf(Feather(20f, 0.23f, 0.07f), Feather(44f, 0.17f, 0.06f))
        4 -> listOf(Feather(14f, 0.27f, 0.07f), Feather(40f, 0.23f, 0.065f))
        5 -> listOf(Feather(8f, 0.29f, 0.06f), Feather(32f, 0.27f, 0.06f), Feather(56f, 0.2f, 0.05f))
        6 -> listOf(Feather(6f, 0.28f, 0.07f), Feather(30f, 0.29f, 0.07f), Feather(56f, 0.23f, 0.065f))
        7 -> listOf(Feather(4f, 0.29f, 0.075f), Feather(28f, 0.31f, 0.075f), Feather(54f, 0.25f, 0.065f))
        else -> listOf(
            Feather(-2f, 0.27f, 0.065f), Feather(18f, 0.31f, 0.07f),
            Feather(38f, 0.31f, 0.07f), Feather(60f, 0.25f, 0.06f)
        )
    }
    val flap = if (level >= 8) sin(wave) * 3f else 0f
    for (mirror in listOf(false, true)) {
        scale(scaleX = if (mirror) -1f else 1f, scaleY = 1f, pivot = Offset(0.5f * s, 0.5f * s)) {
            feathers.reversed().forEach { f ->
                rotate(degrees = f.angle + flap, pivot = pivot) {
                    val tip = Offset(pivot.x - f.length * s, pivot.y)
                    val w = f.width * s
                    val path = Path().apply {
                        moveTo(pivot.x, pivot.y)
                        when (level) {
                            5 -> { // blade
                                lineTo(tip.x, tip.y - w * 0.3f)
                                lineTo(pivot.x - f.length * s * 0.55f, pivot.y + w * 0.9f)
                            }
                            7 -> { // crystal shard
                                lineTo(pivot.x - f.length * s * 0.55f, pivot.y - w)
                                lineTo(tip.x, tip.y)
                                lineTo(pivot.x - f.length * s * 0.45f, pivot.y + w * 0.8f)
                            }
                            6 -> { // leaf
                                quadraticBezierTo(pivot.x - f.length * s * 0.5f, pivot.y - w * 1.6f, tip.x, tip.y)
                                quadraticBezierTo(pivot.x - f.length * s * 0.5f, pivot.y + w * 1.4f, pivot.x, pivot.y)
                            }
                            else -> { // feather
                                quadraticBezierTo(pivot.x - f.length * s * 0.45f, pivot.y - w * 1.3f, tip.x, tip.y)
                                quadraticBezierTo(pivot.x - f.length * s * 0.6f, pivot.y + w * 0.9f, pivot.x, pivot.y + w * 0.4f)
                            }
                        }
                        close()
                    }
                    drawPath(path, brush = Brush.linearGradient(listOf(accent, light, dark), start = tip, end = pivot))
                    drawPath(path, color = dark.darken(0.3f), style = Stroke(width = s * 0.012f, join = StrokeJoin.Round))
                    // Midrib / facet line
                    drawLine(
                        color = accent.copy(alpha = 0.7f),
                        start = Offset(pivot.x - f.length * s * 0.15f, pivot.y),
                        end = Offset(tip.x + f.length * s * 0.12f, tip.y - if (level == 7) w * 0.3f else 0f),
                        strokeWidth = s * 0.008f
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawCrown(level: Int, s: Float, bodyDark: Color, bodyLight: Color, accent: Color) {
    val dark = if (level >= 10) ChallengerGoldDark else bodyDark
    val light = if (level >= 10) ChallengerGold else bodyLight
    val spikes = when {
        level >= 7 -> 5
        else -> 3
    }
    val baseY = when {
        level >= 7 -> 0.22f
        level >= 5 -> 0.25f
        else -> 0.22f
    }
    for (i in 0 until spikes) {
        val t = i / (spikes - 1f)
        val cx = 0.34f + t * 0.32f
        val middle = i == spikes / 2
        val tall = if (middle) 0.17f else if (spikes == 5 && (i == 1 || i == 3)) 0.13f else 0.1f
        val half = if (spikes == 5) 0.035f else 0.045f
        val spike = Path().apply {
            moveTo((cx - half) * s, baseY * s)
            lineTo(cx * s, (baseY - tall) * s)
            lineTo((cx + half) * s, baseY * s)
            close()
        }
        drawPath(spike, brush = Brush.verticalGradient(listOf(accent, light, dark), startY = (baseY - tall) * s, endY = baseY * s))
        drawPath(spike, color = dark.darken(0.3f), style = Stroke(width = s * 0.01f, join = StrokeJoin.Round))
        if (level == 4) {
            drawCircle(accent, radius = s * 0.02f, center = Offset(cx * s, (baseY - tall) * s))
        }
    }
}

private fun DrawScope.drawGem(level: Int, s: Float, dark: Color, light: Color, accent: Color) {
    val c = Offset(0.5f * s, if (level >= 7) 0.2f * s else 0.2f * s)
    val r = s * if (level >= 9) 0.07f else 0.058f
    val gemColor = when (level) {
        6 -> Color(0xFF19C37D)
        else -> light
    }
    val gem = Path().apply {
        moveTo(c.x, c.y - r)
        lineTo(c.x + r * 0.8f, c.y - r * 0.15f)
        lineTo(c.x, c.y + r)
        lineTo(c.x - r * 0.8f, c.y - r * 0.15f)
        close()
    }
    drawPath(gem, brush = Brush.linearGradient(listOf(Color.White, gemColor, dark), start = Offset(c.x - r, c.y - r), end = Offset(c.x + r, c.y + r)))
    drawPath(gem, color = dark.darken(0.4f), style = Stroke(width = s * 0.01f, join = StrokeJoin.Round))
    drawLine(accent.copy(alpha = 0.8f), Offset(c.x - r * 0.8f, c.y - r * 0.15f), Offset(c.x + r * 0.8f, c.y - r * 0.15f), strokeWidth = s * 0.006f)
    drawSparkle(Offset(c.x - r * 0.3f, c.y - r * 0.4f), r * 0.45f, Color.White.copy(alpha = 0.9f))
}

private fun DrawScope.drawRibbon(s: Float, dark: Color, accent: Color) {
    val top = 0.8f * s
    val bottom = 0.92f * s
    // Folded tails
    for (side in listOf(-1f, 1f)) {
        val tail = Path().apply {
            moveTo(0.5f * s + side * 0.2f * s, top + 0.02f * s)
            lineTo(0.5f * s + side * 0.3f * s, top + 0.02f * s)
            lineTo(0.5f * s + side * 0.26f * s, (top + bottom) / 2f + 0.02f * s)
            lineTo(0.5f * s + side * 0.3f * s, bottom + 0.02f * s)
            lineTo(0.5f * s + side * 0.2f * s, bottom + 0.02f * s)
            close()
        }
        drawPath(tail, dark.darken(0.2f))
    }
    val ribbon = Path().apply {
        moveTo(0.27f * s, top)
        lineTo(0.73f * s, top)
        lineTo(0.7f * s, bottom)
        lineTo(0.3f * s, bottom)
        close()
    }
    drawPath(ribbon, brush = Brush.verticalGradient(listOf(Color.White, accent), startY = top, endY = bottom))
    drawPath(ribbon, color = dark.darken(0.2f), style = Stroke(width = s * 0.012f, join = StrokeJoin.Round))
}

private fun DrawScope.drawFlames(s: Float, time: Float, accent: Color, dark: Color) {
    val tongues = 7
    for (i in 0 until tongues) {
        val t = i / (tongues - 1f)
        val x = 0.2f + t * 0.6f
        val flicker = sin((time * 2f * PI + i * 1.3f)).toFloat()
        val height = 0.3f + (if (i == tongues / 2) 0.12f else 0f) + 0.04f * flicker
        val baseY = 0.42f
        val flame = Path().apply {
            moveTo((x - 0.07f) * s, baseY * s)
            quadraticBezierTo((x - 0.06f + 0.02f * flicker) * s, (baseY - height * 0.6f) * s, (x + 0.01f * flicker) * s, (baseY - height) * s)
            quadraticBezierTo((x + 0.07f) * s, (baseY - height * 0.5f) * s, (x + 0.07f) * s, baseY * s)
            close()
        }
        drawPath(flame, brush = Brush.verticalGradient(listOf(Color(0xFFFFF1A8), accent, dark), startY = (baseY - height) * s, endY = baseY * s))
    }
}

private fun DrawScope.drawSunburst(s: Float, accent: Color) {
    val c = Offset(0.5f * s, 0.42f * s)
    for (i in 0 until 11) {
        val angle = -170f + i * 16f
        rotate(degrees = angle + 90f, pivot = c) {
            val ray = Path().apply {
                moveTo(c.x - s * 0.03f, c.y)
                lineTo(c.x, c.y - s * if (i % 2 == 0) 0.4f else 0.33f)
                lineTo(c.x + s * 0.03f, c.y)
                close()
            }
            drawPath(ray, brush = Brush.verticalGradient(listOf(Color.White, accent), startY = c.y - s * 0.4f, endY = c.y))
        }
    }
}

private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticBezierTo(center.x, center.y, center.x + radius, center.y)
        quadraticBezierTo(center.x, center.y, center.x, center.y + radius)
        quadraticBezierTo(center.x, center.y, center.x - radius, center.y)
        quadraticBezierTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path, color)
}

private fun Color.darken(amount: Float): Color = Color(
    red = red * (1f - amount),
    green = green * (1f - amount),
    blue = blue * (1f - amount),
    alpha = alpha
)
