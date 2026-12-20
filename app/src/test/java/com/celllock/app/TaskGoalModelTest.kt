package com.celllock.app

import com.celllock.app.domain.model.DailyTask
import com.celllock.app.domain.model.TaskAlarm
import com.celllock.app.domain.model.formatQuantity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskGoalModelTest {

    private val water = DailyTask(
        id = 1,
        title = "Tomar agua",
        targetAmount = 2500,
        stepAmount = 500,
        unit = "ml",
        progressToday = 1500
    )

    @Test
    fun `quantities read naturally`() {
        assertEquals("500 ml", formatQuantity(500, "ml"))
        assertEquals("2.5 L", formatQuantity(2500, "ml"))
        assertEquals("3 L", formatQuantity(3000, "ml"))
        assertEquals("1.25 L", formatQuantity(1250, "ml"))
        assertEquals("15 min", formatQuantity(15, "min"))
        assertEquals("4", formatQuantity(4, ""))
    }

    @Test
    fun `water goal progress`() {
        assertTrue(water.isQuantified)
        assertEquals("1.5 / 2.5 L", water.progressLabel)
        assertEquals("0.5 / 2.5 L", water.copy(progressToday = 500).progressLabel)
        assertEquals(0.6f, water.progressFraction, 0.001f)
        assertEquals(500, water.effectiveStep)
    }

    @Test
    fun `plain tasks are not quantified and step falls back to a fifth of the goal`() {
        val plain = DailyTask(title = "Leer")
        assertFalse(plain.isQuantified)
        assertEquals(0, plain.effectiveStep)
        assertEquals(6, DailyTask(title = "Pausas", targetAmount = 30).effectiveStep)
    }

    @Test
    fun `alarm question mentions the dose when there is no custom prompt`() {
        val alarm = TaskAlarm(taskId = 1, taskTitle = "Tomar agua", hour = 9, minute = 0, amount = 500, unit = "ml")
        assertEquals("¿Ya hiciste tus 500 ml de \"Tomar agua\"?", alarm.question)
        assertEquals("¿Tomaste tus 500 ml?", alarm.copy(promptText = "¿Tomaste tus 500 ml?").question)
    }
}
