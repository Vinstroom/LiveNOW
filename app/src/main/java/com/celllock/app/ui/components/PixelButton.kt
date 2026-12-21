package com.celllock.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.celllock.app.ui.theme.MonoFont

/** Rectangle whose corners are cut in two square steps, like a sprite. */
class PixelCornerShape(private val step: Dp = 4.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val s = with(density) { step.toPx() }
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(2 * s, 0f)
            lineTo(w - 2 * s, 0f); lineTo(w - 2 * s, s); lineTo(w - s, s); lineTo(w - s, 2 * s); lineTo(w, 2 * s)
            lineTo(w, h - 2 * s); lineTo(w - s, h - 2 * s); lineTo(w - s, h - s); lineTo(w - 2 * s, h - s); lineTo(w - 2 * s, h)
            lineTo(2 * s, h); lineTo(2 * s, h - s); lineTo(s, h - s); lineTo(s, h - 2 * s); lineTo(0f, h - 2 * s)
            lineTo(0f, 2 * s); lineTo(s, 2 * s); lineTo(s, s); lineTo(2 * s, s)
            close()
        }
        return Outline.Generic(path)
    }
}

enum class PixelButtonStyle(val face: Color, val highlight: Color, val base: Color, val text: Color) {
    GO(Color(0xFF5DBB4F), Color(0xFF8FDA7C), Color(0xFF2E7A2A), Color.White),
    SKY(Color(0xFF4FB3EC), Color(0xFF8ACFF3), Color(0xFF1F6FA6), Color.White),
    DISABLED(Color(0xFFE3E6EA), Color(0xFFF1F3F5), Color(0xFFC4C9CF), Color(0xFF8A9099))
}

/**
 * Retro pixel button: stepped corners, a light top highlight and a darker base under it.
 * While pressed the face drops onto the base, like a game-controller key.
 */
@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: PixelButtonStyle = PixelButtonStyle.GO,
    height: Dp = 58.dp
) {
    val colors = if (enabled) style else PixelButtonStyle.DISABLED
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth = 5.dp
    val drop = if (pressed && enabled) depth else 0.dp
    val shape = remember { PixelCornerShape(step = 4.dp) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
    ) {
        // Base (the "side" of the key)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height - depth)
                .offset(y = depth)
                .clip(shape)
                .background(colors.base)
        )
        // Face
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height - depth)
                .offset(y = drop)
                .clip(shape)
                .background(colors.face),
            contentAlignment = Alignment.Center
        ) {
            // Top highlight strip
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 8.dp)
                    .fillMaxWidth()
                    .height(4.dp)
                    .offset(y = 4.dp)
                    .background(colors.highlight)
            )
            Text(
                text = text.uppercase(),
                style = TextStyle(
                    fontFamily = MonoFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    letterSpacing = 1.5.sp,
                    shadow = if (enabled) Shadow(colors.base, Offset(0f, 3f), 0f) else null
                ),
                color = colors.text
            )
        }
    }
}

private val ButtonInk = Color(0xFF12324A)
private val ButtonBase = Color(0xFF0B2234)

/** What the button's window shows. */
enum class ButtonScene(
    val frame: Color,
    val base: Color,
    val textShadow: Color,
    val text: Color,
    val chevron: Color,
    val highlight: Color
) {
    /** Leaving / positive actions: sky and grass. */
    MEADOW(Color(0xFF12324A), Color(0xFF0B2234), Color(0xFF12324A), Color.White, Color.White, Color(0x73FFFFFF)),
    /** Going into a blocked app: lava, flames and embers. */
    INFERNO(Color(0xFF1A0505), Color(0xFF050101), Color(0xFF5A0E06), Color(0xFFFFE6C8), Color(0xFFFF8A2A), Color(0x55FF7A3A))
}

/**
 * The app's signature CTA: a little window onto the pixel meadow (sky, drifting clouds, grass)
 * framed by a dark pixel border, with Meek standing on the grass and pixel chevrons that march
 * towards the right. It sits on a darker base and drops onto it while pressed.
 * Disabled: the scene fades to grey, Meek dozes and the chevrons stop.
 */
@Composable
fun MeadowButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 68.dp,
    scene: ButtonScene = ButtonScene.MEADOW,
    showMeek: Boolean = scene == ButtonScene.MEADOW
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth = 6.dp
    val drop = if (pressed && enabled) depth - 1.dp else 0.dp
    val shape = remember { PixelCornerShape(step = 4.dp) }
    val faceHeight = height - depth
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Grass starts ~62% down the inner window.
    val horizonPx = with(density) { ((faceHeight - 6.dp) * 0.62f).toPx() }

    val march = if (enabled) {
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "meadow_btn")
        val v by t.animateFloat(
            initialValue = 0f,
            targetValue = 3f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.LinearEasing)
            ),
            label = "meadow_btn_march"
        )
        v
    } else -1f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
    ) {
        // Base under the key
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(faceHeight)
                .offset(y = depth)
                .clip(shape)
                .background(if (enabled) scene.base else Color(0xFF3A3438))
        )
        // Face: dark pixel frame + meadow window
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(faceHeight)
                .offset(y = drop)
                .clip(shape)
                .background(if (enabled) scene.frame else Color(0xFF4A4448))
                .padding(3.dp)
                .clip(PixelCornerShape(step = 3.dp))
        ) {
            when (scene) {
                ButtonScene.MEADOW -> PixelMeadowScene(
                    modifier = Modifier.matchParentSize(),
                    horizonPx = horizonPx,
                    pixel = 3.dp,
                    animate = enabled
                )
                ButtonScene.INFERNO -> PixelInfernoScene(
                    modifier = Modifier.matchParentSize(),
                    pixel = 3.dp,
                    animate = enabled
                )
            }
            if (!enabled) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(if (scene == ButtonScene.INFERNO) Color(0xB82A2628) else Color(0xB3E3E6EA))
                )
            }
            // Inner top highlight, like light hitting the frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(if (enabled) scene.highlight else Color.White.copy(alpha = 0.15f))
            )

            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .matchParentSize()
                    .padding(start = if (showMeek) 6.dp else 18.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showMeek) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(48.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        CellLockMascot(
                            mood = if (enabled) com.celllock.app.domain.model.MascotMood.CHEERING
                            else com.celllock.app.domain.model.MascotMood.SLEEPY,
                            size = 46.dp,
                            modifier = Modifier.offset(y = 6.dp)
                        )
                    }
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = text.uppercase(),
                    style = TextStyle(
                        fontFamily = MonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = 1.5.sp,
                        shadow = if (enabled) Shadow(scene.textShadow, Offset(3f, 3f), 0f) else null
                    ),
                    color = when {
                        enabled -> scene.text
                        scene == ButtonScene.INFERNO -> Color.White.copy(alpha = 0.55f)
                        else -> ButtonInk.copy(alpha = 0.7f)
                    },
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                if (enabled) PixelChevrons(phase = march, color = scene.chevron, shadow = scene.textShadow)
            }
        }
    }
}

/** Three pixel chevrons; the lit one moves left → right with [phase] (0..3). */
@Composable
private fun PixelChevrons(phase: Float, color: Color, shadow: Color) {
    androidx.compose.foundation.Canvas(
        modifier = Modifier
            .width(42.dp)
            .height(18.dp)
    ) {
        val px = 3.dp.toPx()
        val lit = phase.toInt().coerceIn(0, 2)
        for (c in 0 until 3) {
            val x0 = c * 5 * px
            val alpha = if (c == lit) 1f else 0.45f
            // ">" made of 5 pixel rows
            val rows = listOf(0 to 0, 1 to 1, 2 to 2, 3 to 1, 4 to 0)
            rows.forEach { (r, dx) ->
                // dark shadow first, then white pixel
                drawRect(shadow.copy(alpha = alpha), Offset(x0 + (dx + 1) * px, (r + 1) * px), Size(px * 1.5f, px))
                drawRect(color.copy(alpha = alpha), Offset(x0 + dx * px, r * px), Size(px * 1.5f, px))
            }
        }
    }
}
