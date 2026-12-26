package com.example.mc_prototype.data.remote

import com.example.mc_prototype.BuildConfig
import com.example.mc_prototype.di.AppModule

/**
 * Hands the [NutritionRemoteDataSource] to the sync worker, which Hilt does not build yet.
 * Everything else gets it injected. The Retrofit setup lives in [AppModule].
 */
object Network {
    val nutritionDataSource: NutritionRemoteDataSource by lazy {
        RetrofitNutritionRemoteDataSource(AppModule.provideNutritionApi(), BuildConfig.USDA_API_KEY)
    }
}
