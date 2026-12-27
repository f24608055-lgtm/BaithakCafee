package com.baithakcafe.app.data.models

data class InventoryItem(
    val id: String = "",
    val itemName: String = "",
    val category: String = "Raw Materials",
    val stockQuantity: Double = 0.0,
    val unit: String = "kg",
    val reorderLevel: Double = 5.0,
    val isLowStock: Boolean = false,
    val supplierName: String = "Local Distributor",
    val lastRestocked: Long = System.currentTimeMillis()
)
