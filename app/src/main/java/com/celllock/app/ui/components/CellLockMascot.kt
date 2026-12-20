package com.celllock.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.ui.theme.BrandVermilion
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.PaperSubtle
import com.celllock.app.ui.theme.PaperWhite
import com.celllock.app.ui.theme.SkyTop
import com.celllock.app.ui.theme.StatusLiveGreen
import kotlinx.coroutines.delay

/**
 * Minimalist Grove / Teenage-Engineering inspired companion mascot ("Bit").
 * Crisp vector silhouette with blinking pixel eyes, gentle breathing motion,
 * and reactive facial expressions tied to real user progress & AI coach mood.
 */
@Composable
fun CellLockMascot(
    mood: MascotMood = MascotMood.HAPPY,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val infinite = rememberInfiniteTransition(label = "bit_float")
    val floatOffset by infinite.animateFloat(
        initialValue = -1.8f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bit_bob"
    )

    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3400L)
            isBlinking = true
            delay(130L)
            isBlinking = false
        }
    }

    val accentColor = when (mood) {
        MascotMood.CHEERING, MascotMood.PROUD -> StatusLiveGreen
        MascotMood.STRICT -> BrandVermilion
        MascotMood.THINKING -> SkyTop
        MascotMood.SLEEPY -> Color(0xFF98A0AC)
        MascotMood.HAPPY -> BrandVermilion
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val dy = floatOffset * (h / 48f)

        // Subtle ground shadow
        drawOval(
            color = InkPrimary.copy(alpha = 0.08f),
            topLeft = Offset(w * 0.22f, h * 0.89f),
            size = Size(w * 0.56f, h * 0.08f)
        )

        // Tiny vermilion antenna stem + glowing bead on top
        drawLine(
            color = InkPrimary,
            start = Offset(w * 0.50f, h * 0.20f + dy),
            end = Offset(w * 0.50f, h * 0.11f + dy),
            strokeWidth = (w * 0.055f).coerceAtLeast(1.8f),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = accentColor,
            radius = w * 0.07f,
            center = Offset(w * 0.50f, h * 0.09f + dy)
        )

        // Crisp rounded body chassis (like a pocket companion device)
        val bodyLeft = w * 0.14f
        val bodyTop = h * 0.21f + dy
        val bodyW = w * 0.72f
        val bodyH = h * 0.62f
        val bodyCorner = w * 0.20f

        drawRoundRect(
            color = PaperSubtle,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(bodyCorner, bodyCorner)
        )
        drawRoundRect(
            color = InkPrimary,
            topLeft = Offset(bodyLeft, bodyTop),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(bodyCorner, bodyCorner),
            style = Stroke(width = (w * 0.048f).coerceAtLeast(1.6f))
        )

        // Inner dark pixel screen faceplate
        val faceLeft = bodyLeft + bodyW * 0.13f
        val faceTop = bodyTop + bodyH * 0.18f
        val faceW = bodyW * 0.74f
        val faceH = bodyH * 0.64f
        val faceCorner = w * 0.11f

        drawRoundRect(
            color = InkPrimary,
            topLeft = Offset(faceLeft, faceTop),
            size = Size(faceW, faceH),
            cornerRadius = CornerRadius(faceCorner, faceCorner)
        )

        // Expressive pixel eyes & mouth inside the dark faceplate
        val eyeY = faceTop + faceH * 0.42f
        val leftEyeX = faceLeft + faceW * 0.30f
        val rightEyeX = faceLeft + faceW * 0.70f
        val eyeSize = w * 0.068f
        val strokeW = (w * 0.045f).coerceAtLeast(1.5f)
        val eyeColor = if (mood == MascotMood.CHEERING) Color(0xFF4ADE80) else PaperWhite

        if (isBlinking || mood == MascotMood.SLEEPY) {
            drawLine(
                color = eyeColor,
                start = Offset(leftEyeX - eyeSize, eyeY),
                end = Offset(leftEyeX + eyeSize, eyeY),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawLine(
                color = eyeColor,
                start = Offset(rightEyeX - eyeSize, eyeY),
                end = Offset(rightEyeX + eyeSize, eyeY),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        } else {
            when (mood) {
                MascotMood.CHEERING, MascotMood.PROUD -> {
                    // Happy ^ ^ curved eyes
                    val leftArch = Path().apply {
                        moveTo(leftEyeX - eyeSize, eyeY + eyeSize * 0.3f)
                        quadraticTo(leftEyeX, eyeY - eyeSize * 0.9f, leftEyeX + eyeSize, eyeY + eyeSize * 0.3f)
                    }
                    val rightArch = Path().apply {
                        moveTo(rightEyeX - eyeSize, eyeY + eyeSize * 0.3f)
                        quadraticTo(rightEyeX, eyeY - eyeSize * 0.9f, rightEyeX + eyeSize, eyeY + eyeSize * 0.3f)
                    }
                    drawPath(leftArch, color = eyeColor, style = Stroke(width = strokeW, cap = StrokeCap.Round))
                    drawPath(rightArch, color = eyeColor, style = Stroke(width = strokeW, cap = StrokeCap.Round))
                }

                MascotMood.STRICT -> {
                    // Focused angled brows
                    drawLine(
                        color = BrandVermilion,
                        start = Offset(leftEyeX - eyeSize, eyeY - eyeSize * 0.4f),
                        end = Offset(leftEyeX + eyeSize, eyeY + eyeSize * 0.2f),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = BrandVermilion,
                        start = Offset(rightEyeX + eyeSize, eyeY - eyeSize * 0.4f),
                        end = Offset(rightEyeX - eyeSize, eyeY + eyeSize * 0.2f),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                }

                MascotMood.THINKING -> {
                    // One big eye, one smaller curious eye
                    drawCircle(color = SkyTop, radius = eyeSize * 0.72f, center = Offset(leftEyeX, eyeY))
                    drawCircle(color = SkyTop, radius = eyeSize * 0.46f, center = Offset(rightEyeX, eyeY - eyeSize * 0.2f))
                }

                else -> {
                    // Crisp friendly pixel dots
                    drawCircle(color = eyeColor, radius = eyeSize * 0.65f, center = Offset(leftEyeX, eyeY))
                    drawCircle(color = eyeColor, radius = eyeSize * 0.65f, center = Offset(rightEyeX, eyeY))
                }
            }
        }

        // Mouth line
        val mouthY = faceTop + faceH * 0.73f
        val mouthHalf = faceW * 0.16f
        val mouthX = faceLeft + faceW * 0.50f

        when (mood) {
            MascotMood.STRICT -> {
                drawLine(
                    color = PaperWhite.copy(alpha = 0.85f),
                    start = Offset(mouthX - mouthHalf, mouthY),
                    end = Offset(mouthX + mouthHalf, mouthY),
                    strokeWidth = strokeW * 0.85f,
                    cap = StrokeCap.Round
                )
            }

            MascotMood.THINKING -> {
                drawCircle(
                    color = SkyTop,
                    radius = w * 0.032f,
                    center = Offset(mouthX + mouthHalf * 0.4f, mouthY)
                )
            }

            else -> {
                val smile = Path().apply {
                    moveTo(mouthX - mouthHalf, mouthY - faceH * 0.03f)
                    quadraticTo(mouthX, mouthY + faceH * 0.12f, mouthX + mouthHalf, mouthY - faceH * 0.03f)
                }
                drawPath(
                    path = smile,
                    color = if (mood == MascotMood.CHEERING) Color(0xFF4ADE80) else PaperWhite,
                    style = Stroke(width = strokeW * 0.85f, cap = StrokeCap.Round)
                )
            }
        }
    }
}
