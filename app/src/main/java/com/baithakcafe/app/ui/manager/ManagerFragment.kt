package com.baithakcafe.app.ui.manager

import android.annotation.SuppressLint
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.baithakcafe.app.R
import com.baithakcafe.app.data.models.AttendanceRecord
import com.baithakcafe.app.data.models.InventoryItem
import com.baithakcafe.app.data.models.Order
import com.baithakcafe.app.data.models.User
import com.baithakcafe.app.data.remote.AuthManager
import com.baithakcafe.app.data.remote.DashboardRepository
import com.baithakcafe.app.databinding.FragmentManagerBinding
import com.baithakcafe.app.ui.components.CafeUiHelper
import com.baithakcafe.app.ui.components.Motion
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.firestore.ListenerRegistration
import java.util.Locale

@SuppressLint("SetTextI18n")
class ManagerFragment : Fragment(R.layout.fragment_manager) {

    private var _binding: FragmentManagerBinding? = null
    private val binding get() = _binding!!

    private var ordersListener: ListenerRegistration? = null
    private var logsListener: ListenerRegistration? = null
    private var inventoryListener: ListenerRegistration? = null
    private var inventoryTxListener: ListenerRegistration? = null
    private var kitchenStaffListener: ListenerRegistration? = null
    private var attendanceTodayListener: ListenerRegistration? = null

    private var currentUser: User? = null
    private val kitchenStaffList = mutableListOf<User>()
    private var latestOrders: List<Order> = emptyList()
    private var latestTodayAttendance: List<AttendanceRecord> = emptyList()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentManagerBinding.bind(view)
        if (savedInstanceState == null) Motion.enterDashboard(binding.root)

        AuthManager.verifyRole(
            allowedRoles = listOf("manager", "owner"),
            onAuthorized = { user ->
                if (!isAdded || _binding == null) return@verifyRole
                currentUser = user
                setupManagerUI(user)
                checkMyAttendance(user.uid)
                listenToKitchenStaff()
                listenToOrdersAndLogs()
                listenToInventoryAndTransactions()
                listenToTodayAttendance()
            },
            onUnauthorized = { errorMsg ->
                if (!isAdded) return@verifyRole
                Toast.makeText(requireContext(), errorMsg, Toast.LENGTH_LONG).show()
                findNavController().popBackStack(R.id.customerFragment, false)
            }
        )

        binding.managerClockInBtn.setOnClickListener {
            val user = currentUser ?: return@setOnClickListener
            DashboardRepository.recordAttendance(
                userUid = user.uid,
                userName = user.name.ifEmpty { "Manager" },
                role = user.role,
                onSuccess = {
                    if (isAdded && _binding != null) {
                        Toast.makeText(requireContext(), "Clock-In recorded!", Toast.LENGTH_SHORT).show()
                        checkMyAttendance(user.uid)
                    }
                },
                onFailure = { e ->
                    if (isAdded) Toast.makeText(requireContext(), "Clock-In failed: $e", Toast.LENGTH_SHORT).show()
                }
            )
        }

        binding.addInventoryItemBtn.setOnClickListener {
            showAddEditInventoryDialog(null)
        }

        binding.logoutButton.setOnClickListener {
            AuthManager.logout()
            Toast.makeText(requireContext(), "Logged out successfully", Toast.LENGTH_SHORT).show()
            findNavController().popBackStack(R.id.customerFragment, false)
        }
    }

    private fun setupManagerUI(user: User) {
        binding.welcomeTextView.text = getString(R.string.welcome_format, user.name.ifEmpty { "Manager" })
        binding.emailTextView.text = user.email
        binding.roleTextView.text = getString(R.string.role_format, user.role.replaceFirstChar { it.uppercase() })
    }

    private fun checkMyAttendance(uid: String) {
        DashboardRepository.fetchTodayAttendanceForUser(uid) { rec ->
            if (!isAdded || _binding == null) return@fetchTodayAttendanceForUser
            if (rec != null) {
                binding.managerAttendanceStatusTv.text = "Clocked In: ${rec.timeIn} (${rec.status})"
                binding.managerAttendanceStatusTv.setTextColor(requireContext().getColor(R.color.cafe_success))
                binding.managerClockInBtn.text = "Update"
            } else {
                binding.managerAttendanceStatusTv.text = "Not Clocked In Yet Today"
                binding.managerAttendanceStatusTv.setTextColor(requireContext().getColor(R.color.cafe_warning))
                binding.managerClockInBtn.text = getString(R.string.clock_in)
            }
        }
    }

    private fun listenToKitchenStaff() {
        kitchenStaffListener = AuthManager.observeKitchenStaff { staff ->
            if (!isAdded || _binding == null) return@observeKitchenStaff
            kitchenStaffList.clear()
            kitchenStaffList.addAll(staff)
            updateLiveStaffOperationsCard()
        }
    }

    private fun listenToTodayAttendance() {
        attendanceTodayListener = DashboardRepository.observeAttendanceForDate(DashboardRepository.todayDateKey()) { records ->
            if (!isAdded || _binding == null) return@observeAttendanceForDate
            latestTodayAttendance = records
            updateLiveStaffOperationsCard()
        }
    }

    private fun updateLiveStaffOperationsCard() {
        val verifiedCount = latestOrders.count { it.paymentStatus.equals("Verified", ignoreCase = true) }
        val pendingVerifyCount = latestOrders.count {
            !it.paymentStatus.equals("Verified", ignoreCase = true) &&
                !it.paymentStatus.equals("Rejected", ignoreCase = true) &&
                !it.orderStatus.equals("Cancelled", ignoreCase = true)
        }
        val activeKitchen = latestOrders.count {
            it.orderStatus.equals("Confirmed", ignoreCase = true) ||
                it.orderStatus.equals("Preparing", ignoreCase = true) ||
                it.orderStatus.equals("In Kitchen", ignoreCase = true)
        }
        val presentNames = latestTodayAttendance.filter {
            it.status.equals("Present", ignoreCase = true) || it.status.equals("Late", ignoreCase = true)
        }.map { "${it.userName} (${it.role})" }

        binding.cashierActivityTv.text = "Cashier Activity: $verifiedCount verified • $pendingVerifyCount awaiting payment check"
        binding.kitchenActivityTv.text = "Kitchen Activity: ${kitchenStaffList.size} active staff • $activeKitchen orders in queue"
        binding.attendanceOpsTv.text = if (presentNames.isEmpty()) {
            "Attendance Today (${DashboardRepository.todayDateKey()}): No staff clocked in yet"
        } else {
            "Checked In Today (${presentNames.size}): ${presentNames.joinToString(", ")}"
        }
    }

    private fun listenToOrdersAndLogs() {
        ordersListener = DashboardRepository.observeOrders { orders ->
            if (!isAdded || _binding == null) return@observeOrders
            latestOrders = orders
            updateLiveStaffOperationsCard()
            binding.ordersContainer.removeAllViews()

            val awaitingConfirmation = orders.filter {
                it.orderStatus.equals("Pending", ignoreCase = true) ||
                    it.orderStatus.equals("Awaiting Payment", ignoreCase = true) ||
                    it.orderStatus.equals("Payment Submitted", ignoreCase = true) ||
                    it.orderStatus.equals("Payment Verification", ignoreCase = true) ||
                    it.orderStatus.equals("Pending Confirmation", ignoreCase = true)
            }
            val confirmed = orders.filter { it.orderStatus.equals("Confirmed", ignoreCase = true) }
            val inKitchen = orders.filter {
                it.orderStatus.equals("Preparing", ignoreCase = true) ||
                    it.orderStatus.equals("In Kitchen", ignoreCase = true)
            }
            val ready = orders.filter { it.orderStatus.equals("Ready", ignoreCase = true) }
            val completed = orders.filter { it.orderStatus.equals("Completed", ignoreCase = true) }
            val activeOrders = orders.filter {
                !it.orderStatus.equals("Completed", ignoreCase = true) &&
                    !it.orderStatus.equals("Cancelled", ignoreCase = true)
            }

            binding.incomingOrdersTv.text = "Active Pipeline: ${activeOrders.size} orders"
            binding.pendingOrdersTv.text = "Pending / Awaiting Confirmation: ${awaitingConfirmation.size}"
            binding.confirmedOrdersTv.text = "Confirmed (In Queue): ${confirmed.size}"
            binding.sentToKitchenTv.text = "Preparing in Kitchen: ${inKitchen.size}"
            binding.kitchenPrepStatusTv.text = "Status Summary: ${inKitchen.size} Preparing • ${ready.size} Ready • ${completed.size} Completed"

            if (activeOrders.isEmpty()) {
                binding.ordersContainer.addView(
                    CafeUiHelper.createEmptyStateText(requireContext(), "No active customer orders right now.")
                )
            } else {
                for (order in activeOrders) {
                    addOrderManagementRow(order)
                }
            }
        }

        logsListener = DashboardRepository.observeActivityLogs { logs ->
            if (!isAdded || _binding == null) return@observeActivityLogs
            binding.activityLogsContainer.removeAllViews()

            if (logs.isEmpty()) {
                binding.activityLogsContainer.addView(TextView(requireContext()).apply {
                    text = "No recent employee activity logs."
                    setTextColor(requireContext().getColor(R.color.muted_text))
                })
            } else {
                for (log in logs.take(10)) {
                    val actor = log["actorName"] as? String ?: "Staff"
                    val role = log["role"] as? String ?: "staff"
                    val details = log["details"] as? String ?: ""
                    val ts = (log["timestamp"] as? Long) ?: System.currentTimeMillis()
                    binding.activityLogsContainer.addView(TextView(requireContext()).apply {
                        text = "• [${role.uppercase()}] $actor: $details • ${DashboardRepository.formatKarachiTime(ts, "hh:mm a")}"
                        setTextColor(requireContext().getColor(R.color.muted_text))
                        textSize = 12f
                        setPadding(0, dp(3), 0, dp(3))
                    })
                }
            }
        }
    }

    private fun listenToInventoryAndTransactions() {
        inventoryListener = DashboardRepository.observeInventory { items ->
            if (!isAdded || _binding == null) return@observeInventory
            binding.inventoryContainer.removeAllViews()

            val lowStockItems = items.filter { it.stockQuantity <= it.reorderLevel }
            binding.inventoryCountTv.text = "Total Managed Stock Items: ${items.size}"

            if (items.isEmpty()) {
                binding.lowStockAlertsTv.text = "No stock items registered yet."
                binding.lowStockAlertsTv.setTextColor(requireContext().getColor(R.color.muted_text))
                binding.inventoryContainer.addView(TextView(requireContext()).apply {
                    text = "Tap 'Add Raw Material Item' or ask the Owner to seed default inventory."
                    setTextColor(requireContext().getColor(R.color.muted_text))
                    setPadding(0, dp(10), 0, dp(10))
                })
                return@observeInventory
            }

            if (lowStockItems.isNotEmpty()) {
                val lowNames = lowStockItems.joinToString(", ") {
                    "${it.itemName} (${DashboardRepository.roundQty(it.stockQuantity)} ${it.unit})"
                }
                binding.lowStockAlertsTv.text = "Low Stock Alerts (${lowStockItems.size}): $lowNames"
                binding.lowStockAlertsTv.setTextColor(requireContext().getColor(R.color.cafe_error))
            } else {
                binding.lowStockAlertsTv.text = "All stock levels healthy — no low-stock alerts."
                binding.lowStockAlertsTv.setTextColor(requireContext().getColor(R.color.cafe_success))
            }

            for (item in items) {
                addInventoryItemRow(item)
            }
        }

        inventoryTxListener = DashboardRepository.observeInventoryTransactions { txs ->
            if (!isAdded || _binding == null) return@observeInventoryTransactions
            binding.inventoryTxContainer.removeAllViews()

            if (txs.isEmpty()) {
                binding.inventoryTxContainer.addView(TextView(requireContext()).apply {
                    text = "No stock transactions recorded yet."
                    setTextColor(requireContext().getColor(R.color.muted_text))
                    setPadding(0, dp(8), 0, dp(8))
                })
            } else {
                for (tx in txs.take(12)) {
                    val sign = if (tx.changeAmount > 0) "+" else ""
                    binding.inventoryTxContainer.addView(TextView(requireContext()).apply {
                        text = "• [${tx.type}] ${tx.itemName}: $sign${DashboardRepository.roundQty(tx.changeAmount)} ${tx.unit} (Now: ${DashboardRepository.roundQty(tx.newStockQuantity)} ${tx.unit}) • ${tx.actorName} • ${DashboardRepository.formatKarachiTime(tx.timestamp)}"
                        setTextColor(requireContext().getColor(if (tx.changeAmount < 0) R.color.cafe_error else R.color.cafe_success))
                        textSize = 12f
                        setPadding(0, dp(3), 0, dp(3))
                    })
                }
            }
        }
    }

    private fun addInventoryItemRow(item: InventoryItem) {
        val (card, rowLayout) = CafeUiHelper.createItemCard(
            requireContext(),
            bgColorRes = R.color.cafe_background,
            paddingDp = 12,
            bottomMarginDp = 10
        )

        val isLow = item.stockQuantity <= item.reorderLevel
        val headerRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        headerRow.addView(TextView(requireContext()).apply {
            text = item.itemName
            setTextColor(requireContext().getColor(R.color.main_text))
            textSize = 14f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val statusLabel = if (isLow) "Low Stock" else "Healthy"
        val (fg, bg, _) = CafeUiHelper.statusStyleFor(if (isLow) "Rejected" else "Verified")
        headerRow.addView(CafeUiHelper.createStatusPill(requireContext(), statusLabel, fg, bg))
        rowLayout.addView(headerRow)

        rowLayout.addView(TextView(requireContext()).apply {
            text = "Stock: ${DashboardRepository.roundQty(item.stockQuantity)} ${item.unit} • Min: ${item.reorderLevel} ${item.unit}\n${item.category} • ${item.supplierName.ifEmpty { "Local Vendor" }}"
            setTextColor(requireContext().getColor(R.color.secondary_text))
            textSize = 12f
            setPadding(0, dp(4), 0, 0)
        })

        val ratio = if (item.reorderLevel > 0) ((item.stockQuantity / (item.reorderLevel * 2.5)) * 100).toInt().coerceIn(5, 100) else 100
        rowLayout.addView(android.widget.ProgressBar(requireContext(), null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = ratio
            progressTintList = android.content.res.ColorStateList.valueOf(
                requireContext().getColor(if (isLow) R.color.cafe_error else R.color.cafe_success)
            )
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(requireContext().getColor(R.color.divider_color))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(5)).apply {
                topMargin = dp(8)
            }
        })

        val btns = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }
        btns.addView(actionBtn("Restock") { showRestockDialog(item) })
        btns.addView(actionBtn("Edit", marginStartDp = 6) { showAddEditInventoryDialog(item) })
        btns.addView(actionBtn("Delete", marginStartDp = 6, colorRes = R.color.cafe_error) {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Delete Inventory Item")
                .setMessage("Remove '${item.itemName}' from inventory tracking?")
                .setPositiveButton("Delete") { _, _ ->
                    DashboardRepository.deleteInventoryItem(item.id, item.itemName, currentUser?.name ?: "Manager", onSuccess = {
                        if (isAdded) Toast.makeText(requireContext(), "Deleted ${item.itemName}", Toast.LENGTH_SHORT).show()
                    }, onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                    })
                }
                .setNegativeButton("Cancel", null)
                .show()
        })

        rowLayout.addView(btns)
        binding.inventoryContainer.addView(card)
    }

    private fun showRestockDialog(item: InventoryItem) {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val p = dp(16)
            setPadding(p, dp(10), p, dp(6))
        }
        val qtyEt = EditText(requireContext()).apply {
            hint = "Quantity to add (${item.unit})"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val supplierEt = EditText(requireContext()).apply {
            hint = "Supplier Name"
            setText(item.supplierName.ifEmpty { "Local Vendor" })
        }
        layout.addView(qtyEt)
        layout.addView(supplierEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Restock ${item.itemName}")
            .setView(layout)
            .setPositiveButton("Record Restock") { _, _ ->
                val addQty = qtyEt.text.toString().toDoubleOrNull() ?: 0.0
                if (addQty <= 0.0) {
                    Toast.makeText(requireContext(), "Enter a valid positive quantity", Toast.LENGTH_SHORT).show()
                } else {
                    DashboardRepository.restockInventoryItem(
                        itemId = item.id,
                        addedQuantity = addQty,
                        supplierName = supplierEt.text.toString().trim(),
                        actorName = currentUser?.name ?: "Manager",
                        onSuccess = {
                            if (isAdded) Toast.makeText(requireContext(), "Restocked $addQty ${item.unit} of ${item.itemName}", Toast.LENGTH_SHORT).show()
                        },
                        onFailure = { e ->
                            if (isAdded) Toast.makeText(requireContext(), "Restock failed: $e", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAddEditInventoryDialog(item: InventoryItem?) {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val p = dp(16)
            setPadding(p, dp(10), p, dp(6))
        }
        val nameEt = EditText(requireContext()).apply { hint = "Item Name"; setText(item?.itemName ?: "") }
        val categoryEt = EditText(requireContext()).apply { hint = "Category"; setText(item?.category ?: "Raw Materials") }
        val stockEt = EditText(requireContext()).apply {
            hint = "Stock Quantity"
            setText(item?.stockQuantity?.toString() ?: "10.0")
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val unitEt = EditText(requireContext()).apply { hint = "Unit (kg, litres, pieces)"; setText(item?.unit ?: "kg") }
        val thresholdEt = EditText(requireContext()).apply {
            hint = "Low-Stock Threshold"
            setText(item?.reorderLevel?.toString() ?: "5.0")
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val supplierEt = EditText(requireContext()).apply { hint = "Supplier Name"; setText(item?.supplierName ?: "Local Vendor") }

        layout.addView(nameEt)
        layout.addView(categoryEt)
        layout.addView(stockEt)
        layout.addView(unitEt)
        layout.addView(thresholdEt)
        layout.addView(supplierEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (item == null) "Add Raw Material Item" else "Edit ${item.itemName}")
            .setView(layout)
            .setPositiveButton("Save Item") { _, _ ->
                val name = nameEt.text.toString().trim()
                if (name.isEmpty()) {
                    Toast.makeText(requireContext(), "Enter item name", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val stock = stockEt.text.toString().toDoubleOrNull() ?: 0.0
                val threshold = thresholdEt.text.toString().toDoubleOrNull() ?: 5.0
                val newItem = InventoryItem(
                    id = item?.id ?: "",
                    itemName = name,
                    category = categoryEt.text.toString().trim().ifEmpty { "Raw Materials" },
                    stockQuantity = stock,
                    unit = unitEt.text.toString().trim().ifEmpty { "kg" },
                    reorderLevel = threshold,
                    isLowStock = stock <= threshold,
                    supplierName = supplierEt.text.toString().trim().ifEmpty { "Local Vendor" }
                )
                DashboardRepository.saveInventoryItem(newItem, currentUser?.name ?: "Manager", onSuccess = {
                    if (isAdded) Toast.makeText(requireContext(), "Saved '$name'!", Toast.LENGTH_SHORT).show()
                }, onFailure = { e ->
                    if (isAdded) Toast.makeText(requireContext(), "Save failed: $e", Toast.LENGTH_SHORT).show()
                })
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun addOrderManagementRow(order: Order) {
        val (card, rowLayout) = CafeUiHelper.createItemCard(
            requireContext(),
            bgColorRes = R.color.cafe_background,
            paddingDp = 12,
            bottomMarginDp = 10
        )

        val itemsSummary = order.items.joinToString(", ") { item ->
            "${item.quantity}x ${item.itemName}" + if (item.instructions.isNotBlank()) " (${item.instructions})" else ""
        }
        val assignedStaff = order.preparedBy.ifEmpty { "Unassigned" }
        val actor = currentUser?.name ?: "Manager"

        val headerRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        headerRow.addView(TextView(requireContext()).apply {
            text = "#${order.orderId.takeLast(6)} • ${order.tableNumber}"
            setTextColor(requireContext().getColor(R.color.main_text))
            textSize = 14f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val (fg, bg, stroke) = CafeUiHelper.statusStyleFor(order.orderStatus)
        headerRow.addView(CafeUiHelper.createStatusPill(requireContext(), order.orderStatus, fg, bg, stroke))
        rowLayout.addView(headerRow)

        rowLayout.addView(TextView(requireContext()).apply {
            text = "$itemsSummary\n${CafeUiHelper.formatPkr(order.totalAmount)} • ${order.paymentStatus} (${order.paymentMethod})\nAssigned: $assignedStaff • ${DashboardRepository.formatKarachiTime(order.createdAt, "hh:mm a")}"
            setTextColor(requireContext().getColor(R.color.secondary_text))
            textSize = 12f
            setPadding(0, dp(4), 0, 0)
        })

        val btns = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(8), 0, 0)
        }

        val statusLower = order.orderStatus.lowercase()
        when (statusLower) {
            "awaiting payment", "pending", "pending confirmation", "payment submitted", "payment verification" -> {
                btns.addView(actionBtn("Send to Kitchen") {
                    DashboardRepository.updateOrderStatus(order.orderId, "Confirmed", actor, "manager", onSuccess = {
                        if (isAdded) Toast.makeText(requireContext(), "Confirmed & sent to kitchen (stock deducted)!", Toast.LENGTH_SHORT).show()
                    }, onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_LONG).show()
                    })
                })
            }
            "ready" -> {
                btns.addView(actionBtn("Mark Completed") {
                    DashboardRepository.updateOrderStatus(order.orderId, "Completed", actor, "manager", onSuccess = {
                        if (isAdded) Toast.makeText(requireContext(), "Order marked Completed!", Toast.LENGTH_SHORT).show()
                    }, onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                    })
                })
            }
        }

        btns.addView(actionBtn("Assign Staff", marginStartDp = if (btns.childCount > 0) 6 else 0) {
            showAssignStaffDialog(order)
        })

        btns.addView(actionBtn("Cancel", marginStartDp = 6, colorRes = R.color.cafe_error) {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Cancel Order #${order.orderId.takeLast(6)}")
                .setMessage("Cancel this order? If stock was already deducted, it will be automatically restored.")
                .setPositiveButton("Cancel Order") { _, _ ->
                    DashboardRepository.updateOrderStatus(order.orderId, "Cancelled", actor, "manager", onSuccess = {
                        if (isAdded) Toast.makeText(requireContext(), "Order cancelled", Toast.LENGTH_SHORT).show()
                    }, onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                    })
                }
                .setNegativeButton("Keep", null)
                .show()
        })

        rowLayout.addView(btns)
        binding.ordersContainer.addView(card)
    }

    private fun showAssignStaffDialog(order: Order) {
        if (kitchenStaffList.isEmpty()) {
            Toast.makeText(requireContext(), "No active kitchen staff found. Add or seed staff first.", Toast.LENGTH_SHORT).show()
            return
        }

        val staffNames = kitchenStaffList.map { "${it.name} (${it.kitchenDesignation.ifEmpty { "Chef" }})" }.toTypedArray()
        val spinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, staffNames)
            val p = dp(16)
            setPadding(p, p, p, p)
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Assign Staff — Order #${order.orderId.takeLast(6)}")
            .setView(spinner)
            .setPositiveButton("Assign") { _, _ ->
                val selectedStaff = kitchenStaffList[spinner.selectedItemPosition]
                DashboardRepository.assignOrderToStaff(order.orderId, selectedStaff.name, currentUser?.name ?: "Manager", onSuccess = {
                    if (isAdded) Toast.makeText(requireContext(), "Assigned to ${selectedStaff.name}", Toast.LENGTH_SHORT).show()
                }, onFailure = { e ->
                    if (isAdded) Toast.makeText(requireContext(), "Assignment failed: $e", Toast.LENGTH_SHORT).show()
                })
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun thinDivider(): View = View(requireContext()).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
            setMargins(0, dp(4), 0, dp(4))
        }
        setBackgroundColor(requireContext().getColor(R.color.divider_color))
    }

    private fun actionBtn(label: String, marginStartDp: Int = 0, colorRes: Int = R.color.main_text, onClick: () -> Unit): MaterialButton =
        MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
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

    override fun onDestroyView() {
        ordersListener?.remove()
        logsListener?.remove()
        inventoryListener?.remove()
        inventoryTxListener?.remove()
        kitchenStaffListener?.remove()
        attendanceTodayListener?.remove()
        super.onDestroyView()
        _binding = null
    }
}
