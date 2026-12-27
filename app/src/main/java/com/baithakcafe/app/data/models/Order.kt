package com.baithakcafe.app.data.models

data class Order(
    val orderId: String = "",
    val tableNumber: String = "Table #1",
    val tableToken: String = "TBL-TOKEN-01",
    val customerUid: String = "",
    val customerName: String = "",
    val items: List<OrderItem> = emptyList(),
    val subtotal: Double = 0.0,
    val tax: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paymentMethod: String = "Cash", // Cash, Easypaisa
    val paymentStatus: String = "Unpaid", // Unpaid, Payment Submitted, Payment Verification, Verified
    val orderStatus: String = "Awaiting Payment",
    val createdAt: Long = System.currentTimeMillis(),
    val statusTimestamps: Map<String, Long> = mapOf("Awaiting Payment" to System.currentTimeMillis()),
    val cashierUid: String = "",
    val kitchenStaffUid: String = "",
    val preparedBy: String = "",
    val paymentScreenshotRef: String = ""
)
