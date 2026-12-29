package com.example.mc_prototype.data.repository

import com.example.mc_prototype.Ingredient
import com.example.mc_prototype.Recipe
import kotlinx.coroutines.flow.Flow

/**
 * The single place the app reads and writes recipes.
 *
 * Why an interface: ViewModels depend on it, not on where recipes are stored. The app uses
 * [RecipeRepositoryImpl], which stores them in Room.
 * The API is shaped so Room fits directly: a [Flow] the DAO can return, and `suspend` writes.
 */
interface RecipeRepository {
    /** Emits the current list, then again after every change. */
    fun observeRecipes(): Flow<List<Recipe>>

    /** Stores a new recipe and returns its id. */
    suspend fun createRecipe(title: String, photoUri: String, ingredients: List<Ingredient>): String

    /**
     * Looks up every PENDING ingredient remotely. Called by the background sync job.
     *
     * - Match: the values are saved and the ingredient becomes SYNCED.
     * - No match: it becomes FAILED, because asking again would give the same answer.
     * - Network or HTTP error: it stays PENDING and the sync stops, with [SyncResult.shouldRetry] true.
     *   Ingredients already looked up stay saved.
     */
    suspend fun syncPending(): SyncResult
}

/**
 * What one sync run did.
 *
 * @property shouldRetry true if an error stopped the run, so PENDING ingredients are left.
 */
data class SyncResult(val syncedCount: Int, val failedCount: Int, val shouldRetry: Boolean)
