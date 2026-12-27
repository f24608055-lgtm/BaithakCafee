package com.baithakcafe.app.data.models

data class RecipeIngredient(
    val inventoryItemId: String = "",
    val inventoryItemName: String = "",
    val quantityRequiredPerUnit: Double = 0.0,
    val unit: String = ""
)
