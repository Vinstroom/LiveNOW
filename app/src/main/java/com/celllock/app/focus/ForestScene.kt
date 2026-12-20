package com.celllock.app.focus

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Seconds since the scene appeared, ticking every frame. */
@Composable
fun rememberSceneTime(): State<Float> = produceState(0f) {
    val start = withFrameNanos { it }
    while (true) {
        withFrameNanos { now -> value = (now - start) / 1_000_000_000f }
    }
}

/** Gentle gusts: 0.3 (calm) … 1.0 (breeze). */
fun windStrength(time: Float): Float =
    0.65f + 0.35f * sin(time * 0.35f) * sin(time * 0.13f + 1f)

private data class Pine(
    val x: Float,          // 0..1 of width
    val heightFrac: Float, // of screen height
    val widthFrac: Float,  // of its own height
    val phase: Float,
    val tiers: Int
)

private data class Leaf(
    val x0: Float,
    val y0: Float,
    val speed: Float,
    val fall: Float,
    val phase: Float,
    val size: Float,
    val color: Color
)

private data class Blade(val x: Float, val depth: Float, val length: Float, val phase: Float, val color: Color)

private data class Streak(val x0: Float, val y: Float, val length: Float, val speed: Float)

private class ForestModel(seed: Int) {
    private val rnd = Random(seed)

    val far = List(16) { i -> pine(i, 16, 0.12f, 0.18f) }
    val mid = List(10) { i -> pine(i, 10, 0.20f, 0.28f) }
    val near = List(6) { i -> pine(i, 6, 0.32f, 0.44f) }

    val leaves = List(20) {
        Leaf(
            x0 = rnd.nextFloat(),
            y0 = rnd.nextFloat() * 0.8f,
            speed = 0.03f + rnd.nextFloat() * 0.05f,
            fall = 0.006f + rnd.nextFloat() * 0.01f,
            phase = rnd.nextFloat() * 6.28f,
            size = 0.008f + rnd.nextFloat() * 0.008f,
            color = listOf(Color(0xFFE9A23B), Color(0xFFC8553D), Color(0xFF8DB580), Color(0xFFF2C14E))[rnd.nextInt(4)]
        )
    }

    val blades = List(90) {
        Blade(
            x = rnd.nextFloat(),
            depth = rnd.nextFloat(),
            length = 0.025f + rnd.nextFloat() * 0.035f,
            phase = rnd.nextFloat() * 6.28f,
            color = listOf(Color(0xFF6FA86A), Color(0xFF4F8B4F), Color(0xFF88BC79), Color(0xFF3E7744))[rnd.nextInt(4)]
        )
    }

    val streaks = List(6) {
        Streak(
            x0 = rnd.nextFloat() * 1.6f,
            y = 0.12f + rnd.nextFloat() * 0.55f,
            length = 0.18f + rnd.nextFloat() * 0.2f,
            speed = 0.10f + rnd.nextFloat() * 0.08f
        )
    }

    private fun pine(index: Int, count: Int, minH: Float, maxH: Float): Pine {
        val slot = 1.2f / count
        return Pine(
            x = -0.1f + slot * index + rnd.nextFloat() * slot * 0.8f,
            heightFrac = minH + rnd.nextFloat() * (maxH - minH),
            widthFrac = 0.42f + rnd.nextFloat() * 0.14f,
            phase = rnd.nextFloat() * 6.28f,
            tiers = 3 + rnd.nextInt(2)
        )
    }
}

/**
 * A calm forest at dawn with a light wind: swaying pines, grass and drifting leaves.
 * [time] comes from [rememberSceneTime] so other elements (Meek) can sway in sync.
 */
@Composable
fun ForestScene(time: Float, modifier: Modifier = Modifier) {
    val model = remember { ForestModel(seed = 7) }
    Canvas(modifier = modifier) {
        val wind = windStrength(time)
        val w = size.width
        val h = size.height

        // Sky
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color(0xFFB9DFE6),
                0.45f to Color(0xFFDDEFE3),
                0.7f to Color(0xFFF6EACB),
                endY = h * 0.75f
            )
        )
        // Morning sun glow
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xCCFFF4D6), Color(0x00FFF4D6)),
                center = Offset(w * 0.76f, h * 0.2f),
                radius = w * 0.45f
            ),
            radius = w * 0.45f,
            center = Offset(w * 0.76f, h * 0.2f)
        )
        drawCircle(Color(0xFFFFF3D1), radius = w * 0.07f, center = Offset(w * 0.76f, h * 0.2f))

        // Slow clouds
        for (i in 0 until 3) {
            val cx = (((i * 0.45f + time * 0.008f * (1 + i * 0.3f)) % 1.4f) - 0.2f) * w
            val cy = h * (0.08f + i * 0.07f)
            drawOval(Color(0x99FFFFFF), topLeft = Offset(cx, cy), size = Size(w * 0.26f, h * 0.025f))
            drawOval(Color(0x99FFFFFF), topLeft = Offset(cx + w * 0.06f, cy - h * 0.014f), size = Size(w * 0.14f, h * 0.03f))
        }

        // Distant hills
        drawHills(baseY = h * 0.6f, amp = h * 0.025f, color = Color(0xFFA7CBBE), w = w, h = h, shift = 0.6f)

        drawPineRow(model.far, baseY = h * 0.63f, color = Color(0xFF86B39E), time = time, wind = wind, sway = 0.010f)
        drawMist(h * 0.6f, h * 0.68f)
        drawPineRow(model.mid, baseY = h * 0.71f, color = Color(0xFF4F8A6B), time = time, wind = wind, sway = 0.016f)
        drawMist(h * 0.68f, h * 0.75f, alpha = 0.18f)

        // Meadow
        val groundTop = h * 0.74f
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF7DB36F), Color(0xFF4E8A4E), Color(0xFF3B6E40)),
                startY = groundTop,
                endY = h
            ),
            topLeft = Offset(0f, groundTop),
            size = Size(w, h - groundTop)
        )
        drawHills(baseY = groundTop + h * 0.01f, amp = h * 0.012f, color = Color(0xFF86BC74), w = w, h = h, shift = 2.1f)

        drawPineRow(model.near, baseY = h * 0.80f, color = Color(0xFF2D5C46), time = time, wind = wind, sway = 0.022f, edgesOnly = true)

        // Grass blades bending with the wind
        model.blades.forEach { blade ->
            val baseX = blade.x * w
            val baseY = groundTop + h * 0.03f + blade.depth * (h - groundTop) * 0.85f
            val len = blade.length * h * (0.6f + blade.depth * 0.6f)
            val bend = (wind * 0.5f + 0.25f * sin(time * 2.2f + blade.phase)) * len * 0.55f
            val path = Path().apply {
                moveTo(baseX, baseY)
                quadraticBezierTo(baseX + bend * 0.3f, baseY - len * 0.6f, baseX + bend, baseY - len)
            }
            drawPath(path, blade.color, style = Stroke(width = 2.2f + blade.depth * 1.8f, cap = StrokeCap.Round))
        }

        // Wind streaks
        model.streaks.forEach { streak ->
            val travel = (streak.x0 + time * streak.speed * wind) % 1.6f
            val progress = travel / 1.6f
            val alpha = (sin(progress * PI.toFloat()) * 0.45f * wind).coerceIn(0f, 0.45f)
            val x = (travel - 0.3f) * w
            val y = streak.y * h + sin(time * 0.8f + streak.x0 * 5f) * h * 0.01f
            val len = streak.length * w
            val path = Path().apply {
                moveTo(x, y)
                cubicTo(x + len * 0.3f, y - h * 0.012f, x + len * 0.6f, y + h * 0.012f, x + len, y)
            }
            drawPath(path, Color.White.copy(alpha = alpha), style = Stroke(width = 2.4f, cap = StrokeCap.Round))
        }

        // Drifting leaves
        model.leaves.forEach { leaf ->
            val x = (((leaf.x0 + time * leaf.speed * (0.5f + wind)) % 1.2f) - 0.1f) * w
            val y = (((leaf.y0 + time * leaf.fall) % 0.85f) + sin(time * 1.7f + leaf.phase) * 0.012f) * h
            val leafSize = leaf.size * w * 1.6f
            rotate(degrees = (time * 90f + leaf.phase * 57f) % 360f, pivot = Offset(x, y)) {
                drawOval(
                    color = leaf.color,
                    topLeft = Offset(x - leafSize / 2f, y - leafSize / 4f),
                    size = Size(leafSize, leafSize / 2f)
                )
            }
        }
    }
}

private fun DrawScope.drawHills(baseY: Float, amp: Float, color: Color, w: Float, h: Float, shift: Float) {
    val path = Path().apply {
        moveTo(0f, h)
        lineTo(0f, baseY)
        val steps = 24
        for (i in 0..steps) {
            val fx = i / steps.toFloat()
            lineTo(fx * w, baseY - amp * (sin(fx * PI.toFloat() * 2.4f + shift) + 0.5f * sin(fx * PI.toFloat() * 5f + shift * 2)))
        }
        lineTo(w, h)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.drawMist(top: Float, bottom: Float, alpha: Float = 0.28f) {
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = alpha), Color.White.copy(alpha = 0f)),
            startY = top,
            endY = bottom
        ),
        topLeft = Offset(0f, top),
        size = Size(size.width, bottom - top)
    )
}

private fun DrawScope.drawPineRow(
    pines: List<Pine>,
    baseY: Float,
    color: Color,
    time: Float,
    wind: Float,
    sway: Float,
    edgesOnly: Boolean = false
) {
    val w = size.width
    val h = size.height
    val trunk = Color(0xFF5A4636).copy(alpha = color.alpha)
    pines.forEachIndexed { index, pine ->
        // Foreground trees only frame the edges so Meek stays in clear view.
        if (edgesOnly && pine.x in 0.18f..0.82f) return@forEachIndexed
        val treeH = pine.heightFrac * h
        val treeW = treeH * pine.widthFrac
        val cx = pine.x * w
        // Lean with the wind plus a small oscillation; the tip moves most.
        val swing = (wind * 0.6f + 0.4f * sin(time * 1.5f + pine.phase) * wind) * sway * h

        drawRect(trunk, topLeft = Offset(cx - treeW * 0.06f, baseY - treeH * 0.12f), size = Size(treeW * 0.12f, treeH * 0.14f))

        for (t in 0 until pine.tiers) {
            val bottomFrac = 0.1f + t * (0.78f / pine.tiers)
            val topFrac = (bottomFrac + 0.42f).coerceAtMost(1f)
            val bottomY = baseY - treeH * bottomFrac
            val topY = baseY - treeH * topFrac
            val halfW = treeW * 0.5f * (1f - t * 0.2f)
            val shiftBottom = swing * bottomFrac.pow(1.6f)
            val shiftTop = swing * topFrac.pow(1.6f)
            val path = Path().apply {
                moveTo(cx - halfW + shiftBottom, bottomY)
                lineTo(cx + halfW + shiftBottom, bottomY)
                lineTo(cx + shiftTop, topY)
                close()
            }
            drawPath(path, color)
            // Soft light side
            val light = Path().apply {
                moveTo(cx + shiftTop, topY)
                lineTo(cx + halfW + shiftBottom, bottomY)
                lineTo(cx + halfW * 0.35f + shiftBottom, bottomY)
                close()
            }
            drawPath(light, Color.White.copy(alpha = 0.07f + (index % 3) * 0.02f))
        }
    }
}
