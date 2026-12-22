package com.celllock.app

import com.celllock.app.food.QuickMeals
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickMealsTest {
    @Test
    fun mutantShakeTotalsMatchResearchedValues() {
        val t = QuickMeals.MUTANT_SHAKE.totals
        assertEquals(722.0, t.kcal, 1.0)
        assertEquals(31.9, t.protein, 0.5)
        assertEquals(87.0, t.carbs, 0.5)
        assertEquals(30.1, t.fat, 0.5)
        assertEquals(12.6, t.fiber, 0.2)
    }
}
