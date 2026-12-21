package com.celllock.app.ui.components

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.celllock.app.domain.model.MeekOutfit
import com.celllock.app.domain.model.WearItem
import com.celllock.app.domain.model.WearSlot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private val Outline = Color(0xFF2A1E16)
private val SoleWhite = Color(0xFFF6F3EC)
private val SoleGrey = Color(0xFFCFC9BE)

/**
 * Draws Meek's clothes in the mascot's 100-unit space (call after the origin translate).
 * Order matters: feet → neck → face → eyes → head, so hats sit over everything.
 */
internal fun DrawScope.drawMeekOutfit(u: Float, outfit: MeekOutfit) {
    if (outfit.items.isEmpty()) return
    outfit[WearSlot.FEET]?.let { drawSneakers(u, it) }
    outfit[WearSlot.NECK]?.let { drawNeck(u, it) }
    outfit[WearSlot.FACE]?.let { drawMustache(u, it) }
    outfit[WearSlot.EYES]?.let { drawGlasses(u, it) }
    outfit[WearSlot.HEAD]?.let { drawHat(u, it) }
}

private fun line(u: Float, w: Float = 1.1f) = Stroke(width = max(w * u, 1f), cap = StrokeCap.Round, join = StrokeJoin.Round)

// ---------------------------------------------------------------------------
// Feet: retro basketball high-tops
// ---------------------------------------------------------------------------

private fun DrawScope.drawSneakers(u: Float, item: WearItem) {
    val main = Color(item.primary)
    val trim = Color(item.secondary)
    listOf(40f, 60f).forEach { cx ->
        // Ankle collar + upper (slightly tapered towards the top)
        val upper = Path().apply {
            moveTo((cx - 6.6f) * u, 81.5f * u)
            lineTo((cx + 6.6f) * u, 81.5f * u)
            lineTo((cx + 8.6f) * u, 89.5f * u)
            lineTo((cx - 8.6f) * u, 89.5f * u)
            close()
        }
        drawPath(upper, color = main)
        // White toe box & side panel
        drawRoundRect(
            color = SoleWhite,
            topLeft = Offset((cx - 7.6f) * u, 86f * u),
            size = Size(15.2f * u, 3.8f * u),
            cornerRadius = CornerRadius(2.4f * u)
        )
        // Contrast heel/ankle overlay
        drawRect(
            color = trim,
            topLeft = Offset((cx - 6.6f) * u, 81.5f * u),
            size = Size(13.2f * u, 2.2f * u)
        )
        // Tongue + laces
        drawRect(
            color = SoleWhite,
            topLeft = Offset((cx - 1.7f) * u, 80.3f * u),
            size = Size(3.4f * u, 6f * u)
        )
        listOf(82.4f, 84.2f).forEach { y ->
            drawLine(
                color = trim,
                start = Offset((cx - 2.4f) * u, y * u),
                end = Offset((cx + 2.4f) * u, y * u),
                strokeWidth = max(0.8f * u, 1f),
                cap = StrokeCap.Round
            )
        }
        // Sole
        drawRoundRect(
            color = SoleWhite,
            topLeft = Offset((cx - 9.2f) * u, 89.2f * u),
            size = Size(18.4f * u, 3.6f * u),
            cornerRadius = CornerRadius(1.8f * u)
        )
        drawLine(
            color = SoleGrey,
            start = Offset((cx - 8.4f) * u, 91.6f * u),
            end = Offset((cx + 8.4f) * u, 91.6f * u),
            strokeWidth = max(0.7f * u, 1f)
        )
        // Outline for readability at small sizes
        drawPath(
            Path().apply {
                moveTo((cx - 6.6f) * u, 81.5f * u)
                lineTo((cx + 6.6f) * u, 81.5f * u)
                lineTo((cx + 8.6f) * u, 89.2f * u)
                lineTo((cx + 9.2f) * u, 89.2f * u)
                lineTo((cx + 9.2f) * u, 92.8f * u)
                lineTo((cx - 9.2f) * u, 92.8f * u)
                lineTo((cx - 9.2f) * u, 89.2f * u)
                lineTo((cx - 8.6f) * u, 89.2f * u)
                close()
            },
            color = Outline.copy(alpha = 0.55f),
            style = line(u, 0.7f)
        )
    }
}

// ---------------------------------------------------------------------------
// Neck: pearls, bow tie, chains
// ---------------------------------------------------------------------------

/** Point on the necklace curve (t in 0..1, from the left shoulder to the right one). */
private fun neckPoint(t: Float, drop: Float): Offset {
    val x = 34f + 32f * t
    val y = 46f + sin(t * PI).toFloat() * drop
    return Offset(x, y)
}

private fun DrawScope.drawNeck(u: Float, item: WearItem) {
    val main = Color(item.primary)
    val shade = Color(item.secondary)
    when (item) {
        WearItem.BOWTIE -> {
            val c = Offset(50f * u, 48.5f * u)
            listOf(-1f, 1f).forEach { side ->
                val wing = Path().apply {
                    moveTo(c.x, c.y)
                    lineTo(c.x + side * 8f * u, c.y - 4.6f * u)
                    quadraticTo(c.x + side * 9.6f * u, c.y, c.x + side * 8f * u, c.y + 4.6f * u)
                    close()
                }
                drawPath(wing, color = main)
                drawPath(wing, color = shade, style = line(u, 0.8f))
            }
            drawRoundRect(
                color = shade,
                topLeft = Offset(c.x - 2.2f * u, c.y - 2.6f * u),
                size = Size(4.4f * u, 5.2f * u),
                cornerRadius = CornerRadius(1.2f * u)
            )
        }

        WearItem.PEARLS -> {
            val n = 11
            for (i in 0 until n) {
                val p = neckPoint(i / (n - 1f), 7f)
                val c = Offset(p.x * u, p.y * u)
                drawCircle(color = shade, radius = 1.9f * u, center = c + Offset(0f, 0.3f * u))
                drawCircle(color = main, radius = 1.7f * u, center = c)
                drawCircle(color = Color.White, radius = 0.55f * u, center = c + Offset(-0.5f * u, -0.6f * u))
            }
        }

        else -> {
            // Chains: chunky alternating links + a pendant
            val big = item == WearItem.ICE_CHAIN
            val drop = if (big) 11f else 9f
            val n = 14
            for (i in 0 until n) {
                val p = neckPoint(i / (n - 1f), drop)
                val c = Offset(p.x * u, p.y * u)
                val horizontal = i % 2 == 0
                val w = (if (horizontal) 3.4f else 2.2f) * u
                val h = (if (horizontal) 2.2f else 3.0f) * u
                drawOval(color = shade, topLeft = Offset(c.x - w / 2f, c.y - h / 2f + 0.3f * u), size = Size(w, h))
                drawOval(color = main, topLeft = Offset(c.x - w / 2f, c.y - h / 2f), size = Size(w, h), style = line(u, 1.2f))
            }
            val tip = neckPoint(0.5f, drop)
            val pc = Offset(tip.x * u, (tip.y + (if (big) 5.2f else 4f)) * u)
            if (big) {
                // Diamond pendant
                val gem = Path().apply {
                    moveTo(pc.x, pc.y - 4.2f * u)
                    lineTo(pc.x + 3.6f * u, pc.y - 0.8f * u)
                    lineTo(pc.x, pc.y + 4.2f * u)
                    lineTo(pc.x - 3.6f * u, pc.y - 0.8f * u)
                    close()
                }
                drawPath(gem, color = shade)
                drawPath(gem, color = Color.White, style = line(u, 0.8f))
                drawLine(Color.White, Offset(pc.x - 3.6f * u, pc.y - 0.8f * u), Offset(pc.x + 3.6f * u, pc.y - 0.8f * u), max(0.6f * u, 1f))
                drawCircle(Color.White, 0.8f * u, pc + Offset(-1.2f * u, -2f * u))
            } else {
                // Round gold medallion
                drawCircle(color = shade, radius = 3.4f * u, center = pc + Offset(0f, 0.4f * u))
                drawCircle(color = main, radius = 3.2f * u, center = pc)
                drawCircle(color = shade, radius = 1.6f * u, center = pc, style = line(u, 0.7f))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Face: mustaches
// ---------------------------------------------------------------------------

private fun DrawScope.drawMustache(u: Float, item: WearItem) {
    val main = Color(item.primary)
    val hi = Color(item.secondary)
    val handlebar = item == WearItem.HANDLEBAR
    listOf(-1f, 1f).forEach { side ->
        val p = Path().apply {
            moveTo(50f * u, 33.2f * u)
            if (handlebar) {
                cubicTo(
                    (50f + side * 4f) * u, 31.6f * u,
                    (50f + side * 9f) * u, 34.6f * u,
                    (50f + side * 11.5f) * u, 32.6f * u
                )
                // curl up at the tip
                quadraticTo((50f + side * 12.8f) * u, 30.4f * u, (50f + side * 11f) * u, 30.6f * u)
                quadraticTo((50f + side * 11.8f) * u, 33.6f * u, (50f + side * 8f) * u, 35.4f * u)
                cubicTo(
                    (50f + side * 5f) * u, 36.4f * u,
                    (50f + side * 2f) * u, 35.6f * u,
                    50f * u, 34.8f * u
                )
            } else {
                cubicTo(
                    (50f + side * 3.5f) * u, 31.8f * u,
                    (50f + side * 7f) * u, 32.4f * u,
                    (50f + side * 8.2f) * u, 34.6f * u
                )
                cubicTo(
                    (50f + side * 6.4f) * u, 36.2f * u,
                    (50f + side * 2.6f) * u, 35.8f * u,
                    50f * u, 34.8f * u
                )
            }
            close()
        }
        drawPath(p, color = main)
        drawLine(
            color = hi,
            start = Offset((50f + side * 2f) * u, 33.4f * u),
            end = Offset((50f + side * 5f) * u, 33.6f * u),
            strokeWidth = max(0.6f * u, 1f),
            cap = StrokeCap.Round
        )
    }
}

// ---------------------------------------------------------------------------
// Eyes: glasses
// ---------------------------------------------------------------------------

private val LeftEye = Offset(42.5f, 30f)
private val RightEye = Offset(57.5f, 30f)

private fun DrawScope.drawGlasses(u: Float, item: WearItem) {
    val frame = Color(item.primary)
    val lens = Color(item.secondary)
    val l = Offset(LeftEye.x * u, LeftEye.y * u)
    val r = Offset(RightEye.x * u, RightEye.y * u)
    when (item) {
        WearItem.ROUND_GLASSES -> {
            listOf(l, r).forEach { c ->
                drawCircle(color = lens, radius = 5.2f * u, center = c)
                drawCircle(color = frame, radius = 5.2f * u, center = c, style = line(u, 1.1f))
            }
            drawLine(frame, Offset(l.x + 5.2f * u, l.y - 0.6f * u), Offset(r.x - 5.2f * u, r.y - 0.6f * u), max(1f * u, 1f))
            drawLine(frame, Offset(l.x - 5.2f * u, l.y - 0.8f * u), Offset(33f * u, 28.6f * u), max(1f * u, 1f), cap = StrokeCap.Round)
            drawLine(frame, Offset(r.x + 5.2f * u, r.y - 0.8f * u), Offset(67f * u, 28.6f * u), max(1f * u, 1f), cap = StrokeCap.Round)
        }

        WearItem.SUNGLASSES -> {
            listOf(l, r).forEach { c ->
                val shape = Path().apply {
                    moveTo(c.x - 6f * u, c.y - 3.4f * u)
                    lineTo(c.x + 6f * u, c.y - 3.4f * u)
                    quadraticTo(c.x + 6.2f * u, c.y + 4.4f * u, c.x, c.y + 4.4f * u)
                    quadraticTo(c.x - 6.2f * u, c.y + 4.4f * u, c.x - 6f * u, c.y - 3.4f * u)
                    close()
                }
                drawPath(shape, color = lens)
                drawPath(shape, color = frame, style = line(u, 1.1f))
                drawLine(
                    Color(0x80FFFFFF),
                    Offset(c.x - 3.6f * u, c.y - 1.6f * u),
                    Offset(c.x - 1.2f * u, c.y - 1.6f * u),
                    max(0.9f * u, 1f),
                    cap = StrokeCap.Round
                )
            }
            drawLine(frame, Offset(l.x + 6f * u, l.y - 3f * u), Offset(r.x - 6f * u, r.y - 3f * u), max(1.2f * u, 1f))
            drawLine(frame, Offset(l.x - 6f * u, l.y - 3f * u), Offset(32.5f * u, 27f * u), max(1f * u, 1f), cap = StrokeCap.Round)
            drawLine(frame, Offset(r.x + 6f * u, r.y - 3f * u), Offset(67.5f * u, 27f * u), max(1f * u, 1f), cap = StrokeCap.Round)
        }

        WearItem.PIXEL_SHADES -> {
            // Blocky 8-bit shades: a stepped black bar with white pixel glints
            val px = 1.9f * u
            val top = 27f * u
            val left = 34.4f * u
            drawRect(frame, Offset(left, top), Size(17 * px, px))
            listOf(0f, 9f).forEach { lensStart ->
                drawRect(frame, Offset(left + lensStart * px, top + px), Size(8 * px, px))
                drawRect(frame, Offset(left + (lensStart + 1) * px, top + 2 * px), Size(6 * px, px))
                drawRect(frame, Offset(left + (lensStart + 2) * px, top + 3 * px), Size(4 * px, px))
                drawRect(lens, Offset(left + (lensStart + 1) * px, top + px), Size(px, px))
                drawRect(lens, Offset(left + (lensStart + 2) * px, top + 2 * px), Size(px, px))
            }
        }

        else -> {
            // Star-shaped party glasses
            listOf(l, r).forEach { c ->
                val star = starPath(c, 6.6f * u, 3.2f * u)
                drawPath(star, color = lens)
                drawPath(star, color = frame, style = line(u, 1.2f))
            }
            drawLine(frame, Offset(l.x + 4f * u, l.y), Offset(r.x - 4f * u, r.y), max(1.1f * u, 1f))
        }
    }
}

private fun starPath(c: Offset, outer: Float, inner: Float): Path = Path().apply {
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) outer else inner
        val a = (-PI / 2 + i * PI / 5).toFloat()
        val x = c.x + cos(a) * radius
        val y = c.y + sin(a) * radius
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

// ---------------------------------------------------------------------------
// Head: beanie, cap, bucket hat, top hat, crown
// ---------------------------------------------------------------------------

private fun DrawScope.drawHat(u: Float, item: WearItem) {
    val main = Color(item.primary)
    val second = Color(item.secondary)
    when (item) {
        WearItem.BEANIE -> {
            val dome = Path().apply {
                moveTo(25f * u, 19f * u)
                cubicTo(25f * u, 4f * u, 75f * u, 4f * u, 75f * u, 19f * u)
                close()
            }
            drawPath(dome, color = main)
            // knit ribs
            for (i in 0..6) {
                val x = (31f + i * 6.3f) * u
                drawLine(second.copy(alpha = 0.35f), Offset(x, 10f * u), Offset(x, 18.5f * u), max(0.8f * u, 1f))
            }
            // folded cuff
            drawRoundRect(second, Offset(23.5f * u, 16.5f * u), Size(53f * u, 6.4f * u), CornerRadius(3f * u))
            drawRoundRect(main.copy(alpha = 0.35f), Offset(23.5f * u, 16.5f * u), Size(53f * u, 6.4f * u), CornerRadius(3f * u), style = line(u, 0.8f))
            // pompom
            drawCircle(second, 4.4f * u, Offset(50f * u, 5.2f * u))
            drawCircle(Color.White.copy(alpha = 0.6f), 1.4f * u, Offset(48.6f * u, 4f * u))
        }

        WearItem.CAP -> {
            val crown = Path().apply {
                moveTo(26f * u, 19.5f * u)
                cubicTo(26f * u, 5f * u, 74f * u, 5f * u, 74f * u, 19.5f * u)
                close()
            }
            drawPath(crown, color = main)
            // front panel
            drawPath(
                Path().apply {
                    moveTo(38f * u, 19.5f * u)
                    cubicTo(39f * u, 9f * u, 61f * u, 9f * u, 62f * u, 19.5f * u)
                    close()
                },
                color = second
            )
            drawCircle(main, 1.6f * u, Offset(50f * u, 7.4f * u))
            // brim, facing forward
            drawOval(main, Offset(30f * u, 17f * u), Size(40f * u, 7f * u))
            drawOval(Color.Black.copy(alpha = 0.18f), Offset(32f * u, 20f * u), Size(36f * u, 3.4f * u))
        }

        WearItem.BUCKET -> {
            drawPath(
                Path().apply {
                    moveTo(31f * u, 17f * u)
                    lineTo(34f * u, 6f * u)
                    quadraticTo(50f * u, 2.6f * u, 66f * u, 6f * u)
                    lineTo(69f * u, 17f * u)
                    close()
                },
                color = main
            )
            drawRect(second, Offset(32f * u, 13f * u), Size(36f * u, 2.6f * u))
            drawOval(main, Offset(21f * u, 15f * u), Size(58f * u, 8f * u))
            drawOval(second.copy(alpha = 0.6f), Offset(21f * u, 15f * u), Size(58f * u, 8f * u), style = line(u, 0.8f))
        }

        WearItem.TOP_HAT -> {
            drawRect(main, Offset(35f * u, -4f * u), Size(30f * u, 20f * u))
            drawRect(second, Offset(35f * u, 9f * u), Size(30f * u, 3.6f * u))
            drawLine(Color.White.copy(alpha = 0.18f), Offset(38f * u, -2f * u), Offset(38f * u, 8f * u), max(1.2f * u, 1f))
            drawOval(main, Offset(24f * u, 13.6f * u), Size(52f * u, 6.6f * u))
        }

        else -> {
            // Crown
            val crown = Path().apply {
                moveTo(33f * u, 17f * u)
                lineTo(33f * u, 5f * u)
                lineTo(40f * u, 11f * u)
                lineTo(45f * u, 2f * u)
                lineTo(50f * u, 9f * u)
                lineTo(55f * u, 2f * u)
                lineTo(60f * u, 11f * u)
                lineTo(67f * u, 5f * u)
                lineTo(67f * u, 17f * u)
                close()
            }
            rotate(degrees = -4f, pivot = Offset(50f * u, 14f * u)) {
                drawPath(crown, color = main)
                drawPath(crown, color = Color(0xFFA87A1E), style = line(u, 0.9f))
                drawRect(Color(0xFFD9A62E), Offset(33f * u, 13.6f * u), Size(34f * u, 3.4f * u))
                listOf(39f to second, 50f to Color(0xFF3E9E44), 61f to Color(0xFF3552B8)).forEach { (x, c) ->
                    drawCircle(c, 1.6f * u, Offset(x * u, 15.3f * u))
                }
                listOf(33f to 5f, 45f to 2f, 55f to 2f, 67f to 5f).forEach { (x, y) ->
                    drawCircle(Color(0xFFFFF4C2), 1.3f * u, Offset(x * u, y * u))
                }
            }
        }
    }
}
