package com.celllock.app.food

import com.celllock.app.domain.model.MealDraft
import com.celllock.app.domain.model.MealItem
import com.celllock.app.domain.model.MealType
import com.celllock.app.domain.model.NutritionFacts
import java.time.LocalTime
import kotlin.math.roundToInt

/** A meal the owner repeats often, logged with one tap and fixed, researched values. */
data class QuickMeal(
    val id: String,
    val emoji: String,
    val title: String,
    val items: List<MealItem>
) {
    val totals: NutritionFacts get() = NutritionFacts.sum(items.map { it.facts })

    /** Saved as the meal's raw text, so the history shows what went in. */
    val rawText: String
        get() = "$title: " + items.joinToString(", ") { "${it.quantityLabel} ${it.name}" }

    fun draft(): MealDraft = MealDraft(
        items = items,
        comment = "Tu $title de siempre: ${totals.kcal.roundToInt()} kcal y " +
            "${totals.protein.roundToInt()} g de proteína. Valores fijos, no hace falta que lo analice.",
        aiParsed = false
    )
}

object QuickMeals {

    /** Official label per 90 g serving, halved (45 g): sodium 120 mg, Ca 100, Mg 30, K 180, P 90, … */
    private val MUTANT_MASS_HALF_MICROS: Map<String, Double> = mapOf(
        "sat_fat" to 1.0,
        "sodium" to 60.0,
        "calcium" to 50.0,
        "magnesium" to 15.0,
        "potassium" to 90.0,
        "phosphorus" to 45.0,
        "vit_c" to 22.5,
        "vit_e" to 2.5,
        "b12" to 1.2,
        "b6" to 0.65,
        "vit_d" to 2.5,
        "vit_a" to 60.0,
        "b3" to 8.0,
        "b7" to 15.0
    )

    /**
     * Shake: ½ serving Star Nutrition Mutant Mass + 400 ml whole milk + 1 banana + 2 tbsp chia +
     * 1 tbsp peanut butter. Sources (researched 2026-12-21):
     * - Mutant Mass 1530 g, official label (photo from the owner): 90 g serving = 382 kcal, 23 P,
     *   59 C (6 simple sugars, 3 fiber), 6 F (2 saturated). ½ serving = 45 g.
     * - La Serenísima Clásica 3%: 114 kcal, 6 P, 9 C, 6 F per 200 ml (sugar = lactose = carbs).
     * - USDA FDC: banana 173944 (118 g), chia 170554 (10.5 g/tbsp), peanut butter 174266 (16 g/tbsp).
     */
    val MUTANT_SHAKE = QuickMeal(
        id = "mutant_shake",
        emoji = "🥤",
        title = "Shake Mutant Mass",
        items = listOf(
            MealItem(
                name = "Mutant Mass Star Nutrition (½ servicio)",
                quantity = 45.0, unit = "g", grams = 45.0,
                facts = NutritionFacts(kcal = 191.0, protein = 11.5, carbs = 29.5, fat = 3.0, sugar = 3.0, fiber = 1.5, micros = MUTANT_MASS_HALF_MICROS)
            ),
            MealItem(
                name = "leche entera",
                quantity = 400.0, unit = "ml", grams = 412.0,
                facts = NutritionFacts(kcal = 228.0, protein = 12.0, carbs = 18.0, fat = 12.0, sugar = 18.0, fiber = 0.0, micros = FoodMicros.SHAKE_MILK_400ML)
            ),
            MealItem(
                name = "banana mediana",
                quantity = 1.0, unit = "", grams = 118.0,
                facts = NutritionFacts(kcal = 105.0, protein = 1.3, carbs = 27.0, fat = 0.4, sugar = 14.4, fiber = 3.1, micros = FoodMicros.SHAKE_BANANA_118G)
            ),
            MealItem(
                name = "cdas de semillas de chía",
                quantity = 2.0, unit = "", grams = 21.0,
                facts = NutritionFacts(kcal = 102.1, protein = 3.5, carbs = 8.9, fat = 6.5, sugar = 0.3, fiber = 7.2, micros = FoodMicros.SHAKE_CHIA_21G)
            ),
            MealItem(
                name = "cda de mantequilla de maní",
                quantity = 1.0, unit = "", grams = 16.0,
                facts = NutritionFacts(kcal = 95.7, protein = 3.6, carbs = 3.6, fat = 8.2, sugar = 1.7, fiber = 0.8, micros = FoodMicros.SHAKE_PEANUT_BUTTER_16G)
            )
        )
    )

    val ALL: List<QuickMeal> = listOf(MUTANT_SHAKE)

    /** Morning shakes go to Desayuno, the rest to Extra (changeable in the dialog). */
    fun suggestedType(now: LocalTime = LocalTime.now()): MealType =
        if (now.hour < 11) MealType.BREAKFAST else MealType.SNACK
}
