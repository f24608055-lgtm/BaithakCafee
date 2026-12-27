package com.baithakcafe.app.utils

import android.content.Context
import android.os.Environment
import com.baithakcafe.app.data.models.Expense
import com.baithakcafe.app.data.models.InventoryItem
import com.baithakcafe.app.data.models.Order
import com.baithakcafe.app.data.models.Vendor
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object BusinessReportGenerator {

    private val karachiTz = TimeZone.getTimeZone("Asia/Karachi")

    private fun getKarachiDateString(timestamp: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = karachiTz }
        return sdf.format(Date(timestamp))
    }

    private fun getKarachiMonthString(timestamp: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM", Locale.US).apply { timeZone = karachiTz }
        return sdf.format(Date(timestamp))
    }

    private fun getKarachiYearString(timestamp: Long): String {
        val sdf = SimpleDateFormat("yyyy", Locale.US).apply { timeZone = karachiTz }
        return sdf.format(Date(timestamp))
    }

    fun exportAutomatedBusinessReport(
        context: Context,
        timeframeType: String, // "Daily", "Monthly", "Yearly"
        targetKey: String, // e.g. "2026-12-27", "2026-12", "2026"
        orders: List<Order>,
        expenses: List<Expense>,
        inventory: List<InventoryItem>,
        vendors: List<Vendor>
    ): File {
        val filteredOrders = when (timeframeType) {
            "Daily" -> orders.filter { getKarachiDateString(it.createdAt) == targetKey }
            "Monthly" -> orders.filter { getKarachiMonthString(it.createdAt) == targetKey }
            else -> orders.filter { getKarachiYearString(it.createdAt) == targetKey }
        }

        val verifiedOrders = filteredOrders.filter { it.paymentStatus.equals("Verified", ignoreCase = true) }
        val completedOrders = filteredOrders.filter { it.orderStatus.equals("Completed", ignoreCase = true) }
        val cancelledOrders = filteredOrders.filter { it.orderStatus.equals("Cancelled", ignoreCase = true) }

        var cashRev = 0.0
        var easypaisaRev = 0.0
        for (ord in verifiedOrders) {
            if (ord.paymentMethod.equals("Cash", ignoreCase = true)) cashRev += ord.totalAmount
            else if (ord.paymentMethod.equals("Easypaisa", ignoreCase = true)) easypaisaRev += ord.totalAmount
        }
        val totalRevenue = cashRev + easypaisaRev

        val filteredExpenses = when (timeframeType) {
            "Daily" -> expenses.filter { getKarachiDateString(it.dateRecorded) == targetKey }
            "Monthly" -> expenses.filter { getKarachiMonthString(it.dateRecorded) == targetKey }
            else -> expenses.filter { getKarachiYearString(it.dateRecorded) == targetKey }
        }
        val totalExpenses = filteredExpenses.sumOf { it.amount }
        val netProfitLoss = totalRevenue - totalExpenses
        val profitMargin = if (totalRevenue > 0) (netProfitLoss / totalRevenue) * 100.0 else 0.0
        val avgOrderValue = if (verifiedOrders.isNotEmpty()) totalRevenue / verifiedOrders.size else 0.0

        val lowStockItems = inventory.filter { it.stockQuantity <= it.reorderLevel }
        val totalVendorPayments = vendors.sumOf { it.amountPaid }
        val totalVendorRemaining = vendors.sumOf { it.remainingBalance }

        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        if (!dir.exists()) dir.mkdirs()
        val safeKey = targetKey.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(dir, "Business_Report_${timeframeType}_$safeKey.csv")

        FileWriter(file).use { writer ->
            writer.append("Baithak Café Automated Business Report ($timeframeType: $targetKey)\n")
            writer.append("Metric,Value\n")
            writer.append("Total Orders Received,${filteredOrders.size}\n")
            writer.append("Verified Paid Orders,${verifiedOrders.size}\n")
            writer.append("Total Completed Orders,${completedOrders.size}\n")
            writer.append("Total Cancelled Orders,${cancelledOrders.size}\n")
            writer.append("Average Verified Order Value (PKR),${String.format(Locale.US, "%.2f", avgOrderValue)}\n")
            writer.append("Total Recognized Revenue (PKR),${String.format(Locale.US, "%.2f", totalRevenue)}\n")
            writer.append("Cash Received (PKR),${String.format(Locale.US, "%.2f", cashRev)}\n")
            writer.append("Easypaisa Received (PKR),${String.format(Locale.US, "%.2f", easypaisaRev)}\n")
            writer.append("Total Operational Expenses (PKR),${String.format(Locale.US, "%.2f", totalExpenses)}\n")
            writer.append("Net Operating Profit / (Loss) (PKR),${String.format(Locale.US, "%.2f", netProfitLoss)}\n")
            writer.append("Net Profit Margin (%),${String.format(Locale.US, "%.1f", profitMargin)}%\n")
            writer.append("Low Stock Items Count,${lowStockItems.size}\n")
            writer.append("Low Stock Items,${CsvExporter.escapeCsv(lowStockItems.joinToString("; ") { "${it.itemName} (${it.stockQuantity} ${it.unit})" })}\n")
            writer.append("Total Vendor Payments Made (PKR),${String.format(Locale.US, "%.2f", totalVendorPayments)}\n")
            writer.append("Total Vendor Payables Remaining (PKR),${String.format(Locale.US, "%.2f", totalVendorRemaining)}\n")
            writer.append("Report Generation Timezone,Asia/Karachi\n")
            writer.append("Generated At,${CsvExporter.escapeCsv(SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply { timeZone = karachiTz }.format(Date()))}\n")
            writer.flush()
        }
        return file
    }
}
