package com.celllock.app.domain.model

import java.time.LocalDate
import java.time.Period
import java.util.Locale
import kotlin.math.roundToInt

enum class MealType(
    val id: String,
    val label: String,
    val emoji: String,
    val defaultHour: Int,
    val defaultMinute: Int,
    /** Share of the day's calories this meal is expected to cover. */
    val kcalShare: Double,
    val question: String,
    val pastVerb: String
) {
    BREAKFAST("breakfast", "Desayuno", "☕", 8, 30, 0.25, "¿Ya desayunaste? Contame qué comiste", "desayunaste"),
    LUNCH("lunch", "Almuerzo", "🍽️", 13, 0, 0.35, "¿Ya almorzaste? Contame qué comiste", "almorzaste"),
    SNACK("snack", "Extra", "🍎", 17, 0, 0.10, "¿Comiste algo extra? Contame qué fue", "comiste de extra"),
    DINNER("dinner", "Cena", "🌙", 21, 0, 0.30, "¿Ya cenaste? Contame qué comiste", "cenaste");

    companion object {
        fun fromId(id: String?): MealType? = entries.find { it.id == id }

        /** The meal that makes sense to log at [hour]. */
        fun forHour(hour: Int): MealType = when (hour) {
            in 5..10 -> BREAKFAST
            in 11..15 -> LUNCH
            in 16..19 -> SNACK
            else -> DINNER
        }
    }
}

data class NutritionFacts(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val sugar: Double = 0.0,
    val fiber: Double = 0.0,
    /** Vitamins, minerals and fat breakdown keyed by [Micronutrient.id]. Missing key = unknown. */
    val micros: Map<String, Double> = emptyMap()
) {
    operator fun plus(o: NutritionFacts) = NutritionFacts(
        kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat, sugar + o.sugar, fiber + o.fiber,
        mergeMicros(micros, o.micros)
    )

    operator fun times(f: Double) = NutritionFacts(
        kcal * f, protein * f, carbs * f, fat * f, sugar * f, fiber * f,
        micros.mapValues { it.value * f }
    )

    fun micro(m: Micronutrient): Double? = micros[m.id]

    val hasMicros: Boolean get() = micros.isNotEmpty()

    companion object {
        val ZERO = NutritionFacts()
        fun sum(list: Iterable<NutritionFacts>): NutritionFacts = list.fold(ZERO) { a, b -> a + b }

        private fun mergeMicros(a: Map<String, Double>, b: Map<String, Double>): Map<String, Double> {
            if (a.isEmpty()) return b
            if (b.isEmpty()) return a
            val out = HashMap<String, Double>(a)
            b.forEach { (k, v) -> out[k] = (out[k] ?: 0.0) + v }
            return out
        }
    }
}

enum class MicroGroup(val label: String) {
    FATS("Grasas y colesterol"),
    MINERALS("Minerales"),
    VITAMINS("Vitaminas")
}

/**
 * Every micronutrient the app tracks. Daily references are the adult (19-50) RDA / AI from the
 * US National Academies (NIH ODS fact sheets), by sex; [isLimit] ones are maximums, not goals.
 */
enum class Micronutrient(
    val id: String,
    val label: String,
    val unit: String,
    val group: MicroGroup,
    val male: Double,
    val female: Double,
    val isLimit: Boolean = false
) {
    SAT_FAT("sat_fat", "Grasas saturadas", "g", MicroGroup.FATS, 0.0, 0.0, isLimit = true),
    CHOLESTEROL("chol", "Colesterol", "mg", MicroGroup.FATS, 300.0, 300.0, isLimit = true),
    OMEGA3("omega3", "Omega-3", "g", MicroGroup.FATS, 1.6, 1.1),

    SODIUM("sodium", "Sodio", "mg", MicroGroup.MINERALS, 2300.0, 2300.0, isLimit = true),
    POTASSIUM("potassium", "Potasio", "mg", MicroGroup.MINERALS, 3400.0, 2600.0),
    CALCIUM("calcium", "Calcio", "mg", MicroGroup.MINERALS, 1000.0, 1000.0),
    IRON("iron", "Hierro", "mg", MicroGroup.MINERALS, 8.0, 18.0),
    MAGNESIUM("magnesium", "Magnesio", "mg", MicroGroup.MINERALS, 400.0, 310.0),
    PHOSPHORUS("phosphorus", "Fósforo", "mg", MicroGroup.MINERALS, 700.0, 700.0),
    ZINC("zinc", "Zinc", "mg", MicroGroup.MINERALS, 11.0, 8.0),
    COPPER("copper", "Cobre", "mg", MicroGroup.MINERALS, 0.9, 0.9),
    MANGANESE("manganese", "Manganeso", "mg", MicroGroup.MINERALS, 2.3, 1.8),
    SELENIUM("selenium", "Selenio", "µg", MicroGroup.MINERALS, 55.0, 55.0),

    VIT_A("vit_a", "Vitamina A", "µg", MicroGroup.VITAMINS, 900.0, 700.0),
    VIT_C("vit_c", "Vitamina C", "mg", MicroGroup.VITAMINS, 90.0, 75.0),
    VIT_D("vit_d", "Vitamina D", "µg", MicroGroup.VITAMINS, 15.0, 15.0),
    VIT_E("vit_e", "Vitamina E", "mg", MicroGroup.VITAMINS, 15.0, 15.0),
    VIT_K("vit_k", "Vitamina K", "µg", MicroGroup.VITAMINS, 120.0, 90.0),
    B1("b1", "B1 · Tiamina", "mg", MicroGroup.VITAMINS, 1.2, 1.1),
    B2("b2", "B2 · Riboflavina", "mg", MicroGroup.VITAMINS, 1.3, 1.1),
    B3("b3", "B3 · Niacina", "mg", MicroGroup.VITAMINS, 16.0, 14.0),
    B5("b5", "B5 · Ác. pantoténico", "mg", MicroGroup.VITAMINS, 5.0, 5.0),
    B6("b6", "B6", "mg", MicroGroup.VITAMINS, 1.3, 1.3),
    B7("b7", "B7 · Biotina", "µg", MicroGroup.VITAMINS, 30.0, 30.0),
    B9("b9", "B9 · Folato", "µg", MicroGroup.VITAMINS, 400.0, 400.0),
    B12("b12", "B12", "µg", MicroGroup.VITAMINS, 2.4, 2.4),
    CHOLINE("choline", "Colina", "mg", MicroGroup.VITAMINS, 550.0, 425.0);

    /** Daily goal (or maximum when [isLimit]). Saturated fat: < 10 % of the calorie target. */
    fun dailyTarget(targets: NutritionTargets): Double = when (this) {
        SAT_FAT -> targets.kcal * 0.10 / 9.0
        else -> if (targets.isMale) male else female
    }

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): Micronutrient? = byId[id]

        /** Compact storage: "sodium=120;vit_c=45". Unknown ids and bad numbers are dropped. */
        fun encode(micros: Map<String, Double>): String =
            micros.entries.filter { byId.containsKey(it.key) && it.value.isFinite() && it.value >= 0.0 }
                .joinToString(";") { "${it.key}=${"%.4f".format(Locale.US, it.value).trimEnd('0').trimEnd('.')}" }

        fun decode(raw: String): Map<String, Double> {
            if (raw.isBlank()) return emptyMap()
            return raw.split(';').mapNotNull { part ->
                val eq = part.indexOf('=')
                if (eq <= 0) return@mapNotNull null
                val key = part.substring(0, eq).trim()
                val value = part.substring(eq + 1).trim().toDoubleOrNull() ?: return@mapNotNull null
                if (byId.containsKey(key) && value >= 0.0) key to value else null
            }.toMap()
        }
    }
}

data class MealItem(
    val id: Long = 0,
    val name: String,
    val quantity: Double = 1.0,
    val unit: String = "",
    val grams: Double = 0.0,
    val facts: NutritionFacts,
    /** false = Meek didn't know this food (no nutrition values). */
    val recognized: Boolean = true
) {
    val quantityLabel: String
        get() {
            val q = formatNumber(quantity)
            return when {
                unit.isBlank() -> q
                unit == "g" || unit == "ml" -> "$q $unit"
                else -> "$q $unit"
            }
        }
}

data class Meal(
    val id: Long = 0,
    val dateKey: String,
    val type: MealType,
    val loggedAtMillis: Long,
    val rawText: String,
    val comment: String,
    val aiParsed: Boolean,
    val items: List<MealItem>
) {
    val totals: NutritionFacts get() = NutritionFacts.sum(items.map { it.facts })
}

/** What Meek extracted from a sentence, before saving. */
data class MealDraft(
    val items: List<MealItem>,
    val comment: String,
    val aiParsed: Boolean,
    val note: String = ""
) {
    val totals: NutritionFacts get() = NutritionFacts.sum(items.map { it.facts })
}

data class NutritionTargets(
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val sugarMax: Double,
    val fiber: Double,
    val bmr: Double,
    val tdee: Double,
    val weightKg: Double,
    val heightCm: Double,
    val age: Int,
    val isMale: Boolean,
    val goal: NutritionGoal,
    val bmrFromScale: Boolean
) {
    fun forMeal(type: MealType): NutritionFacts = NutritionFacts(
        kcal = kcal * type.kcalShare,
        protein = protein * type.kcalShare,
        carbs = carbs * type.kcalShare,
        fat = fat * type.kcalShare,
        sugar = sugarMax * type.kcalShare,
        fiber = fiber * type.kcalShare
    )

    val profileLabel: String
        get() = "${if (isMale) "Hombre" else "Mujer"} · $age años · ${heightCm.roundToInt()} cm · ${formatNumber(weightKg)} kg"
}

enum class NutritionGoal(val label: String) {
    LOSE("Bajar grasa"),
    MAINTAIN("Mantener"),
    GAIN("Ganar masa")
}

enum class IntakeLevel { LOW, OK, HIGH }

object NutritionRules {
    const val DEFAULT_WEIGHT_KG = 70.0

    /** Age in whole years from an ISO yyyy-MM-dd birth date. */
    fun ageFrom(birthDate: String, today: LocalDate = LocalDate.now()): Int? {
        if (birthDate.isBlank()) return null
        val born = runCatching { LocalDate.parse(birthDate.trim()) }.getOrNull() ?: return null
        if (born.isAfter(today)) return null
        return Period.between(born, today).years
    }

    /** Mifflin-St Jeor basal metabolic rate. */
    fun mifflinBmr(weightKg: Double, heightCm: Double, age: Int, isMale: Boolean): Double =
        10.0 * weightKg + 6.25 * heightCm - 5.0 * age + if (isMale) 5.0 else -161.0

    /**
     * Daily targets from the scale profile and the latest weigh-in:
     *  - BMR from the scale (if it measured one) or Mifflin-St Jeor.
     *  - ×1.4 light activity (×1.6 athlete).
     *  - −400 kcal to lose / +300 kcal to gain when a target weight is set
     *    (or +250 if underweight with no target).
     *  - Protein 1.6 g/kg (2.0 athlete), fat 28 %, carbs the rest, added sugar < 10 %, fiber 14 g/1000 kcal.
     */
    fun targets(profile: BodyProfile, latest: WeightRecord?): NutritionTargets {
        val weight = latest?.weightKg?.takeIf { it in 20.0..260.0 } ?: DEFAULT_WEIGHT_KG
        val height = profile.heightCm.toDouble().coerceIn(100.0, 230.0)
        val age = profile.age.coerceIn(12, 99)
        val scaleBmr = latest?.bmrKcal?.takeIf { it in 800..4000 }?.toDouble()
        val bmr = scaleBmr ?: mifflinBmr(weight, height, age, profile.isMale)
        val tdee = bmr * if (profile.isAthlete) 1.6 else 1.4
        val target = profile.targetWeightKg?.toDouble()
        val bmi = weight / ((height / 100.0) * (height / 100.0))
        val goal = when {
            target != null && target < weight - 0.5 -> NutritionGoal.LOSE
            target != null && target > weight + 0.5 -> NutritionGoal.GAIN
            target == null && bmi < 18.5 -> NutritionGoal.GAIN
            else -> NutritionGoal.MAINTAIN
        }
        val kcal = when (goal) {
            NutritionGoal.LOSE -> (tdee - 400.0).coerceAtLeast(bmr)
            NutritionGoal.GAIN -> tdee + if (target != null) 300.0 else 250.0
            NutritionGoal.MAINTAIN -> tdee
        }
        val protein = weight * if (profile.isAthlete) 2.0 else 1.6
        val fat = kcal * 0.28 / 9.0
        val carbs = ((kcal - protein * 4.0 - fat * 9.0) / 4.0).coerceAtLeast(50.0)
        return NutritionTargets(
            kcal = kcal,
            protein = protein,
            carbs = carbs,
            fat = fat,
            sugarMax = kcal * 0.10 / 4.0,
            fiber = kcal / 1000.0 * 14.0,
            bmr = bmr,
            tdee = tdee,
            weightKg = weight,
            heightCm = height,
            age = age,
            isMale = profile.isMale,
            goal = goal,
            bmrFromScale = scaleBmr != null
        )
    }

    fun level(value: Double, target: Double, tolerance: Double = 0.2): IntakeLevel = when {
        target <= 0.0 -> IntakeLevel.OK
        value < target * (1 - tolerance) -> IntakeLevel.LOW
        value > target * (1 + tolerance) -> IntakeLevel.HIGH
        else -> IntakeLevel.OK
    }

    /** Meek's take on one meal vs. what that meal should cover. */
    fun mealComment(type: MealType, meal: NutritionFacts, targets: NutritionTargets): String {
        val t = targets.forMeal(type)
        val parts = mutableListOf<String>()
        val kcal = meal.kcal.roundToInt()
        val kcalT = t.kcal.roundToInt()
        parts += when (level(meal.kcal, t.kcal, 0.25)) {
            IntakeLevel.LOW -> "${type.label} liviano: $kcal kcal de ~$kcalT que te tocan."
            IntakeLevel.HIGH -> "${type.label} pesado: $kcal kcal, ~$kcalT era lo ideal."
            IntakeLevel.OK -> "${type.label} justo: $kcal kcal (ideal ~$kcalT)."
        }
        if (meal.protein < t.protein * 0.7) {
            parts += "Te faltó proteína (${meal.protein.roundToInt()} g de ~${t.protein.roundToInt()} g)."
        } else if (meal.protein >= t.protein) {
            parts += "Buena proteína: ${meal.protein.roundToInt()} g 💪."
        }
        if (meal.sugar > t.sugar * 1.3 && meal.sugar > 10) {
            parts += "Ojo con el azúcar: ${meal.sugar.roundToInt()} g."
        }
        if (meal.fat > t.fat * 1.5 && meal.fat > 15) {
            parts += "Bastante grasa (${meal.fat.roundToInt()} g)."
        }
        return parts.joinToString(" ")
    }

    /** Meek's summary of the whole day so far. */
    fun dayComment(day: NutritionFacts, targets: NutritionTargets, loggedTypes: Set<MealType>): String {
        if (loggedTypes.isEmpty()) {
            return "Hoy necesitás ~${targets.kcal.roundToInt()} kcal y ${targets.protein.roundToInt()} g de proteína. " +
                "Contame cada comida y yo hago las cuentas."
        }
        val expectedShare = loggedTypes.sumOf { it.kcalShare }.coerceIn(0.1, 1.0)
        val expectedKcal = targets.kcal * expectedShare
        val pct = (day.kcal / targets.kcal * 100).roundToInt()
        val head = "Llevás ${day.kcal.roundToInt()} de ${targets.kcal.roundToInt()} kcal ($pct%)."
        val pace = when (level(day.kcal, expectedKcal, 0.2)) {
            IntakeLevel.LOW -> "Vas corto para las comidas que hiciste."
            IntakeLevel.HIGH -> "Vas pasado para esta altura del día."
            IntakeLevel.OK -> "Vas bien de ritmo."
        }
        val proteinLeft = (targets.protein - day.protein).roundToInt()
        val protein = if (proteinLeft > 0) "Te faltan $proteinLeft g de proteína." else "¡Proteína del día cumplida!"
        val sugar = if (day.sugar > targets.sugarMax) " Te pasaste de azúcar (${day.sugar.roundToInt()} g / ${targets.sugarMax.roundToInt()} g)." else ""
        return "$head $pace $protein$sugar"
    }
}

/** 3.0 → "3", 1.5 → "1.5", 0.333 → "0.33". */
fun formatNumber(value: Double): String =
    if (value == value.roundToInt().toDouble()) value.roundToInt().toString()
    else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
