package com.example.mc_prototype.di

import android.content.Context
import androidx.room.Room
import com.example.mc_prototype.BuildConfig
import com.example.mc_prototype.data.local.AppDatabase
import com.example.mc_prototype.data.local.FilePhotoStorage
import com.example.mc_prototype.data.local.PhotoStorage
import com.example.mc_prototype.data.local.RecipeDao
import com.example.mc_prototype.data.remote.NutritionApi
import com.example.mc_prototype.data.remote.NutritionRemoteDataSource
import com.example.mc_prototype.data.remote.RetrofitNutritionRemoteDataSource
import com.example.mc_prototype.data.repository.RecipeRepository
import com.example.mc_prototype.data.repository.RecipeRepositoryImpl
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Singleton

private const val BASE_URL = "https://api.nal.usda.gov/fdc/"

/** Tells Hilt how to build the objects that come from builders, not from an @Inject constructor. */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    /** Singleton: expensive to open, and a second instance would not see changes made by the first. */
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "meal_log.db").build()

    /** Not a singleton: Room already caches the DAO inside the database. */
    @Provides
    fun provideRecipeDao(database: AppDatabase): RecipeDao = database.recipeDao()

    /** Singleton: Retrofit holds an HTTP client with a connection pool, which should be shared. */
    @Provides
    @Singleton
    fun provideNutritionApi(): NutritionApi {
        val json = Json { ignoreUnknownKeys = true } // tolerates the response fields we did not model
        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(NutritionApi::class.java)
    }

    /** Not a singleton: a small wrapper with no state, the expensive part is the API above. */
    @Provides
    fun provideNutritionRemoteDataSource(api: NutritionApi): NutritionRemoteDataSource =
        RetrofitNutritionRemoteDataSource(api, BuildConfig.USDA_API_KEY)
}

/**
 * Tells Hilt which class to use when someone asks for the interface.
 * Separate from [AppModule] because @Binds functions are abstract and an object cannot have those.
 */
@Module
@InstallIn(SingletonComponent::class)
interface RepositoryModule {

    /** Not a singleton: the repository keeps no state, the data lives in the database. */
    @Binds
    fun bindRecipeRepository(impl: RecipeRepositoryImpl): RecipeRepository

    /** Not a singleton: it keeps no state, the photos are files. */
    @Binds
    fun bindPhotoStorage(impl: FilePhotoStorage): PhotoStorage
}
