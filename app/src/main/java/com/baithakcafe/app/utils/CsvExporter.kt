package com.baithakcafe.app.utils

import android.content.Context
import android.os.Environment
import com.baithakcafe.app.data.models.Expense
import com.baithakcafe.app.data.models.Order
import com.baithakcafe.app.data.models.Vendor
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvExporter {

    private fun getExportFile(context: Context, fileNamePrefix: String): File {
        val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
        val timestamp = sdf.format(Date())
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        return File(dir, "${fileNamePrefix}_$timestamp.csv")
    }

    fun exportRevenueReport(context: Context, orders: List<Order>, timeframe: String): File {
        val file = getExportFile(context, "Revenue_Report_$timeframe")
        val writer = FileWriter(file)
        writer.append("Order ID,Table,Customer,Subtotal,Tax,Total Amount,Payment Method,Payment Status,Order Status,Date\n")

        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val verifiedOrders = orders.filter { it.paymentStatus.equals("Verified", ignoreCase = true) }

        for (ord in verifiedOrders) {
            val dateStr = sdf.format(Date(ord.createdAt))
            writer.append("${ord.orderId},${ord.tableNumber},\"${ord.customerName}\",${ord.subtotal},${ord.tax},${ord.totalAmount},${ord.paymentMethod},${ord.paymentStatus},${ord.orderStatus},\"$dateStr\"\n")
        }

        writer.flush()
        writer.close()
        return file
    }

    fun exportBestSellersReport(context: Context, orders: List<Order>, timeframe: String): File {
        val file = getExportFile(context, "Best_Sellers_$timeframe")
        val writer = FileWriter(file)
        writer.append("Dish Name,Units Sold,Total Revenue (PKR),Sales Contribution (%)\n")

        val verifiedOrders = orders.filter { it.paymentStatus.equals("Verified", ignoreCase = true) }
        val itemSalesMap = mutableMapOf<String, Pair<Int, Double>>()
        var grandTotal = 0.0

        for (ord in verifiedOrders) {
            for (item in ord.items) {
                val current = itemSalesMap[item.itemName] ?: Pair(0, 0.0)
                val addQty = item.quantity
                val addRev = item.price * item.quantity
                itemSalesMap[item.itemName] = Pair(current.first + addQty, current.second + addRev)
                grandTotal += addRev
            }
        }

        val sortedList = itemSalesMap.toList().sortedByDescending { it.second.second }
        for ((name, pair) in sortedList) {
            val units = pair.first
            val rev = pair.second
            val pct = if (grandTotal > 0) (rev / grandTotal) * 100 else 0.0
            writer.append("\"$name\",$units,${String.format(Locale.getDefault(), "%.2f", rev)},${String.format(Locale.getDefault(), "%.1f", pct)}%\n")
        }

        writer.flush()
        writer.close()
        return file
    }

    fun exportExpensesReport(context: Context, expenses: List<Expense>): File {
        val file = getExportFile(context, "Expenses_Report")
        val writer = FileWriter(file)
        writer.append("Expense ID,Category,Description,Amount (PKR),Vendor,Date,Recorded By\n")

        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        for (exp in expenses) {
            val dateStr = sdf.format(Date(exp.dateRecorded))
            writer.append("${exp.id},\"${exp.category}\",\"${exp.description}\",${exp.amount},\"${exp.vendorName}\",\"$dateStr\",${exp.recordedBy}\n")
        }

        writer.flush()
        writer.close()
        return file
    }

    fun exportVendorPaymentsReport(context: Context, vendors: List<Vendor>): File {
        val file = getExportFile(context, "Vendor_Payments_Report")
        val writer = FileWriter(file)
        writer.append("Vendor ID,Vendor Name,Contact,Total Payable (PKR),Amount Paid (PKR),Remaining Balance (PKR),Last Payment Date\n")

        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        for (v in vendors) {
            val dateStr = sdf.format(Date(v.lastPaymentDate))
            writer.append("${v.id},\"${v.vendorName}\",\"${v.contactInfo}\",${v.totalPayable},${v.amountPaid},${v.remainingBalance},\"$dateStr\"\n")
        }

        writer.flush()
        writer.close()
        return file
    }

    fun exportProfitAndLossReport(context: Context, totalRevenue: Double, totalExpenses: Double, netProfitLoss: Double): File {
        val file = getExportFile(context, "Profit_And_Loss_Statement")
        val writer = FileWriter(file)
        writer.append("Financial Metric,Amount (PKR)\n")
        writer.append("Total Recognized Revenue (Verified Payments Only),${String.format(Locale.getDefault(), "%.2f", totalRevenue)}\n")
        writer.append("Total Recorded Operational Expenses,${String.format(Locale.getDefault(), "%.2f", totalExpenses)}\n")
        writer.append("Net Operating Profit / (Loss),${String.format(Locale.getDefault(), "%.2f", netProfitLoss)}\n")

        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        writer.append("Report Generation Date,\"${sdf.format(Date())}\"\n")

        writer.flush()
        writer.close()
        return file
    }
}
