package com.example.mc_prototype

import kotlinx.serialization.Serializable

/**
 * Navigation destinations of the app.
 *
 * Each route is a type instead of a string, so a typo in a destination is a compile error,
 * not a crash at runtime. They are `@Serializable` because Navigation Compose turns the
 * type (and later any arguments it holds) into the route it stores in the back stack.
 * None of the screens takes arguments yet, so all three are plain objects.
 */
@Serializable
data object Home

@Serializable
data object AddRecipe

@Serializable
data object MyRecipes
