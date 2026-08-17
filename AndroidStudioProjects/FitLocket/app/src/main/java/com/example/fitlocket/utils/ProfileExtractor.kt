package com.example.fitlocket.utils

import java.util.Locale

/**
 * Data structure representing extracted profile elements from chat messages.
 */
data class ExtractedProfileData(
    val allergies: List<String> = emptyList(),
    val medicalConditions: List<String> = emptyList(),
    val dietaryPreferences: List<String> = emptyList()
) {
    fun hasData(): Boolean = allergies.isNotEmpty() || medicalConditions.isNotEmpty() || dietaryPreferences.isNotEmpty()

    fun getAllergiesString(): String? = if (allergies.isNotEmpty()) allergies.distinct().joinToString(", ") else null
    fun getMedicalConditionsString(): String? = if (medicalConditions.isNotEmpty()) medicalConditions.distinct().joinToString(", ") else null
    fun getDietaryPreferencesString(): String? = if (dietaryPreferences.isNotEmpty()) dietaryPreferences.distinct().joinToString(", ") else null
}

/**
 * Utility class to analyze user chat inputs (Vietnamese & English) and extract structured
 * information regarding allergies, medical conditions, and dietary preferences.
 */
object ProfileExtractor {

    private val allergyKeywordsMap = mapOf(
        "hải sản" to "Hải sản",
        "seafood" to "Hải sản",
        "tôm" to "Tôm",
        "shrimp" to "Tôm",
        "prawn" to "Tôm",
        "cua" to "Cua",
        "crab" to "Cua",
        "ốc" to "Ốc / Sò",
        "shellfish" to "Hải sản vỏ cứng",
        "cá" to "Cá",
        "fish" to "Cá",
        "sữa" to "Sữa / Sản phẩm từ sữa",
        "dairy" to "Sữa / Sản phẩm từ sữa",
        "milk" to "Sữa",
        "lactose" to "Lactose",
        "trứng" to "Trứng",
        "egg" to "Trứng",
        "eggs" to "Trứng",
        "lạc" to "Đậu phộng (Lạc)",
        "đậu phộng" to "Đậu phộng (Lạc)",
        "peanut" to "Đậu phộng (Lạc)",
        "peanuts" to "Đậu phộng (Lạc)",
        "đậu nành" to "Đậu nành",
        "soy" to "Đậu nành",
        "soya" to "Đậu nành",
        "tofu" to "Đậu phụ",
        "hạt" to "Các loại hạt",
        "nuts" to "Các loại hạt",
        "tree nuts" to "Các loại hạt",
        "nấm" to "Nấm",
        "mushroom" to "Nấm",
        "mushrooms" to "Nấm",
        "gluten" to "Gluten",
        "bột mì" to "Bột mì / Gluten",
        "wheat" to "Bột mì"
    )

    private val medicalConditionKeywordsMap = mapOf(
        "tiểu đường" to "Tiểu đường",
        "đường huyết cao" to "Tiểu đường",
        "diabetes" to "Tiểu đường",
        "diabetic" to "Tiểu đường",
        "cao huyết áp" to "Cao huyết áp",
        "huyết áp cao" to "Cao huyết áp",
        "tăng huyết áp" to "Cao huyết áp",
        "hypertension" to "Cao huyết áp",
        "high blood pressure" to "Cao huyết áp",
        "huyết áp thấp" to "Huyết áp thấp",
        "low blood pressure" to "Huyết áp thấp",
        "dạ dày" to "Đau / Trào ngược dạ dày",
        "đau dạ dày" to "Đau dạ dày",
        "trào ngược dạ dày" to "Trào ngược dạ dày",
        "viêm dạ dày" to "Viêm dạ dày",
        "gerd" to "Trào ngược dạ dày (GERD)",
        "stomach ulcer" to "Đau dạ dày",
        "tim mạch" to "Bệnh tim mạch",
        "bệnh tim" to "Bệnh tim mạch",
        "heart disease" to "Bệnh tim mạch",
        "gút" to "Gút (Gout)",
        "gout" to "Gút (Gout)",
        "béo phì" to "Béo phì",
        "thừa cân" to "Béo phì / Thừa cân",
        "obesity" to "Béo phì",
        "mỡ máu" to "Mỡ máu cao",
        "mỡ máu cao" to "Mỡ máu cao",
        "cholesterol cao" to "Mỡ máu cao",
        "high cholesterol" to "Mỡ máu cao",
        "gan nhiễm mỡ" to "Gan nhiễm mỡ",
        "fatty liver" to "Gan nhiễm mỡ",
        "thận" to "Bệnh thận",
        "suy thận" to "Suy thận",
        "kidney disease" to "Bệnh thận",
        "xương khớp" to "Viêm / Đau xương khớp",
        "viêm khớp" to "Viêm khớp",
        "arthritis" to "Viêm khớp"
    )

    private val dietaryPreferenceKeywordsMap = mapOf(
        "ăn chay trường" to "Ăn chay trường",
        "thuần chay" to "Thuần chay (Vegan)",
        "ăn chay thuần" to "Thuần chay (Vegan)",
        "ăn chay" to "Ăn chay (Vegetarian)",
        "vegetarian" to "Ăn chay (Vegetarian)",
        "vegan" to "Thuần chay (Vegan)",
        "ăn kiêng" to "Ăn kiêng",
        "dieting" to "Ăn kiêng",
        "keto" to "Keto",
        "low carb" to "Low-carb",
        "low-carb" to "Low-carb",
        "ít carb" to "Low-carb",
        "giảm carb" to "Low-carb",
        "eat clean" to "Eat clean",
        "ăn sạch" to "Eat clean",
        "ít muối" to "Ít muối (Ăn nhạt)",
        "ăn nhạt" to "Ít muối (Ăn nhạt)",
        "low sodium" to "Ít muối",
        "ít đường" to "Ít đường",
        "kiêng đường" to "Ít đường",
        "low sugar" to "Ít đường",
        "sugar free" to "Không đường",
        "ít dầu mỡ" to "Ít dầu mỡ",
        "kiêng mỡ" to "Ít dầu mỡ",
        "low fat" to "Ít dầu mỡ",
        "không ăn cay" to "Không ăn cay",
        "ít cay" to "Ít cay",
        "kiêng cay" to "Không ăn cay",
        "nhịn ăn gián đoạn" to "Nhịn ăn gián đoạn (IF)",
        "intermittent fasting" to "Nhịn ăn gián đoạn (IF)",
        "halal" to "Halal",
        "kosher" to "Kosher",
        "gluten free" to "Gluten-free",
        "dairy free" to "Dairy-free"
    )

    private fun containsWord(text: String, word: String): Boolean {
        // (?U) flag không được hỗ trợ trên Android — gây PatternSyntaxException với tiếng Việt.
        // Dùng cách kiểm tra đơn giản: word xuất hiện trong text, có hoặc không có ranh giới.
        val lowerText = text.lowercase()
        val lowerWord = word.lowercase()
        if (!lowerText.contains(lowerWord)) return false
        // Kiểm tra ranh giới từ: ký tự trước và sau phải là khoảng trắng/đầu/cuối chuỗi hoặc dấu câu
        val idx = lowerText.indexOf(lowerWord)
        val before = if (idx == 0) true else lowerText[idx - 1].let { it.isWhitespace() || it in ",.!?;:()" }
        val after = if (idx + lowerWord.length >= lowerText.length) true
                    else lowerText[idx + lowerWord.length].let { it.isWhitespace() || it in ",.!?;:()" }
        return before && after
    }

    private fun isNegated(clause: String, key: String): Boolean {
        val lowerClause = clause.lowercase(Locale.getDefault())
        val lowerKey = key.lowercase(Locale.getDefault())
        val keyIndex = lowerClause.indexOf(lowerKey)
        if (keyIndex < 0) return false

        val precedingText = lowerClause.substring(0, keyIndex)
        val negationMarkers = listOf(
            "không bị", "chưa từng", "không kiêng", "không hề", "chưa bao giờ",
            "không có", "không", "chưa", "don't", "not", "no", "never"
        )
        return negationMarkers.any { marker ->
            containsWord(precedingText, marker) || precedingText.contains(marker)
        }
    }

    /**
     * Extracts profile data (allergies, medical conditions, dietary preferences) from text input.
     */
    fun extractProfileData(input: String?): ExtractedProfileData {
        if (input.isNullOrBlank()) return ExtractedProfileData()

        val lowerInput = input.lowercase(Locale.getDefault())
        val extractedAllergies = mutableListOf<String>()
        val extractedConditions = mutableListOf<String>()
        val extractedPreferences = mutableListOf<String>()

        val allergyIndicators = listOf("dị ứng", "mẫn cảm", "không ăn được", "allergic", "allergy", "cannot eat", "can't eat")
        val medicalIndicators = listOf("bị", "mắc", "bệnh", "đang trị", "tiền sử", "have", "suffering", "diagnosed")

        val clauses = lowerInput.split(Regex("""[.!?;\n]|(?<=\s)nhưng(?=\s)"""))

        for (clause in clauses) {
            val hasAllergyContext = allergyIndicators.any { containsWord(clause, it) || clause.contains(it) }

            if (hasAllergyContext) {
                for ((key, value) in allergyKeywordsMap) {
                    if (containsWord(clause, key)) {
                        if (!isNegated(clause, key)) {
                            if (!extractedAllergies.contains(value)) {
                                extractedAllergies.add(value)
                            }
                        }
                    }
                }
            }

            val hasMedicalContext = medicalIndicators.any { containsWord(clause, it) || clause.contains(it) }
            for ((key, value) in medicalConditionKeywordsMap) {
                if (containsWord(clause, key)) {
                    if (hasMedicalContext || key.length >= 5) {
                        if (!isNegated(clause, key)) {
                            if (!extractedConditions.contains(value)) {
                                extractedConditions.add(value)
                            }
                        }
                    }
                }
            }

            for ((key, value) in dietaryPreferenceKeywordsMap) {
                if (containsWord(clause, key)) {
                    if (!extractedPreferences.contains(value)) {
                        extractedPreferences.add(value)
                    }
                }
            }
        }

        return ExtractedProfileData(
            allergies = extractedAllergies.distinct(),
            medicalConditions = extractedConditions.distinct(),
            dietaryPreferences = extractedPreferences.distinct()
        )
    }

    /**
     * Helper to merge existing profile comma-separated string with newly extracted values.
     * Prevents duplicate entries.
     */
    fun mergeField(existingField: String?, newValues: List<String>): String? {
        if (newValues.isEmpty()) return existingField
        if (existingField.isNullOrBlank()) {
            return newValues.distinct().joinToString(", ")
        }
        val existingItems = existingField.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val mergedList = existingItems.toMutableList()
        for (item in newValues) {
            if (mergedList.none { it.equals(item, ignoreCase = true) || existingField.contains(item, ignoreCase = true) }) {
                mergedList.add(item)
            }
        }
        return mergedList.distinct().joinToString(", ")
    }
}
