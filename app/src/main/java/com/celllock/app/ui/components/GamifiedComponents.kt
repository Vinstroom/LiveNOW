package com.celllock.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.celllock.app.ui.theme.BrandVermilion
import com.celllock.app.ui.theme.Hairline
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperHover
import com.celllock.app.ui.theme.PaperSubtle
import com.celllock.app.ui.theme.StatusLiveGreen
import java.util.Locale

/**
 * Quiet monospace XP label — no loud glowing pills.
 */
@Composable
fun QuietXpTag(
    xp: Int,
    modifier: Modifier = Modifier,
    color: Color = InkMuted
) {
    Text(
        text = "+${xp} XP",
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
        color = color,
        modifier = modifier
    )
}

/**
 * Quiet Grove-style slash status tag (e.g., "/ACTIVA", "/LISTO").
 */
@Composable
fun SlashTag(
    text: String,
    color: Color = StatusLiveGreen,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = MonoFont,
            fontWeight = FontWeight.SemiBold
        ),
        color = color,
        modifier = modifier
    )
}

/**
 * Ultra-clean thin linear progress track.
 */
@Composable
fun CleanProgressTrack(
    progress: Float,
    color: Color = InkPrimary,
    trackColor: Color = PaperHover,
    height: Dp = 4.dp,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "clean_progress"
    )
    val shape = RoundedCornerShape(height / 2)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(trackColor)
    ) {
        if (animatedProgress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .height(height)
                    .clip(shape)
                    .background(color)
            )
        }
    }
}

/**
 * Compact 18–22dp ring indicator (inspired by Grove's bottom usage ring).
 */
@Composable
fun MiniProgressRing(
    progress: Float,
    color: Color = BrandVermilion,
    trackColor: Color = Hairline,
    size: Dp = 18.dp,
    strokeWidth: Dp = 2.5.dp,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    Canvas(modifier = modifier.size(size)) {
        val strokePx = strokeWidth.toPx()
        val inset = strokePx / 2f
        val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
        val topLeft = Offset(inset, inset)
        drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
        val sweep = 360f * clamped
        if (sweep > 0f) {
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
    }
}

/**
 * Minimal editorial countdown ring for the Lock Gate timed messages.
 */
@Composable
fun CountdownRing(
    remainingSeconds: Int,
    totalSeconds: Int,
    modifier: Modifier = Modifier,
    size: Dp = 132.dp
) {
    val safeTotal = totalSeconds.coerceAtLeast(1)
    val safeRemaining = remainingSeconds.coerceIn(0, safeTotal)
    val targetFraction = safeRemaining.toFloat() / safeTotal.toFloat()
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "countdown_ring"
    )
    val strokeColor = if (safeRemaining == 0) StatusLiveGreen else InkPrimary

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 4.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = Hairline,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            val sweep = 360f * animatedFraction
            if (sweep > 0f) {
                drawArc(
                    color = strokeColor,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = formatDuration(safeRemaining.toLong()),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = MonoFont,
                    fontSize = (size.value * 0.21f).sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (safeRemaining == 0) StatusLiveGreen else InkPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (safeRemaining == 0) "listo" else "esperá",
                style = MaterialTheme.typography.bodySmall,
                color = if (safeRemaining == 0) StatusLiveGreen else InkMuted
            )
        }
    }
}

/**
 * Quiet flat section label (like "Spaces" in Grove) with optional right action.
 */
@Composable
fun QuietSectionLabel(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 20.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = InkMuted
        )
        trailing?.invoke()
    }
}

@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = Hairline
    )
}

@Composable
fun QuietEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = InkPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = InkSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(10.dp))
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = BrandVermilion
                )
            }
        }
    }
}

/**
 * Crisp 28dp Vermilion brand emblem matching the Grove mark proportions.
 */
@Composable
fun CellLockMark(
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f))
            .background(BrandVermilion),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.56f)) {
            val stroke = (this.size.width * 0.16f).coerceAtLeast(2f)
            val w = this.size.width
            val h = this.size.height
            // Minimal geometric padlock / cell emblem
            drawArc(
                color = Color.White,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(w * 0.24f, h * 0.06f),
                size = Size(w * 0.52f, h * 0.52f),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(w * 0.14f, h * 0.44f),
                size = Size(w * 0.72f, h * 0.50f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.14f, w * 0.14f)
            )
        }
    }
}

@Composable
fun BrandPill(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = PaperSubtle,
    contentColor: Color = InkPrimary
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

fun formatDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    return if (safe >= 3600L) {
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        if (minutes == 0L) "${hours}h" else "${hours}h ${minutes}m"
    } else {
        val minutes = safe / 60L
        val secs = safe % 60L
        String.format(Locale.getDefault(), "%02d:%02d", minutes, secs)
    }
}

fun formatMinutesShort(minutes: Int): String {
    val safe = minutes.coerceAtLeast(0)
    return when {
        safe < 60 -> "${safe}m"
        safe % 60 == 0 -> "${safe / 60}h"
        else -> "${safe / 60}h ${safe % 60}m"
    }
}
