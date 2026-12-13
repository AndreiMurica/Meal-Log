package com.example.mc_prototype.data.remote

import com.example.mc_prototype.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Builds the Retrofit client once and hands out the [NutritionRemoteDataSource] (Lab 5).
 * A plain object instead of dependency injection for now; in M3 (Hilt) this wiring moves into a module.
 * Callers only see the interface, so Retrofit and the DTOs stay inside `data/remote`.
 */
object Network {
    private const val BASE_URL = "https://api.nal.usda.gov/fdc/"

    /** Tolerates the many response fields we did not model. */
    private val json = Json { ignoreUnknownKeys = true }

    private val api: NutritionApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(NutritionApi::class.java)
    }

    val nutritionDataSource: NutritionRemoteDataSource by lazy {
        RetrofitNutritionRemoteDataSource(api, BuildConfig.USDA_API_KEY)
    }
}
