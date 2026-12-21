package com.celllock.app.ui.screens

import com.celllock.app.ui.components.MeadowHero
import com.celllock.app.ui.components.MeadowSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import com.celllock.app.ui.components.PixelProgress
import com.celllock.app.ui.components.PixelSectionTitle
import com.celllock.app.ui.components.PixelSkyCard
import com.celllock.app.ui.components.PaperStatChip
import com.celllock.app.ui.components.PixelCard
import com.celllock.app.ui.components.PixelStepSlider
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.sp
import com.celllock.app.ui.components.SkyHeadline
import com.celllock.app.ui.components.SkyPill
import com.celllock.app.ui.theme.Hairline
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.domain.model.BadgeCategory
import com.celllock.app.domain.model.FocusRules
import com.celllock.app.domain.model.FocusStats
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.enforcement.PermissionHelper
import com.celllock.app.ui.components.BadgeEmblem
import com.celllock.app.ui.components.CellLockMascot
import com.celllock.app.ui.components.MascotSpeechBubble
import com.celllock.app.ui.components.dark
import com.celllock.app.ui.components.icon
import com.celllock.app.ui.theme.BrandVermilion
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperSubtle
import com.celllock.app.ui.theme.PaperWhite
import com.celllock.app.ui.theme.StatusErrorRed
import com.celllock.app.ui.theme.StatusLiveGreen
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FocusScreen(
    onOpenAchievements: () -> Unit,
    onOpenMenu: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as CellLockAppProvider).appContainer }
    val manager = container.focusModeManager
    val statsFlow = remember(manager) { manager.observeStats() }
    val stats by statsFlow.collectAsState(initial = FocusStats())
    val badgesFlow = remember(container) { container.badgeManager.observeStatuses() }
    val badges by badgesFlow.collectAsState(initial = emptyList())
    val focusBadge = badges.find { it.category == BadgeCategory.FOCUS }
    val scope = rememberCoroutineScope()

    var selected by remember { mutableIntStateOf(30) }
    var confirming by remember { mutableStateOf(false) }
    var accessibilityOn by remember { mutableStateOf(PermissionHelper.getPermissionStatus(context).isAccessibilityEnabled) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityOn = PermissionHelper.getPermissionStatus(context).isAccessibilityEnabled
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Duration picker on the pixel sky (same language as Alimentación / Uso)
        item {
            MeadowHero(
                title = "Focus Mode",
                onOpenMenu = onOpenMenu,
                mascotSize = 92.dp,
                speech = MeadowSpeech(
                    message = "Elegí cuánto tiempo querés desaparecer del celular. Yo cuido la puerta: " +
                        "ninguna app se abre hasta que termine.",
                    mood = MascotMood.THINKING
                ),
                sky = {
                Text(
                    text = "FOCUS MODE · ELEGÍ TIEMPO",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = PaperWhite.copy(alpha = 0.9f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    SkyHeadline(text = if (selected < 60) "$selected" else FocusRules.formatDuration(selected), fontSize = 48)
                    if (selected < 60) Text(
                        text = " min",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                        color = PaperWhite,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SkyPill(text = "+${FocusRules.rewardXp(selected)} XP", color = Color(0xFF9FE0B5))
                    SkyPill(text = "rendirse −${FocusRules.penaltyXp(selected)} XP", color = Color(0xFFFFC2B0))
                }
                Spacer(modifier = Modifier.height(22.dp))
                PixelStepSlider(
                    options = FocusRules.DURATIONS,
                    selected = selected,
                    onSelect = { selected = it },
                    labelFor = { if (it < 60) "$it'" else FocusRules.formatDuration(it).replace(" ", "") },
                    showLabel = { it == 5 || it % 30 == 0 }
                )
                },
                ground = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(if (accessibilityOn) 1f else 0.55f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xF2FFFFFF))
                        .clickable(enabled = accessibilityOn) { confirming = true }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(InkPrimary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "▶",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF9FE0B5)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "EMPEZAR FOCUS",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                            color = InkPrimary
                        )
                        Text(
                            text = if (accessibilityOn) "solo inicio y llamadas · ${FocusRules.formatDuration(selected)}" else "activá Accesibilidad primero",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                            color = InkMuted
                        )
                    }
                    Text(text = "›", style = MaterialTheme.typography.titleLarge, color = InkMuted)
                }
                            }
            )
            Text(
                text = "Salir antes pide tu contraseña y cuesta el doble del XP que ibas a ganar.",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
                modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)
            )
        }


        if (!accessibilityOn) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(StatusErrorRed.copy(alpha = 0.08f))
                        .clickable { PermissionHelper.openAccessibilitySettings(context) }
                        .padding(14.dp)
                ) {
                    Text(
                        text = "Activá el Servicio de Accesibilidad",
                        style = MaterialTheme.typography.titleSmall,
                        color = StatusErrorRed
                    )
                    Text(
                        text = "Sin él, Focus Mode no puede bloquear las apps. Tocá para activarlo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }
        }


        item {
            PixelSectionTitle("Tu foco", trailing = "total")
            PixelCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaperStatChip("Completados", stats.completedSessions.toString(), Modifier.weight(1f), valueColor = StatusLiveGreen)
                    PaperStatChip("Minutos", stats.completedMinutes.toString(), Modifier.weight(1f))
                    PaperStatChip(
                        "Abandonados",
                        stats.abortedSessions.toString(),
                        Modifier.weight(1f),
                        valueColor = if (stats.abortedSessions > 0) StatusErrorRed else InkPrimary
                    )
                }
            }
        }

        if (focusBadge != null) {
            item {
                PixelSectionTitle(
                    "Insignia de foco",
                    trailing = "Logros ›",
                    trailingColor = BrandVermilion,
                    onTrailingClick = onOpenAchievements
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(PaperSubtle)
                        .clickable(onClick = onOpenAchievements)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(PaperWhite)
                            .padding(4.dp)
                    ) {
                        com.celllock.app.ui.components.PixelBadge(tier = focusBadge.tier, category = BadgeCategory.FOCUS, size = 60.dp)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = focusBadge.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary
                        )
                        Text(
                            text = focusBadge.tier?.displayName ?: "Completá 15 min para Hierro",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont),
                            color = focusBadge.tier?.dark ?: InkMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        PixelProgress(
                            fraction = focusBadge.progressToNext,
                            color = focusBadge.nextTier?.dark ?: InkPrimary,
                            trackColor = Hairline,
                            segments = 16,
                            height = 6.dp
                        )
                        focusBadge.nextTier?.let { next ->
                            Text(
                                text = "${focusBadge.value} / ${focusBadge.nextThreshold} min → ${next.displayName}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                                color = InkMuted,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        if (stats.recent.isNotEmpty()) {
            item {
                PixelSectionTitle("Historial", trailing = "${stats.recent.size} sesiones")
                val format = remember { SimpleDateFormat("EEE d MMM · HH:mm", Locale("es", "AR")) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(PaperSubtle)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    stats.recent.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(if (entry.completed) StatusLiveGreen else StatusErrorRed)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${entry.plannedMinutes} min · ${if (entry.completed) "Completado" else "Abandonado"}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = InkPrimary
                                )
                                Text(
                                    text = format.format(Date(entry.startedAtMillis)),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont),
                                    color = InkMuted
                                )
                            }
                            Text(
                                text = if (entry.xpDelta >= 0) "+${entry.xpDelta} XP" else "${entry.xpDelta} XP",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                                color = PaperWhite,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (entry.completed) StatusLiveGreen else StatusErrorRed)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            containerColor = PaperWhite,
            shape = RoundedCornerShape(22.dp),
            icon = { CellLockMascot(mood = MascotMood.STRICT, size = 96.dp) },
            title = { Text("¿Listo para ${FocusRules.formatDuration(selected)}?", color = InkPrimary) },
            text = {
                Text(
                    text = "Durante ${FocusRules.formatDuration(selected)} no vas a poder abrir ninguna app (las llamadas sí). " +
                        "Si terminás ganás ${FocusRules.rewardXp(selected)} XP. " +
                        "Si te rendís, perdés ${FocusRules.penaltyXp(selected)} XP.",
                    color = InkSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirming = false
                        scope.launch { manager.start(selected) }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PaperWhite)
                ) { Text("¡Vamos!") }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text("Todavía no", color = InkSecondary) }
            }
        )
    }
}
