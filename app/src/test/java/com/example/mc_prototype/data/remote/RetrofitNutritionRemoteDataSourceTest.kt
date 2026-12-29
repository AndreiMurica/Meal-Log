package com.example.mc_prototype.data.remote

import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** JVM tests for the data source and the DTO -> domain mapping, using the fake API. */
class RetrofitNutritionRemoteDataSourceTest {

    private val api = FakeNutritionApi()
    private val dataSource = RetrofitNutritionRemoteDataSource(api, apiKey = "test-key")

    @Test
    fun `found - maps the first food to kcal and protein per 100 g`() = runTest {
        api.result = Result.success(responseWith(kcal = 18.0, protein = 0.9))

        val result = dataSource.lookup("tomato")

        assertEquals(NutrientsPer100g(caloriesPer100g = 18.0, proteinPer100g = 0.9), result)
        assertEquals("tomato", api.lastQuery)
        assertEquals("test-key", api.lastApiKey)
    }

    @Test
    fun `best match - picks the raw food over a processed one ranked first`() = runTest {
        api.result = Result.success(
            FoodSearchResponseDto(
                foods = listOf(
                    food("Tomato powder", kcal = 302.0, protein = 12.9),
                    food("Tomatoes, red, ripe, raw", kcal = 18.0, protein = 0.88),
                ),
            ),
        )

        val result = dataSource.lookup("tomato")

        assertEquals(NutrientsPer100g(caloriesPer100g = 18.0, proteinPer100g = 0.88), result)
        assertEquals(10, api.lastPageSize)
    }

    @Test
    fun `best match - without a raw match keeps the first result`() {
        val foods = listOf(food("Rice crackers", 416.0, 10.0), food("Strawberries, frozen", 35.0, 0.4))

        assertEquals("Rice crackers", pickBestMatch(foods, "rice")?.description)
        assertEquals("Strawberries, frozen", pickBestMatch(foods.reversed(), "strawberries")?.description)
    }

    @Test
    fun `not found - an empty result list gives null`() = runTest {
        api.result = Result.success(FoodSearchResponseDto(foods = emptyList()))

        assertNull(dataSource.lookup("xyzzy"))
    }

    @Test
    fun `network error - IOException reaches the caller`() = runTest {
        api.result = Result.failure(IOException("offline"))

        val error = runCatching { dataSource.lookup("tomato") }.exceptionOrNull()

        assertTrue(error is IOException)
    }

    @Test
    fun `HTTP 400 - a name USDA rejects gives null`() = runTest {
        api.result = Result.failure(HttpException(Response.error<Any>(400, "".toResponseBody())))

        assertNull(dataSource.lookup("1/2 onion"))
    }

    @Test
    fun `HTTP 500 - the error reaches the caller`() = runTest {
        api.result = Result.failure(HttpException(Response.error<Any>(500, "".toResponseBody())))

        val error = runCatching { dataSource.lookup("tomato") }.exceptionOrNull()

        assertTrue(error is HttpException)
    }

    @Test
    fun `mapping - Atwater kcal is used when 208 is missing, kJ is ignored`() {
        val food = FoodDto(
            foodNutrients = listOf(
                FoodNutrientDto("Energy", "268", 418.0, "kJ"),
                FoodNutrientDto("Energy (Atwater General Factors)", "957", 100.0, "KCAL"),
                FoodNutrientDto("Protein", "203", 16.4, "G"),
            ),
        )

        assertEquals(NutrientsPer100g(100.0, 16.4), food.toNutrientsPer100g())
    }

    @Test
    fun `mapping - a food without protein is not a usable match`() {
        val food = FoodDto(foodNutrients = listOf(FoodNutrientDto("Energy", "208", 52.0, "KCAL")))

        assertNull(food.toNutrientsPer100g())
    }

    private fun food(description: String, kcal: Double, protein: Double) = FoodDto(
        description = description,
        foodNutrients = listOf(
            FoodNutrientDto("Energy", "208", kcal, "KCAL"),
            FoodNutrientDto("Protein", "203", protein, "G"),
        ),
    )
}
