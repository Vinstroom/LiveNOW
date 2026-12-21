package com.celllock.app

import com.celllock.app.domain.model.BodyProfile
import com.celllock.app.scale.BodyCompositionCalculator
import com.celllock.app.scale.BodyMetricKey
import com.celllock.app.scale.BodyReportCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyReportTest {
    private val profile = BodyProfile(heightCm = 178f, age = 30, isMale = true)

    @Test
    fun `report has every OKOK metric with consistent scales`() {
        val record = BodyCompositionCalculator.calculate(80.0, 480.0, profile)
        val report = BodyReportCalculator.build(record, profile)
        listOf(
            BodyMetricKey.WEIGHT, BodyMetricKey.BMI, BodyMetricKey.BODY_FAT, BodyMetricKey.FAT_MASS,
            BodyMetricKey.SUBCUTANEOUS_FAT, BodyMetricKey.VISCERAL_FAT, BodyMetricKey.WATER,
            BodyMetricKey.MUSCLE_MASS, BodyMetricKey.SKELETAL_MUSCLE, BodyMetricKey.BONE_MASS,
            BodyMetricKey.PROTEIN, BodyMetricKey.LEAN_MASS, BodyMetricKey.BMR,
            BodyMetricKey.METABOLIC_AGE, BodyMetricKey.BODY_SCORE, BodyMetricKey.IMPEDANCE
        ).forEach { assertNotNull("missing $it", report[it]) }
        report.metrics.filter { it.thresholds.isNotEmpty() }.forEach {
            assertTrue("${it.key} scale", it.hasScale)
            assertEquals("${it.key} sorted", it.thresholds.sorted(), it.thresholds)
        }
        val fat = report.valueOf(BodyMetricKey.FAT_MASS)!!
        val lean = report.valueOf(BodyMetricKey.LEAN_MASS)!!
        assertEquals(80.0, fat + lean, 0.2)
        assertTrue(report.valueOf(BodyMetricKey.BODY_SCORE)!! in 40.0..100.0)
    }

    @Test
    fun `ideal weight follows height`() {
        val record = BodyCompositionCalculator.calculate(70.0, 0.0, profile)
        val report = BodyReportCalculator.build(record, profile)
        assertEquals(22.0 * 1.78 * 1.78, report.idealWeightKg, 0.01)
        assertEquals(report.idealWeightKg - 70.0, report.weightControlKg, 0.01)
    }
}
