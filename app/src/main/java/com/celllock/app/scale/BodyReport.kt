package com.celllock.app.scale

import com.celllock.app.domain.model.BodyProfile
import com.celllock.app.domain.model.WeightRecord
import kotlin.math.abs
import kotlin.math.roundToInt

/** Every number the OKOK app shows, derived from one weigh-in + the body profile. */
enum class BodyMetricKey(
    val label: String,
    val unit: String,
    val decimals: Int,
    /** true = going up is good (muscle, water…); false = going down is good (fat…); null = neutral. */
    val higherIsBetter: Boolean?,
    val description: String
) {
    WEIGHT("Peso", "kg", 1, null, "Tu peso total sobre la balanza."),
    BMI("IMC", "", 1, null, "Índice de masa corporal: peso / altura². Normal entre 18,5 y 25."),
    BODY_FAT("Grasa corporal", "%", 1, false, "Porcentaje de tu peso que es grasa."),
    FAT_MASS("Masa grasa", "kg", 1, false, "Kilos de grasa que tenés en total."),
    SUBCUTANEOUS_FAT("Grasa subcutánea", "%", 1, false, "Grasa que está justo debajo de la piel."),
    VISCERAL_FAT("Grasa visceral", "", 0, false, "Grasa alrededor de los órganos. Lo ideal es 9 o menos."),
    WATER("Agua corporal", "%", 1, true, "Porcentaje de tu cuerpo que es agua."),
    WATER_MASS("Masa de agua", "kg", 1, true, "Kilos de agua en tu cuerpo."),
    MUSCLE_MASS("Masa muscular", "kg", 1, true, "Todo el músculo de tu cuerpo (incluye el liso y el agua del músculo)."),
    MUSCLE_RATE("Tasa muscular", "%", 1, true, "Porcentaje de tu peso que es músculo."),
    SKELETAL_MUSCLE("Músculo esquelético", "%", 1, true, "El músculo que movés vos: brazos, piernas, espalda."),
    BONE_MASS("Masa ósea", "kg", 1, true, "Peso estimado de tus huesos (minerales)."),
    PROTEIN("Proteína", "%", 1, true, "Porcentaje de proteína en tu cuerpo. Normal 16–20%."),
    PROTEIN_MASS("Masa proteica", "kg", 1, true, "Kilos de proteína en tu cuerpo."),
    LEAN_MASS("Peso sin grasa", "kg", 1, true, "Todo lo que no es grasa: músculo, huesos, agua, órganos."),
    BMR("Metabolismo basal", "kcal", 0, true, "Calorías que quemás por día en reposo total."),
    METABOLIC_AGE("Edad metabólica", "años", 0, false, "La edad que \"aparenta\" tu metabolismo. Mejor si es menor que tu edad real."),
    BODY_SCORE("Puntaje corporal", "pts", 0, true, "Nota general de tu composición, de 0 a 100."),
    IMPEDANCE("Impedancia", "Ω", 0, null, "Resistencia eléctrica medida por la balanza (descalzo).");
}

/** One metric with its OKOK-style range bar. */
data class BodyMetric(
    val key: BodyMetricKey,
    val value: Double,
    /** Ascending boundaries between levels; levels.size == thresholds.size + 1. Empty = no scale. */
    val thresholds: List<Double> = emptyList(),
    val levels: List<String> = emptyList(),
    /** Index into [levels] that counts as healthy (green). */
    val goodLevels: Set<Int> = emptySet()
) {
    val levelIndex: Int get() = thresholds.count { value >= it }
    val levelLabel: String? get() = levels.getOrNull(levelIndex)
    val isGood: Boolean get() = levelIndex in goodLevels
    val hasScale: Boolean get() = thresholds.isNotEmpty() && levels.size == thresholds.size + 1

    fun formatted(): String = formatValue(key, value)
}

fun formatValue(key: BodyMetricKey, value: Double): String =
    if (key.decimals == 0) value.roundToInt().toString()
    else String.format(java.util.Locale.US, "%.${key.decimals}f", value)

data class BodyReport(
    val metrics: List<BodyMetric>,
    val bodyType: String,
    val bodyTypeNote: String,
    val idealWeightKg: Double,
    /** Kilos to lose (negative) or gain (positive) to reach the ideal weight. */
    val weightControlKg: Double,
    val fatControlKg: Double,
    val muscleControlKg: Double,
    val obesityLevel: String
) {
    operator fun get(key: BodyMetricKey): BodyMetric? = metrics.find { it.key == key }
    fun valueOf(key: BodyMetricKey): Double? = get(key)?.value
}

object BodyReportCalculator {

    fun build(record: WeightRecord, profile: BodyProfile): BodyReport {
        val male = profile.isMale
        val age = profile.age.coerceIn(12, 99)
        val heightCm = profile.heightCm.toDouble().coerceIn(100.0, 230.0)
        val h = heightCm / 100.0
        val w = record.weightKg
        val bmi = if (record.bmi > 0) record.bmi else w / (h * h)
        val bf = record.bodyFatPercent
        val fatMass = w * bf / 100.0
        val lean = w - fatMass
        val waterPct = record.waterPercent
        val waterKg = w * waterPct / 100.0
        val muscleKg = record.muscleMassKg
        val musclePct = if (record.musclePercent > 0) record.musclePercent else muscleKg / w * 100.0
        val bone = record.boneMassKg
        val subcutaneous = bf * (if (male) 0.898 else 0.876)
        val imp = record.impedanceOhm
        val okok = if (imp > 0.0) OkokBodyFormulas(age, male, heightCm) else null
        val skeletal = okok?.skeletalMusclePercent(w, imp) ?: (musclePct * 0.595).coerceIn(20.0, 65.0)
        val proteinPct = okok?.proteinPercent(w, imp)
            ?: ((lean - waterKg - bone).coerceAtLeast(w * 0.08) / w * 100.0).coerceIn(8.0, 28.0)
        val proteinKg = w * proteinPct / 100.0
        val bmr = if (record.bmrKcal > 0) record.bmrKcal.toDouble() else 0.0

        // Ranges (OKOK / Chipsea standard tables, simplified)
        val bmiT = listOf(18.5, 25.0, 30.0)
        val weightT = bmiT.map { it * h * h }
        val bfT = if (male) listOf(11.0, 21.0, 26.0) else listOf(21.0, 31.0, 36.0)
        val subT = if (male) listOf(8.6, 16.7, 20.7) else listOf(18.5, 26.7, 30.8)
        val waterT = if (male) listOf(55.0, 65.0) else listOf(45.0, 60.0)
        val muscleT = when {
            male && heightCm < 160 -> listOf(38.5, 46.5)
            male && heightCm < 170 -> listOf(44.0, 52.4)
            male -> listOf(49.4, 59.4)
            heightCm < 150 -> listOf(29.1, 34.7)
            heightCm < 160 -> listOf(32.9, 37.5)
            else -> listOf(36.5, 42.5)
        }
        val boneStd = when {
            male && w < 60 -> 2.5
            male && w < 75 -> 2.9
            male -> 3.2
            w < 45 -> 1.8
            w < 60 -> 2.2
            else -> 2.5
        }
        val skeletalT = if (male) listOf(40.0, 50.0) else listOf(30.0, 40.0)
        val muscleRateT = if (male) listOf(66.0, 80.0) else listOf(53.0, 68.0)
        val bmrPerKg = when {
            male && age < 30 -> 24.0
            male && age < 50 -> 22.3
            male -> 21.5
            age < 30 -> 23.6
            age < 50 -> 21.7
            else -> 20.7
        }
        val bmrStd = bmrPerKg * w

        // Metabolic age: real age nudged by how far fat and BMR are from the standard.
        val bfMid = (bfT[0] + bfT[1]) / 2.0
        val metabolicAge = okok?.bodyAge(w, imp)?.toDouble()
            ?: (age + (bf - bfMid) * 0.6 - (bmr - bmrStd) / 25.0)
                .roundToInt().coerceIn((age - 15).coerceAtLeast(12), age + 20).toDouble()

        val idealWeight = 22.0 * h * h
        val fatLevel = when {
            bf < bfT[0] -> 0
            bf < bfT[1] -> 1
            else -> 2
        }
        val muscleLevel = when {
            muscleKg < muscleT[0] -> 0
            muscleKg < muscleT[1] -> 1
            else -> 2
        }
        val (bodyType, note) = BODY_TYPES[fatLevel][muscleLevel]

        // Score: 100 minus penalties for each metric outside its healthy band.
        var score = 100.0
        score -= abs(bmi - 22.0).let { if (it > 3) (it - 3) * 2.5 else 0.0 }
        score -= when (fatLevel) { 0 -> 4.0; 1 -> 0.0; else -> (bf - bfT[1]) * 1.6 }
        score -= if (muscleLevel == 0) (muscleT[0] - muscleKg) * 1.5 else 0.0
        score -= if (record.visceralFat > 9) (record.visceralFat - 9) * 2.0 else 0.0
        score -= if (waterPct < waterT[0]) (waterT[0] - waterPct) * 0.8 else 0.0
        val bodyScore = (okok?.score(w, imp) ?: score.coerceIn(40.0, 100.0)).roundToInt().toDouble()

        val obesity = when {
            bmi < 18.5 -> "Bajo peso"
            bmi < 25 -> "Normal"
            bmi < 30 -> "Sobrepeso"
            bmi < 35 -> "Obesidad I"
            bmi < 40 -> "Obesidad II"
            else -> "Obesidad III"
        }

        val idealFatMass = w * bfMid / 100.0
        val metrics = buildList {
            add(BodyMetric(BodyMetricKey.WEIGHT, w, weightT, listOf("Bajo", "Normal", "Alto", "Muy alto"), setOf(1)))
            add(BodyMetric(BodyMetricKey.BMI, bmi, bmiT, listOf("Bajo", "Normal", "Sobrepeso", "Obesidad"), setOf(1)))
            add(BodyMetric(BodyMetricKey.BODY_FAT, bf, bfT, listOf("Bajo", "Normal", "Alto", "Muy alto"), setOf(1)))
            add(BodyMetric(BodyMetricKey.FAT_MASS, fatMass, bfT.map { it * w / 100.0 }, listOf("Bajo", "Normal", "Alto", "Muy alto"), setOf(1)))
            add(BodyMetric(BodyMetricKey.SUBCUTANEOUS_FAT, subcutaneous, subT, listOf("Bajo", "Normal", "Alto", "Muy alto"), setOf(1)))
            add(BodyMetric(BodyMetricKey.VISCERAL_FAT, record.visceralFat.toDouble(), listOf(10.0, 15.0), listOf("Normal", "Alto", "Muy alto"), setOf(0)))
            add(BodyMetric(BodyMetricKey.WATER, waterPct, waterT, listOf("Bajo", "Normal", "Óptimo"), setOf(1, 2)))
            add(BodyMetric(BodyMetricKey.WATER_MASS, waterKg, waterT.map { it * w / 100.0 }, listOf("Bajo", "Normal", "Óptimo"), setOf(1, 2)))
            add(BodyMetric(BodyMetricKey.MUSCLE_MASS, muscleKg, muscleT, listOf("Bajo", "Normal", "Muy bueno"), setOf(1, 2)))
            add(BodyMetric(BodyMetricKey.MUSCLE_RATE, musclePct, muscleRateT, listOf("Bajo", "Normal", "Muy bueno"), setOf(1, 2)))
            add(BodyMetric(BodyMetricKey.SKELETAL_MUSCLE, skeletal, skeletalT, listOf("Bajo", "Normal", "Alto"), setOf(1, 2)))
            add(BodyMetric(BodyMetricKey.BONE_MASS, bone, listOf(boneStd - 0.2, boneStd + 0.4), listOf("Bajo", "Normal", "Muy bueno"), setOf(1, 2)))
            add(BodyMetric(BodyMetricKey.PROTEIN, proteinPct, listOf(16.0, 20.0), listOf("Bajo", "Normal", "Alto"), setOf(1, 2)))
            add(BodyMetric(BodyMetricKey.PROTEIN_MASS, proteinKg, listOf(16.0, 20.0).map { it * w / 100.0 }, listOf("Bajo", "Normal", "Alto"), setOf(1, 2)))
            add(BodyMetric(BodyMetricKey.LEAN_MASS, lean))
            if (bmr > 0) add(BodyMetric(BodyMetricKey.BMR, bmr, listOf(bmrStd), listOf("Bajo", "Bueno"), setOf(1)))
            add(BodyMetric(BodyMetricKey.METABOLIC_AGE, metabolicAge, listOf(age + 0.5), listOf("Joven", "Mayor"), setOf(0)))
            add(BodyMetric(BodyMetricKey.BODY_SCORE, bodyScore, listOf(60.0, 80.0, 90.0), listOf("Bajo", "Regular", "Bueno", "Excelente"), setOf(2, 3)))
            if (record.impedanceOhm > 0) add(BodyMetric(BodyMetricKey.IMPEDANCE, record.impedanceOhm))
        }

        return BodyReport(
            metrics = metrics,
            bodyType = bodyType,
            bodyTypeNote = note,
            idealWeightKg = idealWeight,
            weightControlKg = idealWeight - w,
            fatControlKg = (idealFatMass - fatMass).let { if (fatLevel == 2) it else 0.0 },
            muscleControlKg = if (muscleLevel == 0) muscleT[0] - muscleKg else 0.0,
            obesityLevel = obesity
        )
    }

    /** [fatLevel][muscleLevel] → (name, note). */
    private val BODY_TYPES = listOf(
        listOf(
            "Delgado" to "Poca grasa y poco músculo. Sumá fuerza y proteína.",
            "Delgado musculado" to "Poca grasa y músculo normal. Muy bien.",
            "Atlético" to "Poca grasa y mucho músculo. Cuerpo de atleta."
        ),
        listOf(
            "Falta de ejercicio" to "Grasa normal pero poco músculo. Entrená fuerza.",
            "Equilibrado" to "Grasa y músculo en rango. Mantené el ritmo.",
            "Musculoso" to "Grasa normal y mucho músculo. Excelente."
        ),
        listOf(
            "Obesidad oculta" to "Mucha grasa con poco músculo. Prioridad: moverse más.",
            "Con sobrepeso" to "Grasa alta con músculo normal. Bajá la grasa de a poco.",
            "Robusto" to "Grasa alta pero mucho músculo. Recortá grasa sin perder fuerza."
        )
    )
}
