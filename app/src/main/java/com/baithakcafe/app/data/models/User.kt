package com.baithakcafe.app.data.models

data class User(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "customer",
    val kitchenDesignation: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val accountStatus: String = "active"
)
