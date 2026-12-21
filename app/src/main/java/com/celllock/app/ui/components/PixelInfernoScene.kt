package com.celllock.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.sin

private val HellSky = listOf(
    Color(0xFF0D0406),
    Color(0xFF170609),
    Color(0xFF22080B),
    Color(0xFF320B0C),
    Color(0xFF4A100D)
)
private val Rock = Color(0xFF080203)
private val RockEdge = Color(0xFF2A0A08)
private val LavaDeep = Color(0xFF7A1A0C)
private val LavaMid = Color(0xFFB8300E)
private val LavaHot = Color(0xFFE8551A)
private val LavaGlint = Color(0xFFFFA43A)
private val FlameRed = Color(0xFFD8341A)
private val FlameOrange = Color(0xFFFF8A2A)
private val FlameYellow = Color(0xFFFFD25A)
private val Ember = Color(0xFFFFB347)

/** Cheap deterministic hash → 0..1. */
private fun hash(n: Int): Float {
    var x = n * 374761393 + 668265263
    x = (x xor (x ushr 13)) * 1274126177
    return ((x xor (x ushr 16)) and 0x7fffffff) / 2147483647f
}

/**
 * Dark pixel "inferno": blood-red dithered sky, jagged black rocks, a lava river with moving
 * glints, flickering flames on its surface and embers drifting up. Low-res cells, ~11 fps.
 */
@Composable
fun PixelInfernoScene(
    modifier: Modifier = Modifier,
    pixel: Dp = 3.dp,
    animate: Boolean = true
) {
    var tick by remember { mutableLongStateOf(0L) }
    if (animate) {
        LaunchedEffect(Unit) {
            val start = withFrameMillis { it }
            while (true) {
                delay(90L)
                tick = withFrameMillis { it } - start
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val px = pixel.toPx().coerceAtLeast(1f)
        val cols = ceil(size.width / px).toInt()
        val rows = ceil(size.height / px).toInt().coerceAtLeast(8)
        val t = tick / 1000f
        fun cell(x: Int, y: Int, c: Color) = drawRect(c, Offset(x * px, y * px), Size(px, px))

        // Sky bands with dithered seams
        val lavaTop = (rows * 0.72f).toInt()
        val bandH = (lavaTop.toFloat() / HellSky.size).coerceAtLeast(1f)
        HellSky.forEachIndexed { i, c ->
            drawRect(c, Offset(0f, i * bandH * px), Size(size.width, (bandH + 1) * px))
        }
        for (i in 1 until HellSky.size) {
            val y = (i * bandH).toInt()
            for (x in 0 until cols step 2) cell(x + (y % 2), y - 1, HellSky[i])
        }

        // Jagged rock silhouette
        for (x in 0 until cols) {
            val hgt = (2 + 3 * hash(x / 3) + 2 * sin(x * 0.21f)).toInt().coerceAtLeast(1)
            val top = lavaTop - hgt
            drawRect(Rock, Offset(x * px, top * px), Size(px, (hgt + 1) * px))
            cell(x, top, RockEdge)
        }

        // Lava river
        for (y in lavaTop until rows) {
            val depth = y - lavaTop
            val base = when (depth) {
                0 -> LavaHot
                1 -> LavaMid
                else -> LavaDeep
            }
            drawRect(base, Offset(0f, y * px), Size(size.width, px))
        }
        // Moving glints on the lava
        for (y in lavaTop + 1 until rows) {
            for (x in 0 until cols) {
                val v = sin(x * 0.45f + y * 1.3f - t * 3.2f) + sin(x * 0.13f + t * 1.7f)
                if (v > 1.45f) cell(x, y, LavaGlint)
                else if (v > 1.15f) cell(x, y, LavaHot)
            }
        }

        // Flames licking up from the lava surface
        for (x in 0 until cols) {
            val flicker = sin(x * 0.9f + t * 9f) * 0.5f + sin(x * 0.37f - t * 5.3f) * 0.5f
            val h = (1.5f + 2.5f * hash(x) + 2f * flicker).toInt()
            for (k in 0 until h) {
                val y = lavaTop - 1 - k
                if (y < 0) break
                val c = when {
                    k == 0 -> FlameYellow
                    k < h / 2 + 1 -> FlameOrange
                    else -> FlameRed
                }
                cell(x, y, c)
            }
        }

        // Embers drifting up
        val emberCount = (cols / 6).coerceAtLeast(6)
        for (i in 0 until emberCount) {
            val speed = 4f + 6f * hash(i * 7 + 1)
            val travel = (lavaTop + 2).toFloat()
            val prog = ((t * speed / travel) + hash(i * 13 + 5)) % 1f
            val y = (lavaTop - prog * travel).toInt()
            val x = (hash(i * 31 + 3) * cols + sin(t * 2f + i) * 2f).toInt()
            val alpha = (1f - prog).coerceIn(0f, 1f)
            if (y >= 0) cell(x, y, Ember.copy(alpha = alpha))
        }
    }
}
