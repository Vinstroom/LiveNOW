package com.celllock.app.food

import android.content.Context
import com.celllock.app.domain.AppContainer
import com.celllock.app.domain.model.DateUtils
import com.celllock.app.domain.model.NutritionRules
import com.celllock.app.scale.BodyCompositionCalculator

/**
 * The owner's physical profile, loaded once so Alimentación can compare meals against it
 * from day one: loaded from the in-app profile.
 */
object ProfilePreset {
    private const val PREFS = "live_now_presets"
    private const val KEY = "owner_profile_v1"

    private const val BIRTH_DATE = "2000-01-01"
    private const val HEIGHT_CM = 170f
    private const val WEIGHT_KG = 70.0
    private const val WEIGHED_ON = "2000-01-01"

    suspend fun applyOnce(context: Context, container: AppContainer) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY, false)) return
        runCatching {
            val scale = container.scaleRepository
            val profile = scale.getProfile().copy(
                heightCm = HEIGHT_CM,
                isMale = true,
                birthDate = BIRTH_DATE,
                age = NutritionRules.ageFrom(BIRTH_DATE) ?: 28
            )
            scale.updateProfile(profile)

            // "Peso 64 kg hoy" (2026-12-20). Later installs still get it if there's no weigh-in at all.
            val today = DateUtils.todayKey()
            val isThatDay = today == WEIGHED_ON
            val hasAny = scale.getRecentWeightRecords(1).isNotEmpty()
            if (!scale.hasWeighedInForDate(WEIGHED_ON) && (isThatDay || !hasAny)) {
                val record = BodyCompositionCalculator.calculate(
                    weightKg = WEIGHT_KG,
                    impedanceOhm = 0.0,
                    profile = profile,
                    source = "Manual",
                    timestampMillis = if (isThatDay) System.currentTimeMillis()
                    else java.time.LocalDate.parse(WEIGHED_ON).atTime(12, 0)
                        .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(),
                    dateKey = WEIGHED_ON
                )
                scale.saveWeightRecord(record)
                if (isThatDay) {
                    container.taskRepository.markWeighInTaskCompletedToday()?.let { task ->
                        container.gamificationRepository.awardTaskXpOnce(task.id, task.xpReward)
                    }
                }
            }
        }.onSuccess {
            prefs.edit().putBoolean(KEY, true).apply()
        }
    }
}
