package com.celllock.app

import com.celllock.app.ai.MistralCoachClient
import com.celllock.app.domain.model.BodyProfile
import com.celllock.app.domain.model.MascotMood
import com.celllock.app.scale.BodyCompositionCalculator
import com.celllock.app.scale.OkokBleParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScaleAndCoachTest {

    @Test
    fun okokBleParser_parsesChipseaV20FrameWithWeightAndImpedance() {
        // 0xCA 0x20 0x0B ... weight=75.4kg (0x02F2 = 754 / 10), impedance=485.0 ohm (0x12F2 = 4850 / 10)
        val raw = byteArrayOf(
            0xCA.toByte(), 0x20, 0x0B,
            0x00, 0x00, 0x00, 0x00,
            0x01, 0x01, 0x10,
            0x02, 0xF2.toByte(), // 754 -> 75.4 kg
            0x12, 0xF2.toByte(), // 4850 -> 485.0 ohm
            0x00
        )
        val parsed = OkokBleParser.parseRawFrame(raw)
        assertNotNull(parsed)
        assertEquals(75.4, parsed!!.weightKg, 0.05)
        assertEquals(485.0, parsed.impedanceOhm, 0.5)
        assertTrue(parsed.isStabilized)
    }

    @Test
    fun okokBleParser_parsesOkokC0BroadcastViaAndroidCompanyIdSplit() {
        // Android splits first 2 bytes [0xC0, 0x05] into companyId = 0x05C0
        val companyId = 0x05C0
        val payloadAfterCompanyId = byteArrayOf(
            0x1D, 0x6A, // 7530 -> 75.3 kg
            0x13, 0x88.toByte(), // 5000 -> 500.0 ohm
            0x00, 0x01,
            0x01 // locked/final
        )
        val parsed = OkokBleParser.parseManufacturerData(companyId, payloadAfterCompanyId)
        assertNotNull(parsed)
        assertEquals(75.3, parsed!!.weightKg, 0.05)
        assertEquals(500.0, parsed.impedanceOhm, 0.5)
        assertTrue(parsed.isStabilized)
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
