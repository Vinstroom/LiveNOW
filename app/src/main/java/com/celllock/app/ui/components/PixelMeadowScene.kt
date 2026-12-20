package com.celllock.app.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin

/**
 * Detailed pixel-art landscape for the Home hero: light celeste sky, layered hills, a meadow
 * with grass tufts and tiny flowers, and pixel clouds that drift one pixel-step at a time.
 *
 * The static landscape is rendered once into a low-res bitmap (one bitmap pixel = [pixel] dp)
 * and scaled up with nearest-neighbour sampling, so every pixel stays crisp. Only the clouds
 * move; they are redrawn ~8 times per second, without recomposition.
 *
 * @param horizonPx y (in px, inside this element) where the meadow starts. Negative = 62%.
 */
@Composable
fun PixelMeadowScene(
    modifier: Modifier = Modifier,
    horizonPx: Float = -1f,
    pixel: androidx.compose.ui.unit.Dp = 3.dp,
    animate: Boolean = true
) {
    var tick by remember { mutableLongStateOf(0L) }
    if (animate) {
        LaunchedEffect(Unit) {
            val start = withFrameMillis { it }
            while (true) {
                delay(125L)
                // Aligns to a real frame; suspends while the app is not rendering (backgrounded).
                tick = withFrameMillis { it } - start
            }
        }
    }

    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val unit = pixel.toPx().coerceAtLeast(1f)
                val cols = ceil(size.width / unit).toInt().coerceAtLeast(1)
                val rows = ceil(size.height / unit).toInt().coerceAtLeast(1)
                val horizonRow = if (horizonPx >= 0f) {
                    (horizonPx / unit).toInt().coerceIn(4, rows - 1)
                } else {
                    (rows * 0.62f).toInt()
                }
                val landscape = renderLandscape(cols, rows, horizonRow).asImageBitmap()
                val clouds = cloudLayout(cols, horizonRow)

                onDrawBehind {
                    drawImage(
                        image = landscape,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(cols, rows),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize((cols * unit).toInt(), (rows * unit).toInt()),
                        filterQuality = FilterQuality.None
                    )
                    val seconds = tick / 1000f
                    clouds.forEach { cloud ->
                        val travel = cols + cloud.sprite.width + 4
                        val raw = cloud.startCol + seconds * cloud.colsPerSecond
                        val col = floor(((raw % travel) + travel) % travel).toInt() - cloud.sprite.width
                        drawSprite(cloud.sprite, col, cloud.row, unit, cloud.alpha)
                    }
                }
            }
    )
}

// ---------------------------------------------------------------------------
// Palette
// ---------------------------------------------------------------------------

private val SkyBands = intArrayOf(
    0xFF3FA9E8.toInt(),
    0xFF4FB3EC.toInt(),
    0xFF61BDEF.toInt(),
    0xFF74C6F1.toInt(),
    0xFF8ACFF3.toInt()
)
private const val FarHill = 0xFFA9D7A8.toInt()
private const val FarHillShade = 0xFF97CC98.toInt()
private const val MidHill = 0xFF82C276.toInt()
private const val MidHillShade = 0xFF71B566.toInt()
private const val GrassTop = 0xFF9BDB74.toInt()
private const val Grass1 = 0xFF74C25A.toInt()
private const val Grass2 = 0xFF63B14C.toInt()
private const val Grass3 = 0xFF529E40.toInt()
private const val Grass4 = 0xFF448A36.toInt()
private const val TuftLight = 0xFFB4E68C.toInt()
private const val TuftDark = 0xFF3D7E31.toInt()
private const val Stem = 0xFF3F8A34.toInt()
private val FlowerColors = intArrayOf(
    0xFFFFFFFF.toInt(),
    0xFFFFE680.toInt(),
    0xFFFFB3C8.toInt(),
    0xFFC9B8FF.toInt()
)

private val Bayer4 = arrayOf(
    intArrayOf(0, 8, 2, 10),
    intArrayOf(12, 4, 14, 6),
    intArrayOf(3, 11, 1, 9),
    intArrayOf(15, 7, 13, 5)
)

/** Deterministic hash → 0..1 so the landscape is identical on every render. */
private fun hash(x: Int, y: Int): Float {
    var h = x * 374761393 + y * 668265263
    h = (h xor (h ushr 13)) * 1274126177
    h = h xor (h ushr 16)
    return (h and 0x7fffffff) / 2147483647f
}

private fun renderLandscape(cols: Int, rows: Int, horizon: Int): Bitmap {
    val px = IntArray(cols * rows)
    fun set(x: Int, y: Int, c: Int) {
        if (x in 0 until cols && y in 0 until rows) px[y * cols + x] = c
    }

    // Sky: banded gradient with ordered dithering between bands
    for (y in 0 until rows) {
        val t = (y.toFloat() / horizon.coerceAtLeast(1)).coerceIn(0f, 1f) * (SkyBands.size - 1)
        val band = t.toInt().coerceAtMost(SkyBands.size - 2)
        val frac = t - band
        for (x in 0 until cols) {
            val threshold = (Bayer4[y and 3][x and 3] + 0.5f) / 16f
            px[y * cols + x] = if (frac > threshold) SkyBands[band + 1] else SkyBands[band]
        }
    }

    // Far hills (soft, wide)
    for (x in 0 until cols) {
        val top = horizon - 9 + (3.5f * sin(x * 0.055f + 0.6f) + 2f * sin(x * 0.13f + 2.1f)).toInt()
        for (y in top until horizon + 1) {
            val shade = y > top + 2 && hash(x, y) > 0.82f
            set(x, y, if (shade) FarHillShade else FarHill)
        }
    }
    // Mid hills
    for (x in 0 until cols) {
        val top = horizon - 4 + (2.2f * sin(x * 0.09f + 3.4f) + 1.2f * sin(x * 0.21f)).toInt()
        for (y in top until horizon + 1) {
            val shade = y > top + 1 && hash(x + 7, y) > 0.78f
            set(x, y, if (shade) MidHillShade else MidHill)
        }
    }

    // Meadow: depth bands with dithered transitions
    val depthRows = (rows - horizon).coerceAtLeast(1)
    val meadowBands = intArrayOf(Grass1, Grass2, Grass3, Grass4)
    for (y in horizon until rows) {
        val t = ((y - horizon).toFloat() / depthRows) * (meadowBands.size - 1)
        val band = t.toInt().coerceAtMost(meadowBands.size - 2)
        val frac = t - band
        for (x in 0 until cols) {
            val threshold = (Bayer4[y and 3][x and 3] + 0.5f) / 16f
            px[y * cols + x] = if (frac > threshold) meadowBands[band + 1] else meadowBands[band]
        }
    }
    // Sunlit grass edge with blades poking into the hills
    for (x in 0 until cols) {
        set(x, horizon, GrassTop)
        if (hash(x, 1) > 0.55f) set(x, horizon - 1, GrassTop)
        if (hash(x, 2) > 0.85f) set(x, horizon - 2, Grass1)
    }

    // Grass tufts: little "v" shapes, lighter near the top, darker deeper down
    for (y in horizon + 3 until rows - 1) {
        for (x in 1 until cols - 1) {
            val h = hash(x, y)
            if (h > 0.965f) {
                val deep = (y - horizon).toFloat() / depthRows > 0.45f
                val c = if (deep) TuftDark else TuftLight
                set(x, y, c)
                set(x - 1, y - 1, c)
                set(x + 1, y - 1, c)
            }
        }
    }
    // Flowers: a pixel bloom on a stem, sparse
    for (y in horizon + 4 until rows - 2) {
        for (x in 1 until cols - 1) {
            if (hash(x + 101, y + 37) > 0.988f) {
                val color = FlowerColors[(hash(x, y + 5) * FlowerColors.size).toInt().coerceAtMost(FlowerColors.size - 1)]
                set(x, y + 1, Stem)
                set(x, y, color)
                if (hash(x + 3, y) > 0.5f) {
                    set(x - 1, y, color)
                    set(x + 1, y, color)
                    set(x, y - 1, color)
                }
            }
        }
    }

    return Bitmap.createBitmap(px, cols, rows, Bitmap.Config.ARGB_8888)
}

// ---------------------------------------------------------------------------
// Clouds
// ---------------------------------------------------------------------------

private class Sprite(rowsSpec: List<String>) {
    val width = rowsSpec.maxOf { it.length }
    val height = rowsSpec.size
    val cells: List<Triple<Int, Int, Char>> = rowsSpec.flatMapIndexed { y, line ->
        line.mapIndexedNotNull { x, ch -> if (ch == '.' || ch == ' ') null else Triple(x, y, ch) }
    }
}

private val BigCloud = Sprite(
    listOf(
        ".......WWWW..........",
        ".....WWWWWWWW...WWW..",
        "...WWWWWWWWWWWWWWWWW.",
        "..WWWWWWWWWWWWWWWWWWW",
        ".WWWWWWWWWWWWWWWWWWWW",
        "WWWWWWWWWWWWWWWWWWWWW",
        ".SSSSSSSSSSSSSSSSSSS.",
        "...SSSSSSSSSSSSSSS..."
    )
)
private val MidCloud = Sprite(
    listOf(
        "....WWWW.....",
        "..WWWWWWWWW..",
        ".WWWWWWWWWWWW",
        "WWWWWWWWWWWWW",
        ".SSSSSSSSSSS."
    )
)
private val SmallCloud = Sprite(
    listOf(
        "..WWW...",
        ".WWWWWW.",
        "WWWWWWWW",
        ".SSSSSS."
    )
)

private class CloudPlacement(
    val sprite: Sprite,
    val row: Int,
    val startCol: Float,
    val colsPerSecond: Float,
    val alpha: Float
)

private fun cloudLayout(cols: Int, horizon: Int): List<CloudPlacement> {
    val skyRows = horizon.coerceAtLeast(12)
    return listOf(
        CloudPlacement(SmallCloud, (skyRows * 0.10f).toInt(), cols * 0.15f, 0.55f, 0.75f),
        CloudPlacement(BigCloud, (skyRows * 0.22f).toInt(), cols * 0.62f, 1.0f, 0.95f),
        CloudPlacement(MidCloud, (skyRows * 0.48f).toInt(), cols * 1.05f, 0.75f, 0.85f),
        CloudPlacement(SmallCloud, (skyRows * 0.62f).toInt(), cols * 0.40f, 0.45f, 0.6f)
    )
}

private val CloudWhite = Color(0xFFFFFFFF)
private val CloudShade = Color(0xFFD5ECFA)

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSprite(
    sprite: Sprite,
    col: Int,
    row: Int,
    unit: Float,
    alpha: Float
) {
    val cell = Size(unit + 0.5f, unit + 0.5f) // tiny overlap avoids hairline gaps
    sprite.cells.forEach { (x, y, ch) ->
        drawRect(
            color = if (ch == 'S') CloudShade else CloudWhite,
            topLeft = Offset((col + x) * unit, (row + y) * unit),
            size = cell,
            alpha = alpha
        )
    }
}
