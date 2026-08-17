package com.example.fitlocket.data.model

/**
 * Typealias for backward-compatibility with code referencing Ingredient.
 */
typealias Ingredient = RecipeIngredient

/**
 * Represents a single ingredient inside a recipe.
 */
data class RecipeIngredient(
    val id: String = "",
    val name: String = "",
    val quantity: Double = 0.0,
    val unit: String = "",
    val calories: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val baseQuantity: Double = quantity
) {
    val displayQuantity: Double
        get() = if (quantity > 0.0) quantity else baseQuantity
}

/**
 * Represents a step in cooking a recipe.
 */
data class CookingStep(
    val stepNumber: Int = 1,
    val instruction: String = "",
    val durationMinutes: Int? = null,
    val title: String = "Bước $stepNumber",
    val description: String = instruction,
    val timeMinutes: Int? = durationMinutes
) {
    val displayInstruction: String
        get() = instruction.ifBlank { description }

    val displayDuration: Int?
        get() = durationMinutes ?: timeMinutes
}

/**
 * Represents a structured recipe entity containing base calorie information,
 * a list of ingredients, and cooking steps.
 */
data class Recipe(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val baseCalories: Double = 0.0,
    val servings: Int = 1,
    val ingredients: List<RecipeIngredient> = emptyList(),
    val steps: List<CookingStep> = emptyList(),
    val prepTimeMinutes: Int = 0,
    val cookTimeMinutes: Int = 0,
    val category: String = "LUNCH",
    val imageUrl: String? = null,
    val title: String = name,
    val totalCalories: Double = baseCalories,
    val originalAiText: String = ""
) {
    val displayName: String
        get() = name.ifBlank { title.ifBlank { "Món ăn" } }

    val displayCalories: Double
        get() = if (baseCalories > 0.0) baseCalories else totalCalories

    val displayCaloriesInt: Int
        get() = displayCalories.toInt()
}

