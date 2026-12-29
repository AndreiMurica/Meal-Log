package com.example.mc_prototype

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mc_prototype.data.local.PhotoStorage
import com.example.mc_prototype.data.remote.NutritionRemoteDataSource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.UUID
import javax.inject.Inject

/**
 * One ingredient row of the form, exactly as typed (numbers are still text).
 *
 * `@Serializable` so the row list can be saved as the draft. The error fields are `@Transient`:
 * they are not part of the draft and come back as null after process death.
 */
@Serializable
data class IngredientItemState(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val caloriesPer100g: String = "",
    val proteinPer100g: String = "",
    val amountGrams: String = "",
    @Transient val nameError: String? = null,
    @Transient val caloriesError: String? = null,
    @Transient val proteinError: String? = null,
    @Transient val amountError: String? = null,
) {
    /** Both values left empty: allowed, the background sync looks them up after saving. */
    val needsLookup: Boolean get() = caloriesPer100g.isBlank() && proteinPer100g.isBlank()
}

/** Everything the Add Recipe screen draws. Immutable: every change makes a new copy. */
data class AddRecipeUiState(
    val title: String = "",
    val photoUri: String? = null,
    val ingredients: List<IngredientItemState> = listOf(IngredientItemState()),
    val titleError: String? = null,
    val imageError: String? = null,
    val ingredientsGeneralError: String? = null,
    // Nutrition lookup. Not part of the draft: a request in flight dies with the process anyway.
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    /** Row of the current or last failed lookup. Stored by id, not index: rows can be removed meanwhile. */
    val lookupRowId: String? = null,
    /** True while asking the user to confirm dropping untouched, totally empty ingredient rows. */
    val showIncompleteIngredientsDialog: Boolean = false,
) {
    /** Derived from [ingredients], not stored, so it can never disagree with the list. */
    val canRemoveIngredient: Boolean get() = ingredients.size > 1

    fun isLookingUp(rowId: String): Boolean = isLoading && lookupRowId == rowId

    fun lookupErrorFor(rowId: String): String? = if (lookupRowId == rowId) errorMessage else null
}

/**
 * Holds the Add Recipe form state and validation.
 *
 * The draft (title, photo, ingredient rows) is written to [SavedStateHandle] on every change.
 * The ViewModel object itself already survives rotation; the handle is what makes the draft
 * also survive process death, because Android saves it in the activity's saved state.
 */
@HiltViewModel
class AddRecipeViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val nutritionDataSource: NutritionRemoteDataSource,
    private val photoStorage: PhotoStorage,
) : ViewModel() {

    private val _uiState = MutableStateFlow(restoreDraft())
    val uiState: StateFlow<AddRecipeUiState> = _uiState.asStateFlow()

    /** The latest photo copy, kept so that a newer pick can cancel it. */
    private var photoCopyJob: Job? = null

    fun onTitleChange(title: String) = updateState {
        it.copy(
            title = title,
            titleError = if (title.isNotBlank()) null else it.titleError,
        )
    }

    /**
     * Copies the picked photo into the app and keeps the URI of the copy.
     * Receives a plain String, so the ViewModel never sees an Android Uri.
     */
    fun onPhotoPicked(pickedUri: String) {
        photoCopyJob?.cancel() // the last picked photo wins
        photoCopyJob = viewModelScope.launch {
            try {
                val copyUri = photoStorage.copyToAppStorage(pickedUri)
                updateState { it.copy(photoUri = copyUri, imageError = null) }
            } catch (e: IOException) {
                updateState { it.copy(imageError = "Couldn't save the photo. Please pick it again.") }
            }
        }
    }

    fun onIngredientChange(index: Int, item: IngredientItemState) = updateState {
        it.copy(ingredients = it.ingredients.mapIndexed { i, old -> if (i == index) item else old })
    }

    fun addIngredient() = updateState {
        it.copy(
            ingredients = it.ingredients + IngredientItemState(),
            ingredientsGeneralError = null,
        )
    }

    fun removeIngredient(index: Int) = updateState {
        it.copy(ingredients = it.ingredients.filterIndexed { i, _ -> i != index })
    }

    /** Fills kcal and protein of row [index] from USDA, looked up by the row's name. */
    fun lookUpNutrition(index: Int) {
        val rowId = _uiState.value.ingredients.getOrNull(index)?.id ?: return
        lookUp(rowId)
    }

    /** Repeats the last lookup that failed with an error. */
    fun retryLookup() {
        _uiState.value.lookupRowId?.let { lookUp(it) }
    }

    private fun lookUp(rowId: String) {
        val state = _uiState.value
        if (state.isLoading) return // one lookup at a time
        val name = state.ingredients.firstOrNull { it.id == rowId }?.name?.trim() ?: return
        if (name.isEmpty()) {
            updateRow(rowId) { it.copy(nameError = "Enter a name to look it up") }
            return
        }

        updateState { it.copy(isLoading = true, errorMessage = null, lookupRowId = rowId) }
        // viewModelScope: the request is cancelled if the user leaves the screen. Retrofit's
        // suspend call runs off the main thread, so the UI never waits on the network.
        viewModelScope.launch {
            try {
                val nutrients = nutritionDataSource.lookup(name)
                updateState { it.copy(isLoading = false, lookupRowId = null) }
                if (nutrients == null) {
                    // "Not found" is not an error with a Retry: the same name would fail again.
                    updateRow(rowId) { it.copy(nameError = "No USDA match for \"$name\"") }
                } else {
                    updateRow(rowId) {
                        it.copy(
                            caloriesPer100g = nutrients.caloriesPer100g.toInputText(),
                            proteinPer100g = nutrients.proteinPer100g.toInputText(),
                            caloriesError = null,
                            proteinError = null,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e // the screen was left: not an error to show
            } catch (e: Exception) {
                val message = if (e is IOException) {
                    "Couldn't reach USDA. Check your internet connection."
                } else {
                    "Nutrition lookup failed (${e.message?.trim() ?: "unknown error"})"
                }
                updateState { it.copy(isLoading = false, errorMessage = message) }
            }
        }
    }

    private fun updateRow(rowId: String, transform: (IngredientItemState) -> IngredientItemState) =
        updateState { state ->
            state.copy(ingredients = state.ingredients.map { if (it.id == rowId) transform(it) else it })
        }

    private fun isBlankRow(item: IngredientItemState): Boolean =
        item.name.isBlank() && item.caloriesPer100g.isBlank() &&
            item.proteinPer100g.isBlank() && item.amountGrams.isBlank()

    fun dismissIncompleteIngredientsDialog() = updateState {
        it.copy(showIncompleteIngredientsDialog = false)
    }

    /** User confirmed dropping the empty rows: remove them, then save what's left. */
    fun confirmSaveWithoutIncompleteIngredients(): Recipe? {
        updateState { state ->
            state.copy(
                ingredients = state.ingredients.filterNot(::isBlankRow),
                showIncompleteIngredientsDialog = false,
            )
        }
        return save()
    }

    /**
     * Validates the form. Shows the errors and returns null if something is wrong,
     * otherwise returns the finished [Recipe] for the caller to store.
     */
    fun save(): Recipe? {
        val state = _uiState.value

        // A row added via "+" and never touched isn't a mistake to force-fix, offer to drop it
        // instead of blocking with field errors, but only if at least one real row exists.
        val blankRows = state.ingredients.filter(::isBlankRow)
        if (blankRows.isNotEmpty() && blankRows.size < state.ingredients.size) {
            updateState { it.copy(showIncompleteIngredientsDialog = true) }
            return null
        }

        var isValid = true

        // 1. Title validation
        val titleError = if (state.title.isBlank()) {
            isValid = false
            "Recipe title cannot be blank"
        } else null

        // 2. Photo validation
        val imageError = if (state.photoUri == null) {
            isValid = false
            "Please select a photo of the ingredients"
        } else null

        // 3. Ingredients validation
        val ingredientsGeneralError = if (state.ingredients.isEmpty()) {
            isValid = false
            "At least one ingredient is required"
        } else null

        val updatedIngredients = state.ingredients.map { item ->
            var itemValid = true

            val nameErr = if (item.name.isBlank()) {
                itemValid = false
                "Ingredient name is required"
            } else null

            val calVal = item.caloriesPer100g.toDoubleOrNull()
            val calErr = if (item.needsLookup) {
                null
            } else if (item.caloriesPer100g.isBlank()) {
                itemValid = false
                "Calories required"
            } else if ((calVal == null) || (calVal < 0.0)) {
                itemValid = false
                "Must be a valid number ≥ 0"
            } else null

            val protVal = item.proteinPer100g.toDoubleOrNull()
            val protErr = if (item.needsLookup) {
                null
            } else if (item.proteinPer100g.isBlank()) {
                itemValid = false
                "Protein required"
            } else if ((protVal == null) || (protVal < 0.0)) {
                itemValid = false
                "Must be a valid number ≥ 0"
            } else null

            val amtVal = item.amountGrams.toDoubleOrNull()
            val amtErr = if (item.amountGrams.isBlank()) {
                itemValid = false
                "Amount required"
            } else if ((amtVal == null) || (amtVal <= 0.0)) {
                itemValid = false
                "Must be a valid amount > 0"
            } else null

            if (!itemValid) {
                isValid = false
            }

            item.copy(
                nameError = nameErr,
                caloriesError = calErr,
                proteinError = protErr,
                amountError = amtErr,
            )
        }

        updateState {
            it.copy(
                titleError = titleError,
                imageError = imageError,
                ingredientsGeneralError = ingredientsGeneralError,
                ingredients = updatedIngredients,
            )
        }

        if (!isValid) return null

        return Recipe(
            title = state.title.trim(),
            photoUri = state.photoUri!!, // checked above: imageError is null only if photoUri != null
            ingredients = updatedIngredients.map { item ->
                Ingredient(
                    name = item.name.trim(),
                    // 0.0 is only a placeholder while PENDING: the repository stores null instead.
                    caloriesPer100g = if (item.needsLookup) 0.0 else item.caloriesPer100g.toDouble(),
                    proteinPer100g = if (item.needsLookup) 0.0 else item.proteinPer100g.toDouble(),
                    amountGrams = item.amountGrams.toDouble(),
                    syncStatus = if (item.needsLookup) SyncStatus.PENDING else SyncStatus.SYNCED,
                )
            },
        )
    }

    /** The only place that changes the state, so the draft can never be forgotten. */
    private fun updateState(transform: (AddRecipeUiState) -> AddRecipeUiState) {
        _uiState.update(transform)
        saveDraft(_uiState.value)
    }

    private fun saveDraft(state: AddRecipeUiState) {
        savedStateHandle[KEY_TITLE] = state.title
        savedStateHandle[KEY_PHOTO_URI] = state.photoUri
        savedStateHandle[KEY_INGREDIENTS] = Json.encodeToString(state.ingredients)
    }

    private fun restoreDraft(): AddRecipeUiState {
        val ingredientsJson: String? = savedStateHandle[KEY_INGREDIENTS]
        return AddRecipeUiState(
            title = savedStateHandle[KEY_TITLE] ?: "",
            photoUri = savedStateHandle[KEY_PHOTO_URI],
            ingredients = ingredientsJson
                ?.let { Json.decodeFromString<List<IngredientItemState>>(it) }
                ?: listOf(IngredientItemState()),
        )
    }

    /** 302.0 -> "302", 12.9 -> "12.9", so the filled fields look like typed input. */
    private fun Double.toInputText(): String =
        if (this % 1.0 == 0.0) toLong().toString() else toString()

    private companion object {
        const val KEY_TITLE = "draft_title"
        const val KEY_PHOTO_URI = "draft_photo_uri"
        const val KEY_INGREDIENTS = "draft_ingredients"
    }
}
