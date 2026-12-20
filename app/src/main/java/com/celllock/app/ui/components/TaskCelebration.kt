package com.celllock.app.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.celllock.app.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Zero-latency stereo SoundPool player backed by authored acoustic marimba/pop WAVs in res/raw.
 */
object CelebrationSoundPlayer {
    @Volatile
    private var soundPool: SoundPool? = null

    @Volatile
    private var checkSoundId: Int = 0

    @Volatile
    private var allDoneSoundId: Int = 0

    @Volatile
    private var checkLoaded: Boolean = false

    @Volatile
    private var allDoneLoaded: Boolean = false

    @Volatile
    private var pendingCheckPlay: Boolean = false

    @Volatile
    private var pendingAllDonePlay: Boolean = false

    fun warmUp(context: Context) {
        ensureInitialized(context.applicationContext)
    }

    fun playTaskCompleteChime(context: Context) {
        val appContext = context.applicationContext
        if (!shouldPlaySound(appContext)) return
        val pool = ensureInitialized(appContext)
        if (checkLoaded && checkSoundId != 0) {
            pool.play(checkSoundId, 0.92f, 0.92f, 1, 0, 1.0f)
        } else {
            pendingCheckPlay = true
        }
    }

    fun playAllTasksCompleteFanfare(context: Context) {
        val appContext = context.applicationContext
        if (!shouldPlaySound(appContext)) return
        val pool = ensureInitialized(appContext)
        if (allDoneLoaded && allDoneSoundId != 0) {
            pool.play(allDoneSoundId, 1.0f, 1.0f, 1, 0, 1.0f)
        } else {
            pendingAllDonePlay = true
        }
    }

    private fun ensureInitialized(appContext: Context): SoundPool {
        soundPool?.let { return it }
        return synchronized(this) {
            soundPool?.let { return@synchronized it }
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val pool = SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(attrs)
                .build()

            pool.setOnLoadCompleteListener { sp, sampleId, status ->
                if (status != 0) return@setOnLoadCompleteListener
                if (sampleId == checkSoundId) {
                    checkLoaded = true
                    if (pendingCheckPlay) {
                        pendingCheckPlay = false
                        sp.play(checkSoundId, 0.92f, 0.92f, 1, 0, 1.0f)
                    }
                } else if (sampleId == allDoneSoundId) {
                    allDoneLoaded = true
                    if (pendingAllDonePlay) {
                        pendingAllDonePlay = false
                        sp.play(allDoneSoundId, 1.0f, 1.0f, 1, 0, 1.0f)
                    }
                }
            }

            checkSoundId = pool.load(appContext, R.raw.task_check, 1)
            allDoneSoundId = pool.load(appContext, R.raw.tasks_all_done, 1)
            soundPool = pool
            pool
        }
    }

    private fun shouldPlaySound(context: Context): Boolean {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return true
        return am.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }
}

private enum class ConfettiShape {
    RIBBON,
    SQUARE,
    DIAMOND,
    DOT
}

private data class ConfettiPiece(
    val fromLeftCannon: Boolean,
    val launchAngleRad: Float,
    val launchSpeedFraction: Float, // Relative to screen diagonal/height
    val widthDp: Float,
    val heightDp: Float,
    val shape: ConfettiShape,
    val frontColor: Color,
    val backColor: Color,
    val initialRotation: Float,
    val spinDegPerSec: Float,
    val flipFreqRad: Float,
    val flipPhase: Float,
    val swayAmpDp: Float,
    val swayFreqRad: Float,
    val swayPhase: Float,
    val drag: Float,
    val delayFraction: Float
)

/**
 * Dual bottom-corner cannon confetti burst with realistic paper drag, sinusoidal flutter sway,
 * and 3D front/back tumbling ribbons. Non-interactive (zero touch blocking).
 */
@Composable
fun ConfettiBurstOverlay(
    burstKey: Int,
    modifier: Modifier = Modifier
) {
    if (burstKey <= 0) return

    val progress = remember(burstKey) { Animatable(0f) }
    val pieces = remember(burstKey) {
        val rng = Random(burstKey * 9973 + 17)
        val vibrantPalette = listOf(
            Color(0xFFF04425), // Vermilion
            Color(0xFFFACC15), // Sunshine yellow
            Color(0xFF38BDF8), // Electric sky
            Color(0xFF22C55E), // Fresh emerald
            Color(0xFFA855F7), // Vivid violet
            Color(0xFFFB7185), // Coral pink
            Color(0xFFFB923C)  // Warm tangerine
        )

        List(96) { idx ->
            val fromLeft = idx % 2 == 0
            // Left cannon shoots up-right (-80deg..-32deg), right cannon shoots up-left (-148deg..-100deg)
            val deg = if (fromLeft) {
                -78f + rng.nextFloat() * 44f
            } else {
                -102f - rng.nextFloat() * 44f
            }
            val color = vibrantPalette[rng.nextInt(vibrantPalette.size)]
            val backColor = Color(
                red = (color.red * 0.72f).coerceIn(0f, 1f),
                green = (color.green * 0.72f).coerceIn(0f, 1f),
                blue = (color.blue * 0.72f).coerceIn(0f, 1f),
                alpha = 1f
            )
            val shapeRoll = rng.nextFloat()
            val shape = when {
                shapeRoll < 0.45f -> ConfettiShape.RIBBON
                shapeRoll < 0.72f -> ConfettiShape.SQUARE
                shapeRoll < 0.88f -> ConfettiShape.DIAMOND
                else -> ConfettiShape.DOT
            }

            ConfettiPiece(
                fromLeftCannon = fromLeft,
                launchAngleRad = (deg * PI / 180.0).toFloat(),
                launchSpeedFraction = 1.45f + rng.nextFloat() * 1.15f,
                widthDp = when (shape) {
                    ConfettiShape.RIBBON -> 5.5f + rng.nextFloat() * 4.5f
                    ConfettiShape.SQUARE -> 7.0f + rng.nextFloat() * 4.5f
                    ConfettiShape.DIAMOND -> 7.5f + rng.nextFloat() * 4.5f
                    ConfettiShape.DOT -> 5.0f + rng.nextFloat() * 3.5f
                },
                heightDp = when (shape) {
                    ConfettiShape.RIBBON -> 12.0f + rng.nextFloat() * 9.0f
                    ConfettiShape.SQUARE -> 6.5f + rng.nextFloat() * 4.0f
                    ConfettiShape.DIAMOND -> 7.5f + rng.nextFloat() * 4.5f
                    ConfettiShape.DOT -> 5.0f + rng.nextFloat() * 3.5f
                },
                shape = shape,
                frontColor = color,
                backColor = backColor,
                initialRotation = rng.nextFloat() * 360f,
                spinDegPerSec = (rng.nextFloat() - 0.5f) * 340f,
                flipFreqRad = 5.0f + rng.nextFloat() * 8.5f,
                flipPhase = rng.nextFloat() * (2f * PI.toFloat()),
                swayAmpDp = 12f + rng.nextFloat() * 26f,
                swayFreqRad = 3.2f + rng.nextFloat() * 3.8f,
                swayPhase = rng.nextFloat() * (2f * PI.toFloat()),
                drag = 2.0f + rng.nextFloat() * 1.15f,
                delayFraction = rng.nextFloat() * 0.08f
            )
        }
    }

    LaunchedEffect(burstKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 2_150, easing = LinearEasing)
        )
    }

    val rawProgress = progress.value
    if (rawProgress >= 1f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val totalDurationSec = 2.15f
        val screenW = size.width
        val screenH = size.height
        val gravity = screenH * 1.18f

        val diamondPath = Path()

        for (p in pieces) {
            val localProgress = ((rawProgress - p.delayFraction) / (1f - p.delayFraction))
            if (localProgress <= 0f || localProgress >= 1f) continue

            val t = localProgress * totalDurationSec
            val originX = if (p.fromLeftCannon) screenW * 0.04f else screenW * 0.96f
            val originY = screenH * 0.86f

            val speedPx = screenH * p.launchSpeedFraction
            val vx = cos(p.launchAngleRad) * speedPx
            val vy = sin(p.launchAngleRad) * speedPx

            // Exponential air-drag displacement + gentle flutter sway + gravity arc
            val dragFactor = (1f - exp((-p.drag * t).toDouble()).toFloat()) / p.drag
            val swayFade = (t / 0.35f).coerceIn(0f, 1f)
            val swayPx = sin(t * p.swayFreqRad + p.swayPhase) * p.swayAmpDp.dp.toPx() * swayFade

            val x = originX + vx * dragFactor + swayPx
            val y = originY + vy * dragFactor + 0.5f * gravity * t * t

            if (y > screenH + 80f || x < -80f || x > screenW + 80f) continue

            val alpha = when {
                localProgress < 0.72f -> 1f
                else -> (1f - (localProgress - 0.72f) / 0.28f).coerceIn(0f, 1f)
            }

            // 3D tumble flip cosine: positive = front face, negative = darker back face
            val flipCos = cos(t * p.flipFreqRad + p.flipPhase)
            val faceColor = (if (flipCos >= 0f) p.frontColor else p.backColor).copy(alpha = alpha)
            val flipScaleY = abs(flipCos).coerceAtLeast(0.18f)

            val wPx = p.widthDp.dp.toPx()
            val hPx = p.heightDp.dp.toPx() * flipScaleY
            val rot = p.initialRotation + p.spinDegPerSec * t

            when (p.shape) {
                ConfettiShape.DOT -> {
                    drawCircle(
                        color = faceColor,
                        radius = wPx * 0.48f,
                        center = Offset(x, y)
                    )
                }

                ConfettiShape.RIBBON, ConfettiShape.SQUARE -> {
                    rotate(degrees = rot, pivot = Offset(x, y)) {
                        drawRect(
                            color = faceColor,
                            topLeft = Offset(x - wPx / 2f, y - hPx / 2f),
                            size = Size(wPx, hPx)
                        )
                    }
                }

                ConfettiShape.DIAMOND -> {
                    rotate(degrees = rot, pivot = Offset(x, y)) {
                        diamondPath.reset()
                        diamondPath.moveTo(x, y - hPx * 0.65f)
                        diamondPath.lineTo(x + wPx * 0.55f, y)
                        diamondPath.lineTo(x, y + hPx * 0.65f)
                        diamondPath.lineTo(x - wPx * 0.55f, y)
                        diamondPath.close()
                        drawPath(path = diamondPath, color = faceColor)
                    }
                }
            }
        }
    }
}
