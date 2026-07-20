package com.example.fitlocket.ble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyCompositionCalculatorTest {

    @Test
    fun testBmiCalculation() {
        val input = ScaleData(weight = 70.0)
        // 70kg, 175cm -> BMI = 70 / (1.75 * 1.75) = 22.857... -> rounded to 22.9
        val result = BodyCompositionCalculator.fillMissing(
            input = input,
            heightCm = 175.0,
            age = 25,
            gender = BodyGender.MALE
        )
        assertEquals(22.9, result.bmi, 0.05)
    }

    @Test
    fun testCunBaeFallbackCalculation() {
        val input = ScaleData(weight = 70.0)
        val resultMale = BodyCompositionCalculator.fillMissing(
            input = input,
            heightCm = 175.0,
            age = 25,
            gender = BodyGender.MALE
        )
        val resultFemale = BodyCompositionCalculator.fillMissing(
            input = input,
            heightCm = 175.0,
            age = 25,
            gender = BodyGender.FEMALE
        )

        // Verify BMI is identical
        assertEquals(resultMale.bmi, resultFemale.bmi, 0.05)

        // For identical BMI, female body fat percentage must be significantly higher than male
        assertTrue(resultFemale.fatPercentage > resultMale.fatPercentage)
        
        // Check BMR logic: MSJ for Male must be higher than Female
        assertTrue(resultMale.bmr > resultFemale.bmr)
    }

    @Test
    fun testUSNavyCalculation() {
        val input = ScaleData(weight = 75.0)
        // With neck, waist (and hip for female) provided, it should use the US Navy formula
        val resultMale = BodyCompositionCalculator.fillMissing(
            input = input,
            heightCm = 180.0,
            age = 30,
            gender = BodyGender.MALE,
            neckCm = 38.0,
            waistCm = 85.0
        )
        
        val resultFemale = BodyCompositionCalculator.fillMissing(
            input = input,
            heightCm = 165.0,
            age = 30,
            gender = BodyGender.FEMALE,
            neckCm = 32.0,
            waistCm = 75.0,
            hipCm = 95.0
        )

        assertTrue(resultMale.fatPercentage in 5.0..30.0)
        assertTrue(resultFemale.fatPercentage in 10.0..45.0)
    }

    @Test
    fun testInvalidWeightHandling() {
        val input = ScaleData(weight = 0.0)
        val result = BodyCompositionCalculator.fillMissing(
            input = input,
            heightCm = 180.0,
            age = 25,
            gender = BodyGender.MALE
        )
        // Should return original input unchanged if weight is 0 or negative
        assertEquals(0.0, result.weight, 0.01)
        assertEquals(0.0, result.bmi, 0.01)
    }
}
