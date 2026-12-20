package com.celllock.app.usage

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import com.celllock.app.data.local.AppUsageDailyEntity
import com.celllock.app.data.local.CellLockDatabase
import com.celllock.app.data.local.UsageDaySummaryEntity
import com.celllock.app.enforcement.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

data class AppUsageEntry(
    val packageName: String,
    val appName: String,
    val category: String,
    val foregroundMs: Long,
    val launches: Int
)

data class UsageDay(
    val dateKey: String,
    val totalMs: Long,
    val unlocks: Int,
    val launches: Int,
    val hourlyMs: List<Long>
) {
    val peakHour: Int? get() = hourlyMs.withIndex().maxByOrNull { it.value }?.takeIf { it.value > 0 }?.index

    companion object {
        fun from(e: UsageDaySummaryEntity) = UsageDay(
            dateKey = e.dateKey,
            totalMs = e.totalMs,
            unlocks = e.unlocks,
            launches = e.launches,
            hourlyMs = e.hourlyCsv.split(',').map { it.toLongOrNull() ?: 0L }.let { list ->
                if (list.size == 24) list else List(24) { list.getOrElse(it) { 0L } }
            }
        )
    }
}

/**
 * Screen time for EVERY app (not only the protected ones), read from Android's usage events
 * and stored per day so the history survives beyond the ~7 days Android keeps.
 */
class UsageTracker(
    context: Context,
    db: CellLockDatabase
) {
    private val appContext = context.applicationContext
    private val dao = db.usageDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val labelCache = HashMap<String, Pair<String, String>>()

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    fun hasPermission(): Boolean = PermissionHelper.getPermissionStatus(appContext).hasUsageStatsPermission

    fun observeDay(dateKey: String): Flow<UsageDay?> = dao.observeSummary(dateKey).map { it?.let(UsageDay::from) }

    fun observeApps(dateKey: String): Flow<List<AppUsageEntry>> = dao.observeApps(dateKey).map { list ->
        list.map { AppUsageEntry(it.packageName, it.appName, it.category, it.foregroundMs, it.launches) }
    }

    fun observeRecentDays(days: Int = 14): Flow<List<UsageDay>> =
        dao.observeSummariesSince(LocalDate.now().minusDays(days - 1L).toString())
            .map { list -> list.map(UsageDay::from) }

    fun syncAsync(days: Int = 7) {
        scope.launch { runCatching { sync(days) } }
    }

    /** Recomputes the last [days] days (today included) from the system's usage events. */
    suspend fun sync(days: Int = 7) = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext
        mutex.withLock {
            _syncing.value = true
            try {
                val usm = appContext.getSystemService(UsageStatsManager::class.java) ?: return@withLock
                val zone = ZoneId.systemDefault()
                val today = LocalDate.now()
                val now = System.currentTimeMillis()
                val excluded = excludedPackages()
                for (offset in (days - 1) downTo 0) {
                    val date = today.minusDays(offset.toLong())
                    val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
                    val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                    val events = readEvents(usm, dayStart - LOOKBACK_MS, minOf(dayEnd, now))
                    if (events.isEmpty()) continue
                    val usage = UsageComputation.compute(events, dayStart, dayEnd, now, excluded)
                    val stored = dao.getSummary(date.toString())
                    // Same numbers as last time → no write, so the screen doesn't re-render for nothing.
                    if (stored != null && stored.totalMs / 60_000L == usage.totalMs / 60_000L &&
                        stored.unlocks == usage.unlocks && stored.launches == usage.launches
                    ) continue
                    val apps = usage.apps.map { app ->
                        val (label, category) = labelAndCategory(app.packageName)
                        AppUsageDailyEntity(
                            dateKey = date.toString(),
                            packageName = app.packageName,
                            appName = label,
                            category = category,
                            foregroundMs = app.foregroundMs,
                            launches = app.launches
                        )
                    }
                    dao.replaceDay(
                        UsageDaySummaryEntity(
                            dateKey = date.toString(),
                            totalMs = usage.totalMs,
                            unlocks = usage.unlocks,
                            launches = usage.launches,
                            hourlyCsv = usage.hourlyMs.joinToString(","),
                            syncedAtMillis = now
                        ),
                        apps
                    )
                }
            } finally {
                _syncing.value = false
            }
        }
    }

    private fun readEvents(usm: UsageStatsManager, from: Long, to: Long): List<RawUsageEvent> {
        val result = ArrayList<RawUsageEvent>(2048)
        val events = runCatching { usm.queryEvents(from, to) }.getOrNull() ?: return result
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            when (e.eventType) {
                UsageComputation.ACTIVITY_RESUMED,
                UsageComputation.ACTIVITY_PAUSED,
                UsageComputation.ACTIVITY_STOPPED,
                UsageComputation.SCREEN_INTERACTIVE,
                UsageComputation.SCREEN_NON_INTERACTIVE,
                UsageComputation.KEYGUARD_HIDDEN,
                UsageComputation.DEVICE_SHUTDOWN -> result += RawUsageEvent(e.eventType, e.packageName.orEmpty(), e.timeStamp)
            }
        }
        return result
    }

    @Suppress("DEPRECATION")
    private fun excludedPackages(): Set<String> {
        val pm = appContext.packageManager
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launchers = runCatching {
            pm.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY).mapNotNull { it.activityInfo?.packageName }
        }.getOrDefault(emptyList())
        return (launchers + listOf("com.android.systemui", "android", "")).toSet()
    }

    @Suppress("DEPRECATION")
    private fun labelAndCategory(pkg: String): Pair<String, String> = labelCache.getOrPut(pkg) {
        val pm = appContext.packageManager
        val info = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
        val label = info?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() }
            ?.takeIf { it.isNotBlank() } ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        label to categoryOf(pkg, info)
    }

    companion object {
        /** Read a bit before midnight so an app already open at 00:00 is counted. */
        private const val LOOKBACK_MS = 3 * 3_600_000L

        private val KNOWN = listOf(
            "Redes sociales" to listOf("instagram", "facebook.katana", "zhiliaoapp.musically", "ss.android.ugc", "twitter", "x.android", "snapchat", "reddit", "pinterest", "linkedin", "threads", "tumblr", "bereal"),
            "Mensajería" to listOf("whatsapp", "telegram", "facebook.orca", "discord", "signal", "messaging", "mms", "slack", "teams", "skype"),
            "Video" to listOf("youtube", "netflix", "disney", "primevideo", "hbo", "twitch", "max", "star", "vimeo", "kick"),
            "Música" to listOf("spotify", "music", "deezer", "soundcloud", "tidal", "podcast"),
            "Juegos" to listOf("game", "supercell", "king.", "roblox", "mojang", "riotgames", "activision", "ea.", "miniclip"),
            "Navegador" to listOf("chrome", "firefox", "browser", "opera", "brave", "edge", "duckduckgo", "sbrowser"),
            "Productividad" to listOf("gmail", "docs", "sheets", "drive", "calendar", "notion", "office", "outlook", "keep", "todoist", "trello", "zoom", "meet"),
            "Compras y finanzas" to listOf("mercadolibre", "mercadopago", "amazon", "shein", "temu", "aliexpress", "bank", "banco", "uala", "brubank", "galicia", "santander", "bbva", "naranjax", "rappi", "pedidosya", "uber"),
            "Mapas" to listOf("maps", "waze", "moovit")
        )

        fun categoryOf(pkg: String, info: ApplicationInfo?): String {
            val lower = pkg.lowercase()
            KNOWN.firstOrNull { (_, keys) -> keys.any { lower.contains(it) } }?.let { return it.first }
            if (lower == "com.celllock.app") return "Live NOW"
            return when (info?.category) {
                ApplicationInfo.CATEGORY_GAME -> "Juegos"
                ApplicationInfo.CATEGORY_AUDIO -> "Música"
                ApplicationInfo.CATEGORY_VIDEO -> "Video"
                ApplicationInfo.CATEGORY_IMAGE -> "Fotos"
                ApplicationInfo.CATEGORY_SOCIAL -> "Redes sociales"
                ApplicationInfo.CATEGORY_NEWS -> "Noticias"
                ApplicationInfo.CATEGORY_MAPS -> "Mapas"
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productividad"
                else -> if (info != null && (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0) "Sistema" else "Otras"
            }
        }

        fun formatMs(ms: Long): String {
            val minutes = (ms / 60_000L).toInt()
            return when {
                ms in 1..59_999 -> "<1m"
                minutes < 60 -> "${minutes}m"
                minutes % 60 == 0 -> "${minutes / 60}h"
                else -> "${minutes / 60}h ${minutes % 60}m"
            }
        }
    }

    /** One paragraph for Meek's coach prompt. */
    suspend fun coachContext(): String {
        val today = LocalDate.now().toString()
        val apps = dao.getApps(today)
        val days = dao.getSummariesSince(LocalDate.now().minusDays(7).toString())
        val todayDay = days.find { it.dateKey == today } ?: return "- Uso total del teléfono: sin datos (falta permiso de uso)."
        val past = days.filter { it.dateKey != today && it.totalMs > 0 }
        val avg = if (past.isNotEmpty()) past.sumOf { it.totalMs } / past.size else 0L
        val top = apps.take(5).joinToString(", ") { "${it.appName} ${formatMs(it.foregroundMs)}" }
        val vs = if (avg > 0) " (promedio 7 días: ${formatMs(avg)}, ${((todayDay.totalMs - avg) * 100.0 / avg).roundToInt()}%)" else ""
        return "- Uso TOTAL del teléfono hoy: ${formatMs(todayDay.totalMs)}$vs, ${todayDay.unlocks} desbloqueos. Top apps: ${top.ifBlank { "—" }}."
    }
}
