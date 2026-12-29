package com.example.mc_prototype.data.repository

import com.example.mc_prototype.Ingredient
import com.example.mc_prototype.Recipe
import com.example.mc_prototype.SyncStatus
import com.example.mc_prototype.data.remote.NutritionRemoteDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * [RecipeRepository] that keeps recipes in memory, so they are lost when the process dies.
 * Placeholder until the Room-backed repository arrives.
 */
class InMemoryRecipeRepository(
    private val remote: NutritionRemoteDataSource,
) : RecipeRepository {

    private val recipes = MutableStateFlow<List<Recipe>>(emptyList())

    override fun observeRecipes(): Flow<List<Recipe>> = recipes.asStateFlow()

    override suspend fun createRecipe(
        title: String,
        photoUri: String,
        ingredients: List<Ingredient>,
    ): String {
        val recipe = Recipe(title = title, photoUri = photoUri, ingredients = ingredients)
        recipes.update { it + recipe }
        return recipe.id
    }

    override suspend fun syncPending(): SyncResult {
        var synced = 0
        var failed = 0
        val pending = recipes.value.flatMap { it.ingredients }.filter { it.syncStatus == SyncStatus.PENDING }
        for (ingredient in pending) {
            val nutrients = try {
                remote.lookup(ingredient.name)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return SyncResult(syncedCount = synced, failedCount = failed, shouldRetry = true)
            }
            val updated = if (nutrients == null) {
                failed++
                ingredient.copy(syncStatus = SyncStatus.FAILED)
            } else {
                synced++
                ingredient.copy(
                    caloriesPer100g = nutrients.caloriesPer100g,
                    proteinPer100g = nutrients.proteinPer100g,
                    syncStatus = SyncStatus.SYNCED,
                )
            }
            replaceIngredient(updated)
        }
        return SyncResult(syncedCount = synced, failedCount = failed, shouldRetry = false)
    }

    private fun replaceIngredient(updated: Ingredient) = recipes.update { list ->
        list.map { recipe ->
            recipe.copy(ingredients = recipe.ingredients.map { if (it.id == updated.id) updated else it })
        }
    }
}
