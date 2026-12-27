package com.baithakcafe.app.ui.owner

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.core.graphics.toColorInt
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.baithakcafe.app.R
import com.baithakcafe.app.data.models.AttendanceRecord
import com.baithakcafe.app.data.models.Expense
import com.baithakcafe.app.data.models.InventoryItem
import com.baithakcafe.app.data.models.MenuItem
import com.baithakcafe.app.data.models.Order
import com.baithakcafe.app.data.models.SalaryRecord
import com.baithakcafe.app.data.models.User
import com.baithakcafe.app.data.models.Vendor
import com.baithakcafe.app.data.remote.AuthManager
import com.baithakcafe.app.data.remote.DashboardRepository
import com.baithakcafe.app.databinding.FragmentOwnerBinding
import com.baithakcafe.app.utils.BusinessReportGenerator
import com.baithakcafe.app.utils.CsvExporter
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.firestore.ListenerRegistration
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@SuppressLint("SetTextI18n")
class OwnerFragment : Fragment(R.layout.fragment_owner) {

    private var _binding: FragmentOwnerBinding? = null
    private val binding get() = _binding!!

    private var ordersListener: ListenerRegistration? = null
    private var expensesListener: ListenerRegistration? = null
    private var vendorsListener: ListenerRegistration? = null
    private var salariesListener: ListenerRegistration? = null
    private var attendanceListener: ListenerRegistration? = null
    private var activityLogsListener: ListenerRegistration? = null
    private var inventoryListener: ListenerRegistration? = null

    private val currentOrders = mutableListOf<Order>()
    private val currentExpenses = mutableListOf<Expense>()
    private val currentVendors = mutableListOf<Vendor>()
    private val currentSalaries = mutableListOf<SalaryRecord>()
    private val currentAttendance = mutableListOf<AttendanceRecord>()
    private val currentInventory = mutableListOf<InventoryItem>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentOwnerBinding.bind(view)

        // Backend verification to prevent unauthorized access
        AuthManager.verifyRole(
            allowedRoles = listOf("owner"),
            onAuthorized = { user ->
                if (!isAdded) return@verifyRole
                setupOwnerUI(user)
                listenToFinancialsData()
                loadStaffList()
            },
            onUnauthorized = { errorMsg ->
                if (!isAdded) return@verifyRole
                Toast.makeText(requireContext(), errorMsg, Toast.LENGTH_LONG).show()
                findNavController().navigate(R.id.action_owner_to_login)
            }
        )

        binding.recordExpenseBtn.setOnClickListener {
            showRecordExpenseDialog()
        }

        binding.addVendorBtn.setOnClickListener {
            showAddVendorDialog()
        }

        binding.exportAutomatedReportBtn.setOnClickListener {
            showAutomatedReportDialog()
        }

        binding.exportRevenueCsvBtn.setOnClickListener {
            exportCsv { CsvExporter.exportRevenueReport(requireContext(), currentOrders, "AllTime") }
        }

        binding.exportBestSellersCsvBtn.setOnClickListener {
            exportCsv { CsvExporter.exportBestSellersReport(requireContext(), currentOrders, "AllTime") }
        }

        binding.exportExpensesCsvBtn.setOnClickListener {
            exportCsv { CsvExporter.exportExpensesReport(requireContext(), currentExpenses) }
            exportCsv { CsvExporter.exportVendorPaymentsReport(requireContext(), currentVendors) }
        }

        binding.exportPnlCsvBtn.setOnClickListener {
            val totalRev = currentOrders.filter { it.paymentStatus.equals("Verified", ignoreCase = true) }.sumOf { it.totalAmount }
            val totalExp = currentExpenses.sumOf { it.amount }
            exportCsv { CsvExporter.exportProfitAndLossReport(requireContext(), totalRev, totalExp, totalRev - totalExp) }
        }

        binding.addEmployeeButton.setOnClickListener {
            showAddEmployeeDialog()
        }

        binding.seedDataButton.setOnClickListener {
            DashboardRepository.seedDefaultDataIfEmpty {
                if (isAdded) {
                    Toast.makeText(requireContext(), "Default Cafe Menu, Inventory, Vendors & Salaries seeded!", Toast.LENGTH_SHORT).show()
                }
            }
        }

        binding.addFoodItemBtn.setOnClickListener {
            showAddEditFoodItemDialog()
        }

        binding.logoutButton.setOnClickListener {
            AuthManager.logout()
            Toast.makeText(requireContext(), "Logged out successfully", Toast.LENGTH_SHORT).show()
            findNavController().navigate(R.id.action_owner_to_login)
        }
    }

    private fun exportCsv(exportAction: () -> File) {
        try {
            val file = exportAction()
            Toast.makeText(requireContext(), "Exported CSV to: ${file.name}", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "CSV Export Failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupOwnerUI(user: User) {
        binding.welcomeTextView.text = getString(R.string.welcome_format, user.name.ifEmpty { "Owner" })
        binding.emailTextView.text = user.email
        binding.roleTextView.text = getString(R.string.role_format, "Owner")
    }

    private fun listenToFinancialsData() {
        ordersListener = DashboardRepository.observeOrders { orders ->
            if (!isAdded) return@observeOrders
            currentOrders.clear()
            currentOrders.addAll(orders)
            recalculateFinancials()
        }

        expensesListener = DashboardRepository.observeExpenses { expenses ->
            if (!isAdded) return@observeExpenses
            currentExpenses.clear()
            currentExpenses.addAll(expenses)
            updateExpensesUI(expenses)
            recalculateFinancials()
        }

        vendorsListener = DashboardRepository.observeVendors { vendors ->
            if (!isAdded) return@observeVendors
            currentVendors.clear()
            currentVendors.addAll(vendors)
            updateVendorsUI(vendors)
        }

        val currentMonthYear = SimpleDateFormat("yyyy-MM", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone("Asia/Karachi") }.format(Date())
        salariesListener = DashboardRepository.observeSalaries(currentMonthYear) { salaries ->
            if (!isAdded) return@observeSalaries
            currentSalaries.clear()
            currentSalaries.addAll(salaries)
            updateSalariesUI(salaries)
        }

        attendanceListener = DashboardRepository.observeAllAttendance { attendance ->
            if (!isAdded) return@observeAllAttendance
            currentAttendance.clear()
            currentAttendance.addAll(attendance)
            updateAttendanceUI(attendance)
        }

        activityLogsListener = DashboardRepository.observeActivityLogs { logs ->
            if (!isAdded) return@observeActivityLogs
            updateActivityMonitorUI(logs)
        }

        inventoryListener = DashboardRepository.observeInventory { inv ->
            if (!isAdded) return@observeInventory
            currentInventory.clear()
            currentInventory.addAll(inv)
        }
    }

    private fun recalculateFinancials() {
        val locale = Locale.getDefault()
        val verifiedOrders = currentOrders.filter { it.paymentStatus.equals("Verified", ignoreCase = true) }

        var cashRev = 0.0
        var easypaisaRev = 0.0

        for (ord in verifiedOrders) {
            if (ord.paymentMethod.equals("Cash", ignoreCase = true)) {
                cashRev += ord.totalAmount
            } else if (ord.paymentMethod.equals("Easypaisa", ignoreCase = true)) {
                easypaisaRev += ord.totalAmount
            }
        }

        val totalRev = cashRev + easypaisaRev
        val totalExp = currentExpenses.sumOf { it.amount }
        val netProfit = totalRev - totalExp

        binding.dailyRevenueTv.text = "PKR ${String.format(locale, "%.2f", totalRev)}"
        binding.monthlyRevenueTv.text = "PKR ${String.format(locale, "%.2f", totalRev)}"
        binding.yearlyRevenueTv.text = "PKR ${String.format(locale, "%.2f", totalRev)}"
        binding.totalExpensesTv.text = "PKR ${String.format(locale, "%.2f", totalExp)}"

        val profitSign = if (netProfit >= 0) "+" else ""
        binding.netProfitTv.text = "PKR $profitSign${String.format(locale, "%.2f", netProfit)}"
        binding.netProfitTv.setTextColor(if (netProfit >= 0) requireContext().getColor(R.color.cafe_primary) else requireContext().getColor(R.color.cafe_error))

        setupCharts(cashRev, easypaisaRev)
        updateTopSellersUI(verifiedOrders)
    }

    private fun setupCharts(cashRev: Double, easypaisaRev: Double) {
        val pieEntries = listOf(
            PieEntry(cashRev.toFloat(), "Cash"),
            PieEntry(easypaisaRev.toFloat(), "Easypaisa")
        )

        val pieDataSet = PieDataSet(pieEntries, "Payment Methods").apply {
            colors = listOf("#4CAF50".toColorInt(), "#2196F3".toColorInt())
            valueTextColor = Color.WHITE
            valueTextSize = 12f
        }

        binding.paymentPieChart.apply {
            data = PieData(pieDataSet)
            description.isEnabled = false
            centerText = "Payment Channels"
            animateY(1000)
            invalidate()
        }

        val barEntries = listOf(
            BarEntry(1f, cashRev.toFloat()),
            BarEntry(2f, easypaisaRev.toFloat()),
            BarEntry(3f, (cashRev + easypaisaRev).toFloat())
        )

        val barDataSet = BarDataSet(barEntries, "Revenue (Cash | Easypaisa | Total)").apply {
            color = "#121212".toColorInt()
            valueTextColor = Color.BLACK
            valueTextSize = 10f
        }

        binding.revenueBarChart.apply {
            data = BarData(barDataSet)
            description.isEnabled = false
            animateY(1000)
            invalidate()
        }
    }

    private fun updateTopSellersUI(verifiedOrders: List<Order>) {
        binding.topSellersContainer.removeAllViews()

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

        if (itemSalesMap.isEmpty()) {
            val emptyTv = TextView(requireContext()).apply {
                text = "No verified sales data yet."
                setTextColor(requireContext().getColor(R.color.muted_text))
            }
            binding.topSellersContainer.addView(emptyTv)
        } else {
            val sortedList = itemSalesMap.toList().sortedByDescending { it.second.second }
            val locale = Locale.getDefault()

            for ((name, pair) in sortedList) {
                val units = pair.first
                val rev = pair.second
                val pct = if (grandTotal > 0) (rev / grandTotal) * 100 else 0.0

                val itemTv = TextView(requireContext()).apply {
                    text = "• $name\n  Units Sold: $units | Revenue: PKR ${String.format(locale, "%.2f", rev)} (${String.format(locale, "%.1f", pct)}% of sales)"
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                    setTextColor(requireContext().getColor(R.color.main_text))
                    setPadding(0, 4, 0, 4)
                }
                binding.topSellersContainer.addView(itemTv)
            }
        }
    }

    private fun updateExpensesUI(expenses: List<Expense>) {
        binding.expensesContainer.removeAllViews()
        val locale = Locale.getDefault()

        if (expenses.isEmpty()) {
            val emptyTv = TextView(requireContext()).apply {
                text = "No recorded operational expenses."
                setTextColor(requireContext().getColor(R.color.muted_text))
            }
            binding.expensesContainer.addView(emptyTv)
        } else {
            for (exp in expenses) {
                val expTv = TextView(requireContext()).apply {
                    text = "• [${exp.category}] ${exp.description}\n  Amount: PKR ${String.format(locale, "%.2f", exp.amount)} (Vendor: ${exp.vendorName.ifEmpty { "N/A" }})"
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                    setTextColor(requireContext().getColor(R.color.main_text))
                    setPadding(0, 4, 0, 4)
                }
                binding.expensesContainer.addView(expTv)
            }
        }
    }

    private fun updateVendorsUI(vendors: List<Vendor>) {
        binding.vendorsContainer.removeAllViews()
        val locale = Locale.getDefault()

        if (vendors.isEmpty()) {
            val emptyTv = TextView(requireContext()).apply {
                text = "No vendor profiles registered."
                setTextColor(requireContext().getColor(R.color.muted_text))
            }
            binding.vendorsContainer.addView(emptyTv)
        } else {
            for (v in vendors) {
                val vendorLayout = LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.VERTICAL
                    val p = (8 * resources.displayMetrics.density).toInt()
                    setPadding(0, p, 0, p)
                }

                val titleTv = TextView(requireContext()).apply {
                    text = "${v.vendorName} (${v.contactInfo})"
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                    setTextColor(requireContext().getColor(R.color.main_text))
                }

                val detailsTv = TextView(requireContext()).apply {
                    text = "Total Payable: PKR ${String.format(locale, "%.2f", v.totalPayable)} | Paid: PKR ${String.format(locale, "%.2f", v.amountPaid)}\nRemaining Balance: PKR ${String.format(locale, "%.2f", v.remainingBalance)}"
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                    setTextColor(if (v.remainingBalance > 0) requireContext().getColor(R.color.cafe_error) else requireContext().getColor(R.color.cafe_primary))
                }

                val payBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = "Record Vendor Payment"
                    textSize = 11f
                    setOnClickListener {
                        showRecordVendorPaymentDialog(v)
                    }
                }

                vendorLayout.addView(titleTv)
                vendorLayout.addView(detailsTv)
                vendorLayout.addView(payBtn)

                val divider = View(requireContext()).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                        setMargins(0, (6 * resources.displayMetrics.density).toInt(), 0, 0)
                    }
                    setBackgroundColor(requireContext().getColor(R.color.input_background))
                }

                binding.vendorsContainer.addView(vendorLayout)
                binding.vendorsContainer.addView(divider)
            }
        }
    }

    private fun updateSalariesUI(salaries: List<SalaryRecord>) {
        binding.salariesContainer.removeAllViews()
        val locale = Locale.getDefault()

        for (sal in salaries) {
            val rowLayout = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                val p = (8 * resources.displayMetrics.density).toInt()
                setPadding(0, p, 0, p)
            }

            val infoTv = TextView(requireContext()).apply {
                text = "${sal.employeeName} (${sal.designation.ifEmpty { sal.role.uppercase() }})\nMonthly: PKR ${String.format(locale, "%.2f", sal.monthlySalary)} | Paid: PKR ${String.format(locale, "%.2f", sal.amountPaid)} • [${sal.status.uppercase()}]"
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                setTextColor(requireContext().getColor(R.color.main_text))
            }

            val paySalaryBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = "Record Salary Payment"
                textSize = 10f
                val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = 4
                }
                layoutParams = params
                setOnClickListener {
                    showRecordSalaryPaymentDialog(sal)
                }
            }

            rowLayout.addView(infoTv)
            rowLayout.addView(paySalaryBtn)

            val divider = View(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                    setMargins(0, 4, 0, 4)
                }
                setBackgroundColor(requireContext().getColor(R.color.input_background))
            }

            binding.salariesContainer.addView(rowLayout)
            binding.salariesContainer.addView(divider)
        }
    }

    private fun updateAttendanceUI(attendance: List<AttendanceRecord>) {
        binding.attendanceContainer.removeAllViews()

        if (attendance.isEmpty()) {
            val emptyTv = TextView(requireContext()).apply {
                text = "No employee attendance records found."
                setTextColor(requireContext().getColor(R.color.muted_text))
            }
            binding.attendanceContainer.addView(emptyTv)
        } else {
            for (att in attendance.take(10)) {
                val attTv = TextView(requireContext()).apply {
                    text = "• ${att.date}: ${att.userName} (${att.role.uppercase()}) ➔ Status: ${att.status.uppercase()} at ${att.timeIn}"
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                    setTextColor(requireContext().getColor(R.color.muted_text))
                    setPadding(0, 4, 0, 4)
                }
                binding.attendanceContainer.addView(attTv)
            }
        }
    }

    private fun updateActivityMonitorUI(logs: List<Map<String, Any>>) {
        binding.activityMonitorContainer.removeAllViews()

        if (logs.isEmpty()) {
            val emptyTv = TextView(requireContext()).apply {
                text = "No employee activities recorded."
                setTextColor(requireContext().getColor(R.color.muted_text))
            }
            binding.activityMonitorContainer.addView(emptyTv)
        } else {
            val sdf = SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone("Asia/Karachi") }
            for (log in logs.take(12)) {
                val actor = log["actorName"] as? String ?: "Staff"
                val role = log["role"] as? String ?: "staff"
                val details = log["details"] as? String ?: ""
                val ts = (log["timestamp"] as? Long) ?: System.currentTimeMillis()

                val logTv = TextView(requireContext()).apply {
                    text = "• [${role.uppercase()}] $actor: $details at ${sdf.format(Date(ts))}"
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                    setTextColor(requireContext().getColor(R.color.main_text))
                    setPadding(0, 4, 0, 4)
                }
                binding.activityMonitorContainer.addView(logTv)
            }
        }
    }

    private fun showAutomatedReportDialog() {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val p = (16 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }

        val typeSpinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                arrayOf("Daily", "Monthly", "Yearly")
            )
        }

        val keyEt = EditText(requireContext()).apply {
            hint = "Target Key (e.g. 2025-05-20, 2025-05, or 2025)"
            setText(SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone("Asia/Karachi") }.format(Date()))
            inputType = InputType.TYPE_CLASS_TEXT
        }

        layout.addView(TextView(requireContext()).apply { text = "Select Report Timeframe:"; setPadding(0, 0, 0, 4) })
        layout.addView(typeSpinner)
        layout.addView(keyEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Generate Automated Business Report (CSV)")
            .setView(layout)
            .setPositiveButton("Export CSV") { dialog, _ ->
                val type = typeSpinner.selectedItem.toString()
                val key = keyEt.text.toString().trim()
                if (key.isEmpty()) {
                    Toast.makeText(requireContext(), "Please enter a valid target key", Toast.LENGTH_SHORT).show()
                } else {
                    try {
                        val file = BusinessReportGenerator.exportAutomatedBusinessReport(
                            context = requireContext(),
                            timeframeType = type,
                            targetKey = key,
                            orders = currentOrders,
                            expenses = currentExpenses,
                            inventory = currentInventory,
                            vendors = currentVendors
                        )
                        Toast.makeText(requireContext(), "Exported Automated Report: ${file.name}", Toast.LENGTH_LONG).show()
                    } catch (e: Exception) {
                        Toast.makeText(requireContext(), "Export failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun showRecordSalaryPaymentDialog(salary: SalaryRecord) {
        val input = EditText(requireContext()).apply {
            hint = "Payment Amount in PKR (e.g. 20000.0)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            val p = (16 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Record Salary Payment for ${salary.employeeName}")
            .setMessage("Monthly Salary: PKR ${String.format(Locale.getDefault(), "%.2f", salary.monthlySalary)} | Remaining: PKR ${String.format(Locale.getDefault(), "%.2f", salary.remainingBalance)}")
            .setView(input)
            .setPositiveButton("Record Payment") { dialog, _ ->
                val payAmt = input.text.toString().toDoubleOrNull() ?: 0.0
                if (payAmt <= 0.0) {
                    Toast.makeText(requireContext(), "Please enter a valid payment amount", Toast.LENGTH_SHORT).show()
                } else {
                    DashboardRepository.recordSalaryPayment(
                        salaryId = salary.id,
                        paymentAmount = payAmt,
                        note = "Owner Payroll Disbursement",
                        onSuccess = {
                            Toast.makeText(requireContext(), "Paid PKR $payAmt to ${salary.employeeName}", Toast.LENGTH_SHORT).show()
                        },
                        onFailure = { errorMsg ->
                            Toast.makeText(requireContext(), "Error: $errorMsg", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun showRecordExpenseDialog() {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val p = (16 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }

        val categorySpinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                arrayOf(
                    "Electricity bill",
                    "Gas bill",
                    "Water bill",
                    "Internet bill",
                    "Employee salaries",
                    "Raw material purchases",
                    "Vendor payments",
                    "Maintenance",
                    "Miscellaneous expenses"
                )
            )
        }

        val amountEt = EditText(requireContext()).apply {
            hint = "Expense Amount in PKR (e.g. 5000.0)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        val descEt = EditText(requireContext()).apply {
            hint = "Expense Description / Details"
            inputType = InputType.TYPE_CLASS_TEXT
        }

        val vendorEt = EditText(requireContext()).apply {
            hint = "Vendor / Service Provider Name"
            inputType = InputType.TYPE_CLASS_TEXT
        }

        layout.addView(TextView(requireContext()).apply { text = "Select Category:"; setPadding(0, 0, 0, 4) })
        layout.addView(categorySpinner)
        layout.addView(amountEt)
        layout.addView(descEt)
        layout.addView(vendorEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Record Operational Expense")
            .setView(layout)
            .setPositiveButton("Record Expense") { dialog, _ ->
                val category = categorySpinner.selectedItem.toString()
                val amount = amountEt.text.toString().toDoubleOrNull() ?: 0.0
                val desc = descEt.text.toString().trim()
                val vendor = vendorEt.text.toString().trim()

                if (amount <= 0.0 || desc.isEmpty()) {
                    Toast.makeText(requireContext(), "Please enter valid amount and description", Toast.LENGTH_SHORT).show()
                } else {
                    val exp = Expense(
                        category = category,
                        description = desc,
                        amount = amount,
                        vendorName = vendor,
                        dateRecorded = System.currentTimeMillis()
                    )
                    DashboardRepository.addExpense(exp, onSuccess = {
                        Toast.makeText(requireContext(), "Recorded expense PKR $amount", Toast.LENGTH_SHORT).show()
                    }, onFailure = { errorMsg ->
                        Toast.makeText(requireContext(), "Error: $errorMsg", Toast.LENGTH_SHORT).show()
                    })
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun showAddVendorDialog() {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val p = (16 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }

        val nameEt = EditText(requireContext()).apply {
            hint = "Vendor Name (e.g. Lahore Dairy Co.)"
            inputType = InputType.TYPE_CLASS_TEXT
        }

        val contactEt = EditText(requireContext()).apply {
            hint = "Contact Info / Phone Number"
            inputType = InputType.TYPE_CLASS_PHONE
        }

        val payableEt = EditText(requireContext()).apply {
            hint = "Total Payable Amount (PKR)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        val paidEt = EditText(requireContext()).apply {
            hint = "Amount Already Paid (PKR)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        layout.addView(nameEt)
        layout.addView(contactEt)
        layout.addView(payableEt)
        layout.addView(paidEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Add Vendor Profile")
            .setView(layout)
            .setPositiveButton("Save Vendor") { dialog, _ ->
                val name = nameEt.text.toString().trim()
                val contact = contactEt.text.toString().trim()
                val payable = payableEt.text.toString().toDoubleOrNull() ?: 0.0
                val paid = paidEt.text.toString().toDoubleOrNull() ?: 0.0

                if (name.isEmpty()) {
                    Toast.makeText(requireContext(), "Please enter vendor name", Toast.LENGTH_SHORT).show()
                } else {
                    val vendor = Vendor(
                        vendorName = name,
                        contactInfo = contact,
                        totalPayable = payable,
                        amountPaid = paid,
                        remainingBalance = (payable - paid).coerceAtLeast(0.0)
                    )
                    DashboardRepository.saveVendor(vendor, onSuccess = {
                        Toast.makeText(requireContext(), "Saved Vendor profile for $name", Toast.LENGTH_SHORT).show()
                    }, onFailure = { errorMsg ->
                        Toast.makeText(requireContext(), "Error: $errorMsg", Toast.LENGTH_SHORT).show()
                    })
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun showRecordVendorPaymentDialog(vendor: Vendor) {
        val input = EditText(requireContext()).apply {
            hint = "Payment Amount in PKR (e.g. 10000.0)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            val p = (16 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Record Payment for ${vendor.vendorName}")
            .setMessage("Remaining Outstanding Balance: PKR ${String.format(Locale.getDefault(), "%.2f", vendor.remainingBalance)}")
            .setView(input)
            .setPositiveButton("Record Payment") { dialog, _ ->
                val payAmt = input.text.toString().toDoubleOrNull() ?: 0.0
                if (payAmt <= 0.0) {
                    Toast.makeText(requireContext(), "Please enter a valid payment amount", Toast.LENGTH_SHORT).show()
                } else {
                    DashboardRepository.recordVendorPayment(
                        vendorId = vendor.id,
                        paymentAmount = payAmt,
                        note = "Owner Payment Record",
                        onSuccess = {
                            Toast.makeText(requireContext(), "Payment of PKR $payAmt recorded for ${vendor.vendorName}", Toast.LENGTH_SHORT).show()
                        },
                        onFailure = { errorMsg ->
                            Toast.makeText(requireContext(), "Error: $errorMsg", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun loadStaffList() {
        AuthManager.db.collection("users")
            .whereIn("role", listOf("manager", "cashier", "kitchen", "owner"))
            .get()
            .addOnSuccessListener { querySnapshot ->
                if (!isAdded) return@addOnSuccessListener
                binding.staffContainer.removeAllViews()
                val staffList = querySnapshot.documents.mapNotNull { it.toObject(User::class.java) }

                if (staffList.isEmpty()) {
                    val emptyTv = TextView(requireContext()).apply {
                        text = "No employee accounts found."
                        setTextColor(requireContext().getColor(R.color.muted_text))
                    }
                    binding.staffContainer.addView(emptyTv)
                } else {
                    for (staff in staffList) {
                        addStaffItemView(staff)
                    }
                }
            }
            .addOnFailureListener { e ->
                if (!isAdded) return@addOnFailureListener
                Toast.makeText(requireContext(), "Error loading staff: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun addStaffItemView(staff: User) {
        val itemLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val paddingPx = (12 * resources.displayMetrics.density).toInt()
            setPadding(0, paddingPx, 0, paddingPx)
        }

        val nameRoleTv = TextView(requireContext()).apply {
            val designationText = if (staff.role.lowercase() == "kitchen" && staff.kitchenDesignation.isNotEmpty()) {
                " (${staff.kitchenDesignation})"
            } else ""
            text = "${staff.name} [${staff.role.uppercase()}$designationText]"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            setTextColor(requireContext().getColor(R.color.main_text))
        }

        val emailStatusTv = TextView(requireContext()).apply {
            text = "${staff.email} • Status: ${staff.accountStatus.uppercase()}"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
            setTextColor(requireContext().getColor(R.color.muted_text))
        }

        val buttonContainer = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            val marginTopPx = (8 * resources.displayMetrics.density).toInt()
            setPadding(0, marginTopPx, 0, 0)
        }

        val toggleBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            val isActive = staff.accountStatus.lowercase() == "active"
            text = if (isActive) "Deactivate" else "Activate"
            textSize = 12f
            setOnClickListener {
                AuthManager.updateEmployeeStatus(staff.uid, !isActive, onSuccess = {
                    Toast.makeText(requireContext(), "Status updated for ${staff.name}", Toast.LENGTH_SHORT).show()
                    loadStaffList()
                }, onFailure = { errorMsg ->
                    Toast.makeText(requireContext(), "Update failed: $errorMsg", Toast.LENGTH_SHORT).show()
                })
            }
        }

        val resetPasswordBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Reset Password"
            textSize = 12f
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = (12 * resources.displayMetrics.density).toInt()
            }
            layoutParams = params
            setOnClickListener {
                AuthManager.resetEmployeePassword(staff.email, onSuccess = {
                    Toast.makeText(requireContext(), "Reset email sent to ${staff.email}", Toast.LENGTH_LONG).show()
                }, onFailure = { errorMsg ->
                    Toast.makeText(requireContext(), "Reset failed: $errorMsg", Toast.LENGTH_SHORT).show()
                })
            }
        }

        buttonContainer.addView(toggleBtn)
        buttonContainer.addView(resetPasswordBtn)

        itemLayout.addView(nameRoleTv)
        itemLayout.addView(emailStatusTv)
        itemLayout.addView(buttonContainer)

        val divider = View(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                setMargins(0, (8 * resources.displayMetrics.density).toInt(), 0, 0)
            }
            setBackgroundColor(requireContext().getColor(R.color.input_background))
        }

        binding.staffContainer.addView(itemLayout)
        binding.staffContainer.addView(divider)
    }

    private fun showAddEmployeeDialog() {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val p = (16 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }

        val nameEt = EditText(requireContext()).apply {
            hint = "Employee Full Name"
            inputType = InputType.TYPE_TEXT_VARIATION_PERSON_NAME
        }

        val emailEt = EditText(requireContext()).apply {
            hint = "Employee Email Address"
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        }

        val passwordEt = EditText(requireContext()).apply {
            hint = "Initial Password (min 6 chars)"
            inputType = InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        val roleSpinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                arrayOf("Manager", "Cashier", "Kitchen")
            )
        }

        val kitchenEt = EditText(requireContext()).apply {
            hint = "Kitchen Designation (e.g. Head Chef, Barista)"
            inputType = InputType.TYPE_CLASS_TEXT
        }

        layout.addView(nameEt)
        layout.addView(emailEt)
        layout.addView(passwordEt)
        layout.addView(TextView(requireContext()).apply { text = "Select Role:"; setPadding(0, 12, 0, 4) })
        layout.addView(roleSpinner)
        layout.addView(kitchenEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Add New Employee")
            .setView(layout)
            .setPositiveButton("Create Account") { dialog, _ ->
                val name = nameEt.text.toString().trim()
                val email = emailEt.text.toString().trim()
                val password = passwordEt.text.toString().trim()
                val role = roleSpinner.selectedItem.toString().lowercase()
                val kitchenDesig = kitchenEt.text.toString().trim()

                if (name.isEmpty() || email.isEmpty() || password.length < 6) {
                    Toast.makeText(requireContext(), "Please fill in all fields (password min 6 chars)", Toast.LENGTH_SHORT).show()
                } else {
                    AuthManager.createEmployeeAccount(
                        name = name,
                        email = email,
                        password = password,
                        role = role,
                        kitchenDesignation = kitchenDesig,
                        onSuccess = {
                            Toast.makeText(requireContext(), "Employee profile created for $name", Toast.LENGTH_SHORT).show()
                            loadStaffList()
                        },
                        onFailure = { errorMsg ->
                            Toast.makeText(requireContext(), "Error: $errorMsg", Toast.LENGTH_LONG).show()
                        }
                    )
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun showAddEditFoodItemDialog() {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val p = (16 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }

        val nameEt = EditText(requireContext()).apply {
            hint = "Food Item Name"
            inputType = InputType.TYPE_CLASS_TEXT
        }

        val categorySpinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(
                requireContext(),
                android.R.layout.simple_spinner_dropdown_item,
                arrayOf(
                    "Tea and Coffee",
                    "Breakfast",
                    "Sandwiches",
                    "Burgers",
                    "Snacks",
                    "Desserts",
                    "Cold Drinks",
                    "Special Items"
                )
            )
        }

        val priceEt = EditText(requireContext()).apply {
            hint = "Price in PKR (e.g. 250.0)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        val descEt = EditText(requireContext()).apply {
            hint = "Short Description"
            inputType = InputType.TYPE_CLASS_TEXT
        }

        val ingredientsEt = EditText(requireContext()).apply {
            hint = "Ingredients (comma separated)"
            inputType = InputType.TYPE_CLASS_TEXT
        }

        layout.addView(nameEt)
        layout.addView(TextView(requireContext()).apply { text = "Select Category:"; setPadding(0, 12, 0, 4) })
        layout.addView(categorySpinner)
        layout.addView(priceEt)
        layout.addView(descEt)
        layout.addView(ingredientsEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Add / Edit Café Food Item")
            .setView(layout)
            .setPositiveButton("Save to Firestore") { dialog, _ ->
                val name = nameEt.text.toString().trim()
                val category = categorySpinner.selectedItem.toString()
                val price = priceEt.text.toString().toDoubleOrNull() ?: 0.0
                val desc = descEt.text.toString().trim()
                val ingredients = ingredientsEt.text.toString().trim()

                if (name.isEmpty() || price <= 0.0) {
                    Toast.makeText(requireContext(), "Please enter a valid item name and price", Toast.LENGTH_SHORT).show()
                } else {
                    val newItem = MenuItem(
                        name = name,
                        category = category,
                        price = price,
                        description = desc,
                        ingredients = ingredients,
                        imageResName = "ic_food_chai",
                        is3dAvailable = true,
                        isAvailable = true
                    )
                    DashboardRepository.saveMenuItem(newItem, onSuccess = {
                        Toast.makeText(requireContext(), "Saved '$name' to Cafe Menu!", Toast.LENGTH_SHORT).show()
                    }, onFailure = { errorMsg ->
                        Toast.makeText(requireContext(), "Failed to save item: $errorMsg", Toast.LENGTH_LONG).show()
                    })
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        ordersListener?.remove()
        expensesListener?.remove()
        vendorsListener?.remove()
        salariesListener?.remove()
        attendanceListener?.remove()
        activityLogsListener?.remove()
        inventoryListener?.remove()
        _binding = null
    }
}
