package com.example.mc_prototype.data.repository

import android.content.Context
import com.example.mc_prototype.Ingredient
import com.example.mc_prototype.Recipe
import com.example.mc_prototype.SyncStatus
import com.example.mc_prototype.data.local.IngredientEntity
import com.example.mc_prototype.data.local.RecipeDao
import com.example.mc_prototype.data.local.RecipeEntity
import com.example.mc_prototype.data.local.RecipeWithIngredients
import com.example.mc_prototype.data.remote.NutritionRemoteDataSource
import com.example.mc_prototype.sync.SyncScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject

class RecipeRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: RecipeDao,
    private val remote: NutritionRemoteDataSource,
) : RecipeRepository {

    override fun observeRecipes(): Flow<List<Recipe>> {
        return dao.observeRecipesWithIngredients().map { rows -> rows.map { it.toDomain() } }
    }

    override suspend fun createRecipe(
        title: String,
        photoUri: String,
        ingredients: List<Ingredient>,
    ): String {
        val recipeId = UUID.randomUUID().toString()
        dao.insertRecipe(RecipeEntity(id = recipeId, title = title, photoUri = photoUri))
        dao.insertIngredients(ingredients.map { it.toEntity(recipeId) })

        // If anything just got saved as PENDING, kick off a sync attempt in the background.
        // Harmless to call even when nothing is pending; WorkManager just finds no work to do.
        SyncScheduler.enqueue(context)

        return recipeId
    }

    override suspend fun syncPending(): SyncResult {
        var synced = 0
        var failed = 0

        for (entity in dao.getPendingIngredients()) {
            val lookup = remote.lookup(entity.name)
            val updated = if (lookup != null) {
                entity.copy(
                    caloriesPer100g = lookup.caloriesPer100g,
                    proteinPer100g = lookup.proteinPer100g,
                    syncStatus = SyncStatus.SYNCED.name,
                )
            } else {
                entity.copy(syncStatus = SyncStatus.FAILED.name)
            }
            dao.updateIngredient(updated)
            if (lookup != null) synced++ else failed++
        }

        return SyncResult(syncedCount = synced, failedCount = failed)
    }
}

// --- mapping between the domain model (what the UI uses) and Room entities (what gets saved) ---
// Kept as plain functions, not a separate "mapper" class, so there's one obvious place to look.

private fun RecipeWithIngredients.toDomain(): Recipe {
    return Recipe(
        id = recipe.id,
        title = recipe.title,
        photoUri = recipe.photoUri,
        ingredients = ingredients.map { it.toDomain() },
    )
}

private fun IngredientEntity.toDomain(): Ingredient {
    return Ingredient(
        id = id,
        name = name,
        // Still pending means we don't have real values yet; show 0 rather than crash.
        caloriesPer100g = caloriesPer100g ?: 0.0,
        proteinPer100g = proteinPer100g ?: 0.0,
        amountGrams = amountGrams,
        syncStatus = SyncStatus.valueOf(syncStatus),
    )
}

private fun Ingredient.toEntity(recipeId: String): IngredientEntity {
    return IngredientEntity(
        id = id,
        recipeId = recipeId,
        name = name,
        caloriesPer100g = caloriesPer100g,
        proteinPer100g = proteinPer100g,
        amountGrams = amountGrams,
        syncStatus = syncStatus.name,
    )
}
