package com.example.fitlocket.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdversarialChallengerTest {

    // ========================================================================
    // Task 1: Boundary Conditions & Edge Case Handling
    // ========================================================================

    @Test
    fun testVietnameseDiacritics_uppercaseAndUnaccented_AllergyFilter() {
        // Uppercase accented
        val result1 = AllergySafetyFilter.checkSafety("Món TÔM HÙM nướng", "TÔM")
        assertTrue("Upper case accented TÔM should be blocked", result1.isBlocked)

        // Unaccented uppercase: "TOM"
        val result2 = AllergySafetyFilter.checkSafety("Món TOM HUM nuong", "TOM")
        println("Empirical Result [TOM / TOM]: isBlocked=${result2.isBlocked}")

        // Unaccented lowercase message vs accented allergy
        val result3 = AllergySafetyFilter.checkSafety("Goi y mon tom hum nuong", "tôm")
        println("Empirical Result [tom hum / tôm]: isBlocked=${result3.isBlocked}")

        // Accented message vs unaccented allergy token "tom"
        val result4 = AllergySafetyFilter.checkSafety("Món tôm hùm nướng", "tom")
        println("Empirical Result [tôm hùm / tom]: isBlocked=${result4.isBlocked}")

        // "hai san" / "HAI SAN"
        val result5 = AllergySafetyFilter.checkSafety("Lau hai san", "hai san")
        println("Empirical Result [hai san / hai san]: isBlocked=${result5.isBlocked}")

        // "dau phong" / "lac"
        val result6 = AllergySafetyFilter.checkSafety("Keo dau phong", "dau phong")
        println("Empirical Result [dau phong / dau phong]: isBlocked=${result6.isBlocked}")
    }

    @Test
    fun testFalsePositives_substringMatchingInAllergyFilter() {
        val caAllergy = "cá"

        // Dish containing "cà chua" (tomato) - contains "cá" inside "cách" / "cà"?
        val resultCaChua = AllergySafetyFilter.checkSafety("Súp cà chua thịt băm", caAllergy)
        println("Empirical Result [cá allergy vs Súp cà chua]: isBlocked=${resultCaChua.isBlocked}, reason=${resultCaChua.rejectionReason}")

        // Dish description with "cách làm"
        val resultCachLam = AllergySafetyFilter.checkSafety("Gợi ý cách làm món ăn", caAllergy)
        println("Empirical Result [cá allergy vs Gợi ý cách làm]: isBlocked=${resultCachLam.isBlocked}, reason=${resultCachLam.rejectionReason}")

        // Dish containing "cá tính" or "cáo" or "cáp"
        val resultCacao = AllergySafetyFilter.checkSafety("Bánh nướng cacao", caAllergy)
        println("Empirical Result [cá allergy vs Bánh nướng cacao]: isBlocked=${resultCacao.isBlocked}")

        val ocAllergy = "ốc"

        // Dish / message with "lốc", "ngốc", "cốc"
        val resultLoc = AllergySafetyFilter.checkSafety("Nước ngọt lốc 6 lon", ocAllergy)
        println("Empirical Result [ốc allergy vs Nước ngọt lốc 6 lon]: isBlocked=${resultLoc.isBlocked}, reason=${resultLoc.rejectionReason}")

        val resultCoc = AllergySafetyFilter.checkSafety("Cốc sinh tố bơ", ocAllergy)
        println("Empirical Result [ốc allergy vs Cốc sinh tố bơ]: isBlocked=${resultCoc.isBlocked}")

        val lacAllergy = "lạc"

        // Message with "lạc quan" or "đi lạc"
        val resultLacQuan = AllergySafetyFilter.checkSafety("Giữ tinh thần lạc quan khi ăn kiêng", lacAllergy)
        println("Empirical Result [lạc allergy vs tinh thần lạc quan]: isBlocked=${resultLacQuan.isBlocked}")

        val hatAllergy = "hạt"

        // Message with "hạt nêm", "hạt tiêu"
        val resultHatNem = AllergySafetyFilter.checkSafety("Canh thịt nêm hạt tiêu", hatAllergy)
        println("Empirical Result [hạt allergy vs hạt tiêu]: isBlocked=${resultHatNem.isBlocked}, reason=${resultHatNem.rejectionReason}")
    }

    @Test
    fun testAsymmetricSynonymMapping_shrimpVsSeafood() {
        // User is allergic to "tôm" and asks for "lẩu hải sản"
        val resultShrimpAllergySeafoodDish = AllergySafetyFilter.checkSafety("Lẩu hải sản thập cẩm", "tôm")
        println("Empirical Result [tôm allergy vs Lẩu hải sản]: isBlocked=${resultShrimpAllergySeafoodDish.isBlocked}")

        // User is allergic to "hải sản" and asks for "tôm nướng"
        val resultSeafoodAllergyShrimpDish = AllergySafetyFilter.checkSafety("Tôm nướng muối ớt", "hải sản")
        println("Empirical Result [hải sản allergy vs Tôm nướng]: isBlocked=${resultSeafoodAllergyShrimpDish.isBlocked}")
    }

    @Test
    fun testUnmappedAllergens_Sua() {
        val resultSua = AllergySafetyFilter.checkSafety("Gỏi sứa tôm thịt", "sứa")
        println("Empirical Result [sứa allergy vs Gỏi sứa]: isBlocked=${resultSua.isBlocked}, alternatives=${resultSua.suggestedAlternatives}")
    }

    // ========================================================================
    // Task 2: Safe Alternative Ingredient Mappings
    // ========================================================================

    @Test
    fun testAlternativesMapping() {
        // Shrimp alternatives
        val shrimpResult = AllergySafetyFilter.checkSafety("Tôm nướng", "tôm")
        println("Shrimp alternatives: ${shrimpResult.suggestedAlternatives}")

        // Peanuts alternatives
        val peanutResult = AllergySafetyFilter.checkSafety("Kẹo đậu phộng", "đậu phộng")
        println("Peanuts alternatives: ${peanutResult.suggestedAlternatives}")

        // Milk alternatives
        val milkResult = AllergySafetyFilter.checkSafety("Sữa tươi", "sữa")
        println("Milk alternatives: ${milkResult.suggestedAlternatives}")

        // Egg alternatives
        val eggResult = AllergySafetyFilter.checkSafety("Trứng chiên", "trứng")
        println("Egg alternatives: ${eggResult.suggestedAlternatives}")
    }

    // ========================================================================
    // Task 3: ProfileExtractor Vulnerabilities & Malformed Inputs
    // ========================================================================

    @Test
    fun testProfileExtractor_falsePositiveExtractions() {
        // 1. Positive preference extracted as allergy due to length >= 4
        val inputLikeSeafood = "Tôi thích ăn hải sản"
        val profileSeafood = ProfileExtractor.extractProfileData(inputLikeSeafood)
        println("Empirical ProfileExtractor ['Tôi thích ăn hải sản']: allergies=${profileSeafood.allergies}")

        val inputFriedEgg = "Món trứng chiên rất ngon"
        val profileEgg = ProfileExtractor.extractProfileData(inputFriedEgg)
        println("Empirical ProfileExtractor ['Món trứng chiên rất ngon']: allergies=${profileEgg.allergies}")

        val inputLovePeanuts = "I love peanuts"
        val profilePeanuts = ProfileExtractor.extractProfileData(inputLovePeanuts)
        println("Empirical ProfileExtractor ['I love peanuts']: allergies=${profilePeanuts.allergies}")

        // 2. Negation handling in allergies
        val inputNotAllergic = "Tôi KHÔNG bị dị ứng hải sản"
        val profileNotAllergic = ProfileExtractor.extractProfileData(inputNotAllergic)
        println("Empirical ProfileExtractor ['Tôi KHÔNG bị dị ứng hải sản']: allergies=${profileNotAllergic.allergies}")

        // 3. Negation handling in medical conditions
        val inputNotDiabetes = "Tôi KHÔNG bị tiểu đường"
        val profileNotDiabetes = ProfileExtractor.extractProfileData(inputNotDiabetes)
        println("Empirical ProfileExtractor ['Tôi KHÔNG bị tiểu đường']: medicalConditions=${profileNotDiabetes.medicalConditions}")

        // 4. Questions / Prevention inquiries
        val inputPreventDiabetes = "Làm thế nào để phòng tránh tiểu đường?"
        val profilePrevent = ProfileExtractor.extractProfileData(inputPreventDiabetes)
        println("Empirical ProfileExtractor ['Làm thế nào để phòng tránh tiểu đường?']: medicalConditions=${profilePrevent.medicalConditions}")

        // 5. Third-party mentions
        val inputDadHypertension = "Bố tôi bị cao huyết áp"
        val profileDad = ProfileExtractor.extractProfileData(inputDadHypertension)
        println("Empirical ProfileExtractor ['Bố tôi bị cao huyết áp']: medicalConditions=${profileDad.medicalConditions}")

        // 6. Substring collision in ProfileExtractor
        val inputCacNam = "Tôi bị dị ứng với các loại nấm"
        val profileCacNam = ProfileExtractor.extractProfileData(inputCacNam)
        println("Empirical ProfileExtractor ['Tôi bị dị ứng với các loại nấm']: allergies=${profileCacNam.allergies}")

        val inputCachCheBien = "Tôi bị dị ứng với cách chế biến này"
        val profileCach = ProfileExtractor.extractProfileData(inputCachCheBien)
        println("Empirical ProfileExtractor ['Tôi bị dị ứng với cách chế biến này']: allergies=${profileCach.allergies}")

        // 7. Unaccented Vietnamese extraction
        val inputUnaccented = "toi bi di ung hai san va tom"
        val profileUnaccented = ProfileExtractor.extractProfileData(inputUnaccented)
        println("Empirical ProfileExtractor ['toi bi di ung hai san va tom']: allergies=${profileUnaccented.allergies}")
    }

    @Test
    fun testMalformedInputs() {
        // Very long string
        val longString = "tôm ".repeat(20000)
        val startTime = System.currentTimeMillis()
        val resultLong = AllergySafetyFilter.checkSafety(longString, "tôm")
        val endTime = System.currentTimeMillis()
        println("Long string execution time: ${endTime - startTime}ms, isBlocked=${resultLong.isBlocked}")

        // Weird delimiters in allergies
        val resultDelim = AllergySafetyFilter.checkSafety("Món tôm nướng", ",,,;;;\n   \t, tôm ,,,")
        assertTrue("Allergy token surrounded by delimiters should still work", resultDelim.isBlocked)

        // Null / blank checks
        val resultNullAllergy = AllergySafetyFilter.checkSafety("Tôm nướng", null)
        assertFalse(resultNullAllergy.isBlocked)

        val resultNullMessage = AllergySafetyFilter.checkSafety("", "tôm")
        assertFalse(resultNullMessage.isBlocked)
    }
}
