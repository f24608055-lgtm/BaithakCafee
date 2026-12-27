package com.baithakcafe.app.data.models

data class MenuItem(
    val id: String = "",
    val name: String = "",
    val category: String = "Tea and Coffee",
    val price: Double = 0.0,
    val description: String = "",
    val ingredients: String = "",
    val imageResName: String = "ic_launcher_foreground",
    val model3dUrl: String = "",
    val is3dAvailable: Boolean = true,
    val isAvailable: Boolean = true
)
