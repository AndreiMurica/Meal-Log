package com.example.mc_prototype.data.remote

/**
 * [NutritionRemoteDataSource] backed by USDA FoodData Central through [NutritionApi].
 *
 * Takes the API as a constructor parameter so tests can pass a fake. It does NOT catch errors:
 * network and HTTP failures reach the caller, and `null` means only "no usable match".
 */
class RetrofitNutritionRemoteDataSource(
    private val api: NutritionApi,
    private val apiKey: String,
) : NutritionRemoteDataSource {

    override suspend fun lookup(name: String): NutrientsPer100g? {
        val food = api.searchFoods(query = name, apiKey = apiKey).foods.firstOrNull()
            ?: return null
        return food.toNutrientsPer100g()
    }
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
