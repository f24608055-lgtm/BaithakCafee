package com.baithakcafe.app.data.models

data class OrderItem(
    val itemId: String = "",
    val itemName: String = "",
    val price: Double = 0.0,
    val quantity: Int = 1,
    val instructions: String = ""
)
