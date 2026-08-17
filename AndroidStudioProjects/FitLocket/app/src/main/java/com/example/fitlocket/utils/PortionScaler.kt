package com.example.fitlocket.utils

import com.example.fitlocket.data.model.Recipe
import com.example.fitlocket.data.model.RecipeIngredient
import kotlin.math.round

/**
 * Utility for portion scaling recipes and ingredients based on calorie targets or serving counts.
 *
 * Implements precise scaling math: Ratio = targetCalories / baseCalories.
 * Safely handles edge cases (invalid/zero base calories, invalid targets, empty lists).
 */
object PortionScaler {

    /**
     * Rounds a double value to 1 decimal place.
     */
    fun roundTo1Decimal(value: Double): Double {
        if (value.isNaN() || value.isInfinite()) return 0.0
        return round(value * 10.0) / 10.0
    }

    /**
     * Calculates the scaling ratio between target calories and base calories.
     * If baseCalories <= 0 or targetCalories <= 0 or either is NaN/Infinite, returns 1.0 ratio safely.
     */
    fun calculateRatio(baseCalories: Double, targetCalories: Double): Double {
        if (baseCalories <= 0.0 || targetCalories <= 0.0 ||
            baseCalories.isNaN() || baseCalories.isInfinite() ||
            targetCalories.isNaN() || targetCalories.isInfinite()
        ) {
            return 1.0
        }
        return targetCalories / baseCalories
    }

    /**
     * Scales a list of ingredients according to target calories vs base calories.
     * Each ingredient quantity, calories, protein, carbs, and fat are scaled by ratio
     * and rounded to 1 decimal place.
     *
     * @param ingredients List of RecipeIngredients to scale.
     * @param baseCalories Base recipe calories (kcal).
     * @param targetCalories Target calorie intake (kcal).
     * @return New list of scaled RecipeIngredients.
     */
    fun scaleIngredients(
        ingredients: List<RecipeIngredient>,
        baseCalories: Double,
        targetCalories: Double
    ): List<RecipeIngredient> {
        val ratio = calculateRatio(baseCalories, targetCalories)
        if (ratio == 1.0 && (baseCalories <= 0.0 || targetCalories <= 0.0)) {
            return ingredients
        }

        return ingredients.map { ingredient ->
            ingredient.copy(
                quantity = roundTo1Decimal(ingredient.quantity * ratio),
                calories = roundTo1Decimal(ingredient.calories * ratio),
                protein = roundTo1Decimal(ingredient.protein * ratio),
                carbs = roundTo1Decimal(ingredient.carbs * ratio),
                fat = roundTo1Decimal(ingredient.fat * ratio)
            )
        }
    }

    /**
     * Scales a entire Recipe object to match a target calorie requirement.
     *
     * @param recipe Input Recipe to scale.
     * @param targetCalories Target calorie amount for scaled portion.
     * @return A copy of Recipe with scaled baseCalories and scaled ingredients list.
     */
    fun scaleRecipe(recipe: Recipe, targetCalories: Double): Recipe {
        if (recipe.baseCalories <= 0.0 || targetCalories <= 0.0 ||
            recipe.baseCalories.isNaN() || targetCalories.isNaN()
        ) {
            return recipe
        }

        val scaledIngredients = scaleIngredients(recipe.ingredients, recipe.baseCalories, targetCalories)
        val scaledBaseCalories = roundTo1Decimal(targetCalories)

        return recipe.copy(
            baseCalories = scaledBaseCalories,
            ingredients = scaledIngredients
        )
    }

    /**
     * Scales a Recipe object by target serving count.
     *
     * @param recipe Input Recipe.
     * @param targetServings Target number of servings (must be > 0).
     * @return Scaled Recipe with updated servings, calories, and ingredients.
     */
    fun scaleByServings(recipe: Recipe, targetServings: Double): Recipe {
        if (recipe.servings <= 0 || targetServings <= 0.0 ||
            targetServings.isNaN() || targetServings.isInfinite()
        ) {
            return recipe
        }

        val ratio = targetServings / recipe.servings.toDouble()
        val targetCalories = recipe.baseCalories * ratio
        val scaledIngredients = scaleIngredients(recipe.ingredients, recipe.baseCalories, targetCalories)

        return recipe.copy(
            baseCalories = roundTo1Decimal(targetCalories),
            servings = roundTo1Decimal(targetServings).toInt().coerceAtLeast(1),
            ingredients = scaledIngredients
        )
    }

    fun scaleCalories(baseCalories: Double, multiplier: Float): Int {
        if (baseCalories <= 0.0 || multiplier <= 0f) return 0
        return kotlin.math.round(baseCalories * multiplier).toInt()
    }

    fun scaleCalories(baseCalories: Double, multiplier: Double): Int {
        if (baseCalories <= 0.0 || multiplier <= 0.0) return 0
        return kotlin.math.round(baseCalories * multiplier).toInt()
    }

    fun scaleCalories(baseCalories: Int, multiplier: Float): Int {
        if (baseCalories <= 0 || multiplier <= 0f) return 0
        return kotlin.math.round(baseCalories * multiplier).toInt()
    }

    fun scaleQuantity(baseQuantity: Double, multiplier: Float): Double {
        if (baseQuantity <= 0.0 || multiplier <= 0f) return 0.0
        return roundTo1Decimal(baseQuantity * multiplier.toDouble())
    }

    fun scaleQuantity(baseQuantity: Double, multiplier: Double): Double {
        if (baseQuantity <= 0.0 || multiplier <= 0.0) return 0.0
        return roundTo1Decimal(baseQuantity * multiplier)
    }

    fun formatQuantity(value: Double): String {
        val rounded = roundTo1Decimal(value)
        return if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            rounded.toString()
        }
    }

    fun calculateMultiplierFromCalories(baseCalories: Double, targetCalories: Int): Float {
        if (baseCalories <= 0.0 || targetCalories <= 0) return 1.0f
        return (targetCalories.toDouble() / baseCalories).toFloat().coerceIn(0.1f, 10.0f)
    }

    fun calculateMultiplierFromCalories(baseCalories: Double, targetCalories: Double): Float {
        if (baseCalories <= 0.0 || targetCalories <= 0.0) return 1.0f
        return (targetCalories / baseCalories).toFloat().coerceIn(0.1f, 10.0f)
    }
}

