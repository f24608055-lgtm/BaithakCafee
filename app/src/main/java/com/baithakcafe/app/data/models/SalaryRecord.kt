package com.baithakcafe.app.data.models

data class SalaryRecord(
    val id: String = "",
    val employeeUid: String = "",
    val employeeName: String = "",
    val role: String = "",
    val designation: String = "",
    val monthYear: String = "2025-05",
    val monthlySalary: Double = 0.0,
    val amountPaid: Double = 0.0,
    val remainingBalance: Double = 0.0,
    val status: String = "Unpaid", // Paid, Partial, Unpaid
    val paymentHistory: List<Map<String, Any>> = emptyList(),
    val lastPaymentDate: Long = System.currentTimeMillis()
)
