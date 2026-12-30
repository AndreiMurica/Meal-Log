package com.example.mc_prototype

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mc_prototype.data.repository.RecipeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Shared by the screens that read or save recipes. Hilt passes in the repository. */
@HiltViewModel
class RecipeViewModel @Inject constructor(
    private val repository: RecipeRepository,
) : ViewModel() {

    /** The repository is the source of truth; this only turns its Flow into state for the UI. */
    val recipes: StateFlow<List<Recipe>> = repository.observeRecipes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addRecipe(recipe: Recipe) {
        viewModelScope.launch {
            repository.createRecipe(recipe.title, recipe.photoUri, recipe.ingredients)
        }
    }
}
