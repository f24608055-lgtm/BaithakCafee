package com.baithakcafe.app.data.models

// @JvmField: Firestore maps an `isX` getter to a field named `x`, so without it these flags never load back.
data class NotificationItem(
    val id: String = "",
    val recipientRole: String = "customer", // owner, manager, cashier, kitchen, customer
    val recipientUid: String = "",
    val title: String = "",
    val message: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    @JvmField val isRead: Boolean = false,
    val type: String = "General"
)
