package com.baithakcafe.app.data.models

data class Expense(
    val id: String = "",
    val category: String = "Miscellaneous", // Electricity bill, Gas bill, Water bill, Internet bill, Employee salaries, Raw material purchases, Vendor payments, Maintenance, Miscellaneous expenses
    val description: String = "",
    val amount: Double = 0.0,
    val vendorName: String = "",
    val dateRecorded: Long = System.currentTimeMillis(),
    val recordedBy: String = "Owner"
)
