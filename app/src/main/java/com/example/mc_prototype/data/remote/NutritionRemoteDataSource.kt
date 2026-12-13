package com.example.mc_prototype.data.remote

/**
 * Looks up the nutrition of one ingredient by name on a remote service.
 *
 * Why an interface: the rest of the app (ViewModels, repository, later the sync worker) depends on
 * this, never on Retrofit or the USDA JSON shape. Tests pass a fake, and the backend can change
 * without touching the callers.
 *
 * Contract (shared with the sync worker):
 * - returns `null` when the service has no usable match: not an error, retrying will not help;
 * - throws `IOException` on network failure (and other exceptions on server errors): the caller
 *   decides whether to show an error or retry later.
 */
interface NutritionRemoteDataSource {
    suspend fun lookup(name: String): NutrientsPer100g?
}

/** Domain result of a lookup: both values are per 100 g of the ingredient. */
data class NutrientsPer100g(
    val caloriesPer100g: Double,
    val proteinPer100g: Double,
)
