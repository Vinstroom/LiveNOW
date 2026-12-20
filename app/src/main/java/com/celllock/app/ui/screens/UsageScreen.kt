package com.celllock.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.celllock.app.domain.CellLockAppProvider
import com.celllock.app.domain.model.LockedApp
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.enforcement.PermissionHelper
import com.celllock.app.ui.components.AppIcon
import com.celllock.app.ui.components.CleanProgressTrack
import com.celllock.app.ui.components.MascotSpeechBubble
import com.celllock.app.ui.components.QuietSectionLabel
import com.celllock.app.ui.theme.BrandVermilion
import com.celllock.app.ui.theme.Hairline
import com.celllock.app.ui.theme.InkMuted
import com.celllock.app.ui.theme.InkPrimary
import com.celllock.app.ui.theme.InkSecondary
import com.celllock.app.ui.theme.MonoFont
import com.celllock.app.ui.theme.PaperHover
import com.celllock.app.ui.theme.PaperSubtle
import com.celllock.app.ui.theme.PaperWhite
import com.celllock.app.ui.theme.StatusErrorRed
import com.celllock.app.ui.theme.StatusLiveGreen
import com.celllock.app.usage.AppUsageEntry
import com.celllock.app.usage.UsageDay
import com.celllock.app.usage.UsageTracker
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val CategoryColors = listOf(
    Color(0xFFF04425), Color(0xFF3B82F6), Color(0xFF10B981), Color(0xFFF59E0B),
    Color(0xFF8B5CF6), Color(0xFFEC4899), Color(0xFF14B8A6), Color(0xFF64748B)
)

@Composable
fun UsageScreen(
    onOpenApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val container = remember(context) { (context.applicationContext as CellLockAppProvider).appContainer }
    val tracker = container.usageTracker
    val scope = rememberCoroutineScope()

    var hasPermission by remember { mutableStateOf(PermissionHelper.getPermissionStatus(context).hasUsageStatsPermission) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = PermissionHelper.getPermissionStatus(context).hasUsageStatsPermission
                tracker.syncAsync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // Keep "today" live while the screen is open.
    LaunchedEffect(hasPermission) {
        while (hasPermission) {
            tracker.sync(days = 1)
            delay(60_000L)
        }
    }

    val today = remember { LocalDate.now() }
    var selected by remember { mutableStateOf(today) }
    val selectedKey = selected.toString()

    val dayFlow = remember(selectedKey) { tracker.observeDay(selectedKey) }
    val day by dayFlow.collectAsState(initial = null)
    val appsFlow = remember(selectedKey) { tracker.observeApps(selectedKey) }
    val apps by appsFlow.collectAsState(initial = emptyList())
    val recentFlow = remember { tracker.observeRecentDays(14) }
    val recent by recentFlow.collectAsState(initial = emptyList())
    val lockedFlow = remember { container.lockedAppRepository.observeLockedApps() }
    val locked by lockedFlow.collectAsState(initial = emptyList<LockedApp>())
    val syncing by tracker.syncing.collectAsState()
    val lockedPackages = locked.map { it.packageName }.toSet()

    val pastDays = recent.filter { it.dateKey < selectedKey && it.totalMs > 0 }.takeLast(7)
    val average = if (pastDays.isNotEmpty()) pastDays.sumOf { it.totalMs } / pastDays.size else 0L
    val previous = recent.find { it.dateKey == selected.minusDays(1).toString() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!hasPermission) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(StatusErrorRed.copy(alpha = 0.08f))
                        .clickable { PermissionHelper.openUsageAccessSettings(context) }
                        .padding(16.dp)
                ) {
                    Text("Activá \"Acceso al uso\"", style = MaterialTheme.typography.titleMedium, color = StatusErrorRed)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Para medir el tiempo de TODAS tus apps, Android pide este permiso. " +
                            "Tocá acá, buscá Live NOW y activalo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items((6 downTo 0).map { today.minusDays(it.toLong()) }) { date ->
                    val isSel = date == selected
                    val label = when (date) {
                        today -> "Hoy"
                        today.minusDays(1) -> "Ayer"
                        else -> date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale("es", "AR"))
                            .replaceFirstChar { it.uppercase() }.trimEnd('.') + " ${date.dayOfMonth}"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSel) PaperWhite else InkSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (isSel) InkPrimary else PaperSubtle)
                            .clickable { selected = date }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }
        }

        item {
            UsageHero(day = day, average = average, previous = previous, isToday = selected == today, syncing = syncing)
        }

        if (day != null && day!!.totalMs > 0) {
            item {
                MascotSpeechBubble(
                    text = usageInsight(day!!, apps, average, selected == today),
                    mood = when {
                        average > 0 && day!!.totalMs > average * 1.2 -> MascotMood.STRICT
                        average > 0 && day!!.totalMs < average * 0.85 -> MascotMood.PROUD
                        else -> MascotMood.THINKING
                    },
                    mascotSize = 92.dp,
                    maxLines = 6
                )
            }

            item {
                QuietSectionLabel("Por hora")
                HourlyChart(day!!.hourlyMs)
            }

            item {
                QuietSectionLabel("Últimos 7 días")
                WeekChart(
                    days = (6 downTo 0).map { today.minusDays(it.toLong()) },
                    recent = recent,
                    selected = selected,
                    onSelect = { selected = it }
                )
            }

            val categories = apps.groupBy { it.category }
                .map { (cat, list) -> cat to list.sumOf { it.foregroundMs } }
                .sortedByDescending { it.second }
            if (categories.isNotEmpty()) {
                item {
                    QuietSectionLabel("Por categoría")
                    CategoryBreakdown(categories, day!!.totalMs)
                }
            }

            item {
                QuietSectionLabel("Todas las apps (${apps.size})")
            }
            items(apps, key = { it.packageName }) { app ->
                AppUsageRow(
                    app = app,
                    totalMs = day!!.totalMs,
                    isProtected = app.packageName in lockedPackages,
                    canProtect = app.packageName != context.packageName,
                    onProtect = {
                        scope.launch {
                            container.lockedAppRepository.upsertLockedApp(
                                LockedApp(packageName = app.packageName, appName = app.appName)
                            )
                            Toast.makeText(context, "${app.appName} ahora está protegida (10m por sesión · 1h por día)", Toast.LENGTH_LONG).show()
                        }
                    },
                    onOpenProtected = onOpenApps
                )
            }
        } else if (hasPermission) {
            item {
                Text(
                    text = if (syncing) "Leyendo el uso de tus apps…" else "Sin uso registrado para este día.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkMuted,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            }
        }
    }
}

@Composable
private fun UsageHero(day: UsageDay?, average: Long, previous: UsageDay?, isToday: Boolean, syncing: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(InkPrimary)
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (isToday) "Tiempo en el celular hoy" else "Tiempo en el celular",
                style = MaterialTheme.typography.labelLarge,
                color = PaperWhite.copy(alpha = 0.7f),
                modifier = Modifier.weight(1f)
            )
            if (syncing) CircularProgressIndicator(color = PaperWhite, strokeWidth = 1.5.dp, modifier = Modifier.size(14.dp))
        }
        Text(
            text = day?.let { UsageTracker.formatMs(it.totalMs) } ?: "—",
            style = MaterialTheme.typography.displaySmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold, fontSize = 44.sp),
            color = PaperWhite
        )
        if (day != null && average > 0) {
            val diff = ((day.totalMs - average) * 100.0 / average).roundToInt()
            Text(
                text = "${if (diff >= 0) "▲" else "▼"} ${abs(diff)}% vs tu promedio (${UsageTracker.formatMs(average)})",
                style = MaterialTheme.typography.bodySmall,
                color = if (diff > 10) Color(0xFFFF9C8F) else if (diff < -10) Color(0xFF9FE0B5) else PaperWhite.copy(alpha = 0.8f)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroStat("Desbloqueos", day?.unlocks?.toString() ?: "—", Modifier.weight(1f))
            HeroStat("Aperturas", day?.launches?.toString() ?: "—", Modifier.weight(1f))
            HeroStat(
                "vs día anterior",
                if (day != null && previous != null && previous.totalMs > 0) {
                    val d = day.totalMs - previous.totalMs
                    (if (d >= 0) "+" else "−") + UsageTracker.formatMs(abs(d))
                } else "—",
                Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold), color = PaperWhite, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = PaperWhite.copy(alpha = 0.65f), maxLines = 1)
    }
}

@Composable
private fun HourlyChart(hourly: List<Long>) {
    val max = (hourly.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val peak = hourly.withIndex().maxByOrNull { it.value }?.index
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(PaperSubtle)
            .padding(14.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            val slot = size.width / 24f
            val barW = slot * 0.62f
            hourly.forEachIndexed { h, ms ->
                val frac = ms.toFloat() / max
                val barH = (size.height * frac).coerceAtLeast(if (ms > 0) 3f else 1.5f)
                drawRoundRect(
                    color = when {
                        h == peak && ms > 0 -> BrandVermilion
                        ms > 0 -> InkPrimary.copy(alpha = 0.75f)
                        else -> Hairline
                    },
                    topLeft = Offset(h * slot + (slot - barW) / 2f, size.height - barH),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("00", "06", "12", "18", "23").forEach {
                Text(it, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont), color = InkMuted)
            }
        }
        if (peak != null && hourly[peak] > 0) {
            Text(
                text = "Hora pico: ${"%02d".format(peak)}:00 (${UsageTracker.formatMs(hourly[peak])})",
                style = MaterialTheme.typography.labelMedium,
                color = InkSecondary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun WeekChart(days: List<LocalDate>, recent: List<UsageDay>, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val values = days.map { d -> recent.find { it.dateKey == d.toString() }?.totalMs ?: 0L }
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(PaperSubtle)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom
    ) {
        days.forEachIndexed { i, date ->
            val v = values[i]
            val isSel = date == selected
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelect(date) }
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = if (v > 0) UsageTracker.formatMs(v).substringBefore(' ') else "",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontSize = 10.sp),
                    color = if (isSel) InkPrimary else InkMuted,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height((90 * v.toFloat() / max).dp.coerceAtLeast(3.dp))
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSel) BrandVermilion else InkPrimary.copy(alpha = 0.25f))
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale("es", "AR")).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSel) InkPrimary else InkMuted
                )
            }
        }
    }
}

@Composable
private fun CategoryBreakdown(categories: List<Pair<String, Long>>, totalMs: Long) {
    val total = totalMs.coerceAtLeast(1L)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(PaperSubtle)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(6.dp))
        ) {
            categories.forEachIndexed { i, (_, ms) ->
                val w = ms.toFloat() / total
                if (w > 0.005f) {
                    Box(
                        modifier = Modifier
                            .weight(w)
                            .fillMaxSize()
                            .background(CategoryColors[i % CategoryColors.size])
                    )
                }
            }
        }
        categories.take(8).forEachIndexed { i, (cat, ms) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(CategoryColors[i % CategoryColors.size])
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(cat, style = MaterialTheme.typography.bodyMedium, color = InkPrimary, modifier = Modifier.weight(1f))
                Text(
                    "${UsageTracker.formatMs(ms)} · ${(ms * 100 / total)}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont),
                    color = InkSecondary
                )
            }
        }
    }
}

@Composable
private fun AppUsageRow(
    app: AppUsageEntry,
    totalMs: Long,
    isProtected: Boolean,
    canProtect: Boolean,
    onProtect: () -> Unit,
    onOpenProtected: () -> Unit
) {
    val share = app.foregroundMs.toFloat() / totalMs.coerceAtLeast(1L)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(PaperWhite)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(packageName = app.packageName, appName = app.appName, size = 38.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    app.appName,
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    UsageTracker.formatMs(app.foregroundMs),
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = InkPrimary
                )
            }
            Text(
                "${app.category} · ${app.launches} ${if (app.launches == 1) "apertura" else "aperturas"} · ${(share * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            CleanProgressTrack(
                progress = share,
                color = if (isProtected) StatusLiveGreen else InkPrimary,
                trackColor = PaperHover,
                height = 3.dp
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        when {
            isProtected -> Text(
                "PROTEGIDA",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = StatusLiveGreen,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(StatusLiveGreen.copy(alpha = 0.1f))
                    .clickable(onClick = onOpenProtected)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
            canProtect -> Text(
                "Proteger",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = BrandVermilion,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(BrandVermilion.copy(alpha = 0.08f))
                    .clickable(onClick = onProtect)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

/** Meek's local read of the day. */
private fun usageInsight(day: UsageDay, apps: List<AppUsageEntry>, average: Long, isToday: Boolean): String {
    val parts = mutableListOf<String>()
    val total = UsageTracker.formatMs(day.totalMs)
    parts += if (average > 0) {
        val diff = ((day.totalMs - average) * 100.0 / average).roundToInt()
        when {
            diff > 15 -> "${if (isToday) "Hoy llevás" else "Ese día usaste"} $total: $diff% más que tu promedio. Bajemos un cambio."
            diff < -15 -> "${if (isToday) "Hoy llevás" else "Ese día usaste"} $total, ${abs(diff)}% menos que tu promedio. ¡Bien ahí!"
            else -> "${if (isToday) "Hoy llevás" else "Ese día usaste"} $total, parecido a tu promedio."
        }
    } else "${if (isToday) "Hoy llevás" else "Ese día usaste"} $total en el celular."
    apps.firstOrNull()?.let { top ->
        val share = (top.foregroundMs * 100 / day.totalMs.coerceAtLeast(1L))
        parts += "${top.appName} se llevó el $share% (${UsageTracker.formatMs(top.foregroundMs)})."
    }
    val social = apps.filter { it.category == "Redes sociales" || it.category == "Video" }.sumOf { it.foregroundMs }
    if (social > 30 * 60_000L) parts += "Redes y video: ${UsageTracker.formatMs(social)}."
    day.peakHour?.let { h ->
        parts += when (h) {
            in 0..5 -> "Tu hora pico fue a las ${"%02d".format(h)}:00: de madrugada te cuesta soltarlo."
            in 22..23 -> "Pico a las $h:00: el celu antes de dormir te roba sueño."
            else -> "Tu hora pico fue a las ${"%02d".format(h)}:00."
        }
    }
    if (day.unlocks >= 80) parts += "${day.unlocks} desbloqueos es mucho: probá un Focus Mode."
    return parts.joinToString(" ")
}
