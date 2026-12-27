package com.baithakcafe.app.data.models

data class AttendanceRecord(
    val id: String = "",
    val userUid: String = "",
    val userName: String = "",
    val role: String = "cashier",
    val date: String = "",
    val timeIn: String = "",
    val timeOut: String = "",
    val status: String = "Present" // Present, Late, Absent
)
