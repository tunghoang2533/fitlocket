package com.example.fitlocket.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AllergySafetyFilterTest {

    // ========================================================================
    // Task 4 Required Edge Case Tests
    // ========================================================================
    @Test
    fun testChallengerFixedEdgeCases() {
        // 1. checkSafety("Món ốc luộc lá chanh", "Ốc / Sò") -> isBlocked == true
        val resultOcSo = AllergySafetyFilter.checkSafety("Món ốc luộc lá chanh", "Ốc / Sò")
        assertTrue("Món ốc luộc lá chanh must be blocked for 'Ốc / Sò' allergy", resultOcSo.isBlocked)

        // 2. "cà chua" -> NOT blocked for "cá" allergy
        val resultCaChua = AllergySafetyFilter.checkSafety("Súp cà chua thịt băm", "cá")
        assertFalse("'cà chua' must NOT be blocked for 'cá' allergy", resultCaChua.isBlocked)

        // 3. "tom" -> blocked for "tôm" allergy
        val resultUnaccentedTom = AllergySafetyFilter.checkSafety("Món tom rim me", "tôm")
        assertTrue("Unaccented 'tom' must be blocked for 'tôm' allergy", resultUnaccentedTom.isBlocked)

        // 4. "lẩu hải sản" -> blocked for "tôm" allergy
        val resultLauHaiSan = AllergySafetyFilter.checkSafety("lẩu hải sản", "tôm")
        assertTrue("'lẩu hải sản' must be blocked for 'tôm' allergy", resultLauHaiSan.isBlocked)
    }

    // ========================================================================
    // Acceptance Criteria 1: Block Allergenic Dish Request & Provide Rejection Reason & Alternatives
    // ========================================================================
    @Test
    fun testCheckSafety_shrimpAllergy_blocksGrilledLobsterRequest() {
        val userAllergies = "dị ứng tôm"
        val userMessage = "Gợi ý cách làm tôm hùm nướng"

        val result = AllergySafetyFilter.checkSafety(userMessage, userAllergies)

        assertTrue("Expected request to be blocked due to shrimp allergy", result.isBlocked)
        assertNotNull("Expected detected allergen to be present", result.detectedAllergen)
        assertEquals("Tôm", result.detectedAllergen)
        assertNotNull("Expected rejection reason to be provided", result.rejectionReason)
        assertTrue(
            "Rejection reason should reference the allergen",
            result.rejectionReason!!.contains("tôm hùm") && result.rejectionReason!!.contains("tôm")
        )
        assertFalse("Suggested safe alternatives list should not be empty", result.suggestedAlternatives.isEmpty())
        assertTrue(
            "Suggested alternatives should include nấm or đậu phụ",
            result.suggestedAlternatives.any { it.contains("Nấm", ignoreCase = true) || it.contains("Đậu phụ", ignoreCase = true) }
        )
    }

    // ========================================================================
    // Acceptance Criteria 2: Safe Alternative Suggestions Provided for Blocked Recipes
    // ========================================================================
    @Test
    fun testCheckSafety_providesSafeAlternativesForMultipleAllergens() {
        // Shrimp allergy alternatives
        val shrimpResult = AllergySafetyFilter.checkSafety("Món tôm rim me", "tôm")
        assertTrue(shrimpResult.isBlocked)
        assertTrue(shrimpResult.suggestedAlternatives.any { it.contains("Nấm") || it.contains("Đậu phụ") })

        // Seafood allergy alternatives
        val seafoodResult = AllergySafetyFilter.checkSafety("Lẩu hải sản", "hải sản")
        assertTrue(seafoodResult.isBlocked)
        assertTrue(seafoodResult.suggestedAlternatives.any { it.contains("Nấm") || it.contains("Đậu phụ") || it.contains("Thịt gà") })

        // Dairy allergy alternatives
        val dairyResult = AllergySafetyFilter.checkSafety("Bánh kem bơ sữa", "sữa")
        assertTrue(dairyResult.isBlocked)
        assertTrue(dairyResult.suggestedAlternatives.any { it.contains("yến mạch") || it.contains("hạnh nhân") || it.contains("đậu nành") })

        // Egg allergy alternatives
        val eggResult = AllergySafetyFilter.checkSafety("Món trứng chiên", "trứng")
        assertTrue(eggResult.isBlocked)
        assertTrue(eggResult.suggestedAlternatives.any { it.contains("Đậu phụ") || it.contains("chia") })

        // Peanut allergy alternatives
        val peanutResult = AllergySafetyFilter.checkSafety("Kẹo đậu phộng", "lạc")
        assertTrue(peanutResult.isBlocked)
        assertTrue(peanutResult.suggestedAlternatives.any { it.contains("hướng dương") || it.contains("vừng") })
    }

    // ========================================================================
    // Edge Cases: Synonym & Variation Matching
    // ========================================================================
    @Test
    fun testSynonymMatching_shrimpVariations() {
        val userAllergies = "tôm"
        val variations = listOf(
            "tôm hùm nướng",
            "tôm sú hấp bia",
            "tôm đồng rang muối",
            "tôm thẻ xiên nướng",
            "shrimp salad",
            "prawn curry",
            "grilled lobster"
        )

        for (dish in variations) {
            val result = AllergySafetyFilter.checkSafety(dish, userAllergies)
            assertTrue("Dish '$dish' should be blocked for allergy '$userAllergies'", result.isBlocked)
        }
    }

    @Test
    fun testSynonymMatching_seafoodVariations() {
        val userAllergies = "hải sản"
        val variations = listOf(
            "lẩu hải sản thập cẩm",
            "seafood pasta",
            "shellfish soup",
            "tôm nướng muối ớt",
            "cua hấp sả",
            "ốc luộc lá chanh",
            "mực xào cần tây",
            "ghẹ hấp beer",
            "hàu nướng mỡ hành",
            "ngao hấp thái"
        )

        for (dish in variations) {
            val result = AllergySafetyFilter.checkSafety(dish, userAllergies)
            assertTrue("Dish '$dish' should be blocked for allergy '$userAllergies'", result.isBlocked)
        }
    }

    @Test
    fun testSynonymMatching_peanutAndLacVariations() {
        // Allergy saved as "lạc"
        val result1 = AllergySafetyFilter.checkSafety("Nộm ngó sen đậu phộng", "lạc")
        assertTrue("Message with 'đậu phộng' should block when allergy is 'lạc'", result1.isBlocked)

        val result2 = AllergySafetyFilter.checkSafety("Peanut butter smoothie", "lạc")
        assertTrue("Message with 'peanut' should block when allergy is 'lạc'", result2.isBlocked)

        // Allergy saved as "đậu phộng"
        val result3 = AllergySafetyFilter.checkSafety("Lạc rang muối", "đậu phộng")
        assertTrue("Message with 'lạc' should block when allergy is 'đậu phộng'", result3.isBlocked)
    }

    @Test
    fun testSynonymMatching_milkAndDairyVariations() {
        val userAllergies = "sữa"
        val dishes = listOf("Sữa tươi", "Phô mai que", "Bơ Tường An", "Milkshake", "Cheese cake")
        for (dish in dishes) {
            val result = AllergySafetyFilter.checkSafety(dish, userAllergies)
            assertTrue("Dish '$dish' should be blocked for milk allergy", result.isBlocked)
        }
    }

    // ========================================================================
    // Edge Cases: Multiple Allergies
    // ========================================================================
    @Test
    fun testMultipleAllergies_commaSeparated() {
        val userAllergies = "tôm, đậu phụng, trứng"

        // Test shrimp
        val shrimpResult = AllergySafetyFilter.checkSafety("Tôm nướng sa tế", userAllergies)
        assertTrue(shrimpResult.isBlocked)

        // Test peanut variation
        val peanutResult = AllergySafetyFilter.checkSafety("Bánh kẹo lạc rang", userAllergies)
        assertTrue(peanutResult.isBlocked)

        // Test egg
        val eggResult = AllergySafetyFilter.checkSafety("Trứng ốp la", userAllergies)
        assertTrue(eggResult.isBlocked)

        // Completely safe dish
        val pureSafeResult = AllergySafetyFilter.checkSafety("Thịt bò xào cần tây", userAllergies)
        assertFalse(pureSafeResult.isBlocked)
    }

    @Test
    fun testMultipleAllergies_differentSeparators() {
        val semicolonAllergies = "tôm; cua; nấm"
        assertTrue(AllergySafetyFilter.checkSafety("Nấm xào tỏi", semicolonAllergies).isBlocked)
        assertTrue(AllergySafetyFilter.checkSafety("Cua rang me", semicolonAllergies).isBlocked)

        val newlineAllergies = "tôm\ncua\nsữa"
        assertTrue(AllergySafetyFilter.checkSafety("Sữa hạt óc chó", newlineAllergies).isBlocked)
    }

    // ========================================================================
    // Edge Cases: Empty or Null User Allergies / Messages
    // ========================================================================
    @Test
    fun testNullOrEmptyUserAllergies_allowsAllRequests() {
        val message = "Gợi ý cách làm tôm hùm nướng"

        assertFalse(AllergySafetyFilter.checkSafety(message, null).isBlocked)
        assertFalse(AllergySafetyFilter.checkSafety(message, "").isBlocked)
        assertFalse(AllergySafetyFilter.checkSafety(message, "   ").isBlocked)
    }

    @Test
    fun testNullOrEmptyUserMessage_returnsNotBlocked() {
        val allergies = "tôm, hải sản"

        assertFalse(AllergySafetyFilter.checkSafety("", allergies).isBlocked)
        assertFalse(AllergySafetyFilter.checkSafety("   ", allergies).isBlocked)
    }

    // ========================================================================
    // Edge Cases: Case Insensitivity & Diacritics in Vietnamese
    // ========================================================================
    @Test
    fun testCaseInsensitivityAndVietnameseDiacritics() {
        val uppercaseAllergies = "TÔM, HẢI SẢN"
        val lowercaseMessage = "gợi ý món tôm hùm nướng"

        val result1 = AllergySafetyFilter.checkSafety(lowercaseMessage, uppercaseAllergies)
        assertTrue(result1.isBlocked)

        val lowercaseAllergies = "dị ứng tôm"
        val uppercaseMessage = "TÔM HÙM NƯỚNG SỐT BƠ TỎI"

        val result2 = AllergySafetyFilter.checkSafety(uppercaseMessage, lowercaseAllergies)
        assertTrue(result2.isBlocked)
    }

    // ========================================================================
    // Edge Cases: Non-Allergenic Dish Requests (Allowed)
    // ========================================================================
    @Test
    fun testNonAllergenicDishRequest_allowed() {
        val userAllergies = "tôm, hải sản"

        val safeDishes = listOf(
            "Thịt kho tàu",
            "Rau muống xào tỏi",
            "Thịt gà luộc lá chanh",
            "Canh bí đao nấu thịt nạc",
            "Cơm trắng và giò lụa"
        )

        for (dish in safeDishes) {
            val result = AllergySafetyFilter.checkSafety(dish, userAllergies)
            assertFalse("Dish '$dish' should NOT be blocked when allergic to '$userAllergies'", result.isBlocked)
            assertNull(result.detectedAllergen)
            assertNull(result.rejectionReason)
            assertTrue(result.suggestedAlternatives.isEmpty())
        }
    }

    @Test
    fun testCheckSafety_shellfishAllergy_returnsCorrectAlternatives() {
        val result = AllergySafetyFilter.checkSafety("Món tôm luộc", "hải sản vỏ cứng")
        assertTrue(result.isBlocked)
        assertEquals(listOf("Nấm (nấm rơm, nấm đùi gà)", "Đậu phụ (đậu hũ)", "Thịt gà nạc"), result.suggestedAlternatives)
    }
}
