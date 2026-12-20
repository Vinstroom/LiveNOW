package com.celllock.app

import com.celllock.app.domain.model.BodyProfile
import com.celllock.app.domain.model.MealType
import com.celllock.app.domain.model.NutritionGoal
import com.celllock.app.domain.model.NutritionRules
import com.celllock.app.domain.model.WeightRecord
import com.celllock.app.food.FoodParser
import com.celllock.app.usage.RawUsageEvent
import com.celllock.app.usage.UsageComputation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class NutritionAndUsageTest {

    // ---------- Offline food parser ----------

    @Test
    fun parsesTheOwnersBreakfastSentence() {
        val items = FoodParser.parse(
            "Si, desayune 3 huevos fritos, 2 tostadas un juego de naranja y un cafe con 2 cucharadas de azucar"
        )
        assertEquals(listOf("Huevo frito", "Tostada", "Jugo de naranja", "Café", "Azúcar"), items.map { it.name })
        assertEquals(3.0, items[0].quantity, 0.0)
        assertEquals(150.0, items[0].grams, 0.1)
        assertEquals(2.0, items[1].quantity, 0.0)
        assertEquals(25.0, items[4].grams, 0.1) // 2 cucharadas × 12.5 g
        val kcal = items.sumOf { it.facts.kcal }
        assertTrue("kcal was $kcal", kcal in 600.0..700.0)
        val sugar = items.sumOf { it.facts.sugar }
        assertTrue("sugar was $sugar", sugar in 40.0..50.0)
        assertTrue(items.all { it.recognized })
    }

    @Test
    fun keepsCompoundFoodsTogetherAndReadsGrams() {
        val items = FoodParser.parse("Almorcé 200 g de arroz con pollo, medio vaso de coca y un café con leche")
        assertEquals(listOf("Arroz con pollo", "Gaseosa", "Café con leche"), items.map { it.name })
        assertEquals(200.0, items[0].grams, 0.1)
        assertEquals(125.0, items[1].grams, 0.1)
    }

    @Test
    fun unknownFoodIsKeptButMarked() {
        val items = FoodParser.parse("comí 2 tostadas y un plato de xyzzy")
        assertEquals(2, items.size)
        assertFalse(items[1].recognized)
        assertEquals(0.0, items[1].facts.kcal, 0.0)
    }

    // ---------- Targets from the scale profile ----------

    @Test
    fun ageComesFromBirthDate() {
        assertEquals(28, NutritionRules.ageFrom("1998-08-10", LocalDate.of(2026, 12, 20)))
        assertEquals(27, NutritionRules.ageFrom("1998-08-10", LocalDate.of(2026, 5, 18)))
        assertEquals(null, NutritionRules.ageFrom("", LocalDate.of(2026, 12, 20)))
    }

    @Test
    fun targetsForTheOwnersProfile() {
        val profile = BodyProfile(heightCm = 173f, age = 28, isMale = true, birthDate = "1998-08-10")
        val t = NutritionRules.targets(profile, WeightRecord(weightKg = 64.0, bmrKcal = 0))
        assertEquals(1586.25, t.bmr, 0.01) // Mifflin-St Jeor
        assertEquals(2220.75, t.kcal, 0.01) // ×1.4, maintain
        assertEquals(NutritionGoal.MAINTAIN, t.goal)
        assertEquals(102.4, t.protein, 0.01) // 1.6 g/kg
        assertEquals(t.kcal, t.protein * 4 + t.carbs * 4 + t.fat * 9, 1.0)
        assertTrue(t.sugarMax in 50.0..60.0)
        assertEquals(t.kcal * 0.25, t.forMeal(MealType.BREAKFAST).kcal, 0.01)
    }

    @Test
    fun scaleBmrAndTargetWeightChangeTheGoal() {
        val profile = BodyProfile(heightCm = 173f, age = 28, isMale = true, targetWeightKg = 70f)
        val t = NutritionRules.targets(profile, WeightRecord(weightKg = 64.0, bmrKcal = 1650))
        assertTrue(t.bmrFromScale)
        assertEquals(NutritionGoal.GAIN, t.goal)
        assertEquals(1650 * 1.4 + 300, t.kcal, 0.01)
    }

    @Test
    fun mealShareCoversTheWholeDay() {
        assertEquals(1.0, MealType.entries.sumOf { it.kcalShare }, 1e-9)
    }

    // ---------- Screen time of every app ----------

    private val dayStart = 1_000_000_000_000L
    private val dayEnd = dayStart + 24 * 3_600_000L
    private fun at(h: Int, m: Int = 0) = dayStart + h * 3_600_000L + m * 60_000L

    @Test
    fun countsForegroundTimePerApp() {
        val events = listOf(
            RawUsageEvent(UsageComputation.KEYGUARD_HIDDEN, "android", at(10)),
            RawUsageEvent(UsageComputation.ACTIVITY_RESUMED, "com.instagram.android", at(10)),
            RawUsageEvent(UsageComputation.ACTIVITY_PAUSED, "com.instagram.android", at(10, 30)),
            RawUsageEvent(UsageComputation.ACTIVITY_RESUMED, "com.whatsapp", at(10, 30)),
            // Activity change inside WhatsApp: not a new launch
            RawUsageEvent(UsageComputation.ACTIVITY_PAUSED, "com.whatsapp", at(10, 40)),
            RawUsageEvent(UsageComputation.ACTIVITY_RESUMED, "com.whatsapp", at(10, 40)),
            RawUsageEvent(UsageComputation.SCREEN_NON_INTERACTIVE, "android", at(11))
        )
        val usage = UsageComputation.compute(events, dayStart, dayEnd, now = dayEnd, excluded = setOf("android"))
        val byPkg = usage.apps.associateBy { it.packageName }
        assertEquals(30 * 60_000L, byPkg["com.instagram.android"]!!.foregroundMs)
        assertEquals(30 * 60_000L, byPkg["com.whatsapp"]!!.foregroundMs)
        assertEquals(1, byPkg["com.whatsapp"]!!.launches)
        assertEquals(60 * 60_000L, usage.totalMs)
        assertEquals(1, usage.unlocks)
        assertEquals(60 * 60_000L, usage.hourlyMs[10])
    }

    @Test
    fun splitsAcrossMidnightAndSkipsLauncher() {
        val events = listOf(
            RawUsageEvent(UsageComputation.ACTIVITY_RESUMED, "com.zhiliaoapp.musically", dayStart - 30 * 60_000L),
            RawUsageEvent(UsageComputation.ACTIVITY_PAUSED, "com.zhiliaoapp.musically", dayStart + 15 * 60_000L),
            RawUsageEvent(UsageComputation.ACTIVITY_RESUMED, "launcher", dayStart + 15 * 60_000L),
            RawUsageEvent(UsageComputation.SCREEN_NON_INTERACTIVE, "android", dayStart + 60 * 60_000L)
        )
        val usage = UsageComputation.compute(events, dayStart, dayEnd, now = dayEnd, excluded = setOf("launcher", "android"))
        assertEquals(1, usage.apps.size)
        assertEquals(15 * 60_000L, usage.apps.single().foregroundMs)
        assertEquals(0, usage.apps.single().launches) // opened yesterday
    }

    @Test
    fun appStillOpenCountsUntilNow() {
        val events = listOf(RawUsageEvent(UsageComputation.ACTIVITY_RESUMED, "com.google.android.youtube", at(20)))
        val usage = UsageComputation.compute(events, dayStart, dayEnd, now = at(21, 30), excluded = emptySet())
        assertEquals(90 * 60_000L, usage.totalMs)
        assertEquals(60 * 60_000L, usage.hourlyMs[20])
        assertEquals(30 * 60_000L, usage.hourlyMs[21])
    }
}
