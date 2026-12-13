package com.example.mc_prototype

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.mc_prototype.data.local.AppDatabase
import com.example.mc_prototype.data.remote.Network
import com.example.mc_prototype.data.repository.RecipeRepository
import com.example.mc_prototype.data.repository.RecipeRepositoryImpl
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// AndroidViewModel instead of plain ViewModel so the repository below can reach the Room
// database, which needs a Context. Compose's viewModel() builds this automatically, no
// factory needed, the same way it already does for every other ViewModel in the app.
// @JvmOverloads: Android's default factory finds the ViewModel via reflection, looking for a
// constructor that takes only (Application). Kotlin default parameters alone don't generate
// that overload, without this annotation the app crashes on launch with NoSuchMethodException.
class RecipeViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: RecipeRepository = RecipeRepositoryImpl(
        context = application,
        dao = AppDatabase.getInstance(application).recipeDao(),
        remote = Network.nutritionDataSource,
    ),
) : AndroidViewModel(application) {

    /** The repository is the source of truth; this only turns its Flow into state for the UI. */
    val recipes: StateFlow<List<Recipe>> = repository.observeRecipes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addRecipe(recipe: Recipe) {
        viewModelScope.launch {
            repository.createRecipe(recipe.title, recipe.photoUri, recipe.ingredients)
        }
    }
}
