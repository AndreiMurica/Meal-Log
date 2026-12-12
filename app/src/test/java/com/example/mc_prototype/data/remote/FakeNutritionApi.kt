package com.example.mc_prototype.data.remote

/** A fake USDA API that never touches the network, so tests are fast and deterministic. */
class FakeNutritionApi : NutritionApi {
    var result: Result<FoodSearchResponseDto> = Result.success(FoodSearchResponseDto())
    var lastQuery: String? = null
    var lastApiKey: String? = null
    var lastPageSize: Int? = null
    var callCount = 0

    override suspend fun searchFoods(
        query: String,
        pageSize: Int,
        dataType: String,
        apiKey: String,
    ): FoodSearchResponseDto {
        callCount++
        lastQuery = query
        lastApiKey = apiKey
        lastPageSize = pageSize
        return result.getOrThrow()
    }
}

/** A response with one food that has the given energy (kcal, nutrient 208) and protein (203). */
fun responseWith(kcal: Double, protein: Double) = FoodSearchResponseDto(
    foods = listOf(
        FoodDto(
            description = "Test food",
            foodNutrients = listOf(
                FoodNutrientDto("Energy", "208", kcal, "KCAL"),
                FoodNutrientDto("Protein", "203", protein, "G"),
            ),
        ),
    ),
)
