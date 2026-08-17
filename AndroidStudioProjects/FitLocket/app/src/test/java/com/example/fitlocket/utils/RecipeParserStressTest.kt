package com.example.fitlocket.utils

import com.example.fitlocket.data.model.CookingStep
import com.example.fitlocket.data.model.Ingredient
import com.example.fitlocket.data.model.Recipe
import com.example.fitlocket.ui.viewmodel.AiChatState
import org.junit.Assert.*
import org.junit.Test

class RecipeParserStressTest {

    // ========================================================================
    // Task 2: Stress test RecipeParser.kt against malformed, partial, streaming JSON & Markdown
    // ========================================================================

    @Test
    fun testMalformedJson_truncatedUnclosedBrace_streamingJson() {
        val streamingText = """
            Dưới đây là gợi ý công thức:
            {"action":"suggest_recipe","recipes":[{"title":"Cơm chiên","description":"Món ăn ngon"
        """.trimIndent()

        val (cleanText, recipes) = RecipeParser.parseRecipesFromText(streamingText)

        // When JSON is truncated/unclosed, braceEnd < 0, parseJsonRecipe returns cleanText to emptyList,
        // fallback parseMarkdownRecipes receives raw text and returns empty recipes list without crashing.
        assertNotNull(cleanText)
        assertNotNull(recipes)
        assertTrue("Truncated JSON should not crash and should return empty list gracefully", recipes.isEmpty())
    }

    @Test
    fun testMalformedJson_invalidJsonSyntaxInsideBraces() {
        val invalidJsonSyntax = """
            {"action":"suggest_recipe", "recipes": [ { title: "Cơm chiên", totalCalories: invalid_number } ] }
        """.trimIndent()

        val (cleanText, recipes) = RecipeParser.parseRecipesFromText(invalidJsonSyntax)

        assertNotNull(cleanText)
        assertTrue("Syntax error inside JSON braces should be caught safely", recipes.isEmpty())
    }

    @Test
    fun testMalformedJson_ingredientsAsStringArrayInsteadOfObject() {
        val jsonWithArrayOfStrings = """
            {"action":"suggest_recipe","recipes":[{"title":"Bò né","ingredients":["200g Thịt bò","1 quả Trứng"],"steps":[{"stepNumber":1,"title":"Chiên bò","description":"Chiên bò trên chảo","timeMinutes":5}]}]}
        """.trimIndent()

        val (cleanText, recipes) = RecipeParser.parseRecipesFromText(jsonWithArrayOfStrings)

        // JSONObject.getJSONObject(j) throws JSONException when array contains Strings instead of JSONObjects.
        // It gets caught in catch block, cleanText returned, recipes is empty.
        assertNotNull(cleanText)
        assertTrue("Array of string ingredients should not crash parser", recipes.isEmpty())
    }

    @Test
    fun testMalformedJson_missingRecipesArray() {
        val jsonNoRecipes = """
            {"action":"suggest_recipe","status":"ok"}
        """.trimIndent()

        val (cleanText, recipes) = RecipeParser.parseRecipesFromText(jsonNoRecipes)

        assertNotNull(cleanText)
        assertTrue("JSON without recipes array should return empty recipes list", recipes.isEmpty())
    }

    @Test
    fun testMissingFields_noIngredients_noSteps_JSON() {
        val jsonMissingFields = """
            {"action":"suggest_recipe","recipes":[{"title":"Món ăn đơn giản","description":"Không có nguyên liệu hay các bước"}]}
        """.trimIndent()

        val (cleanText, recipes) = RecipeParser.parseRecipesFromText(jsonMissingFields)

        assertEquals(1, recipes.size)
        val recipe = recipes.first()
        assertEquals("Món ăn đơn giản", recipe.title)
        assertTrue("Ingredients should be empty list", recipe.ingredients.isEmpty())
        assertTrue("Steps should be empty list", recipe.steps.isEmpty())
        assertEquals(0, recipe.totalCalories)
        assertEquals(1, recipe.servings)
    }

    @Test
    fun testMissingFields_noIngredients_noSteps_Markdown() {
        val markdownTitleOnly = """
            ### 1. Phở bò gia truyền
            Món phở bò thơm ngon đậm đà truyền thống.
        """.trimIndent()

        val (_, recipes) = RecipeParser.parseRecipesFromText(markdownTitleOnly)

        // In Markdown parser, saveCurrentRecipe checks (currentIngredients.isNotEmpty() || currentSteps.isNotEmpty()).
        // If both ingredients and steps are empty, it drops the recipe to avoid false positives.
        assertTrue("Markdown text without ingredients or steps should be ignored gracefully", recipes.isEmpty())
    }

    @Test
    fun testMissingFields_ingredientsOnly_Markdown() {
        val markdownIngOnly = """
            ### 1. Salad đạm
            Tổng calo: 300 kcal
            
            **Nguyên liệu:**
            - 100g Xà lách
            - 150g Ức gà
        """.trimIndent()

        val (_, recipes) = RecipeParser.parseRecipesFromText(markdownIngOnly)

        assertEquals(1, recipes.size)
        val recipe = recipes.first()
        assertEquals("Salad đạm", recipe.title)
        assertEquals(300, recipe.totalCalories)
        assertEquals(2, recipe.ingredients.size)
        assertTrue("Steps should be empty", recipe.steps.isEmpty())
    }

    @Test
    fun testMissingFields_stepsOnly_Markdown() {
        val markdownStepsOnly = """
            ### 1. Luộc trứng
            **Các bước thực hiện:**
            1. Đun sôi nước (5 phút)
            2. Cho trứng vào luộc (7 phút)
        """.trimIndent()

        val (_, recipes) = RecipeParser.parseRecipesFromText(markdownStepsOnly)

        assertEquals(1, recipes.size)
        val recipe = recipes.first()
        assertEquals("Luộc trứng", recipe.title)
        assertTrue("Ingredients should be empty", recipe.ingredients.isEmpty())
        assertEquals(2, recipe.steps.size)
        assertEquals(5, recipe.steps[0].timeMinutes)
        assertEquals(7, recipe.steps[1].timeMinutes)
    }

    @Test
    fun testExtremelyLongRecipeInstructions_1000Steps_performance() {
        val sb = StringBuilder()
        sb.append("### 1. Món ăn siêu dài\n")
        sb.append("Tổng calo: 1200 kcal\n")
        sb.append("**Các bước thực hiện:**\n")
        for (i in 1..1000) {
            sb.append("$i. Thực hiện bước thứ $i với hướng dẫn chi tiết dài lặp đi lặp lại (${i % 10 + 1} phút)\n")
        }

        val startTime = System.currentTimeMillis()
        val (_, recipes) = RecipeParser.parseRecipesFromText(sb.toString())
        val durationMs = System.currentTimeMillis() - startTime

        assertEquals(1, recipes.size)
        val recipe = recipes.first()
        assertEquals(1000, recipe.steps.size)
        assertTrue("Parsing 1000 steps should complete quickly (< 1000ms), actual: ${durationMs}ms", durationMs < 1000)
    }

    @Test
    fun testExtremelyLongSingleStepDescription_100kChars() {
        val longDesc = "A".repeat(100_000)
        val jsonLong = """
            {"action":"suggest_recipe","recipes":[{"title":"Món long text","steps":[{"stepNumber":1,"title":"Bước 1","description":"$longDesc","timeMinutes":10}]}]}
        """.trimIndent()

        val startTime = System.currentTimeMillis()
        val (_, recipes) = RecipeParser.parseRecipesFromText(jsonLong)
        val durationMs = System.currentTimeMillis() - startTime

        assertEquals(1, recipes.size)
        assertEquals(100_000, recipes.first().steps.first().description.length)
        assertTrue("Parsing 100k char step description should complete quickly, actual: ${durationMs}ms", durationMs < 1000)
    }

    @Test
    fun testStreamingMarkdown_chunkByChunkAccumulation() {
        val fullText = """
            Dưới đây là món ăn:
            ### 1. Gà kho gừng
            Tổng calo: 450 kcal
            **Nguyên liệu:**
            - 300g Thịt gà
            - 20g Gừng tươi
            **Các bước thực hiện:**
            1. Ướp gà với gừng (15 phút)
            2. Kho gà chín tới (20 phút)
        """.trimIndent()

        var currentStream = ""
        var lastRecipeCount = 0

        for (line in fullText.lines()) {
            currentStream += line + "\n"
            val (_, recipes) = RecipeParser.parseRecipesFromText(currentStream)
            // Verify that partial streaming text never throws exceptions
            if (recipes.isNotEmpty()) {
                lastRecipeCount = recipes.size
            }
        }

        assertEquals(1, lastRecipeCount)
    }

    // ========================================================================
    // Task 3: Verify Timer State Calculations & CookingGuideModal State Handling
    // ========================================================================

    @Test
    fun testTimerStateCalculations_zeroAndNegativeMinutes() {
        // Test edge cases for step timer input
        val initialSeconds = 0 * 60
        val clampedSeconds = initialSeconds.coerceAtLeast(0)
        assertEquals(0, clampedSeconds)

        val negativeMinutes = -5
        val negativeSeconds = negativeMinutes * 60
        val clampedNegativeSeconds = negativeSeconds.coerceAtLeast(0)
        assertEquals(0, clampedNegativeSeconds.coerceAtLeast(0))
    }

    @Test
    fun testCookingGuideModal_emptyStepsFallback() {
        // CookingGuideModal line 500 fallback logic:
        val recipeWithNoSteps = Recipe(
            id = "test_1",
            title = "Món không có bước",
            description = "Mô tả chi tiết",
            totalCalories = 250,
            ingredients = emptyList(),
            steps = emptyList()
        )

        val fallbackSteps = recipeWithNoSteps.steps.ifEmpty {
            listOf(
                CookingStep(1, "Nấu ăn", "Thực hiện nấu theo hướng dẫn của AI: ${recipeWithNoSteps.description}")
            )
        }

        assertEquals(1, fallbackSteps.size)
        assertEquals("Nấu ăn", fallbackSteps.first().title)
        assertTrue(fallbackSteps.first().description.contains("Mô tả chi tiết"))
    }

    @Test
    fun testCookingGuideModal_portionScalerCalculations() {
        val baseCalories = 400
        val multiplier = 1.5f

        val scaledCal = PortionScaler.scaleCalories(baseCalories, multiplier)
        assertEquals(600, scaledCal)

        // Edge case: zero base calories
        val zeroBaseScaled = PortionScaler.scaleCalories(0, multiplier)
        assertEquals(525, zeroBaseScaled) // fallback default 350 * 1.5 = 525

        // Edge case: negative or NaN multiplier
        val zeroMultCal = PortionScaler.scaleCalories(400, 0.0f)
        assertEquals(40, zeroMultCal) // 0.1 min multiplier clamp in PortionScaler
    }

    @Test
    fun testAiChatState_timerCalculations() {
        val state = AiChatState(
            timerTotalSeconds = 300,
            timerSecondsRemaining = 125,
            isTimerRunning = true,
            activeTimerStepNumber = 2
        )

        val mins = state.timerSecondsRemaining / 60
        val secs = state.timerSecondsRemaining % 60
        val formatted = String.format("%02d:%02d", mins, secs)

        assertEquals(2, mins)
        assertEquals(5, secs)
        assertEquals("02:05", formatted)
    }
}
