package com.example.fitlocket.utils

import com.example.fitlocket.data.model.CookingStep
import com.example.fitlocket.data.model.Recipe
import com.example.fitlocket.data.model.RecipeIngredient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PortionScalerTest {

    private fun createSampleRecipe(baseCalories: Double = 500.0): Recipe {
        val ingredient1 = RecipeIngredient(
            id = "ing_1",
            name = "Ức gà",
            quantity = 200.0,
            unit = "g",
            calories = 330.0,
            protein = 62.0,
            carbs = 0.0,
            fat = 7.2
        )
        val ingredient2 = RecipeIngredient(
            id = "ing_2",
            name = "Cơm gạo lứt",
            quantity = 150.0,
            unit = "g",
            calories = 170.0,
            protein = 4.0,
            carbs = 36.0,
            fat = 1.5
        )
        val step1 = CookingStep(1, "Rửa sạch ức gà và luộc chín.", 15)
        val step2 = CookingStep(2, "Đơm cơm gạo lứt ra đĩa và xếp ức gà lên trên.", 5)

        return Recipe(
            id = "recipe_1",
            name = "Cơm Ức Gà Luộc",
            description = "Món ăn giàu protein phù hợp cho tăng cơ giảm mỡ",
            baseCalories = baseCalories,
            servings = 1,
            ingredients = listOf(ingredient1, ingredient2),
            steps = listOf(step1, step2),
            prepTimeMinutes = 10,
            cookTimeMinutes = 20,
            category = "LUNCH"
        )
    }

    @Test
    fun testScaleUp_500to700_scalesQuantitiesAndCaloriesCorrectly() {
        val baseRecipe = createSampleRecipe(baseCalories = 500.0)
        val targetCalories = 700.0

        val scaledRecipe = PortionScaler.scaleRecipe(baseRecipe, targetCalories)

        assertEquals(700.0, scaledRecipe.baseCalories, 0.001)
        assertEquals(2, scaledRecipe.ingredients.size)

        // Expected Ratio = 700 / 500 = 1.4
        // Ingredient 1: 200g * 1.4 = 280.0g, 330 cal * 1.4 = 462.0 cal, 62g P * 1.4 = 86.8g P, 7.2g F * 1.4 = 10.08 -> 10.1g F
        val ing1 = scaledRecipe.ingredients[0]
        assertEquals(280.0, ing1.quantity, 0.01)
        assertEquals(462.0, ing1.calories, 0.01)
        assertEquals(86.8, ing1.protein, 0.01)
        assertEquals(0.0, ing1.carbs, 0.01)
        assertEquals(10.1, ing1.fat, 0.01)

        // Ingredient 2: 150g * 1.4 = 210.0g, 170 cal * 1.4 = 238.0 cal, 4g P * 1.4 = 5.6g P, 36g C * 1.4 = 50.4g C, 1.5g F * 1.4 = 2.1g F
        val ing2 = scaledRecipe.ingredients[1]
        assertEquals(210.0, ing2.quantity, 0.01)
        assertEquals(238.0, ing2.calories, 0.01)
        assertEquals(5.6, ing2.protein, 0.01)
        assertEquals(50.4, ing2.carbs, 0.01)
        assertEquals(2.1, ing2.fat, 0.01)
    }

    @Test
    fun testScaleDown_600to300_scalesQuantitiesAndCaloriesCorrectly() {
        val baseRecipe = createSampleRecipe(baseCalories = 600.0)
        val targetCalories = 300.0

        val scaledIngredients = PortionScaler.scaleIngredients(
            ingredients = baseRecipe.ingredients,
            baseCalories = 600.0,
            targetCalories = 300.0
        )

        // Expected Ratio = 300 / 600 = 0.5
        assertEquals(2, scaledIngredients.size)

        // Ingredient 1: 200g * 0.5 = 100.0g, 330 cal * 0.5 = 165.0 cal
        val ing1 = scaledIngredients[0]
        assertEquals(100.0, ing1.quantity, 0.01)
        assertEquals(165.0, ing1.calories, 0.01)
        assertEquals(31.0, ing1.protein, 0.01)

        // Ingredient 2: 150g * 0.5 = 75.0g, 170 cal * 0.5 = 85.0 cal
        val ing2 = scaledIngredients[1]
        assertEquals(75.0, ing2.quantity, 0.01)
        assertEquals(85.0, ing2.calories, 0.01)
    }

    @Test
    fun testScaleEdgeCase_sameCalories_returnsOriginalValues() {
        val recipe = createSampleRecipe(baseCalories = 500.0)
        val scaled = PortionScaler.scaleRecipe(recipe, 500.0)

        assertEquals(500.0, scaled.baseCalories, 0.001)
        assertEquals(recipe.ingredients[0].quantity, scaled.ingredients[0].quantity, 0.001)
        assertEquals(recipe.ingredients[1].quantity, scaled.ingredients[1].quantity, 0.001)
    }

    @Test
    fun testScaleEdgeCase_zeroBaseCalories_returnsRatioOneSafely() {
        val recipe = createSampleRecipe(baseCalories = 0.0)
        val scaled = PortionScaler.scaleRecipe(recipe, 700.0)

        // Should return ratio 1.0, so base recipe is preserved safely without NaN or DivisionByZero
        assertEquals(0.0, scaled.baseCalories, 0.001)
        assertEquals(200.0, scaled.ingredients[0].quantity, 0.001)
        assertEquals(150.0, scaled.ingredients[1].quantity, 0.001)
    }

    @Test
    fun testScaleEdgeCase_negativeBaseCalories_returnsRatioOneSafely() {
        val recipe = createSampleRecipe(baseCalories = -100.0)
        val scaled = PortionScaler.scaleRecipe(recipe, 500.0)

        assertEquals(-100.0, scaled.baseCalories, 0.001)
        assertEquals(200.0, scaled.ingredients[0].quantity, 0.001)
    }

    @Test
    fun testScaleEdgeCase_zeroTargetCalories_returnsRatioOneSafely() {
        val recipe = createSampleRecipe(baseCalories = 500.0)
        val scaled = PortionScaler.scaleRecipe(recipe, 0.0)

        assertEquals(500.0, scaled.baseCalories, 0.001)
        assertEquals(200.0, scaled.ingredients[0].quantity, 0.001)
    }

    @Test
    fun testScaleEdgeCase_negativeTargetCalories_returnsRatioOneSafely() {
        val recipe = createSampleRecipe(baseCalories = 500.0)
        val scaled = PortionScaler.scaleRecipe(recipe, -200.0)

        assertEquals(500.0, scaled.baseCalories, 0.001)
        assertEquals(200.0, scaled.ingredients[0].quantity, 0.001)
    }

    @Test
    fun testScaleEdgeCase_emptyIngredients_returnsEmptyRecipeGracefully() {
        val emptyRecipe = Recipe(
            id = "empty",
            name = "Nước Lọc",
            baseCalories = 0.0,
            ingredients = emptyList()
        )
        val scaled = PortionScaler.scaleRecipe(emptyRecipe, 100.0)

        assertTrue(scaled.ingredients.isEmpty())
        assertNotNull(scaled)
    }

    @Test
    fun testScaleByServings_scalesByServingRatioCorrectly() {
        val recipe = createSampleRecipe(baseCalories = 400.0).copy(servings = 1)
        val scaled = PortionScaler.scaleByServings(recipe, 3.0)

        assertEquals(1200.0, scaled.baseCalories, 0.01)
        assertEquals(3, scaled.servings)
        assertEquals(600.0, scaled.ingredients[0].quantity, 0.01) // 200g * 3
        assertEquals(450.0, scaled.ingredients[1].quantity, 0.01) // 150g * 3
    }

    @Test
    fun testRoundTo1Decimal_handlesFloatingPrecision() {
        assertEquals(10.5, PortionScaler.roundTo1Decimal(10.46), 0.001)
        assertEquals(10.4, PortionScaler.roundTo1Decimal(10.44), 0.001)
        assertEquals(0.0, PortionScaler.roundTo1Decimal(Double.NaN), 0.001)
        assertEquals(0.0, PortionScaler.roundTo1Decimal(Double.POSITIVE_INFINITY), 0.001)
    }

    @Test
    fun testScaleUp_10x_500to5000_scalesQuantitiesAndCaloriesCorrectlyAndPreservesRatios() {
        val baseRecipe = createSampleRecipe(baseCalories = 500.0)
        val targetCalories = 5000.0

        val scaledRecipe = PortionScaler.scaleRecipe(baseRecipe, targetCalories)

        assertEquals(5000.0, scaledRecipe.baseCalories, 0.001)
        assertEquals(2, scaledRecipe.ingredients.size)

        // 10x ratio: Ing1 (200g, 330cal, 62p, 0c, 7.2f) -> (2000g, 3300cal, 620p, 0c, 72f)
        val ing1 = scaledRecipe.ingredients[0]
        assertEquals(2000.0, ing1.quantity, 0.01)
        assertEquals(3300.0, ing1.calories, 0.01)
        assertEquals(620.0, ing1.protein, 0.01)
        assertEquals(0.0, ing1.carbs, 0.01)
        assertEquals(72.0, ing1.fat, 0.01)

        // Ing2 (150g, 170cal, 4p, 36c, 1.5f) -> (1500g, 1700cal, 40p, 360c, 15f)
        val ing2 = scaledRecipe.ingredients[1]
        assertEquals(1500.0, ing2.quantity, 0.01)
        assertEquals(1700.0, ing2.calories, 0.01)
        assertEquals(40.0, ing2.protein, 0.01)
        assertEquals(360.0, ing2.carbs, 0.01)
        assertEquals(15.0, ing2.fat, 0.01)

        // Verify ingredient quantity ratio preservation (200/150 == 2000/1500 == 1.3333...)
        val originalRatio = baseRecipe.ingredients[0].quantity / baseRecipe.ingredients[1].quantity
        val scaledRatio = ing1.quantity / ing2.quantity
        assertEquals(originalRatio, scaledRatio, 0.001)

        // Verify all output fields are non-NaN and non-negative
        for (ing in scaledRecipe.ingredients) {
            assertTrue(!ing.quantity.isNaN() && ing.quantity >= 0.0)
            assertTrue(!ing.calories.isNaN() && ing.calories >= 0.0)
            assertTrue(!ing.protein.isNaN() && ing.protein >= 0.0)
            assertTrue(!ing.carbs.isNaN() && ing.carbs >= 0.0)
            assertTrue(!ing.fat.isNaN() && ing.fat >= 0.0)
        }
    }

    @Test
    fun testScaleDown_01x_1000to100_scalesQuantitiesAndCaloriesCorrectlyAndPreservesRatios() {
        val baseRecipe = createSampleRecipe(baseCalories = 1000.0)
        val targetCalories = 100.0

        val scaledRecipe = PortionScaler.scaleRecipe(baseRecipe, targetCalories)

        assertEquals(100.0, scaledRecipe.baseCalories, 0.001)
        assertEquals(2, scaledRecipe.ingredients.size)

        // 0.1x ratio: Ing1 (200g, 330cal) -> (20g, 33cal)
        val ing1 = scaledRecipe.ingredients[0]
        assertEquals(20.0, ing1.quantity, 0.01)
        assertEquals(33.0, ing1.calories, 0.01)
        assertEquals(6.2, ing1.protein, 0.01)

        // Ing2 (150g, 170cal) -> (15g, 17cal)
        val ing2 = scaledRecipe.ingredients[1]
        assertEquals(15.0, ing2.quantity, 0.01)
        assertEquals(17.0, ing2.calories, 0.01)

        // Verify ratio preservation (200/150 == 20/15 == 1.3333...)
        val originalRatio = baseRecipe.ingredients[0].quantity / baseRecipe.ingredients[1].quantity
        val scaledRatio = ing1.quantity / ing2.quantity
        assertEquals(originalRatio, scaledRatio, 0.001)

        // Verify all output fields are non-NaN and non-negative
        for (ing in scaledRecipe.ingredients) {
            assertTrue(!ing.quantity.isNaN() && ing.quantity >= 0.0)
            assertTrue(!ing.calories.isNaN() && ing.calories >= 0.0)
            assertTrue(!ing.protein.isNaN() && ing.protein >= 0.0)
            assertTrue(!ing.carbs.isNaN() && ing.carbs >= 0.0)
            assertTrue(!ing.fat.isNaN() && ing.fat >= 0.0)
        }
    }

    @Test
    fun testStress_boundaryAndInvalidInputs_alwaysProducesValidNonNaNNonNegativeNumbers() {
        val recipe = createSampleRecipe(baseCalories = 500.0)

        // Test boundary targets: NaN, Infinity, Negative, Zero, Extreme High
        val targets = listOf(
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY,
            -500.0,
            -0.001,
            0.0,
            0.0001,
            50000.0
        )

        for (target in targets) {
            val result = PortionScaler.scaleRecipe(recipe, target)
            assertTrue(!result.baseCalories.isNaN() && result.baseCalories >= 0.0)
            for (ing in result.ingredients) {
                assertTrue(!ing.quantity.isNaN() && ing.quantity >= 0.0)
                assertTrue(!ing.calories.isNaN() && ing.calories >= 0.0)
                assertTrue(!ing.protein.isNaN() && ing.protein >= 0.0)
                assertTrue(!ing.carbs.isNaN() && ing.carbs >= 0.0)
                assertTrue(!ing.fat.isNaN() && ing.fat >= 0.0)
            }
        }
    }
}

