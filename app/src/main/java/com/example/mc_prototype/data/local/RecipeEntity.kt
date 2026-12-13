package com.example.mc_prototype.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val photoUri: String,
)

@Entity(
    tableName = "ingredients",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recipeId")],
)
data class IngredientEntity(
    @PrimaryKey val id: String,
    val recipeId: String,
    val name: String,
    val caloriesPer100g: Double?,
    val proteinPer100g: Double?,
    val amountGrams: Double,
    // Stored as plain text ("PENDING" / "SYNCED" / "FAILED") on purpose, to avoid needing
    // a Room TypeConverter. Converted to/from the SyncStatus enum in the repository mapping.
    val syncStatus: String,
)

// Room builds this for us from the two entities above: one recipe plus all of its ingredient rows.
data class RecipeWithIngredients(
    @Embedded val recipe: RecipeEntity,
    @Relation(parentColumn = "id", entityColumn = "recipeId")
    val ingredients: List<IngredientEntity>,
)
