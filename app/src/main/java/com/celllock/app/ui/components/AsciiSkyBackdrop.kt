package com.celllock.app.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import com.celllock.app.ui.theme.MeadowDeep
import com.celllock.app.ui.theme.MeadowLight
import com.celllock.app.ui.theme.MeadowMid
import com.celllock.app.ui.theme.SkyCloud
import com.celllock.app.ui.theme.SkyMid
import com.celllock.app.ui.theme.SkyTop
import kotlin.math.cos
import kotlin.math.sin

/**
 * Crisp procedural ASCII + Bayer-dithered sky & meadow landscape.
 * The bitmap is generated to match the container's aspect ratio (no stretching), so it
 * works both as a full-screen backdrop and as the fill of a small card.
 *
 * @param horizon fraction of the height where the meadow starts (0 = top, 1 = bottom).
 */
@Composable
fun AsciiSkyBackdrop(
    modifier: Modifier = Modifier,
    horizon: Float = 0.56f
) {
    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val bitmapWidth = 360
                val aspect = if (size.width > 0f) size.height / size.width else 2.1f
                val bitmapHeight = (bitmapWidth * aspect).toInt().coerceIn(40, 1600)
                val bitmap = generateAsciiSkyBitmap(bitmapWidth, bitmapHeight, horizon).asImageBitmap()
                onDrawBehind {
                    drawImage(
                        image = bitmap,
                        dstSize = IntSize(
                            size.width.toInt().coerceAtLeast(1),
                            size.height.toInt().coerceAtLeast(1)
                        )
                    )
                }
            }
    )
}

private fun generateAsciiSkyBitmap(width: Int, height: Int, horizon: Float = 0.56f): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)

    val cellSize = 10
    val cols = (width + cellSize - 1) / cellSize
    val rows = (height + cellSize - 1) / cellSize

    // 4x4 Bayer threshold matrix normalized to 0..1
    val bayer4 = arrayOf(
        floatArrayOf(0f, 8f, 2f, 10f),
        floatArrayOf(12f, 4f, 14f, 6f),
        floatArrayOf(3f, 11f, 1f, 9f),
        floatArrayOf(15f, 7f, 13f, 5f)
    )

    val asciiRamp = charArrayOf(' ', '.', ':', '-', '=', '+', '*', '#')

    val blockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE
        textSize = cellSize * 0.92f
        textAlign = Paint.Align.CENTER
    }

    val skyTopColor = SkyTop
    val skyMidColor = SkyMid
    val cloudColor = SkyCloud
    val meadowLightColor = MeadowLight
    val meadowMidColor = MeadowMid
    val meadowDeepColor = MeadowDeep

    for (r in 0 until rows) {
        val v = r.toFloat() / rows.toFloat()
        for (c in 0 until cols) {
            val u = c.toFloat() / cols.toFloat()
            val bayer = (bayer4[r and 3][c and 3] + 0.5f) / 16f

            // Organic tree/hill silhouette curving along left and bottom edges (echoing Grove backdrop)
            val treeLine = horizon +
                0.08f * sin(u * 5.2f + 0.7f) +
                0.04f * cos(u * 13.0f - 0.4f) -
                (1f - u) * 0.16f

            val isFoliage = v > treeLine

            val cellColor: Color
            val glyphColor: Color
            val density: Float

            if (!isFoliage) {
                // Sky with dithered soft clouds
                val cloudWave =
                    0.5f +
                        0.28f * sin(u * 6.5f + v * 3.2f) +
                        0.22f * cos(u * 11.0f - v * 5.5f + 1.1f) +
                        0.15f * sin((u + v) * 16.0f)

                val horizonBoost = (v / treeLine.coerceAtLeast(0.1f)).coerceIn(0f, 1f) * 0.25f
                val cloudStrength = (cloudWave + horizonBoost - 0.52f).coerceIn(0f, 1f)

                val skyGrad = lerpColor(skyTopColor, skyMidColor, (v * 1.4f).coerceIn(0f, 1f))
                val ditheredCloud = if (cloudStrength > bayer * 0.88f) {
                    lerpColor(skyGrad, cloudColor, (cloudStrength * 1.15f).coerceIn(0.35f, 0.98f))
                } else {
                    skyGrad
                }
                cellColor = ditheredCloud
                density = (1f - cloudStrength) * 0.6f + 0.1f
                glyphColor = if (cloudStrength > bayer) {
                    SkyMid.copy(alpha = 0.28f)
                } else {
                    Color.White.copy(alpha = 0.22f)
                }
            } else {
                // Sunlit foliage & meadow canopy in dithered ASCII blocks
                val depth = ((v - treeLine) / (1f - treeLine).coerceAtLeast(0.05f)).coerceIn(0f, 1f)
                val leafNoise =
                    0.5f +
                        0.32f * sin(u * 19.0f + v * 23.0f) +
                        0.18f * cos(u * 31.0f - v * 17.0f)

                val sunlit = (leafNoise - depth * 0.35f).coerceIn(0f, 1f)
                cellColor = when {
                    sunlit > bayer + 0.15f -> meadowLightColor
                    sunlit > bayer * 0.55f -> meadowMidColor
                    else -> meadowDeepColor
                }
                density = (0.35f + (1f - sunlit) * 0.65f).coerceIn(0f, 1f)
                glyphColor = Color(0xFFE7F2D5).copy(alpha = 0.22f)
            }

            val left = (c * cellSize).toFloat()
            val top = (r * cellSize).toFloat()

            blockPaint.color = cellColor.toArgb()
            canvas.drawRect(left, top, left + cellSize, top + cellSize, blockPaint)

            // Crisp ASCII stipple glyph overlay
            val glyphIdx = (density * (asciiRamp.size - 1)).toInt().coerceIn(0, asciiRamp.lastIndex)
            val ch = asciiRamp[glyphIdx]
            if (ch != ' ') {
                glyphPaint.color = glyphColor.toArgb()
                canvas.drawText(
                    ch.toString(),
                    left + cellSize * 0.5f,
                    top + cellSize * 0.82f,
                    glyphPaint
                )
            }
        }
    }

    return bitmap
}

private fun lerpColor(start: Color, end: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (end.red - start.red) * t,
        green = start.green + (end.green - start.green) * t,
        blue = start.blue + (end.blue - start.blue) * t,
        alpha = start.alpha + (end.alpha - start.alpha) * t
    )
}
