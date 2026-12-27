package com.baithakcafe.app.data.models

// @JvmField: Firestore maps an `isX` getter to a field named `x`, so without it these flags never load back.
data class InventoryItem(
    val id: String = "",
    val itemName: String = "",
    val category: String = "Raw Materials",
    val stockQuantity: Double = 0.0,
    val unit: String = "kg",
    val reorderLevel: Double = 5.0,
    @JvmField val isLowStock: Boolean = false,
    val supplierName: String = "Local Distributor",
    val lastRestocked: Long = System.currentTimeMillis()
)
