package com.celllock.app

import com.celllock.app.ai.MistralCoachClient
import com.celllock.app.domain.model.BodyProfile
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.scale.BodyCompositionCalculator
import com.celllock.app.scale.OkokBleParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScaleAndCoachTest {

    private fun v20Payload(flags: Int, weightRaw: Int, impedanceRaw: Int): ByteArray {
        val data = ByteArray(19)
        data[6] = flags.toByte()
        data[8] = (weightRaw shr 8).toByte(); data[9] = weightRaw.toByte()
        data[10] = (impedanceRaw shr 8).toByte(); data[11] = impedanceRaw.toByte()
        var checksum = 0x20
        for (i in 0 until 12) checksum = checksum xor (data[i].toInt() and 0xFF)
        data[12] = checksum.toByte()
        return data
    }

    @Test
    fun okokBleParser_parsesV20FinalFrameWithWeightAndImpedance() {
        val parsed = OkokBleParser.parseManufacturerData(0x20CA, v20Payload(0x01, 754, 4850))
        assertNotNull(parsed)
        assertEquals(75.4, parsed!!.weightKg, 0.001)
        assertEquals(485.0, parsed.impedanceOhm, 0.001)
        assertTrue(parsed.isStabilized)
        assertTrue(parsed.verified)
    }

    @Test
    fun okokBleParser_v20UsesFlagDividerAndMarksNonFinalFrames() {
        val parsed = OkokBleParser.parseManufacturerData(0x20CA, v20Payload(0x04, 7536, 0))
        assertNotNull(parsed)
        assertEquals(75.36, parsed!!.weightKg, 0.001)
        assertEquals(0.0, parsed.impedanceOhm, 0.001)
        assertFalse(parsed.isStabilized)
    }

    @Test
    fun okokBleParser_rejectsV20FrameWithBadChecksum() {
        val data = v20Payload(0x01, 754, 4850)
        data[12] = (data[12].toInt() xor 0x5A).toByte()
        assertNull(OkokBleParser.parseManufacturerData(0x20CA, data))
    }

    @Test
    fun okokBleParser_parsesC0BroadcastAndChecksEmbeddedMac() {
        val payload = byteArrayOf(
            0x02, 0xF1.toByte(), // 753 -> 75.3 kg (attrib resolution /10)
            0x13, 0x88.toByte(), // 5000 -> 500.0 ohm
            0x00, 0x01,
            0x01, // stable, kg, /10
            0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(), 0x01, 0x02, 0x03
        )
        val parsed = OkokBleParser.parseManufacturerData(0x05C0, payload, "AA:BB:CC:01:02:03")
        assertNotNull(parsed)
        assertEquals(75.3, parsed!!.weightKg, 0.001)
        assertEquals(500.0, parsed.impedanceOhm, 0.001)
        assertTrue(parsed.isStabilized)
        assertTrue(parsed.verified)
        assertFalse(OkokBleParser.parseManufacturerData(0x05C0, payload, "11:22:33:44:55:66")!!.verified)
    }

    @Test
    fun bodyCompositionCalculator_computesMuscleFatWaterAndBmiRealistically() {
        val profile = BodyProfile(heightCm = 178f, age = 26, isMale = true, isAthlete = false)
        val record = BodyCompositionCalculator.calculate(
            weightKg = 78.0,
            impedanceOhm = 470.0,
            profile = profile
        )
        assertTrue(record.bmi in 24.0..25.5)
        assertTrue(record.bodyFatPercent in 8.0..30.0)
        assertTrue(record.muscleMassKg in 45.0..68.0)
        assertTrue(record.musclePercent in 55.0..85.0)
        assertTrue(record.waterPercent in 45.0..68.0)
        assertTrue(record.bmrKcal in 1500..2200)
    }

    @Test
    fun mistralCoachClient_parsesMoodTagPrefixCleanly() {
        val (mood, text) = MistralCoachClient.parseMoodPrefix("[PROUD] Venís subiendo +0.4 kg de músculo esta semana.")
        assertEquals(MascotMood.PROUD, mood)
        assertEquals("Venís subiendo +0.4 kg de músculo esta semana.", text)
    }
}
