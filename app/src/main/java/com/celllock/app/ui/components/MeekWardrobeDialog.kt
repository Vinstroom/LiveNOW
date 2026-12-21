package com.celllock.app.ui.components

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.celllock.app.domain.model.BadgeStatus
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.domain.model.MeekOutfit
import com.celllock.app.domain.model.WardrobeRules
import com.celllock.app.domain.model.WearItem
import com.celllock.app.domain.model.WearSlot
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperSubtle
import com.celllock.app.ui.theme.PaperWhite
import com.celllock.app.ui.theme.StatusLiveGreen

private val WornGreen = Color(0xFF1E3A2E)

/**
 * "Armario de Meek": pick what Meek wears. Unlocked items come from achievement ranks;
 * locked ones show which rank opens them. Changes apply everywhere instantly.
 */
@Composable
fun MeekWardrobeDialog(statuses: List<BadgeStatus>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    remember(context) { MeekWardrobe.ensureLoaded(context) }
    val outfit = MeekWardrobe.outfit
    var slot by remember { mutableStateOf(WearSlot.HEAD) }
    val unlockedCount = WardrobeRules.unlockedCount(statuses)
    val total = WearItem.entries.size

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .heightIn(max = 720.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(PaperWhite)
        ) {
            // Meadow stage with Meek wearing the current outfit
            val stageHeight = 210.dp
            val horizon = with(LocalDensity.current) { (stageHeight - 38.dp).toPx() }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(stageHeight)
            ) {
                PixelMeadowScene(modifier = Modifier.fillMaxSize(), horizonPx = horizon)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ARMARIO DE MEEK",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                            color = MeadowInk
                        )
                        Text(
                            text = "$unlockedCount / $total prendas desbloqueadas",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                            color = MeadowInk.copy(alpha = 0.8f)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xE6FFFFFF))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = MeadowInk, modifier = Modifier.size(20.dp))
                    }
                }
                CellLockMascot(
                    mood = if (outfit.items.isEmpty()) MascotMood.HAPPY else MascotMood.PROUD,
                    size = 140.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                )
                if (outfit.items.isNotEmpty()) {
                    Text(
                        text = "Sacar todo",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                        color = MeadowInk,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xE6FFFFFF))
                            .clickable { MeekWardrobe.takeOffAll(context) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Slot tabs
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(WearSlot.entries) { s ->
                    val selected = s == slot
                    val wornHere = outfit[s] != null
                    Text(
                        text = s.label + if (wornHere) " •" else "",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                        color = if (selected) PaperWhite else InkPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) WornGreen else PaperSubtle)
                            .clickable { slot = s }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 14.dp, bottom = 16.dp)
            ) {
                WearItem.forSlot(slot).chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { item ->
                            val unlocked = WardrobeRules.isUnlocked(item, statuses)
                            WardrobeItemTile(
                                item = item,
                                unlocked = unlocked,
                                worn = outfit.wearing(item),
                                onClick = if (unlocked) ({ MeekWardrobe.toggle(context, item) }) else null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Text(
                    text = "Las prendas se ganan subiendo de rango en Logros. Lo que le pongas a Meek se ve en toda la app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkMuted,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

/** One clothing item: a mini Meek wearing only that piece, its name and lock state. */
@Composable
fun WardrobeItemTile(
    item: WearItem,
    unlocked: Boolean,
    worn: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    mascotSize: Dp = 64.dp
) {
    val preview = remember(item) { MeekOutfit(mapOf(item.slot to item)) }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (worn) Color(0xFFE3F4E8) else PaperSubtle)
            .then(if (worn) Modifier.border(2.dp, WornGreen, RoundedCornerShape(16.dp)) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            CellLockMascot(
                size = mascotSize,
                outfit = preview,
                modifier = Modifier.alpha(if (unlocked) 1f else 0.35f)
            )
            if (!unlocked) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xCC12324A)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = "Bloqueada", tint = Color.White, modifier = Modifier.size(15.dp))
                }
            }
        }
        Text(
            text = item.displayName,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = InkPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = when {
                worn -> "/PUESTO"
                unlocked -> "Tocá para usar"
                else -> item.requirementLabel
            },
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = if (worn) FontWeight.Bold else FontWeight.Normal),
            color = when {
                worn -> StatusLiveGreen
                unlocked -> InkSecondary
                else -> InkMuted
            },
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

/** "Nueva prenda para Meek" strip shown when a badge also unlocks clothes. */
@Composable
fun WardrobeRewardStrip(rewards: List<WearItem>, modifier: Modifier = Modifier) {
    val first = rewards.firstOrNull() ?: return
    val preview = remember(first) { MeekOutfit(mapOf(first.slot to first)) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFE3F4E8))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CellLockMascot(size = 56.dp, outfit = preview, mood = MascotMood.PROUD)
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (rewards.size == 1) "NUEVA PRENDA PARA MEEK" else "NUEVAS PRENDAS PARA MEEK",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = WornGreen
            )
            Text(
                text = rewards.joinToString(" · ") { it.displayName },
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary
            )
            Text(
                text = "Ponésela con la percha junto a Meek en Inicio",
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary
            )
        }
    }
}
