package com.celllock.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.domain.model.MeekOutfit
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.ui.graphics.Canvas as ComposeCanvas

// Plush palette
private val FurBase = Color(0xFFEEE2CE)
private val FurLight = Color(0xFFF8F0E3)
private val FurDark = Color(0xFFD9C6A8)
private val FurShade = Color(0xFFC9B392)
private val FaceTop = Color(0xFFFAEBD7)
private val FaceBottom = Color(0xFFF0D9BC)
private val FaceRim = Color(0x4DBEA582)
private val Blush = Color(0x73F59696)
private val EyeInk = Color(0xFF1C1B1F)
private val Tongue = Color(0xFFF28B82)

/**
 * "Meek" — a soft, fluffy plush companion (cream fur, peach face, rosy cheeks).
 * The furry body is rendered once into a cached bitmap; the face, blink and
 * gentle breathing bob are drawn per frame so the mascot feels alive.
 */
@Composable
fun CellLockMascot(
    mood: MascotMood = MascotMood.HAPPY,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
    talking: Boolean = false,
    /** Override for previews (wardrobe tiles); null = whatever Meek is wearing right now. */
    outfit: MeekOutfit? = null
) {
    val context = LocalContext.current
    val worn = outfit ?: remember(context) { MeekWardrobe.ensureLoaded(context) }.let { MeekWardrobe.outfit }
    val infinite = rememberInfiniteTransition(label = "bit_float")
    val bob by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bit_bob"
    )

    // Fast "chatter" cycle used for the mouth and the bouncy body while talking.
    val chatter by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 260, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bit_chatter"
    )

    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3400L)
            isBlinking = true
            delay(140L)
            isBlinking = false
        }
    }

    Spacer(
        modifier = modifier
            .size(size)
            .drawWithCache {
                val side = min(this.size.width, this.size.height)
                val u = side / 100f
                val originX = (this.size.width - side) / 2f
                val originY = (this.size.height - side) / 2f
                val bodyBitmap = renderPlushBody(
                    pixelSize = IntSize(
                        this.size.width.roundToInt().coerceAtLeast(1),
                        this.size.height.roundToInt().coerceAtLeast(1)
                    ),
                    density = this,
                    layoutDirection = layoutDirection,
                    originX = originX,
                    originY = originY,
                    u = u,
                    armsUp = mood == MascotMood.CHEERING
                )

                onDrawBehind {
                    val wave = sin(chatter * 2f * PI.toFloat())
                    val hop = if (talking) -abs(wave) * 2.6f * u else 0f
                    val dy = bob * 1.4f * u + hop
                    val squash = 1f + bob * 0.012f + if (talking) abs(wave) * 0.03f else 0f
                    val tilt = if (talking) sin(chatter * PI.toFloat()) * 3.2f - 1.6f else 0f
                    // Mouth opens/closes twice per chatter cycle
                    val mouthOpen = if (talking) abs(wave) else 0f

                    // Soft ground shadow (stays on the floor while Meek breathes)
                    val shadowScale = 1f - bob * 0.04f
                    drawOval(
                        color = Color(0x14111827),
                        topLeft = Offset(
                            originX + (50f - 24f * shadowScale) * u,
                            originY + 92.5f * u
                        ),
                        size = Size(48f * shadowScale * u, 5f * u)
                    )

                    translate(top = dy) {
                        rotate(degrees = tilt, pivot = Offset(originX + 50f * u, originY + 92f * u)) {
                            scale(
                                scaleX = 1f / squash,
                                scaleY = squash,
                                pivot = Offset(originX + 50f * u, originY + 92f * u)
                            ) {
                                drawImage(bodyBitmap)
                                translate(left = originX, top = originY) {
                                    drawPlushFace(
                                        u = u,
                                        mood = mood,
                                        blinking = isBlinking,
                                        talking = talking,
                                        mouthOpen = mouthOpen
                                    )
                                    drawMeekOutfit(u = u, outfit = worn)
                                }
                            }
                        }
                    }
                }
            }
    )
}

// ---------------------------------------------------------------------------
// Body (cached)
// ---------------------------------------------------------------------------

private fun renderPlushBody(
    pixelSize: IntSize,
    density: androidx.compose.ui.unit.Density,
    layoutDirection: androidx.compose.ui.unit.LayoutDirection,
    originX: Float,
    originY: Float,
    u: Float,
    armsUp: Boolean
): ImageBitmap {
    val bitmap = ImageBitmap(pixelSize.width, pixelSize.height)
    val canvas = ComposeCanvas(bitmap)
    CanvasDrawScope().draw(
        density = density,
        layoutDirection = layoutDirection,
        canvas = canvas,
        size = Size(pixelSize.width.toFloat(), pixelSize.height.toFloat())
    ) {
        translate(left = originX, top = originY) {
            drawPlushBody(u = u, armsUp = armsUp)
        }
    }
    return bitmap
}

private fun plushBodyPath(u: Float): Path = Path().apply {
    moveTo(50f * u, 9f * u)
    cubicTo(68f * u, 9f * u, 79f * u, 21f * u, 79f * u, 38f * u)
    cubicTo(79f * u, 44f * u, 80f * u, 48f * u, 81f * u, 53f * u)
    cubicTo(84f * u, 63f * u, 84f * u, 75f * u, 77f * u, 81f * u)
    cubicTo(69f * u, 87f * u, 31f * u, 87f * u, 23f * u, 81f * u)
    cubicTo(16f * u, 75f * u, 16f * u, 63f * u, 19f * u, 53f * u)
    cubicTo(20f * u, 48f * u, 21f * u, 44f * u, 21f * u, 38f * u)
    cubicTo(21f * u, 21f * u, 32f * u, 9f * u, 50f * u, 9f * u)
    close()
}

private fun DrawScope.drawPlushBody(u: Float, armsUp: Boolean) {
    val rnd = Random(7)
    // Thin fur strokes only look good when they're at least ~1px wide.
    val furStroke = max(0.9f * u, 0.8f)
    val bodyBrush = Brush.radialGradient(
        colorStops = arrayOf(
            0f to FurLight,
            0.6f to FurBase,
            1f to FurDark
        ),
        center = Offset(44f * u, 40f * u),
        radius = 50f * u
    )

    // Little feet peeking out under the belly
    listOf(40f, 60f).forEach { x ->
        val center = Offset(x * u, 86.5f * u)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(FurBase, FurDark),
                center = center + Offset(0f, -2f * u),
                radius = 9f * u
            ),
            topLeft = Offset(center.x - 8f * u, center.y - 6f * u),
            size = Size(16f * u, 12f * u)
        )
        drawFuzzEllipse(center, 8f * u, 6f * u, 40, 0.9f * u, FurBase, furStroke, rnd)
    }

    // Body
    val body = plushBodyPath(u)
    drawPath(path = body, brush = bodyBrush)
    drawFuzzEllipse(Offset(50f * u, 37f * u), 29f * u, 28f * u, 180, 1.1f * u, FurBase, furStroke, rnd)
    drawFuzzEllipse(Offset(50f * u, 63f * u), 32.5f * u, 22.5f * u, 200, 1.1f * u, FurBase, furStroke, rnd)

    // Fur texture
    clipPath(body) {
        repeat(if (u < 1.2f) 140 else 340) {
            val x = (15f + rnd.nextFloat() * 70f) * u
            val y = (8f + rnd.nextFloat() * 84f) * u
            val angle = rnd.nextFloat() * 6.2832f
            val len = (0.8f + rnd.nextFloat() * 1.4f) * u
            drawLine(
                color = if (rnd.nextBoolean()) Color(0x59FFFFFF) else Color(0x1FAA8C64),
                start = Offset(x, y),
                end = Offset(x + cos(angle) * len, y + sin(angle) * len),
                strokeWidth = max(0.6f * u, 0.7f),
                cap = StrokeCap.Round
            )
        }
    }

    // Stubby arms
    val armTilt = if (armsUp) 150f else 10f
    listOf(Offset(20.5f, 56f) to armTilt, Offset(79.5f, 56f) to -armTilt).forEach { (pivotUnit, degrees) ->
        val pivot = Offset(pivotUnit.x * u, pivotUnit.y * u)
        rotate(degrees = degrees, pivot = pivot) {
            val armCenter = Offset(pivot.x, pivot.y + 9f * u)
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(FurLight, FurBase, FurDark),
                    center = armCenter + Offset(0f, -4f * u),
                    radius = 14f * u
                ),
                topLeft = Offset(armCenter.x - 6.5f * u, armCenter.y - 13f * u),
                size = Size(13f * u, 26f * u)
            )
            drawFuzzEllipse(armCenter, 6.5f * u, 13f * u, 50, 0.9f * u, FurBase, furStroke, rnd)
        }
    }

    // Hood opening shadow (around the face)
    drawOval(
        color = FaceRim,
        topLeft = Offset((50f - 19.5f) * u, (31.5f - 15.2f) * u),
        size = Size(39f * u, 30.4f * u)
    )
}

/** Short fur strands radiating out of an ellipse outline → fluffy silhouette. */
private fun DrawScope.drawFuzzEllipse(
    center: Offset,
    rx: Float,
    ry: Float,
    count: Int,
    length: Float,
    color: Color,
    strokeWidth: Float,
    rnd: Random
) {
    for (i in 0 until count) {
        val t = i.toFloat() / count * 6.2832f + rnd.nextFloat() * 0.05f
        val px = center.x + cos(t) * rx
        val py = center.y + sin(t) * ry
        var nx = cos(t) / rx
        var ny = sin(t) / ry
        val nl = hypot(nx, ny)
        nx /= nl
        ny /= nl
        val len = length * (0.6f + rnd.nextFloat() * 0.7f)
        val jitter = (rnd.nextFloat() - 0.5f) * 0.6f
        drawLine(
            color = color,
            start = Offset(px - nx * len * 0.8f, py - ny * len * 0.8f),
            end = Offset(px + (nx - ny * jitter) * len, py + (ny + nx * jitter) * len),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

// ---------------------------------------------------------------------------
// Face (per frame)
// ---------------------------------------------------------------------------

private fun DrawScope.drawPlushFace(
    u: Float,
    mood: MascotMood,
    blinking: Boolean,
    talking: Boolean = false,
    mouthOpen: Float = 0f
) {
    // Face
    drawOval(
        brush = Brush.verticalGradient(
            colors = listOf(FaceTop, FaceBottom),
            startY = 17f * u,
            endY = 45f * u
        ),
        topLeft = Offset((50f - 18f) * u, (31f - 14f) * u),
        size = Size(36f * u, 28f * u)
    )

    // Rosy cheeks
    val blushColor = if (mood == MascotMood.STRICT) Blush.copy(alpha = 0.25f) else Blush
    listOf(38.5f, 61.5f).forEach { x ->
        drawOval(
            color = blushColor,
            topLeft = Offset((x - 4.2f) * u, (36f - 2.6f) * u),
            size = Size(8.4f * u, 5.2f * u)
        )
    }

    val leftEye = Offset(42.5f * u, 30f * u)
    val rightEye = Offset(57.5f * u, 30f * u)
    val line = max(1.25f * u, 1.2f)
    val lineStroke = Stroke(width = line, cap = StrokeCap.Round)

    // Eyes
    when {
        mood == MascotMood.CHEERING || mood == MascotMood.PROUD -> {
            // Happy ^ ^ eyes
            listOf(leftEye, rightEye).forEach { eye ->
                drawPath(
                    path = Path().apply {
                        moveTo(eye.x - 2.6f * u, eye.y + 1f * u)
                        quadraticTo(eye.x, eye.y - 3f * u, eye.x + 2.6f * u, eye.y + 1f * u)
                    },
                    color = EyeInk,
                    style = lineStroke
                )
            }
        }

        blinking || mood == MascotMood.SLEEPY -> {
            // Closed, relaxed eyes
            listOf(leftEye, rightEye).forEach { eye ->
                drawPath(
                    path = Path().apply {
                        moveTo(eye.x - 2.5f * u, eye.y)
                        quadraticTo(eye.x, eye.y + 2.2f * u, eye.x + 2.5f * u, eye.y)
                    },
                    color = EyeInk,
                    style = lineStroke
                )
            }
        }

        else -> {
            val look = if (mood == MascotMood.THINKING) Offset(0.7f * u, -0.9f * u) else Offset.Zero
            listOf(leftEye, rightEye).forEach { eye ->
                drawCircle(color = EyeInk, radius = 2.7f * u, center = eye + look)
                drawCircle(
                    color = Color.White,
                    radius = 0.9f * u,
                    center = eye + look + Offset(0.9f * u, -1f * u)
                )
            }
            if (mood == MascotMood.STRICT) {
                // Determined little brows
                drawLine(
                    color = EyeInk,
                    start = Offset(leftEye.x - 3f * u, leftEye.y - 5f * u),
                    end = Offset(leftEye.x + 2.4f * u, leftEye.y - 3.6f * u),
                    strokeWidth = line,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = EyeInk,
                    start = Offset(rightEye.x + 3f * u, rightEye.y - 5f * u),
                    end = Offset(rightEye.x - 2.4f * u, rightEye.y - 3.6f * u),
                    strokeWidth = line,
                    cap = StrokeCap.Round
                )
            }
        }
    }

    // Mouth
    val mouthStroke = Stroke(width = max(1.1f * u, 1.1f), cap = StrokeCap.Round)
    if (talking) {
        // Chattering open mouth (with a little tongue when wide open)
        val h = (0.9f + mouthOpen * 3.4f) * u
        val w = (4.6f + mouthOpen * 0.8f) * u
        val top = 35.2f * u
        drawOval(
            color = EyeInk,
            topLeft = Offset(50f * u - w / 2f, top),
            size = Size(w, h)
        )
        if (mouthOpen > 0.45f) {
            drawOval(
                color = Tongue,
                topLeft = Offset(50f * u - w * 0.3f, top + h * 0.55f),
                size = Size(w * 0.6f, h * 0.4f)
            )
        }
        return
    }
    when (mood) {
        MascotMood.CHEERING -> {
            val mouth = Path().apply {
                moveTo(46.5f * u, 35f * u)
                quadraticTo(50f * u, 35.6f * u, 53.5f * u, 35f * u)
                quadraticTo(53f * u, 40f * u, 50f * u, 40f * u)
                quadraticTo(47f * u, 40f * u, 46.5f * u, 35f * u)
                close()
            }
            drawPath(mouth, color = EyeInk)
            drawOval(
                color = Tongue,
                topLeft = Offset(48f * u, 37.6f * u),
                size = Size(4f * u, 2.2f * u)
            )
        }

        MascotMood.STRICT -> drawLine(
            color = EyeInk,
            start = Offset(47.5f * u, 36.2f * u),
            end = Offset(52.5f * u, 36.2f * u),
            strokeWidth = max(1.1f * u, 1.1f),
            cap = StrokeCap.Round
        )

        MascotMood.THINKING, MascotMood.SLEEPY -> {
            // Small soft "o": a filled oval with a hint of tongue, instead of a thin ring
            // (the ring turned into a blurry pixel donut at normal sizes).
            val w = 3.6f * u
            val h = 4.0f * u
            val left = 50.4f * u - w / 2f
            val top = 34.8f * u
            drawOval(color = EyeInk, topLeft = Offset(left, top), size = Size(w, h))
            drawOval(
                color = Tongue,
                topLeft = Offset(left + w * 0.22f, top + h * 0.52f),
                size = Size(w * 0.56f, h * 0.36f)
            )
        }

        else -> drawPath(
            path = Path().apply {
                moveTo(46.5f * u, 35.2f * u)
                quadraticTo(50f * u, 38.3f * u, 53.5f * u, 35.2f * u)
            },
            color = EyeInk,
            style = mouthStroke
        )
    }

    if (mood == MascotMood.SLEEPY) {
        // Tiny "z"
        val z = Path().apply {
            moveTo(70f * u, 12f * u)
            lineTo(75f * u, 12f * u)
            lineTo(70f * u, 17f * u)
            lineTo(75f * u, 17f * u)
        }
        drawPath(z, color = FurShade, style = Stroke(width = max(1f * u, 1f), cap = StrokeCap.Round))
    }
}
