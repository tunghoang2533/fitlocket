package com.example.fitlocket.utils

import org.junit.Assert.*
import org.junit.Test

class RecipeParserTest {

    @Test
    fun parseRecipesFromText_validJsonAction_parsesRecipeCorrectly() {
        val aiResponse = """
            Dưới đây là gợi ý món ăn cho bạn:
            - Thịt lợn xào hành tây ngon miệng.
            
            {"action":"suggest_recipe","recipes":[{"title":"Thịt lợn xào hành tây","description":"Món ăn đạm đà","totalCalories":450,"prepTimeMinutes":10,"cookTimeMinutes":15,"servings":1,"ingredients":[{"name":"Thịt lợn","quantity":200.0,"unit":"g","calories":300},{"name":"Hành tây","quantity":1.0,"unit":"củ","calories":50}],"steps":[{"stepNumber":1,"title":"Sơ chế","description":"Rửa sạch thịt và thái mỏng","timeMinutes":5},{"stepNumber":2,"title":"Xào thịt","description":"Cho dầu ăn vào chảo và xào chín","timeMinutes":10}]}]}
        """.trimIndent()

        val (cleanText, recipes) = RecipeParser.parseRecipesFromText(aiResponse)

        assertFalse(cleanText.contains("suggest_recipe"))
        assertEquals(1, recipes.size)

        val recipe = recipes.first()
        assertEquals("Thịt lợn xào hành tây", recipe.title)
        assertEquals(450, recipe.totalCalories)
        assertEquals(2, recipe.ingredients.size)
        assertEquals("Thịt lợn", recipe.ingredients[0].name)
        assertEquals(200.0, recipe.ingredients[0].baseQuantity, 0.01)
        assertEquals("g", recipe.ingredients[0].unit)
        assertEquals(2, recipe.steps.size)
        assertEquals(1, recipe.steps[0].stepNumber)
        assertEquals(5, recipe.steps[0].timeMinutes)
    }

    @Test
    fun parseRecipesFromText_markdownText_fallbackParsesRecipe() {
        val markdownResponse = """
            ### 1. Cơm chiên trứng hải sản
            Tổng calo: 500 kcal
            
            **Nguyên liệu:**
            - 200g Cơm trắng
            - 2 quả Trứng gà
            - 100g Tôm tươi
            
            **Các bước thực hiện:**
            1. Sơ chế tôm và bóc vỏ (5 phút)
            2. Đánh tan trứng và chiên cùng cơm (10 phút)
        """.trimIndent()

        val (_, recipes) = RecipeParser.parseRecipesFromText(markdownResponse)

        assertEquals(1, recipes.size)
        val recipe = recipes.first()
        assertTrue(recipe.title.contains("Cơm chiên trứng"))
        assertEquals(500, recipe.totalCalories)
        assertEquals(3, recipe.ingredients.size)
        assertEquals("Cơm trắng", recipe.ingredients[0].name)
        assertEquals(200.0, recipe.ingredients[0].baseQuantity, 0.01)
        assertEquals(2, recipe.steps.size)
        assertEquals(5, recipe.steps[0].timeMinutes)
    }

    @Test
    fun parseRecipesFromText_emptyInput_returnsEmptyList() {
        val (cleanText, recipes) = RecipeParser.parseRecipesFromText("")
        assertEquals("", cleanText)
        assertTrue(recipes.isEmpty())
    }
}
