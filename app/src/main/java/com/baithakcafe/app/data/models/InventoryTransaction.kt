package com.baithakcafe.app.data.models

data class InventoryTransaction(
    val id: String = "",
    val itemId: String = "",
    val itemName: String = "",
    val changeAmount: Double = 0.0,
    val newStockQuantity: Double = 0.0,
    val unit: String = "kg",
    val type: String = "Deduction", // "Deduction", "Restock", "Restoration", "Manual Adjustment"
    val orderId: String = "",
    val actorName: String = "System",
    val supplierName: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
