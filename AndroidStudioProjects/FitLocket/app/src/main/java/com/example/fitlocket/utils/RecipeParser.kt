package com.example.fitlocket.utils

import com.example.fitlocket.data.model.CookingStep
import com.example.fitlocket.data.model.Ingredient
import com.example.fitlocket.data.model.Recipe
import org.json.JSONArray
import org.json.JSONObject

/**
 * Phân tích cú pháp văn bản phản hồi từ AI (JSON hoặc Markdown) thành danh sách Recipe có cấu trúc.
 */
object RecipeParser {

    /**
     * Phân tích phản hồi AI thành Pair(văn_bản_sạch, danh_sách_công_thức).
     */
    fun parseRecipesFromText(text: String): Pair<String, List<Recipe>> {
        if (text.isBlank()) return text to emptyList()

        // 1. Thử parse từ khối JSON "suggest_recipe"
        val jsonParseResult = parseJsonRecipe(text)
        if (jsonParseResult.second.isNotEmpty()) {
            return jsonParseResult
        }

        // Nếu text có chứa cấu trúc JSON (đặc biệt trong lúc streaming SSE dở dang),
        // KHÔNG chạy fallback Markdown để tránh sinh ra dữ liệu rác
        val isJsonOrStreamingJson = text.trimStart().startsWith("{") ||
                text.contains("\"action\"") ||
                text.contains("suggest_recipe") ||
                text.contains("\"recipes\"") ||
                text.contains("{\"")

        if (isJsonOrStreamingJson) {
            return jsonParseResult.first to emptyList()
        }

        // 2. Nếu không phải JSON, dùng bộ parse Markdown fallback
        val markdownRecipes = parseMarkdownRecipes(text)
        return text to markdownRecipes
    }

    /**
     * Tìm và parse khối JSON có chứa "suggest_recipe" hoặc mảng "recipes".
     */
    private fun parseJsonRecipe(text: String): Pair<String, List<Recipe>> {
        val regex = "\"action\"\\s*:\\s*\"suggest_recipe\"".toRegex()
        val matchResult = regex.find(text) ?: return text to emptyList()

        val jsonStart = matchResult.range.first
        val braceStart = text.lastIndexOf('{', jsonStart)
        if (braceStart < 0) return text to emptyList()

        var braceEnd = -1
        var openBracesCount = 0
        for (i in braceStart until text.length) {
            if (text[i] == '{') openBracesCount++
            else if (text[i] == '}') {
                openBracesCount--
                if (openBracesCount == 0) {
                    braceEnd = i
                    break
                }
            }
        }

        if (braceEnd < 0) {
            val cleanText = text.substring(0, braceStart).trim()
            return cleanText to emptyList()
        }

        val jsonStr = text.substring(braceStart, braceEnd + 1)
        val cleanText = (text.substring(0, braceStart).trim() + "\n" + text.substring(braceEnd + 1).trim()).trim()

        return try {
            val json = JSONObject(jsonStr)
            val recipesArr = json.optJSONArray("recipes") ?: JSONArray()
            val recipesList = mutableListOf<Recipe>()

            for (i in 0 until recipesArr.length()) {
                val rObj = recipesArr.getJSONObject(i)
                val recipe = parseSingleRecipeJsonObject(rObj, text, recipeIndex = i)
                recipesList.add(recipe)
            }
            cleanText to recipesList
        } catch (e: Exception) {
            android.util.Log.e("RecipeParser", "Lỗi parse JSON công thức: $jsonStr", e)
            cleanText to emptyList()
        }
    }

    private fun parseSingleRecipeJsonObject(obj: JSONObject, originalText: String, recipeIndex: Int = 0): Recipe {
        val title = obj.optString("title", "Món ăn dinh dưỡng")
        val recipeId = obj.optString("id").ifBlank { "recipe_${recipeIndex}_${title.hashCode()}" }
        val description = obj.optString("description", "")
        val totalCalories = obj.optDouble("totalCalories", 0.0)
        val prepTime = obj.optInt("prepTimeMinutes", 0)
        val cookTime = obj.optInt("cookTimeMinutes", 0)
        val servings = obj.optInt("servings", 1)

        val ingredientsList = mutableListOf<Ingredient>()
        val ingArr = obj.optJSONArray("ingredients")
        if (ingArr != null) {
            for (j in 0 until ingArr.length()) {
                val ingObj = ingArr.optJSONObject(j) ?: continue
                val ingName = ingObj.optString("name", "Nguyên liệu")
                val ingId = ingObj.optString("id").ifBlank { "ing_${recipeIndex}_${j}_${ingName.hashCode()}" }
                ingredientsList.add(
                    Ingredient(
                        id = ingId,
                        name = ingName,
                        baseQuantity = ingObj.optDouble("quantity", 1.0),
                        quantity = ingObj.optDouble("quantity", 1.0),
                        unit = ingObj.optString("unit", "g"),
                        calories = ingObj.optDouble("calories", 0.0)
                    )
                )
            }
        }

        val stepsList = mutableListOf<CookingStep>()
        val stepsArr = obj.optJSONArray("steps")
        if (stepsArr != null) {
            for (k in 0 until stepsArr.length()) {
                val stepObj = stepsArr.optJSONObject(k)
                if (stepObj != null) {
                    val timeMin = if (stepObj.isNull("timeMinutes")) null else stepObj.optInt("timeMinutes", -1).let { if (it <= 0) null else it }
                    stepsList.add(
                        CookingStep(
                            stepNumber = stepObj.optInt("stepNumber", k + 1),
                            instruction = stepObj.optString("description", stepObj.optString("title", "Bước ${k + 1}")),
                            durationMinutes = timeMin,
                            title = stepObj.optString("title", "Bước ${k + 1}"),
                            description = stepObj.optString("description", ""),
                            timeMinutes = timeMin
                        )
                    )
                } else {
                    val stepStr = stepsArr.optString(k, "")
                    if (stepStr.isNotBlank()) {
                        stepsList.add(
                            CookingStep(
                                stepNumber = k + 1,
                                instruction = stepStr,
                                title = "Bước ${k + 1}",
                                description = stepStr
                            )
                        )
                    }
                }
            }
        }

        return Recipe(
            id = recipeId,
            name = title,
            title = title,
            description = description,
            baseCalories = totalCalories,
            totalCalories = totalCalories,
            prepTimeMinutes = prepTime,
            cookTimeMinutes = cookTime,
            servings = servings,
            ingredients = ingredientsList,
            steps = stepsList,
            originalAiText = originalText
        )
    }

    /**
     * Fallback parse các đoạn Markdown nếu AI trả về định dạng chữ thông thường.
     */
    private fun parseMarkdownRecipes(text: String): List<Recipe> {
        val recipes = mutableListOf<Recipe>()
        val lines = text.lines()

        var currentTitle: String? = null
        var currentCalories = 0
        var currentPrepTime = 0
        var currentCookTime = 0
        val currentIngredients = mutableListOf<Ingredient>()
        val currentSteps = mutableListOf<CookingStep>()

        var isReadingIngredients = false
        var isReadingSteps = false
        var stepCounter = 1

        fun saveCurrentRecipe() {
            if (!currentTitle.isNullOrBlank() && (currentIngredients.isNotEmpty() || currentSteps.isNotEmpty())) {
                val parsedTitle = currentTitle!!.replace("*", "").replace("#", "").trim()
                val recipeIndex = recipes.size
                recipes.add(
                    Recipe(
                        id = "recipe_${recipeIndex}_${parsedTitle.hashCode()}",
                        name = parsedTitle,
                        title = parsedTitle,
                        baseCalories = currentCalories.toDouble(),
                        totalCalories = currentCalories.toDouble(),
                        prepTimeMinutes = currentPrepTime,
                        cookTimeMinutes = currentCookTime,
                        ingredients = currentIngredients.toList(),
                        steps = currentSteps.toList(),
                        originalAiText = text
                    )
                )
            }
            currentTitle = null
            currentCalories = 0
            currentPrepTime = 0
            currentCookTime = 0
            currentIngredients.clear()
            currentSteps.clear()
            isReadingIngredients = false
            isReadingSteps = false
            stepCounter = 1
        }

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isBlank()) continue

            // Phát hiện tiêu đề công thức (ví dụ: ### 1. Cơm chiên trứng, **Công thức 1: Phở bò**)
            val isRecipeHeader = line.startsWith("###") || 
                    line.contains("Công thức", ignoreCase = true) ||
                    (line.startsWith("**") && line.endsWith("**") && (line.contains("Món") || line.contains("1.") || line.contains("2.") || line.contains("3.")))

            if (isRecipeHeader && !line.contains("Nguyên liệu", ignoreCase = true) && !line.contains("Các bước", ignoreCase = true)) {
                saveCurrentRecipe()
                currentTitle = line.replace("#", "").replace("**", "").replace("###", "").trim()
                continue
            }

            // Phát hiện calo
            if (line.contains("calo", ignoreCase = true) || line.contains("kcal", ignoreCase = true)) {
                val calMatch = "(\\d+)\\s*(kcal|calo)".toRegex(RegexOption.IGNORE_CASE).find(line)
                if (calMatch != null) {
                    currentCalories = calMatch.groupValues[1].toIntOrNull() ?: currentCalories
                }
            }

            // Phát hiện thời gian
            if (line.contains("Chuẩn bị", ignoreCase = true) || line.contains("Thời gian", ignoreCase = true)) {
                val timeMatch = "(\\d+)\\s*(phút|min)".toRegex(RegexOption.IGNORE_CASE).find(line)
                if (timeMatch != null) {
                    currentPrepTime = timeMatch.groupValues[1].toIntOrNull() ?: currentPrepTime
                }
            }

            // Chuyển chế độ đọc nguyên liệu
            if (line.contains("Nguyên liệu", ignoreCase = true)) {
                isReadingIngredients = true
                isReadingSteps = false
                continue
            }

            // Chuyển chế độ đọc các bước
            if (line.contains("Các bước", ignoreCase = true) || line.contains("Cách làm", ignoreCase = true) || line.contains("Hướng dẫn", ignoreCase = true)) {
                isReadingIngredients = false
                isReadingSteps = true
                continue
            }

            // Đọc dòng nguyên liệu (- 200g Thịt lợn hoặc * 2 quả trứng)
            if (isReadingIngredients && (line.startsWith("-") || line.startsWith("*") || line.startsWith("•"))) {
                val cleanLine = line.substring(1).trim()
                val ing = parseIngredientLine(cleanLine, currentIngredients.size)
                if (ing != null) {
                    currentIngredients.add(ing)
                }
            }

            // Đọc dòng bước nấu (1. Sơ chế... hoặc Step 1:)
            if (isReadingSteps) {
                val stepMatch = "^(\\d+)[\\.\\)]\\s*(.*)".toRegex().find(line)
                if (stepMatch != null) {
                    val num = stepMatch.groupValues[1].toIntOrNull() ?: stepCounter
                    val desc = stepMatch.groupValues[2].trim()
                    
                    // Tìm thời gian trong bước (ví dụ: (10 phút))
                    val timeInStepMatch = "(\\d+)\\s*(phút|min)".toRegex(RegexOption.IGNORE_CASE).find(desc)
                    val timeMin = timeInStepMatch?.groupValues?.get(1)?.toIntOrNull()

                    currentSteps.add(
                        CookingStep(
                            stepNumber = num,
                            title = "Bước $num",
                            description = desc,
                            timeMinutes = timeMin
                        )
                    )
                    stepCounter = num + 1
                }
            }
        }

        saveCurrentRecipe()
        return recipes
    }

    /**
     * Tách dòng chữ thành tên, số lượng, đơn vị.
     * Ví dụ: "200g Thịt lợn ba chỉ" -> 200.0, "g", "Thịt lợn ba chỉ"
     * "2 quả Trứng gà" -> 2.0, "quả", "Trứng gà"
     */
    private fun parseIngredientLine(line: String, ingIndex: Int = 0): Ingredient? {
        if (line.isBlank()) return null
        
        // Regex bắt: (số lượng) (đơn vị) (tên nguyên liệu)
        val pattern = "^([0-9]+(?:[\\.,][0-9]+)?)\\s*([a-zA-LàáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđĐ]+)?\\s+(.*)".toRegex()
        val match = pattern.find(line)

        return if (match != null) {
            val qtyStr = match.groupValues[1].replace(",", ".")
            val qty = qtyStr.toDoubleOrNull() ?: 1.0
            val unit = match.groupValues[2].ifBlank { "phần" }
            val name = match.groupValues[3].ifBlank { line }
            Ingredient(
                id = "ing_${ingIndex}_${name.hashCode()}",
                name = name,
                baseQuantity = qty,
                quantity = qty,
                unit = unit
            )
        } else {
            // Trường hợp không tách được số lượng cụ thể
            Ingredient(
                id = "ing_${ingIndex}_${line.hashCode()}",
                name = line,
                baseQuantity = 1.0,
                quantity = 1.0,
                unit = "phần"
            )
        }
    }
}
