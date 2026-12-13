package com.example.mc_prototype

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.mc_prototype.data.remote.Network

/**
 * Stateful entry point for the Add Recipe destination: gets the ViewModel, collects its state
 * and owns the photo picker (it needs the Activity). Everything it draws is in [AddRecipeScreen].
 */
@Composable
fun AddRecipeRoute(
    onBack: () -> Unit,
    onRecipeSaved: (Recipe) -> Unit,
    // The default factory can only pass a SavedStateHandle, so build the ViewModel ourselves.
    viewModel: AddRecipeViewModel = viewModel {
        AddRecipeViewModel(createSavedStateHandle(), Network.nutritionDataSource)
    },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.onPhotoPicked(uri.toString())
        }
    }

    AddRecipeScreen(
        state = state,
        onBack = onBack,
        onTitleChange = viewModel::onTitleChange,
        onPickPhoto = {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
        onIngredientChange = viewModel::onIngredientChange,
        onAddIngredient = viewModel::addIngredient,
        onRemoveIngredient = viewModel::removeIngredient,
        onLookUpNutrition = viewModel::lookUpNutrition,
        onRetryLookup = viewModel::retryLookup,
        onSave = { viewModel.save()?.let(onRecipeSaved) },
        onConfirmSaveWithoutIncomplete = {
            viewModel.confirmSaveWithoutIncompleteIngredients()?.let(onRecipeSaved)
        },
        onDismissIncompleteDialog = viewModel::dismissIncompleteIngredientsDialog,
    )
}

/** Stateless: draws [state] and reports every user action through a callback. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRecipeScreen(
    state: AddRecipeUiState,
    onBack: () -> Unit,
    onTitleChange: (String) -> Unit,
    onPickPhoto: () -> Unit,
    onIngredientChange: (index: Int, item: IngredientItemState) -> Unit,
    onAddIngredient: () -> Unit,
    onRemoveIngredient: (index: Int) -> Unit,
    onLookUpNutrition: (index: Int) -> Unit,
    onRetryLookup: () -> Unit,
    onSave: () -> Unit,
    onConfirmSaveWithoutIncomplete: () -> Unit,
    onDismissIncompleteDialog: () -> Unit,
) {
    if (state.showIncompleteIngredientsDialog) {
        AlertDialog(
            onDismissRequest = onDismissIncompleteDialog,
            title = { Text("Incomplete ingredient") },
            text = { Text("One or more ingredients are still empty. Save the recipe without them?") },
            confirmButton = {
                TextButton(onClick = onConfirmSaveWithoutIncomplete) { Text("Save anyway") }
            },
            dismissButton = {
                TextButton(onClick = onDismissIncompleteDialog) { Text("Go back") }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = "Add Recipe") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Section 1: Recipe Title
            Column {
                OutlinedTextField(
                    value = state.title,
                    onValueChange = onTitleChange,
                    label = { Text("Recipe title") },
                    isError = state.titleError != null,
                    supportingText = {
                        if (state.titleError != null) {
                            Text(
                                text = state.titleError,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }

            // Section 2: Photo Selection
            Column {
                Text(
                    text = "Recipe Photo",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (state.photoUri != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onPickPhoto()
                            }
                    ) {
                        AsyncImage(
                            model = state.photoUri,
                            contentDescription = "Selected photo preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            onPickPhoto()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Replace photo")
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            onPickPhoto()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Select photo")
                        }
                    }
                }

                if (state.imageError != null) {
                    Text(
                        text = state.imageError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 16.dp, top = 4.dp),
                    )
                }
            }

            // Section 3: Ingredients List
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Ingredients",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                if (state.ingredientsGeneralError != null) {
                    Text(
                        text = state.ingredientsGeneralError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                state.ingredients.forEachIndexed { index, ingredientItem ->
                    IngredientCard(
                        index = index,
                        item = ingredientItem,
                        onItemChange = { updated -> onIngredientChange(index, updated) },
                        onRemove = { onRemoveIngredient(index) },
                        canRemove = state.canRemoveIngredient,
                        isLookingUp = state.isLookingUp(ingredientItem.id),
                        lookupEnabled = !state.isLoading,
                        lookupError = state.lookupErrorFor(ingredientItem.id),
                        onLookUp = { onLookUpNutrition(index) },
                        onRetryLookup = onRetryLookup,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                OutlinedButton(
                    onClick = onAddIngredient,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Add ingredient")
                }
            }

            // Section 4: Save Button
            Button(
                onClick = onSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(
                    text = "Save Recipe",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
fun IngredientCard(
    index: Int,
    item: IngredientItemState,
    onItemChange: (IngredientItemState) -> Unit,
    onRemove: () -> Unit,
    canRemove: Boolean,
    isLookingUp: Boolean,
    lookupEnabled: Boolean,
    lookupError: String?,
    onLookUp: () -> Unit,
    onRetryLookup: () -> Unit,
) {
    // Collapsed by default is wrong on first add (user is about to type into it), so this
    // starts expanded. Keyed by item.id, not index, so it stays correct if a row above is
    // removed. rememberSaveable so it survives rotation, like the rest of this screen's state.
    var expanded by rememberSaveable(item.id) { mutableStateOf(true) }
    val hasError = item.nameError != null || item.caloriesError != null ||
        item.proteinError != null || item.amountError != null
    // A row with an error (e.g. failed Save) always opens itself, collapsing it would hide the
    // error the user needs to fix. This sets expanded = true rather than just reading it, so it
    // stays open while the user is mid-fix, typing one character clears that field's error
    // immediately, which would otherwise snap the row shut before they finished typing.
    LaunchedEffect(hasError) {
        if (hasError) expanded = true
    }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (!expanded && item.name.isNotBlank()) {
                        "Ingredient #${index + 1} (${item.name})"
                    } else {
                        "Ingredient #${index + 1}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (canRemove) {
                        IconButton(onClick = onRemove) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Remove ingredient",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                    )
                }
            }

            if (!expanded) return@Column

            OutlinedTextField(
                value = item.name,
                onValueChange = {
                    onItemChange(item.copy(name = it, nameError = null))
                },
                label = { Text("Ingredient name") },
                isError = item.nameError != null,
                supportingText = item.nameError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            if (isLookingUp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Looking up nutrition…")
                }
            } else {
                OutlinedButton(
                    onClick = onLookUp,
                    enabled = lookupEnabled,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Look up kcal & protein (USDA)")
                }
            }

            if (lookupError != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = lookupError,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onRetryLookup, enabled = lookupEnabled) {
                        Text("Retry")
                    }
                }
            }

            OutlinedTextField(
                value = item.caloriesPer100g,
                onValueChange = {
                    onItemChange(item.copy(caloriesPer100g = it, caloriesError = null))
                },
                label = { Text("Calories per 100 g (kcal)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = item.caloriesError != null,
                supportingText = item.caloriesError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            OutlinedTextField(
                value = item.proteinPer100g,
                onValueChange = {
                    onItemChange(item.copy(proteinPer100g = it, proteinError = null))
                },
                label = { Text("Protein per 100 g (g)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = item.proteinError != null,
                supportingText = item.proteinError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            OutlinedTextField(
                value = item.amountGrams,
                onValueChange = {
                    onItemChange(item.copy(amountGrams = it, amountError = null))
                },
                label = { Text("Amount used in recipe (g)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = item.amountError != null,
                supportingText = item.amountError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
        }
    }
}
