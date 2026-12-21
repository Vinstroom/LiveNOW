package com.celllock.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.domain.model.Achievement
import com.celllock.app.domain.model.BadgeCategory
import com.celllock.app.domain.model.BadgeRules
import com.celllock.app.domain.model.BadgeStatus
import com.celllock.app.domain.model.BadgeTier
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.domain.model.WardrobeRules
import com.celllock.app.domain.model.WearItem
import com.celllock.app.ui.components.MeadowHero
import com.celllock.app.ui.components.MeadowInk
import com.celllock.app.ui.components.MeadowSpeech
import com.celllock.app.ui.components.MeekWardrobe
import com.celllock.app.ui.components.MeekWardrobeDialog
import com.celllock.app.ui.components.PixelBadge
import com.celllock.app.ui.components.PixelCard
import com.celllock.app.ui.components.PixelProgress
import com.celllock.app.ui.components.PixelSectionTitle
import com.celllock.app.ui.components.SkyChip
import com.celllock.app.ui.components.SlashTag
import com.celllock.app.ui.components.WardrobeItemTile
import com.celllock.app.ui.components.dark
import com.celllock.app.ui.components.light
import com.celllock.app.ui.theme.BrandVermilion
import com.celllock.app.ui.theme.Hairline
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperWhite
import com.celllock.app.ui.theme.StatusLiveGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PrizeGreen = Color(0xFF1E3A2E)
private val PrizeBg = Color(0xFFE3F4E8)

@Composable
fun AchievementsScreen(modifier: Modifier = Modifier, onOpenMenu: () -> Unit = {}) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as CellLockAppProvider).appContainer }
    val statusesFlow = remember(container) { container.badgeManager.observeStatuses() }
    val statuses by statusesFlow.collectAsState(initial = emptyList())
    val classicFlow = remember(container) { container.gamificationRepository.observeAchievements() }
    val classic by classicFlow.collectAsState(initial = emptyList())
    var ladderFor by remember { mutableStateOf<BadgeStatus?>(null) }
    var showWardrobe by remember { mutableStateOf(false) }
    remember(context) { MeekWardrobe.ensureLoaded(context) }
    val outfit = MeekWardrobe.outfit

    val overallLevel = BadgeRules.overallLevel(statuses)
    val overallTier = BadgeTier.forLevel(overallLevel)
    val earnedCount = statuses.sumOf { it.level }
    val totalCount = statuses.size * BadgeTier.entries.size
    val clothesUnlocked = WardrobeRules.unlockedCount(statuses)
    val clothesTotal = WearItem.entries.size

    // Meek points at the rank that is closest to unlocking (and the clothes it gives).
    val closest = statuses.filter { !it.isMaxed }.maxByOrNull { it.progressToNext }
    val meekLine = when {
        statuses.isEmpty() -> "Cargando tus insignias..."
        closest == null -> "Llegaste a Retador en TODO. Sos leyenda."
        else -> {
            val next = closest.nextTier!!
            val missing = (closest.nextThreshold ?: 0) - closest.value
            val prize = WearItem.rewardsFor(closest.category, next.level).firstOrNull()
            "${if (missing == 1) "Te falta" else "Te faltan"} ${closest.category.amountLabel(missing)} para " +
                "${closest.category.rankTitle(next.level)} · ${next.displayName}" +
                (prize?.let { " y me gano: ${it.displayName.lowercase()}. ¡Dale!" } ?: ". ¡Vamos!")
        }
    }

    // Unlocked clothes first, then the ones closest to unlocking.
    val wardrobeOrder = remember(statuses) {
        WearItem.entries.sortedWith(
            compareByDescending<WearItem> { WardrobeRules.isUnlocked(it, statuses) }
                .thenBy { it.level - (statuses.find { s -> s.category == it.category }?.level ?: 0) }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp)
    ) {
        item {
            MeadowHero(
                title = "Logros",
                onOpenMenu = onOpenMenu,
                speech = MeadowSpeech(
                    message = meekLine,
                    mood = MascotMood.PROUD,
                    onClick = { showWardrobe = true },
                    onOpenWardrobe = { showWardrobe = true }
                ),
                sky = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PixelBadge(
                            tier = overallTier,
                            category = BadgeCategory.LEVEL,
                            size = 78.dp,
                            showNumeral = false
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "RANGO GENERAL",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                                color = MeadowInk.copy(alpha = 0.85f)
                            )
                            Text(
                                text = (overallTier?.displayName ?: "Sin rango").uppercase(),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = MonoFont,
                                    fontWeight = FontWeight.Bold,
                                    shadow = Shadow(color = Color(0x66FFFFFF), offset = Offset(0f, 3f), blurRadius = 0f)
                                ),
                                color = MeadowInk,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            PixelProgress(
                                fraction = if (totalCount > 0) earnedCount.toFloat() / totalCount else 0f,
                                color = PrizeGreen,
                                trackColor = Color(0x80FFFFFF),
                                segments = 30,
                                height = 8.dp
                            )
                        }
                    }
                },
                ground = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkyChip("Rangos", "$earnedCount/$totalCount", Modifier.weight(1f))
                        SkyChip("Prendas", "$clothesUnlocked/$clothesTotal", Modifier.weight(1f))
                        SkyChip("Puestas", "${outfit.items.size}", Modifier.weight(1f))
                    }
                }
            )
        }

        item {
            PixelSectionTitle(
                "Armario de Meek",
                trailing = "Vestir ›",
                trailingColor = BrandVermilion,
                onTrailingClick = { showWardrobe = true }
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(wardrobeOrder, key = { it.id }) { item ->
                    val unlocked = WardrobeRules.isUnlocked(item, statuses)
                    WardrobeItemTile(
                        item = item,
                        unlocked = unlocked,
                        worn = outfit.wearing(item),
                        onClick = if (unlocked) ({ MeekWardrobe.toggle(context, item) }) else ({ showWardrobe = true }),
                        modifier = Modifier.width(108.dp),
                        mascotSize = 60.dp
                    )
                }
            }
        }

        item {
            PixelSectionTitle("Insignias", trailing = "$earnedCount / $totalCount")
        }
        items(statuses, key = { it.category.id }) { status ->
            BadgeCategoryCard(status = status, onClick = { ladderFor = status })
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (classic.isNotEmpty()) {
            item {
                PixelSectionTitle("Hitos", trailing = "${classic.count { it.isUnlocked }} / ${classic.size}")
                PixelCard {
                    classic.forEachIndexed { index, achievement ->
                        if (index > 0) {
                            Spacer(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                                    .height(1.dp)
                                    .background(Hairline)
                            )
                        }
                        ClassicAchievementRow(achievement)
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    ladderFor?.let { status ->
        // Keep the dialog in sync if the status updates while open.
        val live = statuses.find { it.category == status.category } ?: status
        BadgeLadderDialog(status = live, onDismiss = { ladderFor = null })
    }
    if (showWardrobe) {
        MeekWardrobeDialog(statuses = statuses, onDismiss = { showWardrobe = false })
    }
}

@Composable
private fun BadgeCategoryCard(status: BadgeStatus, onClick: () -> Unit) {
    val tier = status.tier
    val next = status.nextTier
    val nextPrize = next?.let { WearItem.rewardsFor(status.category, it.level).firstOrNull() }
    PixelCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixelBadge(tier = tier, category = status.category, size = 76.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "▚ " + (tier?.displayName?.uppercase() ?: "SIN RANGO"),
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
                PixelProgress(
                    fraction = status.progressToNext,
                    color = (next ?: tier)?.dark ?: InkPrimary,
                    trackColor = PaperWhite,
                    segments = 20,
                    height = 7.dp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (next == null) {
                            "${status.category.formatValue(status.value)} · máximo"
                        } else {
                            "${status.value} / ${status.category.formatValue(status.nextThreshold ?: 0)}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                        color = InkMuted,
                        modifier = Modifier.weight(1f)
                    )
                    if (next != null) {
                        Text(
                            text = "→ ${next.displayName}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                            color = next.dark
                        )
                    }
                }
                if (nextPrize != null) {
                    PrizeTag("+ prenda: ${nextPrize.displayName}", Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun PrizeTag(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
        color = PrizeGreen,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(PrizeBg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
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
                Text(
                    text = "▚ " + status.category.title.uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = InkPrimary
                )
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
                    val prizes = WearItem.rewardsFor(status.category, tier.level)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (unlocked) tier.light.copy(alpha = 0.25f) else Color.Transparent)
                            .alpha(if (unlocked) 1f else 0.6f)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PixelBadge(
                            tier = tier,
                            category = status.category,
                            size = 50.dp,
                            showNumeral = false,
                            animated = false
                        )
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
                            if (prizes.isNotEmpty()) {
                                PrizeTag(
                                    "+ prenda: " + prizes.joinToString(", ") { it.displayName },
                                    Modifier.padding(top = 2.dp)
                                )
                            }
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
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = achievement.title, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
            Text(text = achievement.description, style = MaterialTheme.typography.bodySmall, color = InkMuted)
        }
        Spacer(modifier = Modifier.width(12.dp))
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
