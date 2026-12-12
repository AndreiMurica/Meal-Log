package com.example.mc_prototype

import androidx.lifecycle.SavedStateHandle
import com.example.mc_prototype.data.remote.FakeNutritionApi
import com.example.mc_prototype.data.remote.FoodSearchResponseDto
import com.example.mc_prototype.data.remote.RetrofitNutritionRemoteDataSource
import com.example.mc_prototype.data.remote.responseWith
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/** JVM tests for the nutrition lookup in the ViewModel: fake API, virtual time, no network. */
@OptIn(ExperimentalCoroutinesApi::class)
class AddRecipeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeNutritionApi()

    private fun viewModelWithRow(name: String) =
        AddRecipeViewModel(SavedStateHandle(), RetrofitNutritionRemoteDataSource(api, "test-key")).apply {
            onIngredientChange(0, uiState.value.ingredients[0].copy(name = name))
        }

    @Test
    fun `success - shows loading, then fills kcal and protein of the row`() = runTest {
        api.result = Result.success(responseWith(kcal = 302.0, protein = 12.9))
        val vm = viewModelWithRow("tomato")

        vm.lookUpNutrition(0)
        assertTrue(vm.uiState.value.isLoading)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertEquals("302", state.ingredients[0].caloriesPer100g)
        assertEquals("12.9", state.ingredients[0].proteinPer100g)
    }

    @Test
    fun `network error - ends with an error message for that row`() = runTest {
        api.result = Result.failure(IOException("offline"))
        val vm = viewModelWithRow("tomato")

        vm.lookUpNutrition(0)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertEquals("Couldn't reach USDA. Check your internet connection.", state.errorMessage)
        assertEquals(state.errorMessage, state.lookupErrorFor(state.ingredients[0].id))
        assertEquals("", state.ingredients[0].caloriesPer100g)
    }

    @Test
    fun `retry after a failure can succeed`() = runTest {
        api.result = Result.failure(IOException("offline"))
        val vm = viewModelWithRow("tomato")
        vm.lookUpNutrition(0)
        advanceUntilIdle()

        api.result = Result.success(responseWith(kcal = 18.0, protein = 0.9))
        vm.retryLookup()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNull(state.errorMessage)
        assertEquals("18", state.ingredients[0].caloriesPer100g)
        assertEquals("0.9", state.ingredients[0].proteinPer100g)
        assertEquals(2, api.callCount)
    }

    @Test
    fun `not found - marks the name field, no error with Retry`() = runTest {
        api.result = Result.success(FoodSearchResponseDto(foods = emptyList()))
        val vm = viewModelWithRow("xyzzy")

        vm.lookUpNutrition(0)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNull(state.errorMessage)
        assertEquals("No USDA match for \"xyzzy\"", state.ingredients[0].nameError)
    }

    @Test
    fun `blank name - no network call`() = runTest {
        val vm = viewModelWithRow("  ")

        vm.lookUpNutrition(0)
        advanceUntilIdle()

        assertEquals(0, api.callCount)
        assertEquals("Enter a name to look it up", vm.uiState.value.ingredients[0].nameError)
    }
}
