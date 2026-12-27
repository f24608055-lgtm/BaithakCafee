package com.baithakcafe.app.data.models

// @JvmField: Firestore maps an `isX` getter to a field named `x`, so without it these flags never load back.
data class MenuItem(
    val id: String = "",
    val name: String = "",
    val category: String = "Tea and Coffee",
    val price: Double = 0.0,
    val description: String = "",
    val ingredients: String = "",
    val imageResName: String = "ic_launcher_foreground",
    val model3dUrl: String = "",
    @JvmField val is3dAvailable: Boolean = true,
    @JvmField val isAvailable: Boolean = true,
    @JvmField val isDeleted: Boolean = false
)
