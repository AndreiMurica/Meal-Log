package com.example.mc_prototype.data.repository

import com.example.mc_prototype.Ingredient
import com.example.mc_prototype.SyncStatus
import com.example.mc_prototype.data.local.IngredientEntity
import com.example.mc_prototype.data.local.RecipeDao
import com.example.mc_prototype.data.local.RecipeEntity
import com.example.mc_prototype.data.local.RecipeWithIngredients
import com.example.mc_prototype.data.remote.NutrientsPer100g
import com.example.mc_prototype.data.remote.NutritionRemoteDataSource
import com.example.mc_prototype.sync.SyncScheduler
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkObject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * Tests the repository in isolation, with a fake DAO and a fake nutrition source instead of a
 * real database or network: this is the logic the background sync worker (Lab 7) depends on.
 * `context` is mocked (via MockK) because plain JVM tests can't construct a real Android Context.
 * Only createRecipe() uses it, to schedule WorkManager.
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
        assertFalse(result.shouldRetry)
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
        assertFalse(result.shouldRetry) // asking again would give the same answer
        assertEquals("FAILED", dao.updated.single().syncStatus)
    }

    @Test
    fun `syncPending stops on a network error, keeps what it already synced and asks for a retry`() = runTest {
        assertStopsAndAsksForRetry(IOException("offline"))
    }

    @Test
    fun `syncPending treats an HTTP error like a network error`() = runTest {
        assertStopsAndAsksForRetry(HttpException(Response.error<Any>(500, "".toResponseBody())))
    }

    /** Three pending ingredients, and the second lookup throws [error]. */
    private suspend fun assertStopsAndAsksForRetry(error: Exception) {
        val names = listOf("rice", "milk", "egg")
        val dao = FakeRecipeDao(pending = names.map { pendingIngredient(id = it, name = it) })
        val remote = FakeNutritionRemoteDataSource(
            results = names.associateWith { NutrientsPer100g(caloriesPer100g = 130.0, proteinPer100g = 2.7) },
            errors = mapOf("milk" to error),
        )
        val repository = RecipeRepositoryImpl(context = mockk(relaxed = true), dao = dao, remote = remote)

        val result = repository.syncPending()

        assertEquals(1, result.syncedCount)
        assertEquals(0, result.failedCount)
        assertTrue(result.shouldRetry)
        // milk and egg were never written, so they are still PENDING in the database.
        assertEquals("rice", dao.updated.single().name)
    }

    @Test
    fun `createRecipe stores null, not 0, for a PENDING ingredient`() = runTest {
        val dao = FakeRecipeDao(pending = emptyList())
        val remote = FakeNutritionRemoteDataSource(results = emptyMap())
        val repository = RecipeRepositoryImpl(context = mockk(relaxed = true), dao = dao, remote = remote)
        val pending = Ingredient(
            name = "rice",
            caloriesPer100g = 0.0,
            proteinPer100g = 0.0,
            amountGrams = 100.0,
            syncStatus = SyncStatus.PENDING,
        )

        mockkObject(SyncScheduler) // the real one needs WorkManager, which needs a device
        every { SyncScheduler.enqueue(any()) } returns Unit
        try {
            repository.createRecipe("Salad", "photo", listOf(pending))
        } finally {
            unmockkObject(SyncScheduler)
        }

        val stored = dao.inserted.single()
        assertEquals("PENDING", stored.syncStatus)
        assertNull(stored.caloriesPer100g)
        assertNull(stored.proteinPer100g)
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

/** Keeps every inserted or updated ingredient, so the test can inspect what was saved. */
private class FakeRecipeDao(private val pending: List<IngredientEntity>) : RecipeDao {
    val inserted = mutableListOf<IngredientEntity>()
    val updated = mutableListOf<IngredientEntity>()

    override fun observeRecipesWithIngredients(): Flow<List<RecipeWithIngredients>> = flowOf(emptyList())
    override suspend fun insertRecipe(recipe: RecipeEntity) {}
    override suspend fun insertIngredients(ingredients: List<IngredientEntity>) {
        inserted += ingredients
    }
    override suspend fun getPendingIngredients(): List<IngredientEntity> = pending
    override suspend fun updateIngredient(ingredient: IngredientEntity) {
        updated += ingredient
    }
}

private class FakeNutritionRemoteDataSource(
    private val results: Map<String, NutrientsPer100g>,
    private val errors: Map<String, Exception> = emptyMap(),
) : NutritionRemoteDataSource {
    override suspend fun lookup(name: String): NutrientsPer100g? {
        errors[name]?.let { throw it }
        return results[name]
    }
}
