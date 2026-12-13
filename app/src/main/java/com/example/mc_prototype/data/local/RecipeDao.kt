package com.example.mc_prototype.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipes")
    fun observeRecipesWithIngredients(): Flow<List<RecipeWithIngredients>>

    @Insert
    suspend fun insertRecipe(recipe: RecipeEntity)

    @Insert
    suspend fun insertIngredients(ingredients: List<IngredientEntity>)

    @Query("SELECT * FROM ingredients WHERE syncStatus = 'PENDING'")
    suspend fun getPendingIngredients(): List<IngredientEntity>

    @Update
    suspend fun updateIngredient(ingredient: IngredientEntity)
}
