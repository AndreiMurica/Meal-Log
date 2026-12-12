package com.example.mc_prototype.data.repository

import com.example.mc_prototype.Ingredient
import com.example.mc_prototype.Recipe
import kotlinx.coroutines.flow.Flow

/**
 * The single place the app reads and writes recipes.
 *
 * Why an interface: ViewModels depend on it, not on where recipes are stored. Today it is
 * [InMemoryRecipeRepository]; the Room version replaces it without touching the UI.
 * The API is shaped so Room fits directly: a [Flow] the DAO can return, and `suspend` writes.
 */
interface RecipeRepository {
    /** Emits the current list, then again after every change. */
    fun observeRecipes(): Flow<List<Recipe>>

    /** Stores a new recipe and returns its id. */
    suspend fun createRecipe(title: String, photoUri: String, ingredients: List<Ingredient>): String

    /**
     * Looks up every PENDING ingredient remotely. Called by the background sync job.
     * Network errors are thrown (so the job can retry later); "no match" marks the ingredient FAILED.
     */
    suspend fun syncPending(): SyncResult
}

data class SyncResult(val syncedCount: Int, val failedCount: Int)
