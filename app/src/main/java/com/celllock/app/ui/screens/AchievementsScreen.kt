package com.celllock.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.domain.model.Achievement
import com.celllock.app.domain.model.BadgeRules
import com.celllock.app.domain.model.BadgeStatus
import com.celllock.app.domain.model.BadgeTier
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.ui.components.BadgeEmblem
import com.celllock.app.ui.components.CleanProgressTrack
import com.celllock.app.ui.components.HairlineDivider
import com.celllock.app.ui.components.MascotSpeechBubble
import com.celllock.app.ui.components.QuietSectionLabel
import com.celllock.app.ui.components.SlashTag
import com.celllock.app.ui.components.dark
import com.celllock.app.ui.components.icon
import com.celllock.app.ui.components.light
import com.celllock.app.ui.theme.Hairline
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperHover
import com.celllock.app.ui.theme.PaperSubtle
import com.celllock.app.ui.theme.PaperWhite
import com.celllock.app.ui.theme.StatusLiveGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AchievementsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as CellLockAppProvider).appContainer }
    val statusesFlow = remember(container) { container.badgeManager.observeStatuses() }
    val statuses by statusesFlow.collectAsState(initial = emptyList())
    val classicFlow = remember(container) { container.gamificationRepository.observeAchievements() }
    val classic by classicFlow.collectAsState(initial = emptyList())
    var ladderFor by remember { mutableStateOf<BadgeStatus?>(null) }

    val overallLevel = BadgeRules.overallLevel(statuses)
    val overallTier = BadgeTier.forLevel(overallLevel)
    val earnedCount = statuses.sumOf { it.level }
    val totalCount = statuses.size * BadgeTier.entries.size

    // Meek points at the rank that is closest to unlocking.
    val closest = statuses.filter { !it.isMaxed }.maxByOrNull { it.progressToNext }
    val meekLine = when {
        statuses.isEmpty() -> "Cargando tus insignias..."
        closest == null -> "Llegaste a Retador en TODO. Sos leyenda."
        else -> {
            val next = closest.nextTier!!
            val missing = (closest.nextThreshold ?: 0) - closest.value
            "${if (missing == 1) "Te falta" else "Te faltan"} ${closest.category.amountLabel(missing)} para " +
                "${closest.category.rankTitle(next.level)} · ${next.displayName}. ¡Vamos!"
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OverallRankCard(
                tier = overallTier,
                earned = earnedCount,
                total = totalCount
            )
        }
        item {
            MascotSpeechBubble(text = meekLine, mood = MascotMood.PROUD, mascotSize = 92.dp, maxLines = 4)
        }
        item {
            QuietSectionLabel(title = "Insignias")
        }
        items(statuses, key = { it.category.id }) { status ->
            BadgeCategoryCard(status = status, onClick = { ladderFor = status })
        }

        if (classic.isNotEmpty()) {
            item {
                QuietSectionLabel(title = "Hitos (${classic.count { it.isUnlocked }}/${classic.size})")
                HairlineDivider()
            }
            items(classic, key = { "classic_${it.id}" }) { achievement ->
                ClassicAchievementRow(achievement)
                HairlineDivider()
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    ladderFor?.let { status ->
        // Keep the dialog in sync if the status updates while open.
        val live = statuses.find { it.category == status.category } ?: status
        BadgeLadderDialog(status = live, onDismiss = { ladderFor = null })
    }
}

@Composable
private fun OverallRankCard(tier: BadgeTier?, earned: Int, total: Int) {
    val dark = tier?.dark ?: Color(0xFF6B7280)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF0B1220), dark.copy(alpha = 0.95f), Color(0xFF0B1220))))
            .border(1.dp, (tier?.light ?: Color.White).copy(alpha = 0.4f), RoundedCornerShape(22.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BadgeEmblem(tier = tier, size = 124.dp, showNumeral = false, icon = com.celllock.app.domain.model.BadgeCategory.LEVEL.icon)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "RANGO GENERAL",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = Color.White.copy(alpha = 0.75f)
            )
            Text(
                text = tier?.displayName ?: "Sin rango",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
            Spacer(modifier = Modifier.height(6.dp))
            CleanProgressTrack(
                progress = if (total > 0) earned.toFloat() / total else 0f,
                color = tier?.light ?: Color.White,
                trackColor = Color.White.copy(alpha = 0.25f),
                height = 6.dp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "$earned de $total rangos desbloqueados",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun BadgeCategoryCard(status: BadgeStatus, onClick: () -> Unit) {
    val tier = status.tier
    val next = status.nextTier
    val tint = tier?.light ?: PaperHover
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(tint.copy(alpha = 0.45f), PaperSubtle, PaperSubtle)))
            .border(1.dp, (tier?.dark ?: Hairline).copy(alpha = if (tier != null) 0.25f else 1f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(start = 6.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BadgeEmblem(tier = tier, icon = status.category.icon, size = 88.dp)
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tier?.displayName?.uppercase() ?: "SIN RANGO",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = tier?.dark ?: InkMuted
            )
            Text(
                text = status.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary
            )
            Text(
                text = status.category.description,
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
                maxLines = 2
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    CleanProgressTrack(
                        progress = status.progressToNext,
                        color = (next ?: tier)?.dark ?: InkPrimary,
                        trackColor = Color.White,
                        height = 6.dp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (next == null) {
                            "${status.category.formatValue(status.value)} · rango máximo"
                        } else {
                            "${status.value} / ${status.category.formatValue(status.nextThreshold ?: 0)}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                        color = InkMuted
                    )
                }
                if (next != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        BadgeEmblem(tier = next, size = 34.dp, showNumeral = false, animated = false)
                        Text(
                            text = next.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = next.dark
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeLadderDialog(status: BadgeStatus, onDismiss: () -> Unit) {
    val dateFormat = remember { SimpleDateFormat("d MMM yyyy", Locale("es", "AR")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperWhite,
        shape = RoundedCornerShape(22.dp),
        title = {
            Column {
                Text(status.category.title, style = MaterialTheme.typography.titleLarge, color = InkPrimary)
                Text(
                    text = "${status.category.description} Hoy: ${status.category.formatValue(status.value)}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BadgeTier.entries.reversed().forEach { tier ->
                    val unlocked = status.level >= tier.level
                    val unlock = status.unlocks.find { it.tier == tier }
                    val threshold = status.category.thresholds[tier.ordinal]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (unlocked) tier.light.copy(alpha = 0.25f) else Color.Transparent)
                            .alpha(if (unlocked) 1f else 0.55f)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BadgeEmblem(tier = tier, icon = status.category.icon, size = 54.dp, showNumeral = false, animated = false)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${status.category.rankTitle(tier.level)} · ${tier.displayName}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (unlocked) tier.dark else InkPrimary
                            )
                            Text(
                                text = buildString {
                                    append(status.category.formatValue(threshold))
                                    append(" · +${tier.xpReward} XP")
                                    unlock?.let { append(" · ${dateFormat.format(Date(it.unlockedAtMillis))}") }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = InkMuted
                            )
                        }
                        if (unlocked) SlashTag(text = "/LISTO", color = StatusLiveGreen)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar", color = InkPrimary) }
        }
    )
}

@Composable
private fun ClassicAchievementRow(achievement: Achievement) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (achievement.isUnlocked) 1f else 0.5f)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = achievement.title, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
            Text(text = achievement.description, style = MaterialTheme.typography.bodySmall, color = InkMuted)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Box {
            if (achievement.isUnlocked) {
                SlashTag(text = "/LISTO", color = StatusLiveGreen)
            } else {
                Text(
                    text = "+${achievement.xpBonus} XP",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                    color = InkMuted
                )
            }
        }
    }
}
