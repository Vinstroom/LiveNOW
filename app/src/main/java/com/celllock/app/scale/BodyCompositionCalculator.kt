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

        val lbmKg: Double
        val bodyFatPercent: Double

        if (hasValidImpedance) {
            val c1: Double
            val c2: Double
            val c3: Double
            val c4: Double
            if (profile.isMale) {
                c1 = if (profile.isAthlete) 0.637 else 0.503
                c2 = if (profile.isAthlete) 0.205 else 0.165
                c3 = if (profile.isAthlete) -0.180 else -0.158
                c4 = if (profile.isAthlete) 12.5 else 17.8
            } else {
                c1 = if (profile.isAthlete) 0.550 else 0.490
                c2 = if (profile.isAthlete) 0.180 else 0.150
                c3 = if (profile.isAthlete) -0.150 else -0.130
                c4 = if (profile.isAthlete) 8.5 else 11.5
            }

            val rawLbm = c1 * ((heightCm * heightCm) / impedanceOhm) +
                c2 * safeWeight +
                c3 * age +
                c4
            lbmKg = rawLbm.coerceIn(safeWeight * 0.42, safeWeight * 0.95)
            bodyFatPercent = (((safeWeight - lbmKg) / safeWeight) * 100.0).coerceIn(4.0, 58.0)
        } else {
            // Clean Deurenberg anthropometric estimate when stepping on with socks (no impedance)
            val sexFlag = if (profile.isMale) 1.0 else 0.0
            val athleteAdjust = if (profile.isAthlete) -3.0 else 0.0
            bodyFatPercent = ((1.20 * bmi) + (0.23 * age) - (10.8 * sexFlag) - 5.4 + athleteAdjust)
                .coerceIn(5.0, 55.0)
            lbmKg = safeWeight * (1.0 - bodyFatPercent / 100.0)
        }

        // Bone mass (~4.2% of LBM, bounded realistically 1.4..4.5 kg)
        val boneMassKg = (lbmKg * 0.042).coerceIn(1.4, 4.5)

        // Muscle mass = Fat-Free Mass minus bone mass
        val muscleMassKg = (lbmKg - boneMassKg).coerceIn(safeWeight * 0.30, safeWeight * 0.88)
        val musclePercent = ((muscleMassKg / safeWeight) * 100.0).coerceIn(25.0, 85.0)

        // Total Body Water (Hume-Weyers)
        val tbwKg = if (profile.isMale) {
            (0.194786 * heightCm) + (0.296785 * safeWeight) - 14.012934
        } else {
            (0.34454 * heightCm) + (0.183809 * safeWeight) - 35.270121
        }.coerceIn(safeWeight * 0.35, safeWeight * 0.72)
        val waterPercent = ((tbwKg / safeWeight) * 100.0).coerceIn(35.0, 72.0)

        // Visceral Fat Index (1..59 empirical scale)
        val visceralRaw = if (profile.isMale) {
            (bmi - 16.0) * 0.62 + (age - 20) * 0.12 + (bodyFatPercent - 12.0) * 0.20
        } else {
            (bmi - 17.0) * 0.55 + (age - 20) * 0.10 + (bodyFatPercent - 20.0) * 0.18
        }
        val visceralFat = visceralRaw.toInt().coerceIn(1, 30)

        // BMR via Mifflin-St Jeor equation
        val bmr = if (profile.isMale) {
            (10.0 * safeWeight) + (6.25 * heightCm) - (5.0 * age) + 5.0
        } else {
            (10.0 * safeWeight) + (6.25 * heightCm) - (5.0 * age) - 161.0
        }.toInt().coerceIn(900, 4000)

        return WeightRecord(
            timestampMillis = timestampMillis,
            dateKey = dateKey,
            weightKg = round1(safeWeight),
            impedanceOhm = if (hasValidImpedance) round1(impedanceOhm) else 0.0,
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

    private fun round1(v: Double): Double = round(v * 10.0) / 10.0
}
