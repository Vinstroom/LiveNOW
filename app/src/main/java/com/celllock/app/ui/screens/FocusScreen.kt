package com.celllock.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.sp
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
import com.celllock.app.ui.components.CleanProgressTrack
import com.celllock.app.ui.components.HairlineDivider
import com.celllock.app.ui.components.MascotSpeechBubble
import com.celllock.app.ui.components.QuietSectionLabel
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
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MascotSpeechBubble(
                text = "Elegí cuánto tiempo querés desaparecer del celular. Yo cuido la puerta: " +
                    "ninguna app se abre hasta que termine.",
                mood = MascotMood.THINKING,
                mascotSize = 104.dp,
                maxLines = 5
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FocusRules.DURATIONS.take(2).forEach { minutes ->
                    DurationCard(minutes, selected == minutes, Modifier.weight(1f)) { selected = minutes }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FocusRules.DURATIONS.drop(2).forEach { minutes ->
                    DurationCard(minutes, selected == minutes, Modifier.weight(1f)) { selected = minutes }
                }
            }
        }

        item {
            Button(
                onClick = { confirming = true },
                enabled = accessibilityOn,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = InkPrimary, contentColor = PaperWhite),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
            ) {
                Text("Empezar Focus Mode · $selected min", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = "Solo vas a poder usar el inicio y las llamadas. Salir antes pide tu contraseña " +
                    "y cuesta el doble del XP que ibas a ganar.",
                style = MaterialTheme.typography.bodySmall,
                color = InkMuted,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        if (focusBadge != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(PaperSubtle)
                        .clickable(onClick = onOpenAchievements)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BadgeEmblem(tier = focusBadge.tier, icon = BadgeCategory.FOCUS.icon, size = 68.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = focusBadge.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = InkPrimary
                        )
                        Text(
                            text = focusBadge.tier?.displayName ?: "Completá 15 min para Hierro",
                            style = MaterialTheme.typography.labelMedium,
                            color = focusBadge.tier?.dark ?: InkMuted
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        CleanProgressTrack(
                            progress = focusBadge.progressToNext,
                            color = focusBadge.nextTier?.dark ?: InkPrimary,
                            height = 5.dp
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

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Completados", stats.completedSessions.toString(), Modifier.weight(1f))
                StatTile("Minutos", stats.completedMinutes.toString(), Modifier.weight(1f))
                StatTile("Abandonados", stats.abortedSessions.toString(), Modifier.weight(1f))
            }
        }

        if (stats.recent.isNotEmpty()) {
            item {
                QuietSectionLabel(title = "Historial")
                HairlineDivider()
            }
            items(stats.recent, key = { it.id }) { entry ->
                val format = remember { SimpleDateFormat("EEE d MMM · HH:mm", Locale("es", "AR")) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${entry.plannedMinutes} min · ${if (entry.completed) "Completado" else "Abandonado"}",
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary
                        )
                        Text(
                            text = format.format(Date(entry.startedAtMillis)),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkMuted
                        )
                    }
                    Text(
                        text = if (entry.xpDelta >= 0) "+${entry.xpDelta} XP" else "${entry.xpDelta} XP",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                        color = if (entry.completed) StatusLiveGreen else StatusErrorRed
                    )
                }
                HairlineDivider()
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
            title = { Text("¿Listo para $selected min?", color = InkPrimary) },
            text = {
                Text(
                    text = "Durante $selected minutos no vas a poder abrir ninguna app (las llamadas sí). " +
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

@Composable
private fun DurationCard(minutes: Int, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) InkPrimary else PaperSubtle)
            .border(1.dp, if (selected) InkPrimary else PaperSubtle, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = minutes.toString(),
                style = MaterialTheme.typography.displaySmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 40.sp),
                color = if (selected) PaperWhite else InkPrimary
            )
            Text(
                text = " min",
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) PaperWhite.copy(alpha = 0.8f) else InkSecondary,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        Text(
            text = "+${FocusRules.rewardXp(minutes)} XP",
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
            color = if (selected) StatusLiveGreen else StatusLiveGreen
        )
        Text(
            text = "Rendirse: −${FocusRules.penaltyXp(minutes)} XP",
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) BrandVermilion else InkMuted
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(PaperSubtle)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
            color = InkPrimary
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = InkMuted)
    }
}
