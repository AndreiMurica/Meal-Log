package com.example.mc_prototype.data.remote

import retrofit2.HttpException

/**
 * [NutritionRemoteDataSource] backed by USDA FoodData Central through [NutritionApi].
 *
 * Takes the API as a constructor parameter so tests can pass a fake.
 *
 * HTTP 400 means USDA rejects the name itself (e.g. "1/2 onion"), so a retry cannot help and it
 * counts as "no usable match": `null`. Network failures and all other HTTP errors reach the caller.
 */
class RetrofitNutritionRemoteDataSource(
    private val api: NutritionApi,
    private val apiKey: String,
) : NutritionRemoteDataSource {

    override suspend fun lookup(name: String): NutrientsPer100g? {
        try {
            val foods = api.searchFoods(query = name, apiKey = apiKey).foods
            return pickBestMatch(foods, name)?.toNutrientsPer100g()
        } catch (e: HttpException) {
            if (e.code() == 400) return null
            throw e
        }
    }
}

/**
 * USDA ranks "Tomato powder" (302 kcal) above "Tomatoes, red, ripe, raw" (18 kcal), and a recipe
 * ingredient is usually the raw food. USDA descriptions are comma-separated parts, so prefer a
 * food whose first part starts with the query and where one part is exactly "raw".
 * Otherwise keep USDA's first result.
 */
fun pickBestMatch(foods: List<FoodDto>, query: String): FoodDto? {
    val rawMatch = foods.firstOrNull { food ->
        val parts = food.description.split(",").map { it.trim() }
        parts.first().startsWith(query.trim(), ignoreCase = true) &&
            parts.any { it.equals("raw", ignoreCase = true) }
    }
    return rawMatch ?: foods.firstOrNull()
}

/**
 * Maps one search result to the domain model. Returns null if it lacks energy or protein.
 *
 * Search results for Foundation and SR Legacy foods give values per 100 g.
 */
fun FoodDto.toNutrientsPer100g(): NutrientsPer100g? {
    // 208 is the classic "Energy" in kcal. Many Foundation foods have no 208 and only report the
    // Atwater energies, so fall back to 958 (specific factors) and then 957 (general factors).
    // The unit check keeps out 268, which is energy in kJ.
    val calories = ENERGY_KCAL_NUMBERS.firstNotNullOfOrNull { number ->
        foodNutrients.firstOrNull { it.nutrientNumber == number && it.unitName.equals("KCAL", ignoreCase = true) }
            ?.value
    }
    val protein = foodNutrients.firstOrNull { it.nutrientNumber == PROTEIN_NUMBER }?.value

    if (calories == null || protein == null) return null
    return NutrientsPer100g(caloriesPer100g = calories, proteinPer100g = protein)
}

private val ENERGY_KCAL_NUMBERS = listOf("208", "958", "957")
private const val PROTEIN_NUMBER = "203"
