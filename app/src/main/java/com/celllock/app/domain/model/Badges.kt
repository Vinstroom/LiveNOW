package com.celllock.app.domain.model

/**
 * League-style ranks. Every achievement category climbs the same ladder:
 * "Focus Mode I" = Hierro, "Focus Mode II" = Bronce … "Focus Mode X" = Retador.
 */
enum class BadgeTier(
    val displayName: String,
    val darkColor: Long,
    val lightColor: Long,
    val xpReward: Int
) {
    IRON("Hierro", 0xFF4A4340, 0xFF9C918B, 20),
    BRONZE("Bronce", 0xFF7A4528, 0xFFD39466, 35),
    SILVER("Plata", 0xFF6F8190, 0xFFE1E8EE, 50),
    GOLD("Oro", 0xFFA87A1E, 0xFFF6DC8A, 75),
    PLATINUM("Platino", 0xFF1F7A74, 0xFF8EE3D3, 100),
    EMERALD("Esmeralda", 0xFF0B7A45, 0xFF6BE6A8, 150),
    DIAMOND("Diamante", 0xFF3552B8, 0xFFB6CCFF, 200),
    MASTER("Maestro", 0xFF6E2C98, 0xFFDDA6FF, 300),
    GRANDMASTER("Gran Maestro", 0xFF9A1D27, 0xFFFF9C8F, 450),
    CHALLENGER("Retador", 0xFF1D4F86, 0xFF8CC4FF, 700);

    /** 1-based level inside a category (Hierro = 1 … Retador = 10). */
    val level: Int get() = ordinal + 1

    val roman: String get() = ROMAN[ordinal]

    companion object {
        private val ROMAN = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")

        /** [level] is 1..10; 0 or less means "no badge yet". */
        fun forLevel(level: Int): BadgeTier? = entries.getOrNull(level - 1)
    }
}

enum class BadgeCategory(
    val id: String,
    val title: String,
    val description: String,
    val unit: String,
    val thresholds: List<Int>
) {
    FOCUS(
        id = "focus",
        title = "Focus Mode",
        description = "Minutos completos de Focus Mode sin rendirte.",
        unit = "min",
        thresholds = listOf(15, 60, 150, 300, 600, 1200, 2400, 4000, 6000, 10000)
    ),
    RESIST(
        id = "resist",
        title = "Resistencia",
        description = "Veces que cerraste una app protegida en vez de entrar.",
        unit = "",
        thresholds = listOf(1, 5, 15, 35, 75, 150, 300, 500, 800, 1200)
    ),
    STREAK(
        id = "streak",
        title = "Constancia",
        description = "Tu mejor racha de días seguidos activo.",
        unit = "días",
        thresholds = listOf(2, 3, 5, 7, 14, 21, 30, 60, 100, 180)
    ),
    TASKS(
        id = "tasks",
        title = "Disciplina",
        description = "Tareas diarias completadas.",
        unit = "",
        thresholds = listOf(1, 10, 30, 75, 150, 300, 500, 800, 1200, 2000)
    ),
    REMINDERS(
        id = "reminders",
        title = "Recordatorios",
        description = "Alarmas de tareas respondidas con \"Sí\".",
        unit = "",
        thresholds = listOf(1, 7, 20, 50, 100, 200, 400, 700, 1000, 1500)
    ),
    BODY(
        id = "body",
        title = "Cuerpo",
        description = "Pesajes registrados en la balanza.",
        unit = "",
        thresholds = listOf(1, 3, 7, 14, 30, 60, 100, 150, 250, 365)
    ),
    MINDFUL(
        id = "mindful",
        title = "Uso consciente",
        description = "Sesiones en apps protegidas que terminaste dentro del límite.",
        unit = "",
        thresholds = listOf(1, 5, 15, 35, 75, 150, 300, 500, 800, 1200)
    ),
    NUTRITION(
        id = "nutrition",
        title = "Nutrición",
        description = "Comidas que le contaste a Meek.",
        unit = "",
        thresholds = listOf(1, 7, 21, 50, 100, 200, 365, 600, 900, 1460)
    ),
    LEVEL(
        id = "level",
        title = "Experiencia",
        description = "Nivel alcanzado con tu XP.",
        unit = "nivel",
        thresholds = listOf(2, 3, 5, 7, 10, 13, 16, 20, 25, 30)
    );

    /** Highest level (0..10) reached with [value]. */
    fun levelFor(value: Int): Int = thresholds.count { value >= it }

    fun formatValue(value: Int): String = when {
        unit == "nivel" -> "Nivel $value"
        unit.isEmpty() -> value.toString()
        else -> "$value $unit"
    }

    /** "45 min de Focus", "1 tarea", "3 pesajes". */
    fun amountLabel(n: Int): String {
        fun plural(one: String, many: String) = if (n == 1) "1 $one" else "$n $many"
        return when (this) {
            FOCUS -> "$n min de Focus"
            RESIST -> plural("resistencia", "resistencias")
            STREAK -> plural("día de racha", "días de racha")
            TASKS -> plural("tarea", "tareas")
            REMINDERS -> plural("recordatorio", "recordatorios")
            BODY -> plural("pesaje", "pesajes")
            MINDFUL -> plural("sesión", "sesiones")
            NUTRITION -> plural("comida", "comidas")
            LEVEL -> plural("nivel", "niveles")
        }
    }

    /** "Focus Mode III". */
    fun rankTitle(level: Int): String =
        BadgeTier.forLevel(level)?.let { "$title ${it.roman}" } ?: title

    companion object {
        fun fromId(id: String): BadgeCategory? = entries.find { it.id == id }
    }
}

/** Raw numbers each category is measured with. */
data class BadgeMetrics(
    val focusMinutes: Int = 0,
    val resistedOpens: Int = 0,
    val bestStreakDays: Int = 0,
    val tasksCompleted: Int = 0,
    val remindersDone: Int = 0,
    val weighIns: Int = 0,
    val sessionsCompleted: Int = 0,
    val level: Int = 1,
    val mealsLogged: Int = 0
) {
    fun valueFor(category: BadgeCategory): Int = when (category) {
        BadgeCategory.FOCUS -> focusMinutes
        BadgeCategory.RESIST -> resistedOpens
        BadgeCategory.STREAK -> bestStreakDays
        BadgeCategory.TASKS -> tasksCompleted
        BadgeCategory.REMINDERS -> remindersDone
        BadgeCategory.BODY -> weighIns
        BadgeCategory.MINDFUL -> sessionsCompleted
        BadgeCategory.NUTRITION -> mealsLogged
        BadgeCategory.LEVEL -> level
    }
}

data class BadgeUnlock(
    val category: BadgeCategory,
    val tier: BadgeTier,
    val unlockedAtMillis: Long,
    val xpAwarded: Int,
    val seen: Boolean
)

/** Where a category stands right now. */
data class BadgeStatus(
    val category: BadgeCategory,
    val value: Int,
    /** 0 = nothing yet, 1..10 = Hierro..Retador (never goes down once earned). */
    val level: Int,
    val unlocks: List<BadgeUnlock>
) {
    val tier: BadgeTier? get() = BadgeTier.forLevel(level)
    val nextTier: BadgeTier? get() = BadgeTier.forLevel(level + 1)
    val isMaxed: Boolean get() = level >= BadgeTier.entries.size
    val nextThreshold: Int? get() = category.thresholds.getOrNull(level)
    private val currentThreshold: Int get() = category.thresholds.getOrNull(level - 1) ?: 0

    /** Progress from the current rank to the next one. */
    val progressToNext: Float
        get() {
            val next = nextThreshold ?: return 1f
            val span = (next - currentThreshold).coerceAtLeast(1)
            return ((value - currentThreshold).toFloat() / span).coerceIn(0f, 1f)
        }

    val title: String get() = if (level > 0) category.rankTitle(level) else category.title
}

object BadgeRules {
    /** Every (category, level) that [metrics] reaches but is not in [alreadyUnlocked] yet. */
    fun newlyReached(
        metrics: BadgeMetrics,
        alreadyUnlocked: Set<Pair<BadgeCategory, Int>>
    ): List<Pair<BadgeCategory, BadgeTier>> =
        BadgeCategory.entries.flatMap { category ->
            val reached = category.levelFor(metrics.valueFor(category))
            (1..reached).mapNotNull { level ->
                if (category to level in alreadyUnlocked) null
                else BadgeTier.forLevel(level)?.let { category to it }
            }
        }

    /** Overall rank: the average level across all categories, rounded down. */
    fun overallLevel(statuses: List<BadgeStatus>): Int {
        if (statuses.isEmpty()) return 0
        return statuses.sumOf { it.level } / statuses.size
    }
}
