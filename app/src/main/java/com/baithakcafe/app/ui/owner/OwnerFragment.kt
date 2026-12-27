package com.baithakcafe.app.ui.owner

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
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
import com.baithakcafe.app.data.models.NotificationItem
import com.baithakcafe.app.data.models.Order
import com.baithakcafe.app.data.models.SalaryRecord
import com.baithakcafe.app.data.models.User
import com.baithakcafe.app.data.models.Vendor
import com.baithakcafe.app.data.MenuCatalog
import com.baithakcafe.app.data.remote.AuthManager
import com.baithakcafe.app.data.remote.DashboardRepository
import com.baithakcafe.app.databinding.FragmentOwnerBinding
import com.baithakcafe.app.ui.components.CafeUiHelper
import com.baithakcafe.app.utils.BusinessReportGenerator
import com.baithakcafe.app.utils.CsvExporter
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.PercentFormatter
import com.baithakcafe.app.ui.components.Motion
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.firestore.ListenerRegistration
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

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
    private var menuListener: ListenerRegistration? = null
    private var staffListener: ListenerRegistration? = null
    private var notificationsListener: ListenerRegistration? = null

    private var currentUser: User? = null
    private var selectedSection: String = "Overview"
    private var chartsAnimatedOnce = false
    private var selectedTimeframe: String = "All Time" // Today, This Month, This Year, All Time
    private var selectedMonthCal: Calendar = Calendar.getInstance(DashboardRepository.karachiTz)

    private val currentOrders = mutableListOf<Order>()
    private val currentExpenses = mutableListOf<Expense>()
    private val currentVendors = mutableListOf<Vendor>()
    private val currentSalaries = mutableListOf<SalaryRecord>()
    private val currentAttendance = mutableListOf<AttendanceRecord>()
    private val currentInventory = mutableListOf<InventoryItem>()
    private val currentMenu = mutableListOf<MenuItem>()
    private val currentStaff = mutableListOf<User>()
    private val currentNotifications = mutableListOf<NotificationItem>()

    private val iconOptions = MenuCatalog.iconOptions
    private var menuCategory = MenuCatalog.categories.first()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentOwnerBinding.bind(view)
        if (savedInstanceState == null) Motion.enterDashboard(binding.root)

        binding.headerDateTv.text = "Baithak Café • ${DashboardRepository.formatKarachiTime(System.currentTimeMillis(), "EEE, dd MMM yyyy")}"
        updateSelectedMonthLabel()
        setupSectionFilters()
        applySectionVisibility()
        setupTimeframeFilters()
        bindClickListeners()

        AuthManager.verifyRole(
            allowedRoles = listOf("owner"),
            onAuthorized = { user ->
                if (!isAdded || _binding == null) return@verifyRole
                currentUser = user
                setupOwnerUI(user)
                listenToAllData(user)
            },
            onUnauthorized = { errorMsg ->
                if (!isAdded) return@verifyRole
                Toast.makeText(requireContext(), errorMsg, Toast.LENGTH_LONG).show()
                findNavController().popBackStack(R.id.customerFragment, false)
            }
        )
    }

    private fun bindClickListeners() {
        // Quick portal switcher
        binding.openManagerBtn.setOnClickListener { findNavController().navigate(R.id.action_owner_to_manager) }
        binding.openCashierBtn.setOnClickListener { findNavController().navigate(R.id.action_owner_to_cashier) }
        binding.openKitchenBtn.setOnClickListener { findNavController().navigate(R.id.action_owner_to_kitchen) }
        binding.openCustomerBtn.setOnClickListener { findNavController().popBackStack(R.id.customerFragment, false) }

        // Notifications
        binding.markAllReadBtn.setOnClickListener {
            DashboardRepository.markAllNotificationsRead(currentNotifications)
            Toast.makeText(requireContext(), "All notifications marked as read", Toast.LENGTH_SHORT).show()
        }

        // Menu
        binding.addFoodItemBtn.setOnClickListener { showAddEditFoodItemDialog(null) }

        // Expenses
        binding.recordExpenseBtn.setOnClickListener { showAddEditExpenseDialog(null) }

        // Vendors
        binding.addVendorBtn.setOnClickListener { showAddEditVendorDialog(null) }

        // Salaries & month switcher
        binding.prevMonthBtn.setOnClickListener {
            selectedMonthCal.add(Calendar.MONTH, -1)
            updateSelectedMonthLabel()
            attachSalariesListener()
        }
        binding.nextMonthBtn.setOnClickListener {
            selectedMonthCal.add(Calendar.MONTH, 1)
            updateSelectedMonthLabel()
            attachSalariesListener()
        }
        binding.addSalaryBtn.setOnClickListener { showAddEditSalaryDialog(null) }

        // Attendance
        binding.markAttendanceBtn.setOnClickListener { showMarkAttendanceDialog() }

        // CSV Exports
        binding.exportAutomatedReportBtn.setOnClickListener { showAutomatedReportDialog() }
        binding.exportRevenueCsvBtn.setOnClickListener {
            exportAndOfferShare {
                CsvExporter.exportRevenueReport(requireContext(), filterOrdersByTimeframe(currentOrders), safeTimeframeSlug())
            }
        }
        binding.exportBestSellersCsvBtn.setOnClickListener {
            exportAndOfferShare {
                CsvExporter.exportBestSellersReport(requireContext(), filterOrdersByTimeframe(currentOrders), safeTimeframeSlug())
            }
        }
        binding.exportExpensesCsvBtn.setOnClickListener {
            exportAndOfferShare {
                CsvExporter.exportExpensesReport(requireContext(), filterExpensesByTimeframe(currentExpenses))
            }
        }
        binding.exportVendorsCsvBtn.setOnClickListener {
            exportAndOfferShare {
                CsvExporter.exportVendorPaymentsReport(requireContext(), currentVendors)
            }
        }
        binding.exportPnlCsvBtn.setOnClickListener {
            val filteredOrd = filterOrdersByTimeframe(currentOrders).filter { it.paymentStatus.equals("Verified", ignoreCase = true) }
            val filteredExp = filterExpensesByTimeframe(currentExpenses)
            val totalRev = filteredOrd.sumOf { it.totalAmount }
            val totalExp = filteredExp.sumOf { it.amount }
            exportAndOfferShare {
                CsvExporter.exportProfitAndLossReport(requireContext(), totalRev, totalExp, totalRev - totalExp, safeTimeframeSlug())
            }
        }

        // Staff & seed
        binding.addEmployeeButton.setOnClickListener { showAddEmployeeDialog() }
        binding.teamLoginsButton.setOnClickListener { showTeamLoginsDialog() }
        binding.seedDataButton.setOnClickListener {
            binding.seedDataButton.isEnabled = false
            DashboardRepository.seedDefaultDataIfEmpty {
                if (isAdded && _binding != null) {
                    binding.seedDataButton.isEnabled = true
                    Toast.makeText(
                        requireContext(),
                        "Sample staff, inventory, vendors and salaries are ready",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

        binding.logoutButton.setOnClickListener {
            AuthManager.logout()
            Toast.makeText(requireContext(), "Logged out successfully", Toast.LENGTH_SHORT).show()
            findNavController().popBackStack(R.id.customerFragment, false)
        }
    }

    private fun setupOwnerUI(user: User) {
        binding.welcomeTextView.text = getString(R.string.welcome_format, user.name.ifEmpty { "Owner" })
        binding.emailTextView.text = user.email
        binding.roleTextView.text = "Owner"
    }

    private fun selectedMonthKey(): String {
        return SimpleDateFormat("yyyy-MM", Locale.US).apply {
            timeZone = DashboardRepository.karachiTz
        }.format(selectedMonthCal.time)
    }

    private fun updateSelectedMonthLabel() {
        val display = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).apply {
            timeZone = DashboardRepository.karachiTz
        }.format(selectedMonthCal.time)
        binding.selectedMonthTv.text = "$display (${selectedMonthKey()})"
    }

    private fun setupTimeframeFilters() {
        binding.timeframeFilterContainer.removeAllViews()
        val options = listOf("Today", "This Month", "This Year", "All Time")
        for (option in options) {
            val isSelected = option == selectedTimeframe
            val btn = MaterialButton(
                requireContext(),
                null,
                if (isSelected) com.google.android.material.R.attr.materialButtonStyle
                else com.google.android.material.R.attr.materialButtonOutlinedStyle
            ).apply {
                text = option
                textSize = 12f
                isAllCaps = false
                insetTop = 0
                insetBottom = 0
                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(34)
                ).apply {
                    marginEnd = dp(8)
                }
                layoutParams = params
                if (isSelected) {
                    setBackgroundColor(requireContext().getColor(R.color.cafe_primary))
                    setTextColor(requireContext().getColor(R.color.cafe_on_primary))
                } else {
                    setTextColor(requireContext().getColor(R.color.main_text))
                }
                setOnClickListener {
                    selectedTimeframe = option
                    setupTimeframeFilters()
                    recalculateFinancials()
                }
            }
            binding.timeframeFilterContainer.addView(btn)
        }
    }

    private fun setupSectionFilters() {
        binding.sectionFilterContainer.removeAllViews()
        val sections = listOf("Overview", "Finance", "Operations", "Team", "All")
        for (section in sections) {
            val isSelected = section == selectedSection
            val btn = MaterialButton(
                requireContext(),
                null,
                if (isSelected) com.google.android.material.R.attr.materialButtonStyle
                else com.google.android.material.R.attr.materialButtonOutlinedStyle
            ).apply {
                text = section
                textSize = 12f
                isAllCaps = false
                insetTop = 0
                insetBottom = 0
                cornerRadius = dp(100)
                minWidth = 0
                setPadding(dp(14), 0, dp(14), 0)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(34)
                ).apply {
                    marginEnd = dp(8)
                }
                if (isSelected) {
                    setBackgroundColor(requireContext().getColor(R.color.cafe_primary))
                    setTextColor(requireContext().getColor(R.color.cafe_on_primary))
                } else {
                    setBackgroundColor(requireContext().getColor(R.color.card_background))
                    strokeColor = android.content.res.ColorStateList.valueOf(requireContext().getColor(R.color.border_subtle))
                    setTextColor(requireContext().getColor(R.color.main_text))
                }
                setOnClickListener {
                    selectedSection = section
                    setupSectionFilters()
                    applySectionVisibility()
                    Motion.enterDashboard(binding.root)
                }
            }
            binding.sectionFilterContainer.addView(btn)
        }
    }

    private fun applySectionVisibility() {
        val showAll = selectedSection == "All"
        val showOverview = showAll || selectedSection == "Overview"
        val showFinance = showAll || selectedSection == "Finance"
        val showOps = showAll || selectedSection == "Operations"
        val showTeam = showAll || selectedSection == "Team"

        binding.userCard.visibility = if (showOverview) View.VISIBLE else View.GONE
        binding.liveOpsCard.visibility = if (showOverview) View.VISIBLE else View.GONE
        binding.notificationsCard.visibility = if (showOverview) View.VISIBLE else View.GONE

        binding.financialCard.visibility = if (showFinance) View.VISIBLE else View.GONE
        binding.chartsCard.visibility = if (showFinance) View.VISIBLE else View.GONE
        binding.topSellersCard.visibility = if (showFinance) View.VISIBLE else View.GONE
        binding.csvReportsCard.visibility = if (showFinance) View.VISIBLE else View.GONE

        binding.menuManagementCard.visibility = if (showOps) View.VISIBLE else View.GONE
        binding.expenseCard.visibility = if (showOps) View.VISIBLE else View.GONE
        binding.vendorCard.visibility = if (showOps) View.VISIBLE else View.GONE

        binding.salaryCard.visibility = if (showTeam) View.VISIBLE else View.GONE
        binding.attendanceCard.visibility = if (showTeam) View.VISIBLE else View.GONE
        binding.activityMonitorCard.visibility = if (showTeam) View.VISIBLE else View.GONE
        binding.employeeCard.visibility = if (showTeam) View.VISIBLE else View.GONE
    }

    private fun listenToAllData(user: User) {
        ordersListener = DashboardRepository.observeOrders { orders ->
            if (!isAdded || _binding == null) return@observeOrders
            currentOrders.clear()
            currentOrders.addAll(orders)
            updateLiveOpsSnapshot()
            recalculateFinancials()
        }

        expensesListener = DashboardRepository.observeExpenses { expenses ->
            if (!isAdded || _binding == null) return@observeExpenses
            currentExpenses.clear()
            currentExpenses.addAll(expenses)
            updateExpensesUI(expenses)
            recalculateFinancials()
        }

        vendorsListener = DashboardRepository.observeVendors { vendors ->
            if (!isAdded || _binding == null) return@observeVendors
            currentVendors.clear()
            currentVendors.addAll(vendors)
            updateVendorsUI(vendors)
            recalculateFinancials()
        }

        attachSalariesListener()

        attendanceListener = DashboardRepository.observeAllAttendance { attendance ->
            if (!isAdded || _binding == null) return@observeAllAttendance
            currentAttendance.clear()
            currentAttendance.addAll(attendance)
            updateLiveOpsSnapshot()
            updateAttendanceUI(attendance)
        }

        activityLogsListener = DashboardRepository.observeActivityLogs { logs ->
            if (!isAdded || _binding == null) return@observeActivityLogs
            updateActivityMonitorUI(logs)
        }

        inventoryListener = DashboardRepository.observeInventory { inv ->
            if (!isAdded || _binding == null) return@observeInventory
            currentInventory.clear()
            currentInventory.addAll(inv)
            updateLiveOpsSnapshot()
        }

        menuListener = DashboardRepository.observeMenuItems { items ->
            if (!isAdded || _binding == null) return@observeMenuItems
            currentMenu.clear()
            currentMenu.addAll(items)
            updateMenuManagementUI(items)
        }

        staffListener = AuthManager.observeStaffList { staff ->
            if (!isAdded || _binding == null) return@observeStaffList
            currentStaff.clear()
            currentStaff.addAll(staff)
            updateStaffUI(staff)
        }

        notificationsListener = DashboardRepository.observeNotifications("owner", user.uid) { notifs ->
            if (!isAdded || _binding == null) return@observeNotifications
            currentNotifications.clear()
            currentNotifications.addAll(notifs)
            updateNotificationsUI(notifs)
        }
    }

    private fun attachSalariesListener() {
        salariesListener?.remove()
        salariesListener = DashboardRepository.observeSalaries(selectedMonthKey()) { salaries ->
            if (!isAdded || _binding == null) return@observeSalaries
            currentSalaries.clear()
            currentSalaries.addAll(salaries)
            updateSalariesUI(salaries)
            recalculateFinancials()
        }
    }

    private fun safeTimeframeSlug(): String = selectedTimeframe.replace(" ", "")

    private fun filterOrdersByTimeframe(orders: List<Order>): List<Order> {
        val today = DashboardRepository.todayDateKey()
        val month = DashboardRepository.currentMonthKey()
        val year = DashboardRepository.currentYearKey()
        return when (selectedTimeframe) {
            "Today" -> orders.filter { DashboardRepository.dateKeyFor(it.createdAt) == today }
            "This Month" -> orders.filter { DashboardRepository.monthKeyFor(it.createdAt) == month }
            "This Year" -> orders.filter { DashboardRepository.yearKeyFor(it.createdAt) == year }
            else -> orders
        }
    }

    private fun filterExpensesByTimeframe(expenses: List<Expense>): List<Expense> {
        val today = DashboardRepository.todayDateKey()
        val month = DashboardRepository.currentMonthKey()
        val year = DashboardRepository.currentYearKey()
        return when (selectedTimeframe) {
            "Today" -> expenses.filter { DashboardRepository.dateKeyFor(it.dateRecorded) == today }
            "This Month" -> expenses.filter { DashboardRepository.monthKeyFor(it.dateRecorded) == month }
            "This Year" -> expenses.filter { DashboardRepository.yearKeyFor(it.dateRecorded) == year }
            else -> expenses
        }
    }

    private fun updateLiveOpsSnapshot() {
        val activeOrders = currentOrders.count {
            !it.orderStatus.equals("Completed", ignoreCase = true) &&
                !it.orderStatus.equals("Cancelled", ignoreCase = true)
        }
        val pendingPayments = currentOrders.count {
            !it.paymentStatus.equals("Verified", ignoreCase = true) &&
                !it.paymentStatus.equals("Rejected", ignoreCase = true) &&
                !it.orderStatus.equals("Cancelled", ignoreCase = true)
        }
        val lowStockItems = currentInventory.filter { it.stockQuantity <= it.reorderLevel }
        val today = DashboardRepository.todayDateKey()
        val presentToday = currentAttendance.count {
            it.date == today && (it.status.equals("Present", ignoreCase = true) || it.status.equals("Late", ignoreCase = true))
        }

        Motion.countTo(binding.kpiActiveOrdersTv, activeOrders)
        Motion.countTo(binding.kpiPendingPaymentsTv, pendingPayments)
        Motion.countTo(binding.kpiLowStockTv, lowStockItems.size)
        binding.kpiLowStockTv.setTextColor(
            requireContext().getColor(if (lowStockItems.isEmpty()) R.color.cafe_success else R.color.cafe_error)
        )
        Motion.countTo(binding.kpiStaffPresentTv, presentToday)

        if (currentInventory.isEmpty()) {
            binding.ownerInventoryAlertTv.text = "Inventory: No items yet. Open Team and tap 'Load sample data'."
            binding.ownerInventoryAlertTv.setTextColor(requireContext().getColor(R.color.muted_text))
        } else if (lowStockItems.isNotEmpty()) {
            val preview = lowStockItems.take(4).joinToString(", ") {
                "${it.itemName} (${DashboardRepository.roundQty(it.stockQuantity)} ${it.unit})"
            }
            binding.ownerInventoryAlertTv.text = "Low Stock (${lowStockItems.size}): $preview"
            binding.ownerInventoryAlertTv.setTextColor(requireContext().getColor(R.color.cafe_error))
        } else {
            binding.ownerInventoryAlertTv.text = "All ${currentInventory.size} inventory items are at healthy stock levels."
            binding.ownerInventoryAlertTv.setTextColor(requireContext().getColor(R.color.cafe_success))
        }
    }

    private fun updateNotificationsUI(notifs: List<NotificationItem>) {
        binding.notificationsContainer.removeAllViews()
        val unreadCount = notifs.count { !it.isRead }
        binding.notificationsHeaderTv.text = if (unreadCount > 0) "Alerts & Notifications ($unreadCount new)" else "Alerts & Notifications"

        if (notifs.isEmpty()) {
            binding.notificationsContainer.addView(emptyTextView("No alerts or notifications yet."))
            return
        }

        for (notif in notifs.take(6)) {
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(8), dp(6), dp(8), dp(6))
                setBackgroundColor(
                    if (!notif.isRead) requireContext().getColor(R.color.cafe_gold_soft)
                    else Color.TRANSPARENT
                )
                setOnClickListener {
                    if (!notif.isRead) DashboardRepository.markNotificationRead(notif.id)
                }
            }
            val title = TextView(requireContext()).apply {
                text = "[${notif.type}] ${notif.title}"
                setTextColor(requireContext().getColor(R.color.main_text))
                textSize = 12.5f
                paint.isFakeBoldText = !notif.isRead
            }
            val msg = TextView(requireContext()).apply {
                text = "${notif.message} • ${DashboardRepository.formatKarachiTime(notif.timestamp)}"
                setTextColor(requireContext().getColor(R.color.muted_text))
                textSize = 12f
            }
            row.addView(title)
            row.addView(msg)
            binding.notificationsContainer.addView(row)
            binding.notificationsContainer.addView(thinDivider())
        }
    }

    private fun recalculateFinancials() {
        val today = DashboardRepository.todayDateKey()
        val month = DashboardRepository.currentMonthKey()
        val year = DashboardRepository.currentYearKey()

        val allVerified = currentOrders.filter { it.paymentStatus.equals("Verified", ignoreCase = true) }
        val dailyRev = allVerified.filter { DashboardRepository.dateKeyFor(it.createdAt) == today }.sumOf { it.totalAmount }
        val monthlyRev = allVerified.filter { DashboardRepository.monthKeyFor(it.createdAt) == month }.sumOf { it.totalAmount }
        val yearlyRev = allVerified.filter { DashboardRepository.yearKeyFor(it.createdAt) == year }.sumOf { it.totalAmount }

        binding.dailyRevenueTv.text = formatPkr(dailyRev)
        binding.monthlyRevenueTv.text = formatPkr(monthlyRev)
        binding.yearlyRevenueTv.text = formatPkr(yearlyRev)

        // Filtered timeframe metrics
        val filteredOrders = filterOrdersByTimeframe(currentOrders)
        val filteredVerified = filteredOrders.filter { it.paymentStatus.equals("Verified", ignoreCase = true) }
        val filteredExpenses = filterExpensesByTimeframe(currentExpenses)

        var cashRev = 0.0
        var easypaisaRev = 0.0
        for (ord in filteredVerified) {
            if (ord.paymentMethod.equals("Cash", ignoreCase = true)) cashRev += ord.totalAmount
            else if (ord.paymentMethod.equals("Easypaisa", ignoreCase = true)) easypaisaRev += ord.totalAmount
        }

        val totalRev = cashRev + easypaisaRev
        val totalExp = filteredExpenses.sumOf { it.amount }
        val netProfit = totalRev - totalExp
        val margin = if (totalRev > 0) (netProfit / totalRev) * 100.0 else 0.0
        val avgOrder = if (filteredVerified.isNotEmpty()) totalRev / filteredVerified.size else 0.0

        val pendingReceivables = currentOrders.filter {
            !it.paymentStatus.equals("Verified", ignoreCase = true) &&
                !it.paymentStatus.equals("Rejected", ignoreCase = true) &&
                !it.orderStatus.equals("Cancelled", ignoreCase = true)
        }.sumOf { it.totalAmount }
        val vendorDue = currentVendors.sumOf { it.remainingBalance }
        val salaryDue = currentSalaries.sumOf { it.remainingBalance }

        binding.periodRevenueLabelTv.text = "$selectedTimeframe Revenue:"
        binding.filteredRevenueTv.text = formatPkr(totalRev)
        binding.totalExpensesTv.text = formatPkr(totalExp)

        val profitSign = if (netProfit >= 0) "+" else ""
        binding.netProfitTv.text = "PKR $profitSign${String.format(Locale.US, "%,.2f", netProfit)}"
        binding.netProfitTv.setTextColor(
            requireContext().getColor(if (netProfit >= 0) R.color.cafe_success else R.color.cafe_error)
        )

        binding.financialMetaTv.text = "Verified Orders: ${filteredVerified.size} • Avg Order: ${formatPkr(avgOrder)} • Margin: ${String.format(Locale.US, "%.1f", margin)}%"
        binding.payablesMetaTv.text = "Pending Receivables: ${formatPkr(pendingReceivables)} • Vendor Due: ${formatPkr(vendorDue)} • Unpaid Salaries: ${formatPkr(salaryDue)}"

        setupCharts(cashRev, easypaisaRev, totalExp, netProfit)
        updateTopSellersUI(filteredVerified)
    }

    private fun setupCharts(cashRev: Double, easypaisaRev: Double, totalExp: Double, netProfit: Double) {
        binding.chartsTitleTv.text = "Revenue & Payment Charts ($selectedTimeframe)"
        val totalRev = cashRev + easypaisaRev
        val hasAnyData = totalRev > 0.0 || totalExp > 0.0

        if (!hasAnyData) {
            binding.chartsEmptyTv.visibility = View.VISIBLE
            binding.revenueBarChart.clear()
            binding.revenueBarChart.setNoDataText("No revenue/expense data for $selectedTimeframe")
            binding.paymentPieChart.clear()
            binding.paymentPieChart.setNoDataText("No verified payments yet")
            return
        }

        binding.chartsEmptyTv.visibility = View.GONE

        // Bar chart with clean X-axis labels
        val labels = listOf("Cash", "Easypaisa", "Expenses", "Net P/L")
        val barEntries = listOf(
            BarEntry(0f, cashRev.toFloat()),
            BarEntry(1f, easypaisaRev.toFloat()),
            BarEntry(2f, totalExp.toFloat()),
            BarEntry(3f, netProfit.toFloat())
        )
        val barColors = listOf(
            "#0F5A41".toColorInt(),
            "#1B7A4B".toColorInt(),
            "#C92C62".toColorInt(),
            if (netProfit >= 0) "#F7A81B".toColorInt() else "#C92C62".toColorInt()
        )

        val barDataSet = BarDataSet(barEntries, "Amount (PKR)").apply {
            colors = barColors
            valueTextColor = "#14231D".toColorInt()
            valueTextSize = 10f
        }

        binding.revenueBarChart.apply {
            data = BarData(barDataSet).apply { barWidth = 0.55f }
            description.isEnabled = false
            legend.isEnabled = false
            setFitBars(true)
            axisRight.isEnabled = false
            axisLeft.textColor = "#66786E".toColorInt()
            axisLeft.gridColor = "#E1E9E2".toColorInt()
            xAxis.apply {
                valueFormatter = IndexAxisValueFormatter(labels)
                position = XAxis.XAxisPosition.BOTTOM
                granularity = 1f
                setDrawGridLines(false)
                textColor = "#14231D".toColorInt()
                textSize = 12f
            }
            if (!chartsAnimatedOnce) {
                animateY(500)
            }
            invalidate()
        }

        // Pie chart (only positive revenue slices)
        val pieEntries = mutableListOf<PieEntry>()
        val pieColors = mutableListOf<Int>()
        if (cashRev > 0.0) {
            pieEntries.add(PieEntry(cashRev.toFloat(), "Cash"))
            pieColors.add("#0F5A41".toColorInt())
        }
        if (easypaisaRev > 0.0) {
            pieEntries.add(PieEntry(easypaisaRev.toFloat(), "Easypaisa"))
            pieColors.add("#1B7A4B".toColorInt())
        }

        if (pieEntries.isEmpty()) {
            binding.paymentPieChart.clear()
            binding.paymentPieChart.setNoDataText("No verified payment split for $selectedTimeframe")
        } else {
            val pieDataSet = PieDataSet(pieEntries, "").apply {
                colors = pieColors
                valueTextColor = Color.WHITE
                valueTextSize = 12f
                sliceSpace = 2f
            }
            val pieData = PieData(pieDataSet).apply {
                setValueFormatter(PercentFormatter(binding.paymentPieChart))
            }
            binding.paymentPieChart.apply {
                data = pieData
                setUsePercentValues(true)
                description.isEnabled = false
                isDrawHoleEnabled = true
                holeRadius = 54f
                setHoleColor("#FFFFFF".toColorInt())
                centerText = "Total\nPKR ${String.format(Locale.US, "%,.0f", totalRev)}"
                setCenterTextColor("#14231D".toColorInt())
                setCenterTextSize(12f)
                setEntryLabelColor(Color.WHITE)
                if (!chartsAnimatedOnce) {
                    animateY(500)
                    chartsAnimatedOnce = true
                }
                invalidate()
            }
        }
    }

    private fun updateTopSellersUI(verifiedOrders: List<Order>) {
        binding.topSellersContainer.removeAllViews()

        val itemSalesMap = mutableMapOf<String, Pair<Int, Double>>()
        var grandTotal = 0.0
        for (ord in verifiedOrders) {
            for (item in ord.items) {
                val cur = itemSalesMap[item.itemName] ?: Pair(0, 0.0)
                val addRev = item.price * item.quantity
                itemSalesMap[item.itemName] = Pair(cur.first + item.quantity, cur.second + addRev)
                grandTotal += addRev
            }
        }

        if (itemSalesMap.isEmpty()) {
            binding.topSellersContainer.addView(emptyTextView("No verified sales data for $selectedTimeframe yet."))
            return
        }

        val sortedList = itemSalesMap.toList().sortedByDescending { it.second.second }
        sortedList.forEachIndexed { idx, (name, pair) ->
            val pct = if (grandTotal > 0) (pair.second / grandTotal) * 100.0 else 0.0
            val block = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(6), 0, dp(6))
            }
            val labelTv = TextView(requireContext()).apply {
                text = "#${idx + 1} $name — ${pair.first} sold • ${formatPkr(pair.second)} (${String.format(Locale.US, "%.1f", pct)}%)"
                setTextColor(requireContext().getColor(R.color.main_text))
                textSize = 12.5f
            }
            val bar = ProgressBar(requireContext(), null, android.R.attr.progressBarStyleHorizontal).apply {
                max = 100
                progress = pct.toInt().coerceIn(0, 100)
                progressTintList = android.content.res.ColorStateList.valueOf(requireContext().getColor(R.color.cafe_gold))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6)).apply {
                    topMargin = dp(4)
                }
            }
            block.addView(labelTv)
            block.addView(bar)
            binding.topSellersContainer.addView(block)
        }
    }

    private fun updateMenuManagementUI(items: List<MenuItem>) {
        binding.menuListContainer.removeAllViews()
        val availCount = items.count { it.isAvailable }
        binding.menuHeaderTv.text = "Café Menu Management ($availCount/${items.size} live)"

        if (items.isEmpty()) {
            binding.menuListContainer.addView(emptyTextView("No menu items yet. Add a dish or tap 'Seed Sample Data'."))
            return
        }

        // One category at a time keeps this quick with the full menu.
        val categories = (MenuCatalog.categories + items.map { it.category }).distinct()
        binding.menuListContainer.addView(Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, categories)
            setSelection(categories.indexOf(menuCategory).coerceAtLeast(0))
            minimumHeight = dp(48)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    if (categories[position] == menuCategory) return
                    menuCategory = categories[position]
                    post { if (_binding != null) updateMenuManagementUI(currentMenu) }
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        })

        for (item in items.filter { it.category == menuCategory }) {
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(8), 0, dp(8))
            }
            val top = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val thumb = ImageView(requireContext()).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                com.baithakcafe.app.ui.components.FoodPhotos.show(this, item)
                layoutParams = LinearLayout.LayoutParams(dp(56), dp(42)).apply { marginEnd = dp(10) }
            }
            val info = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            info.addView(TextView(requireContext()).apply {
                text = "${item.name} • ${formatPkr(item.price)}"
                setTextColor(requireContext().getColor(R.color.main_text))
                textSize = 13.5f
                paint.isFakeBoldText = true
            })
            info.addView(TextView(requireContext()).apply {
                text = "${item.category} • ${if (item.isAvailable) "Available" else "HIDDEN / OUT OF STOCK"}"
                setTextColor(requireContext().getColor(if (item.isAvailable) R.color.cafe_success else R.color.cafe_error))
                textSize = 12f
            })
            top.addView(thumb)
            top.addView(info)

            val btns = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(6), 0, 0)
            }
            btns.addView(smallOutlinedBtn(if (item.isAvailable) "Mark Out" else "Mark Live") {
                DashboardRepository.toggleMenuItemAvailability(item, !item.isAvailable, onSuccess = {
                    if (isAdded) Toast.makeText(requireContext(), "Updated availability for ${item.name}", Toast.LENGTH_SHORT).show()
                }, onFailure = { e ->
                    if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                })
            })
            btns.addView(smallOutlinedBtn("Edit", marginStartDp = 6) { showAddEditFoodItemDialog(item) })
            btns.addView(smallOutlinedBtn("Delete", marginStartDp = 6, colorRes = R.color.cafe_error) {
                confirmDelete("Delete Menu Item", "Remove '${item.name}' from the live café menu?") {
                    DashboardRepository.deleteMenuItem(item, onSuccess = {
                        if (isAdded) Toast.makeText(requireContext(), "Deleted ${item.name}", Toast.LENGTH_SHORT).show()
                    }, onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                    })
                }
            })

            row.addView(top)
            row.addView(btns)
            binding.menuListContainer.addView(row)
            binding.menuListContainer.addView(thinDivider())
        }
    }

    private fun updateExpensesUI(expenses: List<Expense>) {
        binding.expensesContainer.removeAllViews()
        val total = expenses.sumOf { it.amount }
        binding.expenseHeaderTv.text = "Operational Expenses (${expenses.size} • ${formatPkr(total)})"

        if (expenses.isEmpty()) {
            binding.expensesContainer.addView(emptyTextView("No recorded operational expenses yet."))
            return
        }

        for (exp in expenses.take(20)) {
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(8), 0, dp(8))
            }
            row.addView(TextView(requireContext()).apply {
                text = "[${exp.category}] ${exp.description}"
                setTextColor(requireContext().getColor(R.color.main_text))
                textSize = 13f
                paint.isFakeBoldText = true
            })
            row.addView(TextView(requireContext()).apply {
                text = "${formatPkr(exp.amount)} • Vendor: ${exp.vendorName.ifEmpty { "N/A" }} • ${DashboardRepository.formatKarachiTime(exp.dateRecorded, "dd MMM yyyy")} (by ${exp.recordedBy})"
                setTextColor(requireContext().getColor(R.color.muted_text))
                textSize = 12f
            })
            val btns = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(6), 0, 0)
            }
            btns.addView(smallOutlinedBtn("Edit") { showAddEditExpenseDialog(exp) })
            btns.addView(smallOutlinedBtn("Delete", marginStartDp = 6, colorRes = R.color.cafe_error) {
                confirmDelete("Delete Expense", "Delete '${exp.description}' (${formatPkr(exp.amount)})?") {
                    DashboardRepository.deleteExpense(exp.id, exp.description, actorName(), onSuccess = {
                        if (isAdded) Toast.makeText(requireContext(), "Expense deleted", Toast.LENGTH_SHORT).show()
                    }, onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                    })
                }
            })
            row.addView(btns)
            binding.expensesContainer.addView(row)
            binding.expensesContainer.addView(thinDivider())
        }
    }

    private fun updateVendorsUI(vendors: List<Vendor>) {
        binding.vendorsContainer.removeAllViews()
        val totalDue = vendors.sumOf { it.remainingBalance }
        binding.vendorHeaderTv.text = "Vendors & Payables (Due: ${formatPkr(totalDue)})"

        if (vendors.isEmpty()) {
            binding.vendorsContainer.addView(emptyTextView("No vendor profiles registered yet."))
            return
        }

        for (v in vendors) {
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(8), 0, dp(8))
            }
            row.addView(TextView(requireContext()).apply {
                text = "${v.vendorName} (${v.contactInfo.ifEmpty { "No phone" }})"
                setTextColor(requireContext().getColor(R.color.main_text))
                textSize = 13.5f
                paint.isFakeBoldText = true
            })
            row.addView(TextView(requireContext()).apply {
                text = "Payable: ${formatPkr(v.totalPayable)} | Paid: ${formatPkr(v.amountPaid)}\nRemaining: ${formatPkr(v.remainingBalance)}"
                setTextColor(requireContext().getColor(if (v.remainingBalance > 0) R.color.cafe_error else R.color.cafe_success))
                textSize = 12f
            })

            val btns1 = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(6), 0, 0)
            }
            btns1.addView(smallOutlinedBtn("Pay") { showRecordVendorPaymentDialog(v) })
            btns1.addView(smallOutlinedBtn("+ Invoice", marginStartDp = 6) { showAddVendorInvoiceDialog(v) })
            btns1.addView(smallOutlinedBtn("History", marginStartDp = 6) { showHistoryDialog("${v.vendorName} History", v.paymentHistory) })

            val btns2 = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(4), 0, 0)
            }
            btns2.addView(smallOutlinedBtn("Edit") { showAddEditVendorDialog(v) })
            btns2.addView(smallOutlinedBtn("Delete", marginStartDp = 6, colorRes = R.color.cafe_error) {
                confirmDelete("Delete Vendor", "Delete vendor profile '${v.vendorName}'?") {
                    DashboardRepository.deleteVendor(v.id, v.vendorName, actorName(), onSuccess = {
                        if (isAdded) Toast.makeText(requireContext(), "Vendor deleted", Toast.LENGTH_SHORT).show()
                    }, onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                    })
                }
            })

            row.addView(btns1)
            row.addView(btns2)
            binding.vendorsContainer.addView(row)
            binding.vendorsContainer.addView(thinDivider())
        }
    }

    private fun updateSalariesUI(salaries: List<SalaryRecord>) {
        binding.salariesContainer.removeAllViews()
        val total = salaries.sumOf { it.monthlySalary }
        val paid = salaries.sumOf { it.amountPaid }
        val remaining = salaries.sumOf { it.remainingBalance }
        binding.payrollSummaryTv.text = "Total: ${formatPkr(total)} • Paid: ${formatPkr(paid)} • Remaining: ${formatPkr(remaining)}"

        if (salaries.isEmpty()) {
            binding.salariesContainer.addView(emptyTextView("No payroll records for ${selectedMonthKey()}. Tap '+ Add Salary Record' to create one."))
            return
        }

        for (sal in salaries) {
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(8), 0, dp(8))
            }
            row.addView(TextView(requireContext()).apply {
                text = "${sal.employeeName} (${sal.designation.ifEmpty { sal.role.uppercase() }}) • [${sal.status.uppercase()}]"
                setTextColor(requireContext().getColor(R.color.main_text))
                textSize = 13f
                paint.isFakeBoldText = true
            })
            val statusColor = when (sal.status.lowercase()) {
                "paid" -> R.color.cafe_success
                "partial" -> R.color.cafe_warning
                else -> R.color.cafe_error
            }
            row.addView(TextView(requireContext()).apply {
                text = "Monthly: ${formatPkr(sal.monthlySalary)} | Paid: ${formatPkr(sal.amountPaid)} | Due: ${formatPkr(sal.remainingBalance)}"
                setTextColor(requireContext().getColor(statusColor))
                textSize = 12f
            })

            val btns = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(6), 0, 0)
            }
            btns.addView(smallOutlinedBtn("Pay") { showRecordSalaryPaymentDialog(sal) })
            btns.addView(smallOutlinedBtn("Edit", marginStartDp = 6) { showAddEditSalaryDialog(sal) })
            btns.addView(smallOutlinedBtn("History", marginStartDp = 6) { showHistoryDialog("${sal.employeeName} Salary History", sal.paymentHistory) })
            btns.addView(smallOutlinedBtn("Del", marginStartDp = 6, colorRes = R.color.cafe_error) {
                confirmDelete("Delete Salary Record", "Delete payroll entry for ${sal.employeeName} (${sal.monthYear})?") {
                    DashboardRepository.deleteSalaryRecord(sal.id, sal.employeeName, actorName(), onSuccess = {
                        if (isAdded) Toast.makeText(requireContext(), "Deleted salary record", Toast.LENGTH_SHORT).show()
                    }, onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                    })
                }
            })

            row.addView(btns)
            binding.salariesContainer.addView(row)
            binding.salariesContainer.addView(thinDivider())
        }
    }

    private fun updateAttendanceUI(attendance: List<AttendanceRecord>) {
        binding.attendanceContainer.removeAllViews()
        val today = DashboardRepository.todayDateKey()
        val todayRecords = attendance.filter { it.date == today }
        binding.attendanceHeaderTv.text = "Employee Attendance Audit (${todayRecords.size} today)"

        if (attendance.isEmpty()) {
            binding.attendanceContainer.addView(emptyTextView("No employee attendance records found yet."))
            return
        }

        for (att in attendance.take(15)) {
            val statusColor = when (att.status.lowercase()) {
                "present" -> R.color.cafe_success
                "late" -> R.color.cafe_warning
                else -> R.color.cafe_error
            }
            binding.attendanceContainer.addView(TextView(requireContext()).apply {
                text = "• ${att.date}: ${att.userName} (${att.role.uppercase()}) — ${att.status.uppercase()} at ${att.timeIn}"
                setTextColor(requireContext().getColor(statusColor))
                textSize = 12f
                setPadding(0, dp(3), 0, dp(3))
            })
        }
    }

    private fun updateActivityMonitorUI(logs: List<Map<String, Any>>) {
        binding.activityMonitorContainer.removeAllViews()

        if (logs.isEmpty()) {
            binding.activityMonitorContainer.addView(emptyTextView("No employee activities recorded yet."))
            return
        }

        for (log in logs.take(15)) {
            val actor = log["actorName"] as? String ?: "Staff"
            val role = log["role"] as? String ?: "staff"
            val details = log["details"] as? String ?: ""
            val ts = (log["timestamp"] as? Long) ?: System.currentTimeMillis()
            binding.activityMonitorContainer.addView(TextView(requireContext()).apply {
                text = "• [${role.uppercase()}] $actor: $details • ${DashboardRepository.formatKarachiTime(ts)}"
                setTextColor(requireContext().getColor(R.color.main_text))
                textSize = 12f
                setPadding(0, dp(3), 0, dp(3))
            })
        }
    }

    private fun updateStaffUI(staffList: List<User>) {
        binding.staffContainer.removeAllViews()
        val activeCount = staffList.count { it.accountStatus.equals("active", ignoreCase = true) }
        binding.staffListHeader.text = "Manage Staff & Roles ($activeCount/${staffList.size} active)"

        if (staffList.isEmpty()) {
            binding.staffContainer.addView(emptyTextView("No employee accounts found."))
            return
        }

        for (staff in staffList) {
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(10), 0, dp(10))
            }
            val designationText = if (staff.role.lowercase() == "kitchen" && staff.kitchenDesignation.isNotEmpty()) {
                " (${staff.kitchenDesignation})"
            } else ""
            row.addView(TextView(requireContext()).apply {
                text = "${staff.name} [${staff.role.uppercase()}$designationText]"
                setTextColor(requireContext().getColor(R.color.main_text))
                textSize = 13.5f
                paint.isFakeBoldText = true
            })
            val isActive = staff.accountStatus.equals("active", ignoreCase = true)
            row.addView(TextView(requireContext()).apply {
                text = "${staff.email} • ${staff.accountStatus.uppercase()}"
                setTextColor(requireContext().getColor(if (isActive) R.color.cafe_success else R.color.cafe_error))
                textSize = 12f
            })

            val btns1 = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(6), 0, 0)
            }
            val isSelf = staff.uid == currentUser?.uid
            btns1.addView(smallOutlinedBtn("Edit Role") { showEditEmployeeRoleDialog(staff) })
            btns1.addView(smallOutlinedBtn("Reset Pwd", marginStartDp = 6) {
                AuthManager.resetEmployeePassword(staff.email, onSuccess = {
                    if (isAdded) Toast.makeText(requireContext(), "Reset email sent to ${staff.email}", Toast.LENGTH_LONG).show()
                }, onFailure = { e ->
                    if (isAdded) Toast.makeText(requireContext(), "Reset failed: $e", Toast.LENGTH_SHORT).show()
                })
            })
            if (!isSelf) {
                btns1.addView(smallOutlinedBtn(if (isActive) "Deactivate" else "Activate", marginStartDp = 6) {
                    AuthManager.updateEmployeeStatus(staff.uid, !isActive, onSuccess = {
                        if (isAdded) Toast.makeText(requireContext(), "Status updated for ${staff.name}", Toast.LENGTH_SHORT).show()
                    }, onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Update failed: $e", Toast.LENGTH_SHORT).show()
                    })
                })
                btns1.addView(smallOutlinedBtn("Del", marginStartDp = 6, colorRes = R.color.cafe_error) {
                    confirmDelete("Delete Employee Profile", "Delete profile for ${staff.name} (${staff.email})?") {
                        AuthManager.deleteEmployeeProfile(staff.uid, onSuccess = {
                            if (isAdded) Toast.makeText(requireContext(), "Deleted ${staff.name}", Toast.LENGTH_SHORT).show()
                        }, onFailure = { e ->
                            if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                        })
                    }
                })
            }

            row.addView(btns1)
            binding.staffContainer.addView(row)
            binding.staffContainer.addView(thinDivider())
        }
    }

    // --- Dialogs ---

    private fun showAutomatedReportDialog() {
        val layout = paddedDialogLayout()
        val typeSpinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, arrayOf("Daily", "Monthly", "Yearly"))
        }
        val keyEt = EditText(requireContext()).apply {
            hint = "Target Key (e.g. 2026-12-27, 2026-12, 2026)"
            setText(DashboardRepository.todayDateKey())
            inputType = InputType.TYPE_CLASS_TEXT
        }
        typeSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                keyEt.setText(
                    when (position) {
                        0 -> DashboardRepository.todayDateKey()
                        1 -> DashboardRepository.currentMonthKey()
                        else -> DashboardRepository.currentYearKey()
                    }
                )
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        layout.addView(TextView(requireContext()).apply { text = "Report Timeframe:" })
        layout.addView(typeSpinner)
        layout.addView(keyEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Generate Automated Business Report")
            .setView(layout)
            .setPositiveButton("Export & Share") { _, _ ->
                val type = typeSpinner.selectedItem.toString()
                val key = keyEt.text.toString().trim()
                if (key.isEmpty()) {
                    Toast.makeText(requireContext(), "Enter a valid date/month/year key", Toast.LENGTH_SHORT).show()
                } else {
                    exportAndOfferShare {
                        BusinessReportGenerator.exportAutomatedBusinessReport(
                            context = requireContext(),
                            timeframeType = type,
                            targetKey = key,
                            orders = currentOrders,
                            expenses = currentExpenses,
                            inventory = currentInventory,
                            vendors = currentVendors
                        )
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAddEditFoodItemDialog(existing: MenuItem?) {
        val layout = paddedDialogLayout()
        val categories = MenuCatalog.categories.toTypedArray()

        val nameEt = EditText(requireContext()).apply {
            hint = "Dish Name"
            setText(existing?.name ?: "")
        }
        val categorySpinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, categories)
            val idx = categories.indexOfFirst { it.equals(existing?.category, ignoreCase = true) }
            if (idx >= 0) setSelection(idx)
        }
        val iconSpinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, iconOptions.map { it.first })
            val idx = iconOptions.indexOfFirst { it.second == existing?.imageResName }
            if (idx >= 0) setSelection(idx)
        }
        val priceEt = EditText(requireContext()).apply {
            hint = "Price (PKR)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(existing?.price?.toString() ?: "")
        }
        val descEt = EditText(requireContext()).apply {
            hint = "Short Description"
            setText(existing?.description ?: "")
        }
        val ingredientsEt = EditText(requireContext()).apply {
            hint = "Ingredients (comma separated)"
            setText(existing?.ingredients ?: "")
        }
        val availCb = CheckBox(requireContext()).apply {
            text = "Available on Customer Menu"
            isChecked = existing?.isAvailable ?: true
        }

        layout.addView(nameEt)
        layout.addView(TextView(requireContext()).apply { text = "Category:"; setPadding(0, dp(8), 0, 0) })
        layout.addView(categorySpinner)
        layout.addView(TextView(requireContext()).apply { text = "Dish Icon:"; setPadding(0, dp(8), 0, 0) })
        layout.addView(iconSpinner)
        layout.addView(priceEt)
        layout.addView(descEt)
        layout.addView(ingredientsEt)
        layout.addView(availCb)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (existing == null) "Add New Menu Item" else "Edit ${existing.name}")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                val name = nameEt.text.toString().trim()
                val price = priceEt.text.toString().toDoubleOrNull() ?: 0.0
                if (name.isEmpty() || price <= 0.0) {
                    Toast.makeText(requireContext(), "Enter valid name and price", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val item = MenuItem(
                    id = existing?.id ?: "",
                    name = name,
                    category = categorySpinner.selectedItem.toString(),
                    price = price,
                    description = descEt.text.toString().trim(),
                    ingredients = ingredientsEt.text.toString().trim(),
                    imageResName = iconOptions[iconSpinner.selectedItemPosition].second,
                    is3dAvailable = existing?.is3dAvailable ?: true,
                    isAvailable = availCb.isChecked
                )
                DashboardRepository.saveMenuItem(item, onSuccess = {
                    if (isAdded) Toast.makeText(requireContext(), "Saved '$name' to Menu!", Toast.LENGTH_SHORT).show()
                }, onFailure = { e ->
                    if (isAdded) Toast.makeText(requireContext(), "Save failed: $e", Toast.LENGTH_LONG).show()
                })
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAddEditExpenseDialog(existing: Expense?) {
        val layout = paddedDialogLayout()
        val categories = arrayOf(
            "Electricity bill", "Gas bill", "Water bill", "Internet bill",
            "Employee salaries", "Raw material purchases", "Vendor payments",
            "Maintenance", "Rent", "Miscellaneous expenses"
        )
        val categorySpinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, categories)
            val idx = categories.indexOfFirst { it.equals(existing?.category, ignoreCase = true) }
            if (idx >= 0) setSelection(idx)
        }
        val amountEt = EditText(requireContext()).apply {
            hint = "Amount (PKR)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(existing?.amount?.toString() ?: "")
        }
        val descEt = EditText(requireContext()).apply {
            hint = "Description / Details"
            setText(existing?.description ?: "")
        }
        val vendorEt = EditText(requireContext()).apply {
            hint = "Vendor / Service Provider"
            setText(existing?.vendorName ?: "")
        }
        layout.addView(TextView(requireContext()).apply { text = "Category:" })
        layout.addView(categorySpinner)
        layout.addView(amountEt)
        layout.addView(descEt)
        layout.addView(vendorEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (existing == null) "Record Operational Expense" else "Edit Expense")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                val amount = amountEt.text.toString().toDoubleOrNull() ?: 0.0
                val desc = descEt.text.toString().trim()
                if (amount <= 0.0 || desc.isEmpty()) {
                    Toast.makeText(requireContext(), "Enter valid amount and description", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val expense = Expense(
                    id = existing?.id ?: "",
                    category = categorySpinner.selectedItem.toString(),
                    description = desc,
                    amount = amount,
                    vendorName = vendorEt.text.toString().trim(),
                    dateRecorded = existing?.dateRecorded ?: System.currentTimeMillis(),
                    recordedBy = existing?.recordedBy ?: actorName()
                )
                if (existing == null) {
                    DashboardRepository.addExpense(expense, onSuccess = {
                        if (isAdded) Toast.makeText(requireContext(), "Recorded expense ${formatPkr(amount)}", Toast.LENGTH_SHORT).show()
                    }, onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                    })
                } else {
                    DashboardRepository.updateExpense(expense, actorName(), onSuccess = {
                        if (isAdded) Toast.makeText(requireContext(), "Expense updated", Toast.LENGTH_SHORT).show()
                    }, onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                    })
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAddEditVendorDialog(existing: Vendor?) {
        val layout = paddedDialogLayout()
        val nameEt = EditText(requireContext()).apply { hint = "Vendor Name"; setText(existing?.vendorName ?: "") }
        val contactEt = EditText(requireContext()).apply {
            hint = "Phone / Contact"
            inputType = InputType.TYPE_CLASS_PHONE
            setText(existing?.contactInfo ?: "")
        }
        val payableEt = EditText(requireContext()).apply {
            hint = "Total Payable (PKR)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(existing?.totalPayable?.toString() ?: "")
        }
        val paidEt = EditText(requireContext()).apply {
            hint = "Amount Paid (PKR)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(existing?.amountPaid?.toString() ?: "0")
        }
        layout.addView(nameEt)
        layout.addView(contactEt)
        layout.addView(payableEt)
        layout.addView(paidEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (existing == null) "Add Vendor Profile" else "Edit ${existing.vendorName}")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                val name = nameEt.text.toString().trim()
                val payable = payableEt.text.toString().toDoubleOrNull() ?: 0.0
                val paid = paidEt.text.toString().toDoubleOrNull() ?: 0.0
                if (name.isEmpty()) {
                    Toast.makeText(requireContext(), "Enter vendor name", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val vendor = Vendor(
                    id = existing?.id ?: "",
                    vendorName = name,
                    contactInfo = contactEt.text.toString().trim(),
                    totalPayable = payable,
                    amountPaid = paid,
                    remainingBalance = (payable - paid).coerceAtLeast(0.0),
                    paymentHistory = existing?.paymentHistory ?: emptyList(),
                    lastPaymentDate = existing?.lastPaymentDate ?: System.currentTimeMillis()
                )
                DashboardRepository.saveVendor(vendor, actorName(), onSuccess = {
                    if (isAdded) Toast.makeText(requireContext(), "Saved vendor $name", Toast.LENGTH_SHORT).show()
                }, onFailure = { e ->
                    if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                })
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAddVendorInvoiceDialog(vendor: Vendor) {
        val layout = paddedDialogLayout()
        val amtEt = EditText(requireContext()).apply {
            hint = "New Invoice Amount (PKR)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val noteEt = EditText(requireContext()).apply { hint = "Invoice Note (e.g. Milk supply)" }
        layout.addView(amtEt)
        layout.addView(noteEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Add Payable Invoice — ${vendor.vendorName}")
            .setView(layout)
            .setPositiveButton("Add Invoice") { _, _ ->
                val amt = amtEt.text.toString().toDoubleOrNull() ?: 0.0
                if (amt <= 0.0) {
                    Toast.makeText(requireContext(), "Enter a valid amount", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                DashboardRepository.addVendorPayable(vendor.id, amt, noteEt.text.toString().trim(), actorName(), onSuccess = {
                    if (isAdded) Toast.makeText(requireContext(), "Added invoice ${formatPkr(amt)}", Toast.LENGTH_SHORT).show()
                }, onFailure = { e ->
                    if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                })
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showRecordVendorPaymentDialog(vendor: Vendor) {
        val layout = paddedDialogLayout()
        val amtEt = EditText(requireContext()).apply {
            hint = "Payment Amount (PKR)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val noteEt = EditText(requireContext()).apply { hint = "Note (e.g. Bank transfer / Cash)" }
        val logExpenseCb = CheckBox(requireContext()).apply {
            text = "Also record as Operational Expense (updates P&L)"
            isChecked = true
        }
        layout.addView(amtEt)
        layout.addView(noteEt)
        layout.addView(logExpenseCb)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Pay ${vendor.vendorName}")
            .setMessage("Remaining Balance: ${formatPkr(vendor.remainingBalance)}")
            .setView(layout)
            .setPositiveButton("Record Payment") { _, _ ->
                val payAmt = amtEt.text.toString().toDoubleOrNull() ?: 0.0
                val note = noteEt.text.toString().trim()
                if (payAmt <= 0.0) {
                    Toast.makeText(requireContext(), "Enter a valid payment amount", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                DashboardRepository.recordVendorPayment(vendor.id, payAmt, note, actorName(), onSuccess = {
                    if (logExpenseCb.isChecked) {
                        DashboardRepository.addExpense(
                            Expense(
                                category = "Vendor payments",
                                description = "Paid ${vendor.vendorName}${if (note.isNotEmpty()) " ($note)" else ""}",
                                amount = payAmt,
                                vendorName = vendor.vendorName,
                                dateRecorded = System.currentTimeMillis(),
                                recordedBy = actorName()
                            ),
                            onSuccess = {},
                            onFailure = {}
                        )
                    }
                    if (isAdded) Toast.makeText(requireContext(), "Paid ${formatPkr(payAmt)} to ${vendor.vendorName}", Toast.LENGTH_SHORT).show()
                }, onFailure = { e ->
                    if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                })
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAddEditSalaryDialog(existing: SalaryRecord?) {
        val layout = paddedDialogLayout()
        val nameEt = EditText(requireContext()).apply { hint = "Employee Name"; setText(existing?.employeeName ?: "") }
        val roles = arrayOf("manager", "cashier", "kitchen", "owner")
        val roleSpinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, roles.map { it.replaceFirstChar { c -> c.uppercase() } })
            val idx = roles.indexOfFirst { it.equals(existing?.role, ignoreCase = true) }
            if (idx >= 0) setSelection(idx)
        }
        val desigEt = EditText(requireContext()).apply { hint = "Designation (e.g. Line Chef)"; setText(existing?.designation ?: "") }
        val monthlyEt = EditText(requireContext()).apply {
            hint = "Monthly Salary (PKR)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(existing?.monthlySalary?.toString() ?: "")
        }
        val paidEt = EditText(requireContext()).apply {
            hint = "Amount Paid (PKR)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(existing?.amountPaid?.toString() ?: "0")
        }

        layout.addView(nameEt)
        layout.addView(TextView(requireContext()).apply { text = "Role:"; setPadding(0, dp(6), 0, 0) })
        layout.addView(roleSpinner)
        layout.addView(desigEt)
        layout.addView(monthlyEt)
        layout.addView(paidEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (existing == null) "Add Salary Record (${selectedMonthKey()})" else "Edit ${existing.employeeName} Salary")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                val empName = nameEt.text.toString().trim()
                val monthly = monthlyEt.text.toString().toDoubleOrNull() ?: 0.0
                val paid = paidEt.text.toString().toDoubleOrNull() ?: 0.0
                if (empName.isEmpty() || monthly <= 0.0) {
                    Toast.makeText(requireContext(), "Enter valid name and salary amount", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val sal = SalaryRecord(
                    id = existing?.id ?: "",
                    employeeUid = existing?.employeeUid ?: "",
                    employeeName = empName,
                    role = roles[roleSpinner.selectedItemPosition],
                    designation = desigEt.text.toString().trim(),
                    monthYear = existing?.monthYear ?: selectedMonthKey(),
                    monthlySalary = monthly,
                    amountPaid = paid,
                    remainingBalance = (monthly - paid).coerceAtLeast(0.0),
                    paymentHistory = existing?.paymentHistory ?: emptyList(),
                    lastPaymentDate = existing?.lastPaymentDate ?: System.currentTimeMillis()
                )
                DashboardRepository.saveSalaryRecord(sal, actorName(), onSuccess = {
                    if (isAdded) Toast.makeText(requireContext(), "Saved salary for $empName", Toast.LENGTH_SHORT).show()
                }, onFailure = { e ->
                    if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                })
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showRecordSalaryPaymentDialog(salary: SalaryRecord) {
        val layout = paddedDialogLayout()
        val amtEt = EditText(requireContext()).apply {
            hint = "Payment Amount (PKR)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setText(if (salary.remainingBalance > 0) salary.remainingBalance.toString() else "")
        }
        val noteEt = EditText(requireContext()).apply { hint = "Note (e.g. Monthly payroll)" }
        val logExpenseCb = CheckBox(requireContext()).apply {
            text = "Also record as Operational Expense (updates P&L)"
            isChecked = true
        }
        layout.addView(amtEt)
        layout.addView(noteEt)
        layout.addView(logExpenseCb)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Pay Salary — ${salary.employeeName}")
            .setMessage("Monthly: ${formatPkr(salary.monthlySalary)} | Remaining: ${formatPkr(salary.remainingBalance)}")
            .setView(layout)
            .setPositiveButton("Record Payment") { _, _ ->
                val payAmt = amtEt.text.toString().toDoubleOrNull() ?: 0.0
                val note = noteEt.text.toString().trim()
                if (payAmt <= 0.0) {
                    Toast.makeText(requireContext(), "Enter a valid amount", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                DashboardRepository.recordSalaryPayment(salary.id, payAmt, note, actorName(), onSuccess = {
                    if (logExpenseCb.isChecked) {
                        DashboardRepository.addExpense(
                            Expense(
                                category = "Employee salaries",
                                description = "Salary for ${salary.employeeName} (${salary.monthYear})",
                                amount = payAmt,
                                vendorName = salary.employeeName,
                                dateRecorded = System.currentTimeMillis(),
                                recordedBy = actorName()
                            ),
                            onSuccess = {},
                            onFailure = {}
                        )
                    }
                    if (isAdded) Toast.makeText(requireContext(), "Paid ${formatPkr(payAmt)} to ${salary.employeeName}", Toast.LENGTH_SHORT).show()
                }, onFailure = { e ->
                    if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                })
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showMarkAttendanceDialog() {
        if (currentStaff.isEmpty()) {
            Toast.makeText(requireContext(), "No staff accounts found to mark attendance.", Toast.LENGTH_SHORT).show()
            return
        }
        val layout = paddedDialogLayout()
        val staffSpinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, currentStaff.map { "${it.name} (${it.role})" })
        }
        val statuses = arrayOf("Present", "Late", "Absent")
        val statusSpinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, statuses)
        }
        layout.addView(TextView(requireContext()).apply { text = "Select Employee:" })
        layout.addView(staffSpinner)
        layout.addView(TextView(requireContext()).apply { text = "Status:"; setPadding(0, dp(8), 0, 0) })
        layout.addView(statusSpinner)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Mark Staff Attendance (${DashboardRepository.todayDateKey()})")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                val staff = currentStaff[staffSpinner.selectedItemPosition]
                val status = statuses[statusSpinner.selectedItemPosition]
                DashboardRepository.recordAttendance(
                    userUid = staff.uid,
                    userName = staff.name,
                    role = staff.role,
                    status = status,
                    onSuccess = {
                        if (isAdded) Toast.makeText(requireContext(), "${staff.name} marked $status", Toast.LENGTH_SHORT).show()
                    },
                    onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                    }
                )
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAddEmployeeDialog() {
        val layout = paddedDialogLayout()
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
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val roles = arrayOf("Manager", "Cashier", "Kitchen")
        val roleSpinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, roles)
        }
        val kitchenEt = EditText(requireContext()).apply {
            hint = "Kitchen Designation (e.g. Head Chef, Barista)"
        }

        layout.addView(nameEt)
        layout.addView(emailEt)
        layout.addView(passwordEt)
        layout.addView(TextView(requireContext()).apply { text = "Select Role:"; setPadding(0, dp(8), 0, 0) })
        layout.addView(roleSpinner)
        layout.addView(kitchenEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Add New Employee Account")
            .setMessage("Creates a real login account without signing you out.")
            .setView(layout)
            .setPositiveButton("Create Account") { _, _ ->
                val name = nameEt.text.toString().trim()
                val email = emailEt.text.toString().trim()
                val password = passwordEt.text.toString().trim()
                val role = roleSpinner.selectedItem.toString().lowercase()
                val desig = kitchenEt.text.toString().trim()

                if (name.isEmpty() || email.isEmpty() || password.length < 6) {
                    Toast.makeText(requireContext(), "Fill in all fields (password min 6 chars)", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                AuthManager.createEmployeeAccount(
                    context = requireContext(),
                    name = name,
                    email = email,
                    password = password,
                    role = role,
                    kitchenDesignation = desig,
                    onSuccess = {
                        if (isAdded) {
                            DashboardRepository.logActivity("Employee Created", actorName(), "owner", "Created $role account for $name ($email)")
                            Toast.makeText(requireContext(), "Login account created for $name!", Toast.LENGTH_LONG).show()
                        }
                    },
                    onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_LONG).show()
                    }
                )
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /** Creates one login per role in a single step, using a password the owner types here. */
    private fun showTeamLoginsDialog() {
        val team = listOf(
            Triple("owner@gmail.com", "Baithak Owner", "owner"),
            Triple("manager@gmail.com", "Baithak Manager", "manager"),
            Triple("cashier@gmail.com", "Baithak Cashier", "cashier"),
            Triple("kitchen@gmail.com", "Baithak Kitchen", "kitchen"),
            Triple("user@gmail.com", "Baithak Customer", "customer")
        )
        val layout = paddedDialogLayout()
        val passwordEt = EditText(requireContext()).apply {
            hint = "Password for all five (min 6 characters)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        layout.addView(passwordEt)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Set up team logins")
            .setMessage(team.joinToString("\n") { it.first })
            .setView(layout)
            .setPositiveButton("Create logins") { _, _ ->
                val password = passwordEt.text.toString()
                if (password.length < 6) {
                    Toast.makeText(requireContext(), "Use at least 6 characters", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                binding.teamLoginsButton.isEnabled = false
                createTeamLogins(requireContext().applicationContext, team, password, emptyList())
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun createTeamLogins(app: Context, remaining: List<Triple<String, String, String>>, password: String, problems: List<String>) {
        val next = remaining.firstOrNull()
        if (next == null) {
            if (!isAdded || _binding == null) return
            binding.teamLoginsButton.isEnabled = true
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(if (problems.isEmpty()) "All five logins are ready" else "Some logins need attention")
                .setMessage(problems.joinToString("\n\n").ifEmpty { "Your team can log in now." })
                .setPositiveButton("OK", null)
                .show()
            return
        }
        val (email, name, role) = next
        AuthManager.createEmployeeAccount(
            context = app, name = name, email = email, password = password, role = role,
            kitchenDesignation = if (role == "kitchen") "Head Chef" else "",
            onSuccess = { createTeamLogins(app, remaining.drop(1), password, problems) },
            onFailure = { e -> createTeamLogins(app, remaining.drop(1), password, problems + "$email: $e") }
        )
    }

    private fun showEditEmployeeRoleDialog(staff: User) {
        val layout = paddedDialogLayout()
        val roles = arrayOf("owner", "manager", "cashier", "kitchen")
        val roleSpinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, roles.map { it.replaceFirstChar { c -> c.uppercase() } })
            val idx = roles.indexOfFirst { it.equals(staff.role, ignoreCase = true) }
            if (idx >= 0) setSelection(idx)
        }
        val desigEt = EditText(requireContext()).apply {
            hint = "Kitchen Designation (if Kitchen role)"
            setText(staff.kitchenDesignation)
        }
        layout.addView(TextView(requireContext()).apply { text = "Select New Role:" })
        layout.addView(roleSpinner)
        layout.addView(desigEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Edit Role — ${staff.name}")
            .setView(layout)
            .setPositiveButton("Update Role") { _, _ ->
                val newRole = roles[roleSpinner.selectedItemPosition]
                AuthManager.updateEmployeeRole(
                    uid = staff.uid,
                    newRole = newRole,
                    kitchenDesignation = desigEt.text.toString().trim(),
                    onSuccess = {
                        if (isAdded) {
                            DashboardRepository.logActivity("Role Changed", actorName(), "owner", "Updated ${staff.name}'s role to $newRole")
                            Toast.makeText(requireContext(), "Updated ${staff.name} to $newRole", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                    }
                )
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showHistoryDialog(title: String, history: List<Map<String, Any>>) {
        val msg = if (history.isEmpty()) {
            "No payment or invoice transactions recorded yet."
        } else {
            history.reversed().joinToString("\n\n") { entry ->
                val amt = (entry["amount"] as? Number)?.toDouble() ?: 0.0
                val ts = (entry["date"] as? Number)?.toLong() ?: 0L
                val type = entry["type"] as? String ?: "Payment"
                val note = entry["note"] as? String ?: ""
                "• [$type] ${formatPkr(amt)}\n  $note • ${if (ts > 0) DashboardRepository.formatKarachiTime(ts) else ""}"
            }
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setMessage(msg)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun exportAndOfferShare(action: () -> File) {
        try {
            val file = action()
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Report Exported")
                .setMessage("Saved CSV file:\n${file.name}\n\nWould you like to share it now (WhatsApp, Email, Drive)?")
                .setPositiveButton("Share CSV") { _, _ ->
                    try {
                        CsvExporter.shareCsvFile(requireContext(), file, "Share ${file.name}")
                    } catch (e: Exception) {
                        Toast.makeText(requireContext(), "Unable to share: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Done", null)
                .show()
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "CSV Export Failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    private fun confirmDelete(title: String, message: String, onConfirm: () -> Unit) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("Delete") { _, _ -> onConfirm() }
            .setNegativeButton("Cancel", null)
            .show()
    }

    // --- UI Helpers ---

    private fun actorName(): String = currentUser?.name?.ifEmpty { "Owner" } ?: "Owner"

    private fun formatPkr(amount: Double): String = "PKR ${String.format(Locale.US, "%,.2f", amount)}"

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun paddedDialogLayout(): LinearLayout = LinearLayout(requireContext()).apply {
        orientation = LinearLayout.VERTICAL
        val p = dp(18)
        setPadding(p, dp(10), p, dp(6))
    }

    private fun emptyTextView(message: String): TextView = TextView(requireContext()).apply {
        text = message
        setTextColor(requireContext().getColor(R.color.muted_text))
        textSize = 12.5f
        setPadding(0, dp(6), 0, dp(6))
    }

    private fun thinDivider(): View = View(requireContext()).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
            setMargins(0, dp(4), 0, dp(4))
        }
        setBackgroundColor(requireContext().getColor(R.color.divider_color))
    }

    private fun smallOutlinedBtn(
        label: String,
        marginStartDp: Int = 0,
        colorRes: Int = R.color.main_text,
        onClick: () -> Unit
    ): MaterialButton = MaterialButton(
        requireContext(),
        null,
        com.google.android.material.R.attr.materialButtonOutlinedStyle
    ).apply {
        text = label
        textSize = 12f
        isAllCaps = false
        insetTop = 0
        insetBottom = 0
        minWidth = 0
        minimumWidth = 0
        setPadding(dp(10), 0, dp(10), 0)
        setTextColor(requireContext().getColor(colorRes))
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)).apply {
            if (marginStartDp > 0) marginStart = dp(marginStartDp)
        }
        setOnClickListener { onClick() }
    }

    private fun getDrawableId(resName: String): Int = CafeUiHelper.getFoodDrawableId(resName)

    override fun onDestroyView() {
        ordersListener?.remove()
        expensesListener?.remove()
        vendorsListener?.remove()
        salariesListener?.remove()
        attendanceListener?.remove()
        activityLogsListener?.remove()
        inventoryListener?.remove()
        menuListener?.remove()
        staffListener?.remove()
        notificationsListener?.remove()
        super.onDestroyView()
        _binding = null
    }
}
