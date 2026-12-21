package com.celllock.app.ui.screens

import com.celllock.app.ui.components.MeadowHero
import com.celllock.app.ui.components.MeadowSpeech
import com.celllock.app.ui.components.MeadowDayPicker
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
import com.celllock.app.ui.components.AppIconCache
import com.celllock.app.ui.components.PixelColumnLabels
import com.celllock.app.ui.components.PixelColumns
import com.celllock.app.ui.components.PixelProgress
import com.celllock.app.ui.components.PixelSectionTitle
import com.celllock.app.ui.components.PixelSkyCard
import com.celllock.app.ui.components.SkyChip
import com.celllock.app.ui.components.SkyHeadline
import com.celllock.app.ui.components.SkyHeadlineShadow
import com.celllock.app.ui.components.SkyPill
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
    onOpenMenu: () -> Unit = {},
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
            // MainActivity already syncs the last 2 days on every resume.
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = PermissionHelper.getPermissionStatus(context).hasUsageStatsPermission
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // Keep "today" live while the screen is open.
    LaunchedEffect(hasPermission) {
        while (hasPermission) {
            delay(60_000L)
            tracker.sync(days = 1)
        }
    }

    val liveTodayKey by com.celllock.app.domain.model.DateUtils.todayFlow
        .collectAsState(initial = com.celllock.app.domain.model.DateUtils.todayKey())
    val today = remember(liveTodayKey) { LocalDate.parse(liveTodayKey) }
    var selected by remember(today) { mutableStateOf(today) }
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
    val lockedPackages = remember(locked) { locked.map { it.packageName }.toSet() }

    // Permission just granted and nothing stored yet → read the whole week once.
    LaunchedEffect(hasPermission, recent.isEmpty()) {
        if (hasPermission && recent.isEmpty()) tracker.syncAsync(days = 7)
    }

    // Everything each row shows, computed once per data change (not per frame while scrolling).
    val dayTotalMs = day?.totalMs ?: 0L
    val rows = remember(apps, dayTotalMs, lockedPackages) {
        val total = dayTotalMs.coerceAtLeast(1L)
        apps.map { app ->
            val share = app.foregroundMs.toFloat() / total
            UsageRowModel(
                app = app,
                time = UsageTracker.formatMs(app.foregroundMs),
                subtitle = "${app.category} · ${app.launches} ${if (app.launches == 1) "apertura" else "aperturas"} · ${(share * 100).roundToInt()}%",
                share = share.coerceIn(0f, 1f),
                isProtected = app.packageName in lockedPackages,
                canProtect = app.packageName != context.packageName
            )
        }
    }
    val categories = remember(apps) {
        apps.groupBy { it.category }
            .map { (cat, list) -> cat to list.sumOf { it.foregroundMs } }
            .sortedByDescending { it.second }
    }
    LaunchedEffect(apps) {
        AppIconCache.prefetch(context.applicationContext, apps.map { it.packageName })
    }

    val pastDays = recent.filter { it.dateKey < selectedKey && it.totalMs > 0 }.takeLast(7)
    val average = if (pastDays.isNotEmpty()) pastDays.sumOf { it.totalMs } / pastDays.size else 0L
    val previous = recent.find { it.dateKey == selected.minusDays(1).toString() }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PaperWhite),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            val currentDay = day
            val insight = remember(currentDay, apps, average, selected) {
                if (currentDay != null && currentDay.totalMs > 0) usageInsight(currentDay, apps, average, selected == today) else null
            }
            UsageHero(
                day = currentDay,
                average = average,
                previous = previous,
                isToday = selected == today,
                syncing = syncing,
                days = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } },
                selected = selected,
                onSelect = { selected = it },
                onOpenMenu = onOpenMenu,
                speech = insight?.let {
                    MeadowSpeech(
                        message = it,
                        mood = when {
                            average > 0 && currentDay!!.totalMs > average * 1.2 -> MascotMood.STRICT
                            average > 0 && currentDay!!.totalMs < average * 0.85 -> MascotMood.PROUD
                            else -> MascotMood.THINKING
                        }
                    )
                }
            )
        }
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



        if (day != null && day!!.totalMs > 0) {

            item {
                val days = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } }
                PixelSectionTitle(
                    "Últimos 7 días",
                    trailing = if (average > 0) "promedio ${UsageTracker.formatMs(average)}" else null
                )
                WeekChart(days = days, recent = recent, selected = selected, onSelect = { selected = it })
            }

            if (categories.isNotEmpty()) {
                item {
                    PixelSectionTitle("Por categoría")
                    CategoryBreakdown(categories, day!!.totalMs)
                }
            }

            item {
                PixelSectionTitle("Todas las apps", trailing = "${apps.size} apps")
            }
            items(rows, key = { it.app.packageName }, contentType = { "app" }) { row ->
                val app = row.app
                AppUsageRow(
                    row = row,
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
private fun UsageHero(
    day: UsageDay?,
    average: Long,
    previous: UsageDay?,
    isToday: Boolean,
    syncing: Boolean,
    days: List<LocalDate>,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    onOpenMenu: () -> Unit,
    speech: MeadowSpeech?
) {
    MeadowHero(
        title = "Uso del teléfono",
        onOpenMenu = onOpenMenu,
        mascotSize = 92.dp,
        speech = speech,
        sky = {
        MeadowDayPicker(days = days, selected = selected, onSelect = onSelect)
        Spacer(modifier = Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (isToday) "EN PANTALLA · HOY" else "EN PANTALLA",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = MonoFont, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, shadow = SkyHeadlineShadow
                ),
                color = PaperWhite,
                modifier = Modifier.weight(1f)
            )
            if (syncing) CircularProgressIndicator(color = PaperWhite, strokeWidth = 1.5.dp, modifier = Modifier.size(14.dp))
        }
        Spacer(modifier = Modifier.height(2.dp))
        SkyHeadline(day?.let { UsageTracker.formatMs(it.totalMs) } ?: "—", fontSize = 44)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (day != null && average > 0) {
                val diff = ((day.totalMs - average) * 100.0 / average).roundToInt()
                SkyPill(
                    "${if (diff >= 0) "▲" else "▼"} ${abs(diff)}% vs promedio",
                    color = when {
                        diff > 10 -> Color(0xFFFFC2B8)
                        diff < -10 -> Color(0xFFC6F5D5)
                        else -> PaperWhite
                    }
                )
            }
            day?.peakHour?.let { SkyPill("pico ${"%02d".format(it)}:00") }
        }

        // Hour-by-hour pixels drawn straight on the sky.
        val hourly = day?.hourlyMs ?: List(24) { 0L }
        val max = (hourly.maxOrNull() ?: 0L).coerceAtLeast(1L)
        val peak = day?.peakHour
        Spacer(modifier = Modifier.height(14.dp))
        PixelColumns(
            values = hourly.map { it.toFloat() / max },
            height = 64.dp,
            columnGap = 2.dp,
            trackColor = Color.White.copy(alpha = 0.16f)
        ) { i -> if (i == peak) Color(0xFFFFE08A) else Color.White.copy(alpha = 0.92f) }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("00", "06", "12", "18", "23").forEach {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, shadow = SkyHeadlineShadow),
                    color = PaperWhite.copy(alpha = 0.9f)
                )
            }
        }

        },
        ground = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SkyChip("Desbloqueos", day?.unlocks?.toString() ?: "—", Modifier.weight(1f))
            SkyChip("Aperturas", day?.launches?.toString() ?: "—", Modifier.weight(1f))
            SkyChip(
                "vs día anterior",
                if (day != null && previous != null && previous.totalMs > 0) {
                    val d = day.totalMs - previous.totalMs
                    (if (d >= 0) "+" else "−") + UsageTracker.formatMs(abs(d))
                } else "—",
                Modifier.weight(1f)
            )
        }
            }
    )
}

@Composable
private fun WeekChart(days: List<LocalDate>, recent: List<UsageDay>, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val values = days.map { d -> recent.find { it.dateKey == d.toString() }?.totalMs ?: 0L }
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    val selectedIndex = days.indexOf(selected).takeIf { it >= 0 }
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            values.forEachIndexed { i, v ->
                Text(
                    text = if (v > 0) UsageTracker.formatMs(v).replace(" ", "") else "",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFont, fontSize = 9.sp),
                    color = if (i == selectedIndex) InkPrimary else InkMuted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        PixelColumns(
            values = values.map { it.toFloat() / max },
            height = 92.dp,
            columnGap = 10.dp,
            trackColor = PaperHover
        ) { i -> if (i == selectedIndex) BrandVermilion else InkPrimary }
        Spacer(modifier = Modifier.height(4.dp))
        PixelColumnLabels(
            labels = days.map { it.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale("es", "AR")).uppercase() },
            selectedIndex = selectedIndex,
            onSelect = { onSelect(days[it]) }
        )
    }
}

@Composable
private fun CategoryBreakdown(categories: List<Pair<String, Long>>, totalMs: Long) {
    val total = totalMs.coerceAtLeast(1L)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 40 pixels split by category share.
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
        ) {
            val cells = 40
            val gap = 2.dp.toPx()
            val cell = (size.width - gap * (cells - 1)) / cells
            val bounds = categories.runningFold(0L) { acc, it -> acc + it.second }.map { it.toFloat() / total * cells }
            for (c in 0 until cells) {
                val idx = bounds.indexOfLast { it <= c + 0.5f }.coerceIn(0, categories.lastIndex)
                drawRect(
                    color = CategoryColors[idx % CategoryColors.size],
                    topLeft = Offset(c * (cell + gap), 0f),
                    size = Size(cell, size.height)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        categories.take(8).forEachIndexed { i, (cat, ms) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(CategoryColors[i % CategoryColors.size])
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(cat, style = MaterialTheme.typography.bodyMedium, color = InkPrimary, modifier = Modifier.weight(1f))
                Text(
                    UsageTracker.formatMs(ms),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFont, fontWeight = FontWeight.SemiBold),
                    color = InkPrimary
                )
                Text(
                    "${(ms * 100 / total)}%".padStart(5),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFont),
                    color = InkMuted
                )
            }
        }
    }
}

private class UsageRowModel(
    val app: AppUsageEntry,
    val time: String,
    val subtitle: String,
    val share: Float,
    val isProtected: Boolean,
    val canProtect: Boolean
)

private val RowTagShape = RoundedCornerShape(50)
private val ProtectedTagBg = StatusLiveGreen.copy(alpha = 0.1f)
private val ProtectTagBg = BrandVermilion.copy(alpha = 0.08f)

@Composable
private fun AppUsageRow(
    row: UsageRowModel,
    onProtect: () -> Unit,
    onOpenProtected: () -> Unit
) {
    val barColor = if (row.isProtected) StatusLiveGreen else InkPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(packageName = row.app.packageName, appName = row.app.appName, size = 38.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    row.app.appName,
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    row.time,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFont, fontWeight = FontWeight.Bold),
                    color = InkPrimary
                )
            }
            Text(
                row.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = InkMuted,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            // Pixel share bar: plain drawing, no animation state.
            PixelProgress(
                fraction = row.share,
                color = barColor,
                trackColor = PaperHover,
                segments = 20,
                height = 5.dp
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        when {
            row.isProtected -> Text(
                "PROTEGIDA",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = StatusLiveGreen,
                modifier = Modifier
                    .background(ProtectedTagBg, RowTagShape)
                    .clickable(onClick = onOpenProtected)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
            row.canProtect -> Text(
                "Proteger",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = BrandVermilion,
                modifier = Modifier
                    .background(ProtectTagBg, RowTagShape)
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
