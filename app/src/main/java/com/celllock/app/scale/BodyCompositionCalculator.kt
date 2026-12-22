package com.celllock.app.scale

import com.celllock.app.domain.model.BodyProfile
import com.celllock.app.domain.model.DateUtils
import com.celllock.app.domain.model.WeightRecord
import kotlin.math.round

/**
 * Pure Kotlin Bioelectrical Impedance Analysis (BIA) body composition calculator.
 * Computes BMI, body fat %, skeletal muscle mass (kg & %), water %, bone mass,
 * visceral fat index, and BMR from OKOK/Chipsea weight + raw impedance + user profile.
 */
object BodyCompositionCalculator {

    fun calculate(
        weightKg: Double,
        impedanceOhm: Double,
        profile: BodyProfile,
        source: String = "BLE",
        timestampMillis: Long = System.currentTimeMillis(),
        dateKey: String = DateUtils.todayKey()
    ): WeightRecord {
        val safeWeight = weightKg.coerceIn(20.0, 260.0)
        val heightCm = profile.heightCm.toDouble().coerceIn(100.0, 230.0)
        val heightM = heightCm / 100.0
        val age = profile.age.coerceIn(12, 99)

        val bmi = safeWeight / (heightM * heightM)
        val hasValidImpedance = impedanceOhm in 150.0..1200.0

        if (hasValidImpedance) {
            // Same regressions as the official OKOK app, so the numbers match it.
            val okok = OkokBodyFormulas(age, profile.isMale, heightCm)
            val muscleKg = okok.muscleMass(safeWeight, impedanceOhm)
            return WeightRecord(
                timestampMillis = timestampMillis,
                dateKey = dateKey,
                weightKg = round1(safeWeight),
                impedanceOhm = round1(impedanceOhm),
                bodyFatPercent = round1(okok.bodyFat(safeWeight, impedanceOhm)),
                muscleMassKg = round1(muscleKg),
                musclePercent = round1(muscleKg / safeWeight * 100.0),
                waterPercent = round1(okok.waterPercent(safeWeight, impedanceOhm)),
                boneMassKg = round1(okok.boneMass(safeWeight, impedanceOhm)),
                bmi = round1(bmi),
                visceralFat = okok.visceralFat(safeWeight, impedanceOhm).toInt(),
                bmrKcal = okok.bmr(safeWeight).toInt(),
                source = source
            )
        }

        // No impedance (socks, stepped off early): anthropometric estimate only.
        val sexFlag = if (profile.isMale) 1.0 else 0.0
        val athleteAdjust = if (profile.isAthlete) -3.0 else 0.0
        val bodyFatPercent = ((1.20 * bmi) + (0.23 * age) - (10.8 * sexFlag) - 5.4 + athleteAdjust)
            .coerceIn(5.0, 55.0)
        val lbmKg = safeWeight * (1.0 - bodyFatPercent / 100.0)

        // Bone mass (~4.2% of LBM, bounded realistically 1.4..4.5 kg)
        val boneMassKg = (lbmKg * 0.042).coerceIn(1.4, 4.5)
        val muscleMassKg = (lbmKg - boneMassKg).coerceIn(safeWeight * 0.30, safeWeight * 0.88)
        val musclePercent = ((muscleMassKg / safeWeight) * 100.0).coerceIn(25.0, 85.0)

        // Total Body Water (Hume-Weyers)
        val tbwKg = if (profile.isMale) {
            (0.194786 * heightCm) + (0.296785 * safeWeight) - 14.012934
        } else {
            (0.34454 * heightCm) + (0.183809 * safeWeight) - 35.270121
        }.coerceIn(safeWeight * 0.35, safeWeight * 0.72)
        val waterPercent = ((tbwKg / safeWeight) * 100.0).coerceIn(35.0, 72.0)

        val visceralRaw = if (profile.isMale) {
            (bmi - 16.0) * 0.62 + (age - 20) * 0.12 + (bodyFatPercent - 12.0) * 0.20
        } else {
            (bmi - 17.0) * 0.55 + (age - 20) * 0.10 + (bodyFatPercent - 20.0) * 0.18
        }
        val visceralFat = visceralRaw.toInt().coerceIn(1, 30)

        val bmr = OkokBodyFormulas(age, profile.isMale, heightCm).bmr(safeWeight).toInt().coerceIn(900, 4000)

        return WeightRecord(
            timestampMillis = timestampMillis,
            dateKey = dateKey,
            weightKg = round1(safeWeight),
            impedanceOhm = 0.0,
            bodyFatPercent = round1(bodyFatPercent),
            muscleMassKg = round1(muscleMassKg),
            musclePercent = round1(musclePercent),
            waterPercent = round1(waterPercent),
            boneMassKg = round1(boneMassKg),
            bmi = round1(bmi),
            visceralFat = visceralFat,
            bmrKcal = bmr,
            source = source
        )
    }

    /**
     * Recomputes a stored weigh-in from its raw weight + impedance with the current formulas and
     * profile, so old records and profile edits (height, age, sex) stay consistent everywhere.
     */
    fun recompute(record: WeightRecord, profile: BodyProfile): WeightRecord =
        calculate(
            weightKg = record.weightKg,
            impedanceOhm = record.impedanceOhm,
            profile = profile,
            source = record.source,
            timestampMillis = record.timestampMillis,
            dateKey = record.dateKey
        ).copy(id = record.id)

    private fun round1(v: Double): Double = round(v * 10.0) / 10.0
}
