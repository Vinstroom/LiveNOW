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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.celllock.app.domain.model.BadgeCategory
import com.celllock.app.domain.model.BadgeTier
import com.celllock.app.ui.theme.MonoFont
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private const val GW = 31
private const val GH = 32
private const val CX = 15

private val LockedDarkPx = Color(0xFF9AA0A8)
private val LockedLightPx = Color(0xFFE3E6EA)

/**
 * 8-bit rank crest: a pixel shield with the category glyph, wings from Plata,
 * a crown from Oro, sparkles from Diamante and a golden halo for Retador.
 * Drawn from a 31×32 bitmap scaled with nearest-neighbour so it stays crisp.
 *
 * @param tier null draws a grey locked crest.
 */
@Composable
fun PixelBadge(
    tier: BadgeTier?,
    category: BadgeCategory?,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    showNumeral: Boolean = true,
    animated: Boolean = true
) {
    val ribbon = showNumeral && tier != null
    val bitmap = remember(tier, category, ribbon) { buildBadgeBitmap(tier, category, ribbon) }
    val cellPx = with(LocalDensity.current) { size.toPx() / GH }

    val phase = if (animated && tier != null) {
        val t = rememberInfiniteTransition(label = "pixel_badge")
        val v by t.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(2_400, easing = LinearEasing), RepeatMode.Restart),
            label = "pixel_badge_phase"
        )
        v
    } else -1f

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Floats one pixel up and down, snapped to the grid.
                    translationY = if (phase >= 0f) {
                        (sin(phase * 2f * Math.PI).toFloat() * 0.9f).roundToInt() * cellPx
                    } else 0f
                }
        ) {
            val cell = this.size.height / GH
            val w = GW * cell
            val left = (this.size.width - w) / 2f
            drawImage(
                image = bitmap,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(GW, GH),
                dstOffset = IntOffset(left.roundToInt(), 0),
                dstSize = IntSize(w.roundToInt(), this.size.height.roundToInt()),
                filterQuality = FilterQuality.None
            )
            if (phase >= 0f) {
                // Twinkle: a pixel cross that blinks on the shield's shoulder.
                val a = (1f - abs(phase * 2f - 1f)).let { if (it > 0.55f) 1f else 0f }
                if (a > 0f) {
                    val sx = left + 10f * cell
                    val sy = 9f * cell
                    val c = Color.White
                    drawRect(c, Offset(sx, sy), Size(cell, cell))
                    drawRect(c.copy(alpha = 0.7f), Offset(sx - cell, sy), Size(cell, cell))
                    drawRect(c.copy(alpha = 0.7f), Offset(sx + cell, sy), Size(cell, cell))
                    drawRect(c.copy(alpha = 0.7f), Offset(sx, sy - cell), Size(cell, cell))
                    drawRect(c.copy(alpha = 0.7f), Offset(sx, sy + cell), Size(cell, cell))
                }
            }
        }
        if (ribbon) {
            val fontSize = with(LocalDensity.current) { (size * 0.12f).toSp() }
            Text(
                text = tier!!.roman,
                textAlign = TextAlign.Center,
                style = TextStyle(fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = fontSize, color = Color.White),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = size * (24.4f / GH) - with(LocalDensity.current) { fontSize.toDp() } * 0.62f)
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Bitmap construction
// ---------------------------------------------------------------------------

private fun Color.darker(f: Float) = lerp(this, Color.Black, f)
private fun Color.lighter(f: Float) = lerp(this, Color.White, f)

private fun buildBadgeBitmap(tier: BadgeTier?, category: BadgeCategory?, ribbon: Boolean): ImageBitmap {
    val level = tier?.level ?: 0
    val dark = tier?.dark ?: LockedDarkPx
    val light = tier?.light ?: LockedLightPx
    val outline = dark.darker(0.55f)
    val grid = Array(GH) { arrayOfNulls<Color>(GW) }

    fun set(x: Int, y: Int, c: Color) {
        if (x in 0 until GW && y in 0 until GH) grid[y][x] = c
    }

    /** Paints [mask] with an outline where the mask meets empty cells. */
    fun paintMask(mask: (Int, Int) -> Boolean, fill: (Int, Int) -> Color, border: Color) {
        for (y in 0 until GH) for (x in 0 until GW) {
            if (!mask(x, y)) continue
            val edge = !mask(x - 1, y) || !mask(x + 1, y) || !mask(x, y - 1) || !mask(x, y + 1)
            set(x, y, if (edge) border else fill(x, y))
        }
    }

    // Retador: golden halo behind everything
    if (level >= BadgeTier.CHALLENGER.level) {
        val gold = Color(0xFFF2C14E)
        for (y in 0 until GH) for (x in 0 until GW) {
            val dx = x - CX
            val dy = y - 15
            val d2 = dx * dx + dy * dy
            if (d2 in 182..225 && (x + y) % 3 != 0) set(x, y, if ((x + y) % 2 == 0) gold else gold.lighter(0.4f))
        }
    }

    // Wings (Plata and up; bigger from Maestro)
    if (level >= BadgeTier.SILVER.level) {
        val wing = if (level >= BadgeTier.MASTER.level) WingBig else WingSmall
        val wingTop = if (level >= BadgeTier.MASTER.level) 6 else 8
        val wingMask = { x: Int, y: Int ->
            val ry = y - wingTop
            if (ry !in wing.indices) false
            else {
                val row = wing[ry]
                val lx = x - 1          // left wing: columns 1..7, touching the shield
                val rx = GW - 2 - x     // right wing mirrored
                (lx in row.indices && row[lx] == '#') || (rx in row.indices && row[rx] == '#')
            }
        }
        paintMask(wingMask, { _, y -> if ((y - wingTop) % 2 == 0) light else light.darker(0.12f) }, outline)
    }

    // Shield
    val shieldMask = { x: Int, y: Int -> inShield(x, y) }
    paintMask(shieldMask, { x, y ->
        val ring = !inShield(x - 1, y) || !inShield(x + 1, y) || !inShield(x, y - 1) || !inShield(x, y + 1) ||
            !inShield(x - 2, y) || !inShield(x + 2, y) || !inShield(x, y - 2) || !inShield(x, y + 2)
        when {
            ring -> if (x < CX || y < 10) light else light.darker(0.18f)
            x < CX - 2 && y < 14 && (x + y) % 2 == 0 -> dark.lighter(0.18f)
            x > CX + 2 && y > 14 && (x + y) % 2 == 0 -> dark.darker(0.18f)
            else -> dark
        }
    }, outline)

    // Crown (Oro and up)
    if (level >= BadgeTier.GOLD.level) {
        val gold = Color(0xFFF2C14E)
        val crownMask = { x: Int, y: Int ->
            val r = y - 3
            if (r !in Crown.indices) false else {
                val cx = x - (CX - 5)
                cx in Crown[r].indices && Crown[r][cx] == '#'
            }
        }
        paintMask(crownMask, { x, _ -> if (x < CX) gold.lighter(0.25f) else gold }, Color(0xFF8A5A0B))
        set(CX, 5, Color(0xFFE5533D))
    }

    // Glyph
    val glyph = if (tier == null) GlyphLock else category?.let { Glyphs[it] } ?: GlyphStar
    val gx = CX - 3
    val gy = 10
    val shadow = dark.darker(0.5f)
    glyph.forEachIndexed { r, row ->
        row.forEachIndexed { c, ch ->
            if (ch == '#') {
                if (grid[gy + r + 1][gx + c] != Color.White) set(gx + c, gy + r + 1, shadow)
            }
        }
    }
    glyph.forEachIndexed { r, row ->
        row.forEachIndexed { c, ch -> if (ch == '#') set(gx + c, gy + r, Color.White) }
    }

    // Ribbon with the roman numeral (text is drawn on top by the composable)
    if (ribbon) {
        val band = dark.darker(0.25f)
        for (y in 21..27) for (x in 4..26) {
            val inTail = x < 8 || x > 22
            val ok = if (inTail) y in 22..27 && !(y in 24..25 && (x == 4 || x == 26)) else y in 21..26
            if (!ok) continue
            val edge = y == 21 || y == 26 && !inTail || y == 27 || x == 4 || x == 26 || (inTail && y == 22)
            set(x, y, if (edge) outline else if (inTail) band.darker(0.2f) else band)
        }
    }

    // Sparkles (Diamante and up)
    if (level >= BadgeTier.DIAMOND.level) {
        listOf(3 to 3, 27 to 2, 28 to 24, 2 to 22).forEach { (x, y) ->
            set(x, y, Color.White)
            set(x - 1, y, light)
            set(x + 1, y, light)
            set(x, y - 1, light)
            set(x, y + 1, light)
        }
    }

    val pixels = IntArray(GW * GH) { i ->
        grid[i / GW][i % GW]?.toArgb() ?: 0
    }
    return android.graphics.Bitmap
        .createBitmap(pixels, GW, GH, android.graphics.Bitmap.Config.ARGB_8888)
        .asImageBitmap()
}

/** Shield silhouette: flat top with clipped corners, tapering to a point at the bottom. */
private fun inShield(x: Int, y: Int): Boolean {
    val r = y - 7
    if (r < 0) return false
    val half = when {
        r == 0 -> 6
        r <= 11 -> 7
        else -> 7 - (r - 11)
    }
    return half >= 0 && abs(x - CX) <= half
}

private val WingSmall = listOf(
    ".......",
    "......#",
    "....###",
    "..#####",
    ".######",
    "#######",
    ".######",
    "..#####",
    "...####",
    ".....##"
)

private val WingBig = listOf(
    "......#",
    "....###",
    "..#####",
    "#######",
    "#######",
    ".######",
    "#######",
    ".######",
    "..#####",
    "...####",
    "....###",
    "......#"
)

private val Crown = listOf(
    "#....#....#",
    "##..###..##",
    "###########",
    "###########"
)

private val GlyphLock = listOf(
    "..###..",
    ".#...#.",
    ".#...#.",
    "#######",
    "###.###",
    "###.###",
    "#######"
)

private val GlyphStar = listOf(
    "...#...",
    "...#...",
    "#######",
    ".#####.",
    "..###..",
    ".##.##.",
    "#.....#"
)

private val Glyphs: Map<BadgeCategory, List<String>> = mapOf(
    BadgeCategory.FOCUS to listOf(
        "...#...",
        "..###..",
        ".#.#.#.",
        "##.#.##",
        "#######",
        ".#####.",
        "...#..."
    ),
    BadgeCategory.RESIST to listOf(
        ".#####.",
        ".#...#.",
        ".##.##.",
        ".#.#.#.",
        ".##.##.",
        ".#...#.",
        ".#####."
    ),
    BadgeCategory.STREAK to listOf(
        "...#...",
        "..##...",
        "..###.#",
        ".#####.",
        "###.###",
        "##...##",
        ".#####."
    ),
    BadgeCategory.TASKS to listOf(
        "......#",
        ".....##",
        "#...##.",
        "##.##..",
        ".###...",
        "..#....",
        "......."
    ),
    BadgeCategory.REMINDERS to listOf(
        "...#...",
        "..###..",
        ".#####.",
        ".#####.",
        ".#####.",
        "#######",
        "...#..."
    ),
    BadgeCategory.BODY to listOf(
        ".......",
        "##...##",
        "##...##",
        "#######",
        "##...##",
        "##...##",
        "......."
    ),
    BadgeCategory.MINDFUL to listOf(
        "....###",
        "..#####",
        ".####.#",
        ".###.##",
        ".#.####",
        "#.###..",
        "#......"
    ),
    BadgeCategory.NUTRITION to listOf(
        "...#...",
        "..#....",
        ".##.##.",
        "#######",
        "#######",
        "#######",
        ".##.##."
    ),
    BadgeCategory.LEVEL to GlyphStar
)
