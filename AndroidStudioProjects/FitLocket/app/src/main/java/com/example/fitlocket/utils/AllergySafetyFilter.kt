package com.example.fitlocket.utils

import java.text.Normalizer
import java.util.Locale

/**
 * Result structure returned by AllergySafetyFilter.
 */
data class AllergySafetyResult(
    val isBlocked: Boolean,
    val detectedAllergen: String? = null,
    val rejectionReason: String? = null,
    val suggestedAlternatives: List<String> = emptyList()
)

/**
 * Utility filter to check user messages/ingredients for allergen conflicts against their saved profile.
 */
object AllergySafetyFilter {

    // Mapping of allergen keywords to recommended safe ingredient alternatives
    private val allergenAlternativesMap = mapOf(
        "tôm" to listOf("Nấm (nấm rơm, nấm đùi gà)", "Đậu phụ (đậu hũ)", "Thịt gà nạc"),
        "shrimp" to listOf("Nấm", "Đậu phụ", "Thịt gà nạc"),
        "prawn" to listOf("Nấm", "Đậu phụ", "Thịt gà nạc"),
        "lobster" to listOf("Nấm", "Đậu phụ", "Thịt gà nạc"),
        "hải sản" to listOf("Nấm tươi (nấm đùi gà, nấm rơm)", "Đậu phụ (đậu hũ)", "Thịt gà nạc", "Thịt lợn nạc"),
        "hải sản vỏ cứng" to listOf("Nấm (nấm rơm, nấm đùi gà)", "Đậu phụ (đậu hũ)", "Thịt gà nạc"),
        "seafood" to listOf("Nấm tươi", "Đậu phụ", "Thịt gà nạc"),
        "shellfish" to listOf("Nấm tươi", "Đậu phụ", "Thịt gà nạc"),
        "cua" to listOf("Nấm rơm", "Đậu phụ (đậu hũ)", "Thịt nạc lợn"),
        "crab" to listOf("Nấm rơm", "Đậu phụ", "Thịt nạc lợn"),
        "ốc" to listOf("Nấm đùi gà", "Đậu phụ"),
        "sò" to listOf("Nấm đùi gà", "Đậu phụ"),
        "cá" to listOf("Đậu phụ (đậu hũ)", "Thịt gà nạc", "Nấm kim châm / Nấm hương"),
        "fish" to listOf("Đậu phụ", "Thịt gà nạc", "Nấm"),
        "sữa" to listOf("Sữa yến mạch", "Sữa hạnh nhân", "Sữa đậu nành"),
        "dairy" to listOf("Oat milk", "Almond milk", "Soy milk"),
        "milk" to listOf("Sữa yến mạch", "Sữa hạnh nhân", "Sữa đậu nành"),
        "trứng" to listOf("Đậu phụ xào", "Hạt chia", "Bột năng"),
        "egg" to listOf("Đậu phụ", "Hạt chia"),
        "lạc" to listOf("Hạt hướng dương", "Hạt vừng (mè)", "Hạt bí"),
        "đậu phộng" to listOf("Hạt hướng dương", "Hạt vừng (mè)", "Hạt bí"),
        "peanut" to listOf("Sunflower seeds", "Sesame seeds", "Pumpkin seeds"),
        "đậu nành" to listOf("Đậu xanh", "Đậu đen", "Nấm"),
        "soy" to listOf("Chickpeas", "Lentils", "Mushrooms"),
        "hạt" to listOf("Hạt vừng (mè)", "Đậu nành", "Yến mạch"),
        "nuts" to listOf("Sesame seeds", "Sunflower seeds"),
        "nấm" to listOf("Bí ngòi", "Cà tím", "Súp lơ"),
        "mushroom" to listOf("Zucchini", "Eggplant", "Cauliflower"),
        "gluten" to listOf("Bột gạo", "Bột ngô", "Bột năng"),
        "bột mì" to listOf("Bột gạo", "Bột ngô", "Bột sắn")
    )

    // Synonym map to support substring matching across languages and related items
    private val synonymMap = mapOf(
        "tôm" to listOf("tôm", "tôm hùm", "tôm sú", "tôm đồng", "tôm thẻ", "tôm nướng", "shrimp", "prawn", "lobster"),
        "hải sản" to listOf("hải sản", "seafood", "shellfish", "tôm", "cua", "ốc", "mực", "ghẹ", "hàu", "ngao", "nghêu", "sò"),
        "cua" to listOf("cua", "cua đồng", "cua biển", "ghẹ", "crab"),
        "ốc" to listOf("ốc", "sò", "ốc luộc", "shellfish"),
        "cá" to listOf("cá", "cá lóc", "cá hố", "cá thu", "cá hồi", "cá diêu hồng", "cá rô", "fish", "salmon"),
        "sữa" to listOf("sữa", "bơ", "phô mai", "cheese", "butter", "milk", "lactose", "dairy"),
        "trứng" to listOf("trứng", "egg", "eggs", "lòng đỏ", "lòng trắng"),
        "lạc" to listOf("lạc", "đậu phộng", "peanut", "peanuts"),
        "đậu phộng" to listOf("đậu phộng", "lạc", "peanut", "peanuts"),
        "đậu nành" to listOf("đậu nành", "soy", "soya", "tofu", "đậu phụ", "đậu hũ"),
        "hạt" to listOf("hạt", "nuts", "tree nuts", "óc chó", "hạnh nhân", "hạt điều"),
        "nấm" to listOf("nấm", "mushroom", "mushrooms", "nấm rơm", "nấm đùi gà", "nấm kim châm", "nấm hương"),
        "gluten" to listOf("gluten", "bột mì", "wheat")
    )

    private fun stripDiacritics(input: String): String {
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
        val regex = Regex("\\p{InCombiningDiacriticalMarks}+")
        return regex.replace(normalized, "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
    }

    private fun tokenizeAllergies(userAllergies: String): List<Pair<String, String>> {
        val rawTokens = userAllergies.split(",", ";", "\n", "/", "(", ")")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val list = mutableListOf<Pair<String, String>>()
        for (raw in rawTokens) {
            val clean = raw.lowercase(Locale.getDefault())
            if (clean.isNotEmpty()) {
                list.add(Pair(raw, clean))
            }
        }
        return list
    }

    private fun getSynonymsForToken(token: String): List<String> {
        val cleanToken = token.lowercase(Locale.getDefault()).trim()
        val unaccentedToken = stripDiacritics(cleanToken)
        val synonymSet = mutableSetOf(cleanToken, unaccentedToken)

        synonymMap.forEach { (key, synonyms) ->
            val cleanKey = key.lowercase(Locale.getDefault()).trim()
            val unaccentedKey = stripDiacritics(cleanKey)
            val cleanSynonyms = synonyms.map { it.lowercase(Locale.getDefault()).trim() }
            val unaccentedSynonyms = cleanSynonyms.map { stripDiacritics(it) }

            val matchesKey = cleanToken == cleanKey || unaccentedToken == unaccentedKey ||
                    cleanToken.contains(cleanKey) || cleanKey.contains(cleanToken) ||
                    unaccentedToken.contains(unaccentedKey) || unaccentedKey.contains(unaccentedToken)

            val matchesValue = cleanSynonyms.any { cleanToken == it || unaccentedToken == stripDiacritics(it) } ||
                    unaccentedSynonyms.any { unaccentedToken == it || it.contains(unaccentedToken) }

            if (matchesKey || matchesValue) {
                synonymSet.add(cleanKey)
                synonymSet.add(unaccentedKey)
                synonymSet.addAll(cleanSynonyms)
                synonymSet.addAll(unaccentedSynonyms)
            }
        }

        return synonymSet.filter { it.isNotBlank() }.distinct()
    }

    private fun isAccentConflict(wordInMessage: String, targetSynonym: String): Boolean {
        val normWord = Normalizer.normalize(wordInMessage, Normalizer.Form.NFD)
        val normSyn = Normalizer.normalize(targetSynonym, Normalizer.Form.NFD)

        val wordDiacritics = normWord.filter { Character.getType(it) == Character.NON_SPACING_MARK.toInt() }
        val synDiacritics = normSyn.filter { Character.getType(it) == Character.NON_SPACING_MARK.toInt() }

        if (wordDiacritics.isNotEmpty() && synDiacritics.isNotEmpty() && wordDiacritics != synDiacritics) {
            return true
        }
        return false
    }

    private fun matchesSynonym(userMessage: String, synonym: String): Boolean {
        var processedMessage = userMessage.lowercase(Locale.getDefault())

        val cleanSyn = synonym.lowercase(Locale.getDefault()).trim()
        val unaccentedSyn = stripDiacritics(cleanSyn)

        if (cleanSyn == "hạt" || unaccentedSyn == "hat") {
            processedMessage = processedMessage
                .replace("hạt tiêu", "hat_tieu_placeholder")
                .replace("hạt nêm", "hat_nem_placeholder")
                .replace("hat tieu", "hat_tieu_placeholder")
                .replace("hat nem", "hat_nem_placeholder")
        }

        // (?U) flag không hỗ trợ trên Android — dùng contains() thay thế
        if (processedMessage.contains(cleanSyn, ignoreCase = true)) {
            return true
        }

        val synWords = unaccentedSyn.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (synWords.isEmpty()) return false
        val k = synWords.size

        val messageWords = Regex("""[\p{L}\p{N}_]+""").findAll(processedMessage).map { it.value }.toList()
        if (messageWords.size < k) return false

        for (i in 0..(messageWords.size - k)) {
            val candidateWindow = messageWords.subList(i, i + k).joinToString(" ")
            val unaccentedCandidate = stripDiacritics(candidateWindow)
            if (unaccentedCandidate == unaccentedSyn) {
                if (!isAccentConflict(candidateWindow, cleanSyn)) {
                    return true
                }
            }
        }

        return false
    }

    /**
     * Checks if userMessage contains any ingredient or dish matching userAllergies.
     *
     * @param userMessage Input text or ingredients specified by the user.
     * @param userAllergies Saved user allergies string (e.g. "Tôm, Hải sản").
     * @return AllergySafetyResult indicating if blocked, detected allergen, reason, and suggested alternatives.
     */
    fun checkSafety(userMessage: String, userAllergies: String?): AllergySafetyResult {
        if (userAllergies.isNullOrBlank() || userMessage.isBlank()) {
            return AllergySafetyResult(isBlocked = false)
        }

        val allergyTokens = tokenizeAllergies(userAllergies)
        if (allergyTokens.isEmpty()) {
            return AllergySafetyResult(isBlocked = false)
        }

        for ((rawToken, cleanToken) in allergyTokens) {
            val matchedSynonyms = getSynonymsForToken(cleanToken)

            for (synonym in matchedSynonyms) {
                if (matchesSynonym(userMessage, synonym)) {
                    val alternatives = getAlternativesForToken(cleanToken)
                    val rejectionReason = "Yêu cầu món ăn/nguyên liệu chứa '$synonym' vi phạm hồ sơ dị ứng '$rawToken' của bạn."
                    return AllergySafetyResult(
                        isBlocked = true,
                        detectedAllergen = rawToken.capitalizeWords(),
                        rejectionReason = rejectionReason,
                        suggestedAlternatives = alternatives
                    )
                }
            }
        }

        return AllergySafetyResult(isBlocked = false)
    }

    private fun getAlternativesForToken(token: String): List<String> {
        val cleanToken = token.lowercase(Locale.getDefault()).trim()
        val unaccentedToken = stripDiacritics(cleanToken)
        for ((key, alternatives) in allergenAlternativesMap) {
            val cleanKey = key.lowercase(Locale.getDefault()).trim()
            val unaccentedKey = stripDiacritics(cleanKey)
            if (cleanToken.contains(cleanKey) || cleanKey.contains(cleanToken) ||
                unaccentedToken.contains(unaccentedKey) || unaccentedKey.contains(unaccentedToken)) {
                return alternatives
            }
        }
        return listOf("Nấm (nấm rơm, nấm đùi gà)", "Đậu phụ (đậu hũ)", "Thịt gà nạc")
    }

    private fun String.capitalizeWords(): String {
        return this.split(" ").joinToString(" ") { word ->
            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        }
    }
}
