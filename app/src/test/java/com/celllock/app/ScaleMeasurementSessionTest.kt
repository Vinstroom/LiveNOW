package com.celllock.app

import com.celllock.app.scale.ParsedScaleReading
import com.celllock.app.scale.ScaleMeasurementSession
import com.celllock.app.scale.ScalePhase
import com.celllock.app.scale.ScaleSessionEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScaleMeasurementSessionTest {

    private val mac = "AA:BB:CC:01:02:03"

    private fun frame(kg: Double, final: Boolean, ohm: Double = 0.0, verified: Boolean = true) =
        ParsedScaleReading(kg, ohm, final, "OKOK-V20", "", hasFinalFlag = true, verified = verified)

    @Test
    fun waitsForImpedanceInsteadOfSavingTheFirstStableWeight() {
        val s = ScaleMeasurementSession()
        var t = 0L
        // Settling weights repeat many times per second: must NOT finish.
        repeat(8) { assertTrue(s.onFrame(frame(74.8, false), mac, "ADV", t) is ScaleSessionEvent.Progress); t += 100 }
        repeat(8) { assertTrue(s.onFrame(frame(75.4, true), mac, "ADV", t) is ScaleSessionEvent.Progress); t += 300 }
        assertEquals(ScalePhase.LOCKED, s.phase)
        // Impedance arrives, then settles for 2 s.
        s.onFrame(frame(75.4, true, 486.0), mac, "ADV", t)
        assertEquals(ScalePhase.IMPEDANCE, s.phase)
        t += 1000
        assertTrue(s.onFrame(frame(75.4, true, 484.0), mac, "ADV", t) is ScaleSessionEvent.Progress)
        t += 1100
        val done = s.onFrame(frame(75.4, true, 485.0), mac, "ADV", t)
        assertTrue(done is ScaleSessionEvent.Final)
        done as ScaleSessionEvent.Final
        assertEquals(75.4, done.reading.weightKg, 0.001)
        assertEquals(485.0, done.reading.impedanceOhm, 0.001)
    }

    @Test
    fun fallsBackToWeightOnlyWhenImpedanceNeverArrives() {
        val s = ScaleMeasurementSession(impedanceWaitMs = 12_000)
        var t = 0L
        while (t < 12_000) {
            assertTrue(s.onFrame(frame(80.2, true), mac, "ADV", t) is ScaleSessionEvent.Progress)
            t += 500
        }
        val done = s.onTick(12_000)
        assertTrue(done is ScaleSessionEvent.Final)
        assertEquals(0.0, (done as ScaleSessionEvent.Final).reading.impedanceOhm, 0.001)
        assertEquals(80.2, done.reading.weightKg, 0.001)
    }

    @Test
    fun ignoresUnverifiedFramesFromUnknownDevicesAndOtherScales() {
        val s = ScaleMeasurementSession()
        assertNull(s.onFrame(frame(60.0, true, verified = false), "11:11:11:11:11:11", "Random TV", 0))
        s.onFrame(frame(75.4, false), mac, "ADV", 10)
        assertNull(s.onFrame(frame(90.0, true), "22:22:22:22:22:22", "ADV", 20))
        assertEquals(mac, (s.onFrame(frame(75.4, false), mac, "ADV", 30) as ScaleSessionEvent.Progress).mac)
    }

    @Test
    fun restartsLockWhenThePersonMovesAfterLocking() {
        val s = ScaleMeasurementSession()
        s.onFrame(frame(75.4, true), mac, "ADV", 0)
        s.onFrame(frame(72.0, false), mac, "ADV", 500)
        assertEquals(ScalePhase.WEIGHING, s.phase)
        s.onFrame(frame(75.5, true), mac, "ADV", 1_000)
        assertEquals(ScalePhase.LOCKED, s.phase)
        // The 12 s impedance wait counts from the new lock, not the first one.
        assertTrue(s.onFrame(frame(75.5, true), mac, "ADV", 12_500) is ScaleSessionEvent.Progress)
        assertTrue(s.onTick(13_000) is ScaleSessionEvent.Final)
    }
}
