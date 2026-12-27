package com.baithakcafe.app.data.models

data class Vendor(
    val id: String = "",
    val vendorName: String = "",
    val contactInfo: String = "",
    val totalPayable: Double = 0.0,
    val amountPaid: Double = 0.0,
    val remainingBalance: Double = 0.0,
    val paymentHistory: List<Map<String, Any>> = emptyList(),
    val lastPaymentDate: Long = System.currentTimeMillis()
)
