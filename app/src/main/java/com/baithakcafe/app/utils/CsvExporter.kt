package com.baithakcafe.app.utils

import android.content.Context
import android.content.Intent
import android.os.Environment
import androidx.core.content.FileProvider
import com.baithakcafe.app.data.models.Expense
import com.baithakcafe.app.data.models.Order
import com.baithakcafe.app.data.models.Vendor
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object CsvExporter {

    private val karachiTz: TimeZone = TimeZone.getTimeZone("Asia/Karachi")

    fun escapeCsv(value: String): String {
        val cleaned = value.replace("\"", "\"\"").replace("\n", " ").replace("\r", " ")
        return "\"$cleaned\""
    }

    private fun getExportFile(context: Context, fileNamePrefix: String): File {
        val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).apply { timeZone = karachiTz }
        val timestamp = sdf.format(Date())
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "${fileNamePrefix}_$timestamp.csv")
    }

    fun shareCsvFile(context: Context, file: File, title: String = "Share CSV Report") {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun exportRevenueReport(context: Context, orders: List<Order>, timeframe: String): File {
        val file = getExportFile(context, "Revenue_Report_$timeframe")
        FileWriter(file).use { writer ->
            writer.append("Order ID,Table,Customer,Subtotal,Tax,Total Amount,Payment Method,Payment Status,Order Status,Date (PKT)\n")

            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply { timeZone = karachiTz }
            val verifiedOrders = orders.filter { it.paymentStatus.equals("Verified", ignoreCase = true) }

            for (ord in verifiedOrders) {
                val dateStr = sdf.format(Date(ord.createdAt))
                writer.append(
                    "${escapeCsv(ord.orderId)},${escapeCsv(ord.tableNumber)},${escapeCsv(ord.customerName)}," +
                        "${String.format(Locale.US, "%.2f", ord.subtotal)}," +
                        "${String.format(Locale.US, "%.2f", ord.tax)}," +
                        "${String.format(Locale.US, "%.2f", ord.totalAmount)}," +
                        "${escapeCsv(ord.paymentMethod)},${escapeCsv(ord.paymentStatus)},${escapeCsv(ord.orderStatus)},${escapeCsv(dateStr)}\n"
                )
            }
            writer.flush()
        }
        return file
    }

    fun exportBestSellersReport(context: Context, orders: List<Order>, timeframe: String): File {
        val file = getExportFile(context, "Best_Sellers_$timeframe")
        FileWriter(file).use { writer ->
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
                writer.append("${escapeCsv(name)},$units,${String.format(Locale.US, "%.2f", rev)},${String.format(Locale.US, "%.1f", pct)}%\n")
            }
            writer.flush()
        }
        return file
    }

    fun exportExpensesReport(context: Context, expenses: List<Expense>): File {
        val file = getExportFile(context, "Expenses_Report")
        FileWriter(file).use { writer ->
            writer.append("Expense ID,Category,Description,Amount (PKR),Vendor,Date (PKT),Recorded By\n")

            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply { timeZone = karachiTz }
            for (exp in expenses) {
                val dateStr = sdf.format(Date(exp.dateRecorded))
                writer.append(
                    "${escapeCsv(exp.id)},${escapeCsv(exp.category)},${escapeCsv(exp.description)}," +
                        "${String.format(Locale.US, "%.2f", exp.amount)},${escapeCsv(exp.vendorName)}," +
                        "${escapeCsv(dateStr)},${escapeCsv(exp.recordedBy)}\n"
                )
            }
            writer.flush()
        }
        return file
    }

    fun exportVendorPaymentsReport(context: Context, vendors: List<Vendor>): File {
        val file = getExportFile(context, "Vendor_Payments_Report")
        FileWriter(file).use { writer ->
            writer.append("Vendor ID,Vendor Name,Contact,Total Payable (PKR),Amount Paid (PKR),Remaining Balance (PKR),Last Payment Date\n")

            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = karachiTz }
            for (v in vendors) {
                val dateStr = sdf.format(Date(v.lastPaymentDate))
                writer.append(
                    "${escapeCsv(v.id)},${escapeCsv(v.vendorName)},${escapeCsv(v.contactInfo)}," +
                        "${String.format(Locale.US, "%.2f", v.totalPayable)}," +
                        "${String.format(Locale.US, "%.2f", v.amountPaid)}," +
                        "${String.format(Locale.US, "%.2f", v.remainingBalance)},${escapeCsv(dateStr)}\n"
                )
            }
            writer.flush()
        }
        return file
    }

    fun exportProfitAndLossReport(context: Context, totalRevenue: Double, totalExpenses: Double, netProfitLoss: Double, timeframe: String = "AllTime"): File {
        val file = getExportFile(context, "Profit_And_Loss_$timeframe")
        FileWriter(file).use { writer ->
            writer.append("Financial Metric,Amount (PKR)\n")
            writer.append("Period,${escapeCsv(timeframe)}\n")
            writer.append("Total Recognized Revenue (Verified Payments Only),${String.format(Locale.US, "%.2f", totalRevenue)}\n")
            writer.append("Total Recorded Operational Expenses,${String.format(Locale.US, "%.2f", totalExpenses)}\n")
            writer.append("Net Operating Profit / (Loss),${String.format(Locale.US, "%.2f", netProfitLoss)}\n")

            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply { timeZone = karachiTz }
            writer.append("Report Generation Date (PKT),${escapeCsv(sdf.format(Date()))}\n")
            writer.flush()
        }
        return file
    }
}
