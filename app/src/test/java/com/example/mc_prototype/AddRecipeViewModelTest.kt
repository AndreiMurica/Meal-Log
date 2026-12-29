package com.example.mc_prototype

import androidx.lifecycle.SavedStateHandle
import com.example.mc_prototype.data.local.FakePhotoStorage
import com.example.mc_prototype.data.remote.FakeNutritionApi
import com.example.mc_prototype.data.remote.FoodSearchResponseDto
import com.example.mc_prototype.data.remote.RetrofitNutritionRemoteDataSource
import com.example.mc_prototype.data.remote.responseWith
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/** JVM tests for the ViewModel (nutrition lookup, photo copy, save): fakes, virtual time, no network. */
@OptIn(ExperimentalCoroutinesApi::class)
class AddRecipeViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeNutritionApi()
    private val photoStorage = FakePhotoStorage()

    private fun viewModel(savedStateHandle: SavedStateHandle = SavedStateHandle()) =
        AddRecipeViewModel(savedStateHandle, RetrofitNutritionRemoteDataSource(api, "test-key"), photoStorage)

    private fun viewModelWithRow(name: String) = viewModel().apply {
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

    @Test
    fun `photo copied - the copy's URI is in the state and in the restored draft`() = runTest {
        val savedStateHandle = SavedStateHandle()
        val vm = viewModel(savedStateHandle)

        vm.onPhotoPicked("picked")
        advanceUntilIdle()

        assertEquals("copy-of-picked", vm.uiState.value.photoUri)
        assertNull(vm.uiState.value.imageError)
        // A new ViewModel with the same handle is what we get after process death.
        assertEquals("copy-of-picked", viewModel(savedStateHandle).uiState.value.photoUri)
    }

    @Test
    fun `photo copy fails - shows an error and keeps the previous photo`() = runTest {
        val vm = viewModel()
        vm.onPhotoPicked("first")
        advanceUntilIdle()

        photoStorage.error = IOException("disk full")
        vm.onPhotoPicked("second")
        advanceUntilIdle()

        assertEquals("Couldn't save the photo. Please pick it again.", vm.uiState.value.imageError)
        assertEquals("copy-of-first", vm.uiState.value.photoUri)
    }

    @Test
    fun `two quick picks - the last photo wins even if the first copy is slower`() = runTest {
        photoStorage.delays["first"] = 1_000
        val vm = viewModel()

        vm.onPhotoPicked("first")
        runCurrent() // the first copy has started
        vm.onPhotoPicked("second")
        advanceUntilIdle()

        assertEquals("copy-of-second", vm.uiState.value.photoUri)
    }

    /** A form that is valid except for what the test puts in calories and protein. */
    private fun TestScope.viewModelReadyToSave(calories: String, protein: String) = viewModel().apply {
        onTitleChange("Salad")
        onPhotoPicked("picked")
        advanceUntilIdle()
        val row = uiState.value.ingredients[0]
        onIngredientChange(
            0,
            row.copy(name = "tomato", caloriesPer100g = calories, proteinPer100g = protein, amountGrams = "150"),
        )
    }

    @Test
    fun `save with both values blank - the ingredient is PENDING`() = runTest {
        val recipe = viewModelReadyToSave(calories = "", protein = "").save()

        assertEquals(SyncStatus.PENDING, recipe!!.ingredients.single().syncStatus)
    }

    @Test
    fun `save with one value blank - not saved, error only on the blank one`() = runTest {
        val vm = viewModelReadyToSave(calories = "18", protein = "")

        assertNull(vm.save())
        assertNull(vm.uiState.value.ingredients[0].caloriesError)
        assertEquals("Protein required", vm.uiState.value.ingredients[0].proteinError)
    }

    @Test
    fun `save with both values typed - the ingredient is SYNCED with those values`() = runTest {
        val ingredient = viewModelReadyToSave(calories = "18", protein = "0.9").save()!!.ingredients.single()

        assertEquals(SyncStatus.SYNCED, ingredient.syncStatus)
        assertEquals(18.0, ingredient.caloriesPer100g, 0.0)
        assertEquals(0.9, ingredient.proteinPer100g, 0.0)
    }
}
