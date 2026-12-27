package com.baithakcafe.app.data.models

data class FinancialSummary(
    val dailyRevenue: Double = 12450.00,
    val monthlyRevenue: Double = 348200.00,
    val yearlyRevenue: Double = 4120000.00,
    val totalExpenses: Double = 185000.00,
    val netProfitLoss: Double = 163200.00,
    val totalOrders: Int = 142,
    val cashReceived: Double = 7800.00,
    val easypaisaReceived: Double = 4650.00,
    val salaryPaidStatus: String = "Paid (Current Month)"
)
