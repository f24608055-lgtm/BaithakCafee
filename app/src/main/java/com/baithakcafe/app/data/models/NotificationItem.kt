package com.baithakcafe.app.data.models

data class NotificationItem(
    val id: String = "",
    val recipientRole: String = "customer", // owner, manager, cashier, kitchen, customer
    val recipientUid: String = "",
    val title: String = "",
    val message: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val type: String = "General"
)
