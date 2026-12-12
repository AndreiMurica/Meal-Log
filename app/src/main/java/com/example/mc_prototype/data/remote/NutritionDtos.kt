package com.example.mc_prototype.data.remote

import kotlinx.serialization.Serializable

/*
 * NETWORK models: only the fields of the USDA `foods/search` response that we read.
 * Everything else in the JSON is skipped (`ignoreUnknownKeys = true` in [Network]).
 * Field names checked against a live response, Dec 2026. The official OpenAPI file
 * (last modified 2020) still calls them number/name/amount, which is outdated.
 * Defaults make a missing field harmless instead of a parse error.
 */

@Serializable
data class FoodSearchResponseDto(
    val foods: List<FoodDto> = emptyList(),
)

@Serializable
data class FoodDto(
    val description: String = "",
    val foodNutrients: List<FoodNutrientDto> = emptyList(),
)

@Serializable
data class FoodNutrientDto(
    val nutrientName: String? = null,
    /** USDA nutrient number as a string, e.g. "208" = Energy in kcal. */
    val nutrientNumber: String? = null,
    val value: Double? = null,
    /** Upper case in the live API: "KCAL", "kJ", "G". */
    val unitName: String? = null,
)
