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
import com.baithakcafe.app.data.models.InventoryItem
import com.baithakcafe.app.data.models.Order
import com.baithakcafe.app.data.models.User
import com.baithakcafe.app.data.remote.AuthManager
import com.baithakcafe.app.data.remote.DashboardRepository
import com.baithakcafe.app.databinding.FragmentManagerBinding
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.firestore.ListenerRegistration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@SuppressLint("SetTextI18n")
class ManagerFragment : Fragment(R.layout.fragment_manager) {

    private var _binding: FragmentManagerBinding? = null
    private val binding get() = _binding!!
    private var ordersListener: ListenerRegistration? = null
    private var logsListener: ListenerRegistration? = null
    private var inventoryListener: ListenerRegistration? = null
    private var inventoryTxListener: ListenerRegistration? = null
    private var currentUser: User? = null
    private val kitchenStaffList = mutableListOf<User>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentManagerBinding.bind(view)

        // Backend role verification: Manager & Owner permitted; Owner-only financials hidden
        AuthManager.verifyRole(
            allowedRoles = listOf("manager", "owner"),
            onAuthorized = { user ->
                if (!isAdded) return@verifyRole
                currentUser = user
                setupManagerUI(user)
                loadKitchenStaff()
                listenToOrdersAndLogs()
                listenToInventoryAndTransactions()
            },
            onUnauthorized = { errorMsg ->
                if (!isAdded) return@verifyRole
                Toast.makeText(requireContext(), errorMsg, Toast.LENGTH_LONG).show()
                findNavController().navigate(R.id.action_manager_to_login)
            }
        )

        binding.addInventoryItemBtn.setOnClickListener {
            showAddEditInventoryDialog(null)
        }

        binding.logoutButton.setOnClickListener {
            AuthManager.logout()
            Toast.makeText(requireContext(), "Logged out successfully", Toast.LENGTH_SHORT).show()
            findNavController().navigate(R.id.action_manager_to_login)
        }
    }

    private fun setupManagerUI(user: User) {
        binding.welcomeTextView.text = getString(R.string.welcome_format, user.name.ifEmpty { "Manager" })
        binding.emailTextView.text = user.email
        binding.roleTextView.text = getString(R.string.role_format, "Manager")
    }

    private fun loadKitchenStaff() {
        AuthManager.db.collection("users")
            .whereEqualTo("role", "kitchen")
            .get()
            .addOnSuccessListener { snapshot ->
                if (!isAdded) return@addOnSuccessListener
                kitchenStaffList.clear()
                val staff = snapshot.documents.mapNotNull { it.toObject(User::class.java) }
                kitchenStaffList.addAll(staff)
            }
    }

    private fun listenToOrdersAndLogs() {
        ordersListener = DashboardRepository.observeOrders { orders ->
            if (!isAdded) return@observeOrders
            binding.ordersContainer.removeAllViews()

            val pending = orders.filter { it.orderStatus.equals("Pending", ignoreCase = true) || it.orderStatus.equals("Awaiting Payment", ignoreCase = true) || it.orderStatus.equals("Payment Submitted", ignoreCase = true) || it.orderStatus.equals("Payment Verification", ignoreCase = true) }
            val confirmed = orders.filter { it.orderStatus.equals("Confirmed", ignoreCase = true) }
            val inKitchen = orders.filter { it.orderStatus.equals("Preparing", ignoreCase = true) || it.orderStatus.equals("In Kitchen", ignoreCase = true) }
            val ready = orders.filter { it.orderStatus.equals("Ready", ignoreCase = true) }
            val completed = orders.filter { it.orderStatus.equals("Completed", ignoreCase = true) }

            binding.incomingOrdersTv.text = "Incoming Orders: ${pending.size}"
            binding.pendingOrdersTv.text = "Pending / Unpaid: ${pending.size}"
            binding.confirmedOrdersTv.text = "Confirmed Orders: ${confirmed.size}"
            binding.sentToKitchenTv.text = "Sent to Kitchen: ${inKitchen.size}"
            binding.kitchenPrepStatusTv.text = "Kitchen Prep Status: ${inKitchen.size} Preparing, ${ready.size} Ready, ${completed.size} Completed"

            if (orders.isEmpty()) {
                val emptyTv = TextView(requireContext()).apply {
                    text = "No active customer orders."
                    setTextColor(requireContext().getColor(R.color.muted_text))
                    setPadding(0, 16, 0, 16)
                }
                binding.ordersContainer.addView(emptyTv)
            } else {
                for (order in orders.filter { !it.orderStatus.equals("Completed", ignoreCase = true) }) {
                    addOrderManagementRow(order)
                }
            }
        }

        logsListener = DashboardRepository.observeActivityLogs { logs ->
            if (isAdded) {
                binding.activityLogsContainer.removeAllViews()

                if (logs.isEmpty()) {
                    val emptyTv = TextView(requireContext()).apply {
                        text = "No recent employee activity logs."
                        setTextColor(requireContext().getColor(R.color.muted_text))
                    }
                    binding.activityLogsContainer.addView(emptyTv)
                } else {
                    for (log in logs.take(8)) {
                        val actor = log["actorName"] as? String ?: "Staff"
                        val role = log["role"] as? String ?: "staff"
                        val details = log["details"] as? String ?: ""
                        val logTv = TextView(requireContext()).apply {
                            text = "• [$role] $actor: $details"
                            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                            setTextColor(requireContext().getColor(R.color.muted_text))
                            setPadding(0, 4, 0, 4)
                        }
                        binding.activityLogsContainer.addView(logTv)
                    }
                }
            }
        }
    }

    private fun listenToInventoryAndTransactions() {
        inventoryListener = DashboardRepository.observeInventory { items ->
            if (!isAdded) return@observeInventory
            binding.inventoryContainer.removeAllViews()

            val lowStockItems = items.filter { it.stockQuantity <= it.reorderLevel }
            binding.inventoryCountTv.text = "Total Managed Stock Items: ${items.size}"

            if (lowStockItems.isNotEmpty()) {
                val lowNames = lowStockItems.joinToString(", ") { "${it.itemName} (${it.stockQuantity} ${it.unit})" }
                binding.lowStockAlertsTv.text = "⚠️ Low Stock Alerts (${lowStockItems.size}): $lowNames"
                binding.lowStockAlertsTv.setTextColor(requireContext().getColor(R.color.cafe_error))
            } else {
                binding.lowStockAlertsTv.text = "✅ Stock Levels Healthy (No Low-Stock Alerts)"
                binding.lowStockAlertsTv.setTextColor(requireContext().getColor(R.color.cafe_primary))
            }

            if (items.isEmpty()) {
                val emptyTv = TextView(requireContext()).apply {
                    text = "No raw material items in inventory. Tap 'Add Raw Material Item' or Seed Data."
                    setTextColor(requireContext().getColor(R.color.muted_text))
                    setPadding(0, 16, 0, 16)
                }
                binding.inventoryContainer.addView(emptyTv)
            } else {
                for (item in items) {
                    addInventoryItemRow(item)
                }
            }
        }

        inventoryTxListener = DashboardRepository.observeInventoryTransactions { txs ->
            if (!isAdded) return@observeInventoryTransactions
            binding.inventoryTxContainer.removeAllViews()

            if (txs.isEmpty()) {
                val emptyTv = TextView(requireContext()).apply {
                    text = "No stock transactions recorded yet."
                    setTextColor(requireContext().getColor(R.color.muted_text))
                    setPadding(0, 16, 0, 16)
                }
                binding.inventoryTxContainer.addView(emptyTv)
            } else {
                val sdf = SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault())
                for (tx in txs.take(10)) {
                    val sign = if (tx.changeAmount > 0) "+" else ""
                    val txTv = TextView(requireContext()).apply {
                        text = "• [${tx.type}] ${tx.itemName}: $sign${tx.changeAmount} ${tx.unit} (New Stock: ${tx.newStockQuantity} ${tx.unit}) by ${tx.actorName} at ${sdf.format(Date(tx.timestamp))}"
                        setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                        setTextColor(if (tx.changeAmount < 0) requireContext().getColor(R.color.cafe_primary) else requireContext().getColor(R.color.main_text))
                        setPadding(0, 4, 0, 4)
                    }
                    binding.inventoryTxContainer.addView(txTv)
                }
            }
        }
    }

    private fun addInventoryItemRow(item: InventoryItem) {
        val rowLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val p = (10 * resources.displayMetrics.density).toInt()
            setPadding(0, p, 0, p)
        }

        val isLow = item.stockQuantity <= item.reorderLevel
        val statusBadge = if (isLow) " ⚠️ LOW STOCK" else " ✅"

        val titleTv = TextView(requireContext()).apply {
            text = "${item.itemName}$statusBadge"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            setTextColor(if (isLow) requireContext().getColor(R.color.cafe_error) else requireContext().getColor(R.color.main_text))
        }

        val detailsTv = TextView(requireContext()).apply {
            text = "Current Stock: ${item.stockQuantity} ${item.unit} | Min Threshold: ${item.reorderLevel} ${item.unit}\nCategory: ${item.category} • Supplier: ${item.supplierName.ifEmpty { "Local Vendor" }}"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
            setTextColor(requireContext().getColor(R.color.muted_text))
        }

        val buttonContainer = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            val marginTop = (6 * resources.displayMetrics.density).toInt()
            setPadding(0, marginTop, 0, 0)
        }

        val restockBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Restock"
            textSize = 11f
            setOnClickListener {
                showRestockDialog(item)
            }
        }

        val editBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Edit Item"
            textSize = 11f
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = (8 * resources.displayMetrics.density).toInt()
            }
            layoutParams = params
            setOnClickListener {
                showAddEditInventoryDialog(item)
            }
        }

        buttonContainer.addView(restockBtn)
        buttonContainer.addView(editBtn)

        rowLayout.addView(titleTv)
        rowLayout.addView(detailsTv)
        rowLayout.addView(buttonContainer)

        val divider = View(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                setMargins(0, (6 * resources.displayMetrics.density).toInt(), 0, 0)
            }
            setBackgroundColor(requireContext().getColor(R.color.input_background))
        }

        binding.inventoryContainer.addView(rowLayout)
        binding.inventoryContainer.addView(divider)
    }

    private fun showRestockDialog(item: InventoryItem) {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val p = (16 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }

        val qtyEt = EditText(requireContext()).apply {
            hint = "Quantity to add in ${item.unit} (e.g. 5.0)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        val supplierEt = EditText(requireContext()).apply {
            hint = "Supplier Name"
            setText(item.supplierName.ifEmpty { "Local Vendor" })
            inputType = InputType.TYPE_CLASS_TEXT
        }

        layout.addView(qtyEt)
        layout.addView(supplierEt)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Record Restock Purchase for ${item.itemName}")
            .setView(layout)
            .setPositiveButton("Record Purchase") { dialog, _ ->
                val addQty = qtyEt.text.toString().toDoubleOrNull() ?: 0.0
                val supplier = supplierEt.text.toString().trim()
                if (addQty <= 0.0) {
                    Toast.makeText(requireContext(), "Please enter a valid positive quantity", Toast.LENGTH_SHORT).show()
                } else {
                    DashboardRepository.restockInventoryItem(
                        itemId = item.id,
                        addedQuantity = addQty,
                        supplierName = supplier,
                        actorName = currentUser?.name ?: "Manager",
                        onSuccess = {
                            Toast.makeText(requireContext(), "Restocked $addQty ${item.unit} to ${item.itemName}", Toast.LENGTH_SHORT).show()
                        },
                        onFailure = { errorMsg ->
                            Toast.makeText(requireContext(), "Restock failed: $errorMsg", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun showAddEditInventoryDialog(item: InventoryItem?) {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val p = (16 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }

        val nameEt = EditText(requireContext()).apply {
            hint = "Item Name (e.g. Tea, Milk, Sugar)"
            setText(item?.itemName ?: "")
            inputType = InputType.TYPE_CLASS_TEXT
        }

        val categoryEt = EditText(requireContext()).apply {
            hint = "Category (e.g. Dairy, Grains, Bakery)"
            setText(item?.category ?: "Raw Materials")
            inputType = InputType.TYPE_CLASS_TEXT
        }

        val stockEt = EditText(requireContext()).apply {
            hint = "Stock Quantity"
            setText(item?.stockQuantity?.toString() ?: "10.0")
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        val unitEt = EditText(requireContext()).apply {
            hint = "Unit (kg, litres, loaves, pieces, bottles)"
            setText(item?.unit ?: "kg")
            inputType = InputType.TYPE_CLASS_TEXT
        }

        val thresholdEt = EditText(requireContext()).apply {
            hint = "Minimum Low-Stock Threshold"
            setText(item?.reorderLevel?.toString() ?: "5.0")
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        val supplierEt = EditText(requireContext()).apply {
            hint = "Supplier Name"
            setText(item?.supplierName ?: "Local Vendor")
            inputType = InputType.TYPE_CLASS_TEXT
        }

        layout.addView(nameEt)
        layout.addView(categoryEt)
        layout.addView(stockEt)
        layout.addView(unitEt)
        layout.addView(thresholdEt)
        layout.addView(supplierEt)

        val title = if (item == null) "Add New Inventory Raw Material" else "Edit ${item.itemName}"

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(title)
            .setView(layout)
            .setPositiveButton("Save Item") { dialog, _ ->
                val name = nameEt.text.toString().trim()
                val category = categoryEt.text.toString().trim()
                val stock = stockEt.text.toString().toDoubleOrNull() ?: 0.0
                val unit = unitEt.text.toString().trim().ifEmpty { "kg" }
                val threshold = thresholdEt.text.toString().toDoubleOrNull() ?: 5.0
                val supplier = supplierEt.text.toString().trim().ifEmpty { "Local Vendor" }

                if (name.isEmpty()) {
                    Toast.makeText(requireContext(), "Please enter item name", Toast.LENGTH_SHORT).show()
                } else {
                    val newItem = InventoryItem(
                        id = item?.id ?: "",
                        itemName = name,
                        category = category,
                        stockQuantity = stock,
                        unit = unit,
                        reorderLevel = threshold,
                        isLowStock = stock <= threshold,
                        supplierName = supplier
                    )
                    DashboardRepository.saveInventoryItem(
                        item = newItem,
                        actorName = currentUser?.name ?: "Manager",
                        onSuccess = {
                            Toast.makeText(requireContext(), "Saved '$name' to Inventory!", Toast.LENGTH_SHORT).show()
                        },
                        onFailure = { errorMsg ->
                            Toast.makeText(requireContext(), "Save failed: $errorMsg", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun addOrderManagementRow(order: Order) {
        val rowLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val p = (12 * resources.displayMetrics.density).toInt()
            setPadding(0, p, 0, p)
        }

        val itemsSummary = order.items.joinToString(", ") { item ->
            "${item.quantity}x ${item.itemName}" + if (item.instructions.isNotBlank()) " (${item.instructions})" else ""
        }
        val assignedStaff = order.preparedBy.ifEmpty { "Unassigned" }

        val titleTv = TextView(requireContext()).apply {
            text = "Order #${order.orderId.takeLast(6)} • ${order.tableNumber}\nStatus: ${order.orderStatus.uppercase()} • Payment: ${order.paymentStatus}"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            setTextColor(requireContext().getColor(R.color.main_text))
        }

        val detailsTv = TextView(requireContext()).apply {
            text = "Dishes: $itemsSummary\nTotal: PKR ${String.format(Locale.getDefault(), "%.2f", order.totalAmount)} • Assigned Staff: $assignedStaff"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
            setTextColor(requireContext().getColor(R.color.muted_text))
        }

        val buttonContainer = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            val marginTop = (8 * resources.displayMetrics.density).toInt()
            setPadding(0, marginTop, 0, 0)
        }

        // Direct to Kitchen button
        if (order.orderStatus.equals("Awaiting Payment", ignoreCase = true) || order.orderStatus.equals("Pending Confirmation", ignoreCase = true) || order.orderStatus.equals("Payment Verification", ignoreCase = true)) {
            val directKitchenBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = "Direct to Kitchen"
                textSize = 11f
                setOnClickListener {
                    DashboardRepository.updateOrderStatus(order.orderId, "Confirmed", currentUser?.name ?: "Manager", "manager", onSuccess = {
                        Toast.makeText(requireContext(), "Order directed to kitchen!", Toast.LENGTH_SHORT).show()
                    }, onFailure = { e -> Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show() })
                }
            }
            buttonContainer.addView(directKitchenBtn)
        }

        // Assign Staff button
        val assignBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Assign Staff"
            textSize = 11f
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = (8 * resources.displayMetrics.density).toInt()
            }
            layoutParams = params
            setOnClickListener {
                showAssignStaffDialog(order)
            }
        }
        buttonContainer.addView(assignBtn)

        rowLayout.addView(titleTv)
        rowLayout.addView(detailsTv)
        rowLayout.addView(buttonContainer)

        val divider = View(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                setMargins(0, (8 * resources.displayMetrics.density).toInt(), 0, 0)
            }
            setBackgroundColor(requireContext().getColor(R.color.input_background))
        }

        binding.ordersContainer.addView(rowLayout)
        binding.ordersContainer.addView(divider)
    }

    private fun showAssignStaffDialog(order: Order) {
        if (kitchenStaffList.isEmpty()) {
            Toast.makeText(requireContext(), "No kitchen staff accounts found. (Seed Data first)", Toast.LENGTH_SHORT).show()
            return
        }

        val staffNames = kitchenStaffList.map { "${it.name} (${it.kitchenDesignation})" }.toTypedArray()
        val spinner = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, staffNames)
            val p = (16 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Assign Kitchen Staff to Order #${order.orderId.takeLast(6)}")
            .setView(spinner)
            .setPositiveButton("Assign") { dialog, _ ->
                val selectedIndex = spinner.selectedItemPosition
                val selectedStaff = kitchenStaffList[selectedIndex]
                DashboardRepository.assignOrderToStaff(order.orderId, selectedStaff.name, currentUser?.name ?: "Manager", onSuccess = {
                    Toast.makeText(requireContext(), "Assigned to ${selectedStaff.name}", Toast.LENGTH_SHORT).show()
                }, onFailure = { e ->
                    Toast.makeText(requireContext(), "Assignment failed: $e", Toast.LENGTH_SHORT).show()
                })
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        ordersListener?.remove()
        logsListener?.remove()
        inventoryListener?.remove()
        inventoryTxListener?.remove()
        _binding = null
    }
}
