package com.celllock.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.LocalFireDepartment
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.celllock.app.domain.model.BadgeCategory
import com.celllock.app.domain.model.BadgeTier
import com.celllock.app.ui.theme.MonoFont

val BadgeCategory.icon: ImageVector
    get() = when (this) {
        BadgeCategory.FOCUS -> Icons.Rounded.SelfImprovement
        BadgeCategory.RESIST -> Icons.Rounded.Shield
        BadgeCategory.STREAK -> Icons.Rounded.LocalFireDepartment
        BadgeCategory.TASKS -> Icons.Rounded.TaskAlt
        BadgeCategory.REMINDERS -> Icons.Rounded.Alarm
        BadgeCategory.BODY -> Icons.Rounded.MonitorWeight
        BadgeCategory.MINDFUL -> Icons.Rounded.Spa
        BadgeCategory.LEVEL -> Icons.Rounded.Star
    }

val BadgeTier.dark: Color get() = Color(darkColor)
val BadgeTier.light: Color get() = Color(lightColor)

private val LockedDark = Color(0xFFB9B9B9)
private val LockedLight = Color(0xFFEDEDED)

/**
 * A League-style rank emblem. The crest grows with the rank: wings from Plata, a crown from
 * Platino, a gem from Diamante and a glowing aura from Maestro up.
 *
 * @param tier null draws a grey, locked emblem.
 * @param icon category glyph in the middle (null for the overall rank).
 */
@Composable
fun BadgeEmblem(
    tier: BadgeTier?,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    icon: ImageVector? = null,
    showNumeral: Boolean = true
) {
    val dark = tier?.dark ?: LockedDark
    val light = tier?.light ?: LockedLight
    val level = tier?.level ?: 0

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawEmblem(level = level, dark = dark, light = light)
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (tier == null) Color.White.copy(alpha = 0.9f) else Color.White,
                modifier = Modifier
                    .size(size * 0.3f)
                    .offset(y = -size * 0.02f)
            )
        }
        if (showNumeral && tier != null) {
            val fontSize = with(LocalDensity.current) { (size * 0.13f).toSp() }
            Text(
                text = tier.roman,
                style = TextStyle(fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = fontSize),
                color = dark,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = -size * 0.085f)
            )
        }
    }
}

private fun DrawScope.drawEmblem(level: Int, dark: Color, light: Color) {
    val s = size.minDimension
    fun p(x: Float, y: Float) = Offset(x * s, y * s)

    // Aura (Maestro+)
    if (level >= 8) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(light.copy(alpha = 0.75f), light.copy(alpha = 0f)),
                center = p(0.5f, 0.48f),
                radius = s * 0.52f
            ),
            radius = s * 0.52f,
            center = p(0.5f, 0.48f)
        )
        // Rays
        for (i in 0 until 12) {
            rotate(degrees = i * 30f, pivot = p(0.5f, 0.48f)) {
                drawLine(
                    color = light.copy(alpha = 0.45f),
                    start = p(0.5f, 0.06f),
                    end = p(0.5f, 0.16f),
                    strokeWidth = s * 0.018f
                )
            }
        }
    }

    // Wings (Plata+), more feathers with each rank
    if (level >= 3) {
        val feathers = when {
            level >= 7 -> 3
            level >= 5 -> 2
            else -> 1
        }
        for (side in listOf(-1f, 1f)) {
            for (f in 0 until feathers) {
                val spread = 0.08f * f
                val wing = Path().apply {
                    moveTo(0.5f * s + side * 0.18f * s, (0.34f + spread * 0.6f) * s)
                    quadraticBezierTo(
                        0.5f * s + side * (0.42f + spread) * s, (0.20f + spread) * s,
                        0.5f * s + side * (0.47f + spread * 0.4f) * s, (0.10f + spread * 1.6f) * s
                    )
                    quadraticBezierTo(
                        0.5f * s + side * (0.40f + spread * 0.5f) * s, (0.40f + spread) * s,
                        0.5f * s + side * 0.20f * s, (0.56f + spread * 0.4f) * s
                    )
                    close()
                }
                drawPath(wing, brush = Brush.verticalGradient(listOf(light, dark), startY = 0.1f * s, endY = 0.6f * s))
                drawPath(wing, color = dark.copy(alpha = 0.6f), style = Stroke(width = s * 0.012f))
            }
        }
    }

    // Crown spikes (Platino+)
    if (level >= 5) {
        val spikes = if (level >= 8) 5 else 3
        for (i in 0 until spikes) {
            val t = if (spikes == 1) 0.5f else i / (spikes - 1f)
            val cx = 0.32f + t * 0.36f
            val tall = if (i == spikes / 2) 0.15f else 0.1f
            val spike = Path().apply {
                moveTo((cx - 0.05f) * s, 0.22f * s)
                lineTo(cx * s, (0.22f - tall) * s)
                lineTo((cx + 0.05f) * s, 0.22f * s)
                close()
            }
            drawPath(spike, brush = Brush.verticalGradient(listOf(light, dark), startY = 0.05f * s, endY = 0.22f * s))
        }
    }

    // Shield
    val shield = shieldPath(s)
    drawPath(
        shield,
        brush = Brush.linearGradient(listOf(light, dark, dark), start = p(0.3f, 0.18f), end = p(0.7f, 0.92f))
    )
    drawPath(shield, color = light, style = Stroke(width = s * 0.03f))
    scale(scale = 0.8f, pivot = p(0.5f, 0.52f)) {
        drawPath(shieldPath(s), color = Color.Black.copy(alpha = 0.16f), style = Stroke(width = s * 0.02f))
    }
    // Shine
    val shine = Path().apply {
        moveTo(0.28f * s, 0.24f * s)
        lineTo(0.5f * s, 0.24f * s)
        lineTo(0.3f * s, 0.6f * s)
        close()
    }
    drawPath(shine, color = Color.White.copy(alpha = 0.16f))

    // Ribbon for the numeral
    if (level >= 1) {
        val ribbon = Path().apply {
            moveTo(0.3f * s, 0.78f * s)
            lineTo(0.7f * s, 0.78f * s)
            lineTo(0.66f * s, 0.9f * s)
            lineTo(0.34f * s, 0.9f * s)
            close()
        }
        drawPath(ribbon, color = Color.White.copy(alpha = 0.95f))
        drawPath(ribbon, color = dark, style = Stroke(width = s * 0.012f))
    }

    // Gem on top (Diamante+)
    if (level >= 7) {
        val gem = Path().apply {
            moveTo(0.5f * s, 0.12f * s)
            lineTo(0.56f * s, 0.2f * s)
            lineTo(0.5f * s, 0.28f * s)
            lineTo(0.44f * s, 0.2f * s)
            close()
        }
        drawPath(gem, brush = Brush.verticalGradient(listOf(Color.White, light), startY = 0.12f * s, endY = 0.28f * s))
        drawPath(gem, color = dark, style = Stroke(width = s * 0.01f))
    }
}

private fun shieldPath(s: Float): Path = Path().apply {
    moveTo(0.24f * s, 0.24f * s)
    quadraticBezierTo(0.5f * s, 0.17f * s, 0.76f * s, 0.24f * s)
    lineTo(0.76f * s, 0.56f * s)
    quadraticBezierTo(0.74f * s, 0.78f * s, 0.5f * s, 0.92f * s)
    quadraticBezierTo(0.26f * s, 0.78f * s, 0.24f * s, 0.56f * s)
    close()
}
