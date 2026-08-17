package com.example.fitlocket.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileExtractorTest {

    // ========================================================================
    // Task 4 Required Edge Case Tests: Negation & Substring Collision
    // ========================================================================
    @Test
    fun testExtractProfileData_negationDetection() {
        val input1 = "Tôi không bị dị ứng tôm"
        val result1 = ProfileExtractor.extractProfileData(input1)
        assertFalse("Negated allergy 'Tôi không bị dị ứng tôm' must NOT extract any allergy", result1.allergies.contains("Tôm"))

        val input2 = "Tôi không kiêng hải sản"
        val result2 = ProfileExtractor.extractProfileData(input2)
        assertFalse("Negated allergy 'Tôi không kiêng hải sản' must NOT extract any allergy", result2.allergies.contains("Hải sản"))

        val input3 = "Tôi chưa từng bị dị ứng tôm"
        val result3 = ProfileExtractor.extractProfileData(input3)
        assertFalse("Negated allergy 'Tôi chưa từng bị dị ứng tôm' must NOT extract any allergy", result3.allergies.contains("Tôm"))
    }

    @Test
    fun testExtractProfileData_substringTokenCollisionPrevention() {
        val input = "Các loại rau tươi"
        val result = ProfileExtractor.extractProfileData(input)
        assertFalse("'Các' must NOT trigger 'Cá' allergy extraction", result.allergies.contains("Cá"))
    }

    // ========================================================================
    // Acceptance Criteria: Chat message "Tôi bị dị ứng hải sản" extracts "hải sản"
    // ========================================================================
    @Test
    fun testExtractAllergiesSeafoodFromChatWithoutForm() {
        val input = "Tôi bị dị ứng hải sản"
        val result = ProfileExtractor.extractProfileData(input)

        assertTrue("Profile data should be extracted", result.hasData())
        assertEquals(1, result.allergies.size)
        assertTrue("Allergies should contain 'Hải sản'", result.allergies.contains("Hải sản"))
        assertEquals("Hải sản", result.getAllergiesString())
        assertTrue("Medical conditions should be empty", result.medicalConditions.isEmpty())
        assertTrue("Dietary preferences should be empty", result.dietaryPreferences.isEmpty())
    }

    // ========================================================================
    // Multiple Allergy Extractions
    // ========================================================================
    @Test
    fun testExtractMultipleAllergiesVietnamese() {
        val input = "Tôi bị dị ứng hải sản, tôm, cua và đậu phộng"
        val result = ProfileExtractor.extractProfileData(input)

        assertTrue(result.hasData())
        assertTrue(result.allergies.contains("Hải sản"))
        assertTrue(result.allergies.contains("Tôm"))
        assertTrue(result.allergies.contains("Cua"))
        assertTrue(result.allergies.contains("Đậu phộng (Lạc)"))
        assertEquals(4, result.allergies.size)
    }

    @Test
    fun testExtractAllergiesEnglish() {
        val input = "I am allergic to peanuts and shellfish"
        val result = ProfileExtractor.extractProfileData(input)

        assertTrue(result.hasData())
        assertTrue(result.allergies.contains("Đậu phộng (Lạc)"))
        assertTrue(result.allergies.contains("Hải sản vỏ cứng"))
    }

    // ========================================================================
    // Dietary Preference Extractions ("Tôi ăn chay", keto, etc.)
    // ========================================================================
    @Test
    fun testExtractDietaryPreferencesSingleAndMultiple() {
        val inputVegetarian = "Tôi ăn chay"
        val resultVeg = ProfileExtractor.extractProfileData(inputVegetarian)
        assertTrue(resultVeg.hasData())
        assertTrue(resultVeg.dietaryPreferences.contains("Ăn chay (Vegetarian)"))

        val inputComplex = "Tôi ăn chay trường, theo chế độ keto, eat clean và kiêng đường"
        val resultComplex = ProfileExtractor.extractProfileData(inputComplex)
        assertTrue(resultComplex.hasData())
        assertTrue(resultComplex.dietaryPreferences.contains("Ăn chay trường"))
        assertTrue(resultComplex.dietaryPreferences.contains("Keto"))
        assertTrue(resultComplex.dietaryPreferences.contains("Eat clean"))
        assertTrue(resultComplex.dietaryPreferences.contains("Ít đường"))
    }

    // ========================================================================
    // Medical Conditions Extractions
    // ========================================================================
    @Test
    fun testExtractMedicalConditionsVietnamese() {
        val input = "Tôi bị tiểu đường, cao huyết áp và đau dạ dày"
        val result = ProfileExtractor.extractProfileData(input)

        assertTrue(result.hasData())
        assertTrue(result.medicalConditions.contains("Tiểu đường"))
        assertTrue(result.medicalConditions.contains("Cao huyết áp"))
        assertTrue(result.medicalConditions.contains("Đau dạ dày") || result.medicalConditions.contains("Đau / Trào ngược dạ dày"))
    }

    @Test
    fun testExtractCombinedProfileDataFromSingleChatMessage() {
        val input = "Tôi ăn chay, bị tiểu đường và mẫn cảm với tôm"
        val result = ProfileExtractor.extractProfileData(input)

        assertTrue(result.hasData())
        assertTrue(result.dietaryPreferences.contains("Ăn chay (Vegetarian)"))
        assertTrue(result.medicalConditions.contains("Tiểu đường"))
        assertTrue(result.allergies.contains("Tôm"))
    }

    // ========================================================================
    // Profile Field Merging & Deduplication
    // ========================================================================
    @Test
    fun testMergeField_preventsDuplicates() {
        val existing = "Tôm, Hải sản"
        val newValues = listOf("Tôm", "Đậu phộng (Lạc)")
        val merged = ProfileExtractor.mergeField(existing, newValues)

        assertEquals("Tôm, Hải sản, Đậu phộng (Lạc)", merged)
    }

    @Test
    fun testMergeField_nullOrEmptyExisting() {
        val existingNull: String? = null
        val newValues = listOf("Tôm", "Cua")
        val mergedNull = ProfileExtractor.mergeField(existingNull, newValues)
        assertEquals("Tôm, Cua", mergedNull)

        val existingBlank = "   "
        val mergedBlank = ProfileExtractor.mergeField(existingBlank, newValues)
        assertEquals("Tôm, Cua", mergedBlank)
    }

    @Test
    fun testMergeField_emptyNewValues() {
        val existing = "Tôm, Hải sản"
        val newValues = emptyList<String>()
        val merged = ProfileExtractor.mergeField(existing, newValues)
        assertEquals("Tôm, Hải sản", merged)
    }

    @Test
    fun testMergeField_caseInsensitiveDeduplication() {
        val existing = "Tôm, Hải sản"
        val newValues = listOf("tôm", "HẢI SẢN", "Trứng")
        val merged = ProfileExtractor.mergeField(existing, newValues)

        assertEquals("Tôm, Hải sản, Trứng", merged)
    }

    // ========================================================================
    // Edge Cases: Null, Blank, Irrelevant Text
    // ========================================================================
    @Test
    fun testExtractProfileData_nullOrBlankInput() {
        assertFalse(ProfileExtractor.extractProfileData(null).hasData())
        assertFalse(ProfileExtractor.extractProfileData("").hasData())
        assertFalse(ProfileExtractor.extractProfileData("   ").hasData())
    }

    @Test
    fun testExtractProfileData_noMatchingKeywords() {
        val input = "Xin chào MasterChef, hôm nay thời tiết đẹp quá!"
        val result = ProfileExtractor.extractProfileData(input)

        assertFalse(result.hasData())
        assertTrue(result.allergies.isEmpty())
        assertTrue(result.medicalConditions.isEmpty())
        assertTrue(result.dietaryPreferences.isEmpty())
        assertNull(result.getAllergiesString())
        assertNull(result.getMedicalConditionsString())
        assertNull(result.getDietaryPreferencesString())
    }
}
