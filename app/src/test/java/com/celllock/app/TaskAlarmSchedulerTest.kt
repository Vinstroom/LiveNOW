package com.celllock.app

import com.celllock.app.alarms.TaskAlarmScheduler
import com.celllock.app.domain.model.TaskAlarm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

class TaskAlarmSchedulerTest {

    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")

    // 2026-12-21 is a Monday
    private fun at(day: Int, hour: Int, minute: Int) =
        ZonedDateTime.of(2026, 12, day, hour, minute, 0, 0, zone)

    private fun alarm(hour: Int = 13, minute: Int = 0, mask: Int = TaskAlarm.EVERY_DAY_MASK) =
        TaskAlarm(id = 1, taskId = 1, hour = hour, minute = minute, daysMask = mask)

    @Test
    fun `rings later today when time has not passed`() {
        val next = TaskAlarmScheduler.nextTriggerAfter(alarm(), at(21, 9, 30))
        assertEquals(at(21, 13, 0), next)
    }

    @Test
    fun `rolls to tomorrow once today's time passed`() {
        val next = TaskAlarmScheduler.nextTriggerAfter(alarm(), at(21, 13, 0))
        assertEquals(at(22, 13, 0), next)
    }

    @Test
    fun `weekdays-only alarm skips the weekend`() {
        // Friday 2026-12-25 after 13:00 → next is Monday 2026-12-28
        val next = TaskAlarmScheduler.nextTriggerAfter(
            alarm(mask = TaskAlarm.WEEKDAYS_MASK),
            at(25, 14, 0)
        )
        assertEquals(at(28, 13, 0), next)
    }

    @Test
    fun `single day alarm waits a full week`() {
        val mondayOnly = 1 shl (DayOfWeek.MONDAY.value - 1)
        val next = TaskAlarmScheduler.nextTriggerAfter(alarm(mask = mondayOnly), at(21, 13, 1))
        assertEquals(at(28, 13, 0), next)
    }

    @Test
    fun `no days selected never rings`() {
        assertNull(TaskAlarmScheduler.nextTriggerAfter(alarm(mask = 0), at(21, 9, 0)))
    }

    @Test
    fun `day mask helpers and labels`() {
        val weekdays = alarm(mask = TaskAlarm.WEEKDAYS_MASK)
        assertTrue(weekdays.isScheduledOn(DayOfWeek.FRIDAY))
        assertFalse(weekdays.isScheduledOn(DayOfWeek.SUNDAY))
        assertEquals("09:05", alarm(hour = 9, minute = 5).timeLabel)
        assertEquals("¿Tomaste tus 500ml?", alarm().copy(promptText = " ¿Tomaste tus 500ml? ").question)
        assertEquals("¿Ya hiciste \"Agua\"?", alarm().copy(taskTitle = "Agua").question)
    }
}
