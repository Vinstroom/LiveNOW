package com.celllock.app.ui.components

import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import kotlin.math.abs

/** Dark ink that reads well on the celeste pixel sky. */
val MeadowInk = Color(0xFF12324A)

/** What Meek says inside a [MeadowHero]. */
class MeadowSpeech(
    val message: String,
    val mood: MascotMood,
    val name: String = "Meek",
    val onClick: (() -> Unit)? = null,
    val headerExtras: (@Composable RowScope.() -> Unit)? = null,
    /** Shows a translucent hanger at Meek's top-left that opens the wardrobe. */
    val onOpenWardrobe: (() -> Unit)? = null,
    /** Drive Meek's mouth from outside (e.g. the Coach chat); the bubble then shows [message] statically. */
    val talking: Boolean? = null
)

/**
 * Full-bleed animated pixel meadow that reaches the status bar (the Home look), used as the
 * first item of every pixel screen. It draws its own menu button + title, so the app top bar
 * is hidden on these screens.
 *
 * Layout, top → bottom: top bar · [sky] · Meek standing on the grass (optional) · [ground].
 * The meadow starts at Meek's feet, or right above [ground] when there is no Meek.
 *
 * @param sidePadding the horizontal content padding of the list the hero sits in; the hero
 *        breaks out of it to reach both screen edges.
 */
@Composable
fun MeadowHero(
    title: String,
    onOpenMenu: (() -> Unit)?,
    modifier: Modifier = Modifier,
    sidePadding: Dp = 20.dp,
    action: (@Composable () -> Unit)? = null,
    topBar: (@Composable RowScope.() -> Unit)? = null,
    speech: MeadowSpeech? = null,
    mascotSize: Dp = 96.dp,
    sky: @Composable ColumnScope.() -> Unit = {},
    ground: @Composable ColumnScope.() -> Unit = {}
) {
    val density = LocalDensity.current
    var horizonPx by remember { mutableFloatStateOf(-1f) }
    val coords = remember { arrayOfNulls<LayoutCoordinates>(2) }
    val sinkPx = with(density) { (if (speech != null) 14.dp else 10.dp).toPx() }

    fun updateHorizon() {
        val hero = coords[0] ?: return
        val marker = coords[1] ?: return
        if (!hero.isAttached || !marker.isAttached) return
        val y = hero.localPositionOf(marker, Offset.Zero).y + marker.size.height - sinkPx
        if (abs(y - horizonPx) > 0.5f) horizonPx = y
    }

    Box(
        modifier = modifier
            .layout { measurable, constraints ->
                val extra = (sidePadding * 2).roundToPx()
                val width = constraints.maxWidth + extra
                val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
            }
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .onGloballyPositioned { coords[0] = it; updateHorizon() }
    ) {
        PixelMeadowScene(modifier = Modifier.matchParentSize(), horizonPx = horizonPx)

        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (topBar != null) {
                    topBar()
                } else {
                if (onOpenMenu != null) Box(
                    modifier = Modifier
                        .offset(x = (-8).dp)
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenMenu),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Menu,
                        contentDescription = "Abrir menú",
                        tint = MeadowInk,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MeadowInk,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                action?.invoke()
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            sky()

            if (speech != null) {
                Spacer(modifier = Modifier.height(12.dp))
                MeadowMeekRow(
                    speech = speech,
                    mascotSize = mascotSize,
                    markerModifier = Modifier.onGloballyPositioned { coords[1] = it; updateHorizon() }
                )
                Spacer(modifier = Modifier.height(12.dp))
            } else {
                // Invisible marker: the grass begins just above the ground content.
                Spacer(
                    modifier = Modifier
                        .height(22.dp)
                        .onGloballyPositioned { coords[1] = it; updateHorizon() }
                )
            }

            ground()
        }
    }
}

/** White action pill for the hero's top bar (e.g. "+ Nueva"). */
@Composable
fun MeadowTopAction(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
        color = MeadowInk,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xE6FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

@Composable
private fun MeadowMeekRow(speech: MeadowSpeech, mascotSize: Dp, markerModifier: Modifier) {
    val talk = rememberMascotSpeech(speech.message, enabled = speech.talking == null)
    var expanded by remember(speech.message) { mutableStateOf(false) }
    var overflowing by remember(speech.message) { mutableStateOf(false) }
    val onTap = { if (talk.isTalking) talk.skip() else speech.onClick?.invoke() ?: Unit }

    Row(verticalAlignment = Alignment.Bottom) {
        Box(modifier = markerModifier) {
            CellLockMascot(
                mood = speech.mood,
                size = mascotSize,
                talking = speech.talking ?: talk.isTalking,
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTap
                )
            )
            speech.onOpenWardrobe?.let { openWardrobe ->
                // Free-floating hanger, a bit away from Meek's head (no container).
                Icon(
                    imageVector = Icons.Outlined.Checkroom,
                    contentDescription = "Vestir a Meek",
                    tint = MeadowInk.copy(alpha = 0.5f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (-10).dp, y = (-18).dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = openWardrobe
                        )
                        .padding(6.dp)
                        .size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 28.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xF2FFFFFF))
                .clickable(onClick = onTap)
                .padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = speech.name.uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = MeadowInk
                )
                speech.headerExtras?.invoke(this)
            }
            SpeechText(
                speech = talk,
                style = MaterialTheme.typography.bodySmall,
                color = InkPrimary,
                maxLines = if (expanded) Int.MAX_VALUE else 4,
                onOverflowChange = { if (!expanded) overflowing = it }
            )
            if (overflowing || expanded) {
                Text(
                    text = if (expanded) "ver menos ▴" else "ver más ▾",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = InkSecondary,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            talk.skip()
                            expanded = !expanded
                        }
                        .padding(vertical = 2.dp)
                )
            }
        }
    }
}

/** Day chips drawn on the sky (Hoy · Ayer · Lun 14 …). */
@Composable
fun MeadowDayPicker(
    days: List<java.time.LocalDate>,
    selected: java.time.LocalDate,
    onSelect: (java.time.LocalDate) -> Unit
) {
    val today = java.time.LocalDate.now()
    // Newest day pinned to the right edge ("… Ayer · Hoy"); scroll left for older days.
    val newestFirst = remember(days) { days.sortedDescending() }
    androidx.compose.foundation.lazy.LazyRow(
        reverseLayout = true,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp, Alignment.End)
    ) {
        items(newestFirst.size) { i ->
            val date = newestFirst[i]
            val isSel = date == selected
            val label = when (date) {
                today -> "Hoy"
                today.minusDays(1) -> "Ayer"
                else -> date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale("es", "AR"))
                    .replaceFirstChar { it.uppercase() }.trimEnd('.') + " ${date.dayOfMonth}"
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                color = if (isSel) Color.White else MeadowInk,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSel) MeadowInk else Color(0xB3FFFFFF))
                    .clickable { onSelect(date) }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
    }
}
