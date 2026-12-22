package com.celllock.app.scale

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Body-composition regressions used by the official OKOK app for its broadcast scales, as
 * reverse engineered by the openScale project (OkOkV2Lib, based on com.leaone.btcontrol.en).
 * Inputs: weight in kg, impedance in ohms, height in cm, age in years.
 * Using the vendor's own formulas is what makes our numbers match the OKOK app.
 */
class OkokBodyFormulas(private val age: Int, private val isMale: Boolean, private val heightCm: Double) {
    private val sex = if (isMale) 1.0 else 0.0

    fun fatMass(w: Double, imp: Double): Double =
        if (isMale) heightCm * -0.3315 + w * 0.6216 + age * 0.0183 + imp * 0.0085 + 22.554
        else heightCm * -0.3332 + w * 0.7509 + age * 0.0196 + imp * 0.0072 + 22.7193

    fun bodyFat(w: Double, imp: Double): Double = (fatMass(w, imp) / w * 100.0).coerceIn(5.0, 45.0)

    fun leanMass(w: Double, imp: Double): Double = w - fatMass(w, imp)

    /** "Masa muscular" in kg. */
    fun muscleMass(w: Double, imp: Double): Double {
        val bf = bodyFat(w, imp)
        if (bf > 45.0) return (w - w * 0.05) - 4.0
        if (bf < 5.0) return (w - w * 0.05) - 1.0
        val raw = if (isMale) heightCm * 0.2867 + w * 0.3894 - age * 0.0408 - imp * 0.01235 - 15.7665
        else heightCm * 0.3186 + w * 0.1934 - age * 0.0206 - imp * 0.0132 - 16.4556
        return raw.coerceIn(20.0, 70.0)
    }

    /** Skeletal muscle as % of body weight. */
    fun skeletalMusclePercent(w: Double, imp: Double): Double =
        (heightCm * 0.2573 + w * 0.1745 - age * 0.0161 + sex * 2.4269 - imp * 0.017 - 20.2165)
            .coerceIn(20.0, 70.0) * 100.0 / w

    fun waterPercent(w: Double, imp: Double): Double {
        val kg = if (isMale) heightCm * 0.0939 + w * 0.3758 - age * 0.0032 - imp * 6.925E-3 + 0.097
        else heightCm * 0.0877 + w * 0.2973 - age * 0.0128 - imp * 0.00603 + 0.5175
        return (kg / w * 100.0).coerceIn(20.0, 85.0)
    }

    fun boneMass(w: Double, imp: Double): Double =
        (w - fatMass(w, imp) - muscleMass(w, imp)).coerceIn(1.0, 4.0)

    fun visceralFat(w: Double, imp: Double): Double =
        (if (isMale) heightCm * -0.2675 + w * 0.42 + age * 0.1462 + imp * 0.0123 + 13.9871
        else heightCm * -0.1651 + w * 0.2628 + age * 0.0649 + imp * 0.0024 + 12.3445).coerceIn(1.0, 60.0)

    /** Harris-Benedict, as the OKOK app does. */
    fun bmr(w: Double): Double =
        if (isMale) 66.0 + w * 13.7 + heightCm * 5.0 - age * 6.8
        else 655.0 + w * 9.6 + heightCm * 1.8 - age * 4.7

    fun proteinPercent(w: Double, imp: Double): Double =
        (muscleMass(w, imp) - waterPercent(w, imp) / 100.0 * w) / w * 100.0

    fun bodyAge(w: Double, imp: Double): Int =
        (if (isMale) heightCm * -0.7471 + w * 0.9161 + age * 0.4184 + imp * 0.0517 + 54.2267
        else heightCm * -1.1165 + w * 1.5784 + age * 0.4615 + imp * 0.0415 + 83.2548).toInt().coerceIn(18, 80)

    fun score(w: Double, imp: Double): Double {
        val bf = bodyFat(w, imp)
        val muscle = muscleMass(w, imp)
        val viscera = visceralFat(w, imp)
        val bmi = w / (heightCm * heightCm) * 10000.0
        val var1 = (bmi * bmi * -5.686 + bmi * 241.7 - 2470.0).coerceIn(55.0, 96.0) * 0.4
        val i = bf + age * 0.03
        val var2: Double
        val var3: Double
        if (isMale) {
            var2 = min(55.0, 0.4248 + i * 10.85 - i.pow(2) * 0.2952 - i.pow(3) * 3.181E-3 + i.pow(4) * 1.085E-4)
            var3 = max(muscle + 90.0 - w * 0.77, 100.0)
        } else {
            var2 = min(55.0, 80.42 - i * 10.02 + i.pow(2) * 0.9597 - i.pow(3) * 0.02788 + i.pow(4) * 2.469E-4)
            var3 = max(muscle + 90.0 - w * 0.735, 100.0)
        }
        val var4 = if (viscera >= 15.0) -4.0 else min(
            -50.0,
            89.35 + viscera * 30.38 + viscera.pow(2) * -22.27 + viscera.pow(3) * 3.912 +
                viscera.pow(4) * -0.2825 + viscera.pow(5) * 7.212E-3
        ) * 0.08
        return (var1 + 0.4 * var2 + 0.1 * var3 + var4).coerceIn(45.0, 100.0)
    }
}
