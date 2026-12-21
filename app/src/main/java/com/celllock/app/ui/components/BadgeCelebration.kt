package com.celllock.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.celllock.app.domain.model.BadgeUnlock
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperWhite

/**
 * "¡Subiste de rango!" — shown once for badges that were unlocked while you weren't looking.
 * Several unlocks at once collapse into one screen with the best rank in front.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BadgeUnlockCelebration(
    unlocks: List<BadgeUnlock>,
    onDismiss: () -> Unit
) {
    if (unlocks.isEmpty()) return
    val context = LocalContext.current
    // Only the highest new rank per category matters.
    val best = remember(unlocks) {
        unlocks.groupBy { it.category }
            .map { (_, list) -> list.maxBy { it.tier.ordinal } }
            .sortedByDescending { it.tier.ordinal }
    }
    val hero = best.first()
    val totalXp = unlocks.sumOf { it.xpAwarded }
    val pop = remember(unlocks) { Animatable(0.3f) }

    LaunchedEffect(unlocks) {
        CelebrationSoundPlayer.playAllTasksCompleteFanfare(context)
        pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }

    val line = if (best.size == 1) {
        "¡Subiste a ${hero.category.rankTitle(hero.tier.level)}! Ahora sos ${hero.tier.displayName}."
    } else {
        "¡${best.size} insignias nuevas! La mejor: ${hero.category.rankTitle(hero.tier.level)}, rango ${hero.tier.displayName}."
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(PaperWhite)
        ) {
            ConfettiBurstOverlay(burstKey = 1, modifier = Modifier.fillMaxSize())
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (best.size == 1) "¡NUEVO RANGO!" else "¡NUEVAS INSIGNIAS!",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = hero.tier.dark
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(230.dp)) {
                    // Rotating light rays behind the new crest
                    val spin = rememberInfiniteTransition(label = "rays")
                    val angle by spin.animateFloat(
                        initialValue = 0f,
                        targetValue = 360f,
                        animationSpec = infiniteRepeatable(tween(12_000, easing = LinearEasing)),
                        label = "rays_angle"
                    )
                    val rayColor = hero.tier.light
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = center
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(rayColor.copy(alpha = 0.7f), rayColor.copy(alpha = 0f)),
                                center = c,
                                radius = size.minDimension / 2f
                            ),
                            radius = size.minDimension / 2f
                        )
                        rotate(angle, c) {
                            for (i in 0 until 14) {
                                rotate(i * 360f / 14f, c) {
                                    val ray = Path().apply {
                                        moveTo(c.x - size.width * 0.035f, c.y)
                                        lineTo(c.x, c.y - size.minDimension * 0.5f)
                                        lineTo(c.x + size.width * 0.035f, c.y)
                                        close()
                                    }
                                    drawPath(ray, rayColor.copy(alpha = 0.35f))
                                }
                            }
                        }
                    }
                    PixelBadge(
                        tier = hero.tier,
                        category = hero.category,
                        size = 180.dp,
                        modifier = Modifier.graphicsLayer {
                            scaleX = pop.value
                            scaleY = pop.value
                        }
                    )
                }
                Text(
                    text = hero.category.rankTitle(hero.tier.level),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary
                )
                Text(
                    text = hero.tier.displayName.uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = hero.tier.dark
                )

                if (best.size > 1) {
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        best.drop(1).forEach { unlock ->
                            PixelBadge(tier = unlock.tier, category = unlock.category, size = 52.dp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                MascotSpeechBubble(
                    text = line,
                    mood = MascotMood.CHEERING,
                    mascotSize = 84.dp,
                    maxLines = 4
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "+$totalXp XP",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = Color(0xFF16A34A),
                    textAlign = TextAlign.Center
                )
                val rewards = remember(unlocks) {
                    unlocks.flatMap { com.celllock.app.domain.model.WearItem.rewardsFor(it.category, it.tier.level) }
                }
                if (rewards.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    WardrobeRewardStrip(rewards)
                }
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PaperWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text("¡Genial!", style = MaterialTheme.typography.titleSmall)
                }
                Text(
                    text = "Mirá todas tus insignias en Logros",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}
