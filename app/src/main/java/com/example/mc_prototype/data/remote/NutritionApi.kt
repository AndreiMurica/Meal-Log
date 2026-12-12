package com.example.mc_prototype.data.remote

import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Retrofit description of the one USDA FoodData Central endpoint we use.
 *
 * Why an interface: Retrofit generates the network client from it, and tests replace it with a
 * fake so they never touch the network. `suspend` makes Retrofit run the call off the main thread.
 * Only [RetrofitNutritionRemoteDataSource] should use it, so Retrofit stays inside `data/remote`.
 *
 * Docs: https://fdc.nal.usda.gov/api-guide (GET /v1/foods/search).
 */
interface NutritionApi {
    @GET("v1/foods/search")
    suspend fun searchFoods(
        @Query("query") query: String,
        @Query("pageSize") pageSize: Int = 1,
        @Query("api_key") apiKey: String,
    ): FoodSearchResponseDto
}
