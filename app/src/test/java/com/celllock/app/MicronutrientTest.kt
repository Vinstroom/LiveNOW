package com.celllock.app

import com.celllock.app.domain.model.Micronutrient
import com.celllock.app.domain.model.NutritionFacts
import com.celllock.app.food.FoodMicros
import com.celllock.app.food.FoodParser
import com.celllock.app.food.QuickMeals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MicronutrientTest {

    @Test
    fun encodeDecodeRoundTripDropsUnknownKeys() {
        val raw = Micronutrient.encode(mapOf("sodium" to 120.0, "b12" to 1.25, "bogus" to 9.0))
        assertEquals(mapOf("sodium" to 120.0, "b12" to 1.25), Micronutrient.decode(raw))
        assertEquals(emptyMap<String, Double>(), Micronutrient.decode(""))
    }

    @Test
    fun factsSumAndScaleMicros() {
        val a = NutritionFacts(kcal = 100.0, micros = mapOf("calcium" to 50.0))
        val b = NutritionFacts(kcal = 50.0, micros = mapOf("calcium" to 25.0, "iron" to 2.0))
        val sum = (a + b) * 2.0
        assertEquals(150.0, sum.micros["calcium"]!!, 1e-9)
        assertEquals(4.0, sum.micros["iron"]!!, 1e-9)
    }

    @Test
    fun everyOfflineFoodHasAMicronutrientEntryWithKnownKeys() {
        val missing = FoodParser.FOODS.map { it.name }.filterNot { FoodMicros.PER_100G.containsKey(it) }
        assertTrue("sin micros: $missing", missing.isEmpty())
        FoodMicros.PER_100G.values.flatMap { it.keys }.forEach { key ->
            assertTrue("clave desconocida $key", Micronutrient.fromId(key) != null)
        }
    }

    @Test
    fun shakeCarriesLabelAndUsdaMicros() {
        val t = QuickMeals.MUTANT_SHAKE.totals
        assertTrue(t.micro(Micronutrient.CALCIUM)!! > 400.0) // 50 label + ~466 milk + chia + …
        assertEquals(15.0, t.micro(Micronutrient.B7)!!, 0.01) // only the label has biotin
        assertTrue(t.micro(Micronutrient.POTASSIUM)!! > 800.0)
    }
}
