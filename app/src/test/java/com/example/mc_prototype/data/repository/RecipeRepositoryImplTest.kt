package com.example.mc_prototype.data.repository

import com.example.mc_prototype.data.local.IngredientEntity
import com.example.mc_prototype.data.local.RecipeDao
import com.example.mc_prototype.data.local.RecipeEntity
import com.example.mc_prototype.data.local.RecipeWithIngredients
import com.example.mc_prototype.data.remote.NutrientsPer100g
import com.example.mc_prototype.data.remote.NutritionRemoteDataSource
import io.mockk.mockk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tests syncPending() in isolation, with a fake DAO and a fake nutrition source instead of a
 * real database or network: this is the logic the background sync worker (Lab 7) depends on.
 * `context` is mocked (via MockK) since syncPending() never touches it, only createRecipe()
 * does (to schedule WorkManager), and plain JVM tests can't construct a real Android Context.
 */
class RecipeRepositoryImplTest {

    @Test
    fun `syncPending fills in nutrition values and marks the ingredient SYNCED when a match is found`() = runTest {
        val dao = FakeRecipeDao(pending = listOf(pendingIngredient(id = "1", name = "rice")))
        val remote = FakeNutritionRemoteDataSource(
            results = mapOf("rice" to NutrientsPer100g(caloriesPer100g = 130.0, proteinPer100g = 2.7)),
        )
        val repository = RecipeRepositoryImpl(context = mockk(relaxed = true), dao = dao, remote = remote)

        val result = repository.syncPending()

        assertEquals(1, result.syncedCount)
        assertEquals(0, result.failedCount)
        val updated = dao.updated.single()
        assertEquals("SYNCED", updated.syncStatus)
        assertEquals(130.0, updated.caloriesPer100g)
        assertEquals(2.7, updated.proteinPer100g)
    }

    @Test
    fun `syncPending marks the ingredient FAILED when the remote source finds no match`() = runTest {
        val dao = FakeRecipeDao(pending = listOf(pendingIngredient(id = "1", name = "mystery meat")))
        val remote = FakeNutritionRemoteDataSource(results = emptyMap())
        val repository = RecipeRepositoryImpl(context = mockk(relaxed = true), dao = dao, remote = remote)

        val result = repository.syncPending()

        assertEquals(0, result.syncedCount)
        assertEquals(1, result.failedCount)
        assertEquals("FAILED", dao.updated.single().syncStatus)
    }

    private fun pendingIngredient(id: String, name: String) = IngredientEntity(
        id = id,
        recipeId = "recipe-1",
        name = name,
        caloriesPer100g = null,
        proteinPer100g = null,
        amountGrams = 100.0,
        syncStatus = "PENDING",
    )
}

/** Keeps every ingredient passed to updateIngredient(), so the test can inspect what was saved. */
private class FakeRecipeDao(private val pending: List<IngredientEntity>) : RecipeDao {
    val updated = mutableListOf<IngredientEntity>()

    override fun observeRecipesWithIngredients(): Flow<List<RecipeWithIngredients>> = flowOf(emptyList())
    override suspend fun insertRecipe(recipe: RecipeEntity) {}
    override suspend fun insertIngredients(ingredients: List<IngredientEntity>) {}
    override suspend fun getPendingIngredients(): List<IngredientEntity> = pending
    override suspend fun updateIngredient(ingredient: IngredientEntity) {
        updated += ingredient
    }
}

private class FakeNutritionRemoteDataSource(
    private val results: Map<String, NutrientsPer100g>,
) : NutritionRemoteDataSource {
    override suspend fun lookup(name: String): NutrientsPer100g? = results[name]
}
