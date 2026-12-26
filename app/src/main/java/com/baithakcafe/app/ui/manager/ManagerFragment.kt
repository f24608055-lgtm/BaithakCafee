package com.baithakcafe.app.ui.manager

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.baithakcafe.app.R
import com.baithakcafe.app.data.models.Order
import com.baithakcafe.app.data.models.User
import com.baithakcafe.app.data.remote.AuthManager
import com.baithakcafe.app.data.remote.DashboardRepository
import com.baithakcafe.app.databinding.FragmentManagerBinding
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
            },
            onUnauthorized = { errorMsg ->
                if (!isAdded) return@verifyRole
                Toast.makeText(requireContext(), errorMsg, Toast.LENGTH_LONG).show()
                findNavController().navigate(R.id.action_manager_to_login)
            }
        )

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

    private fun addOrderManagementRow(order: Order) {
        val rowLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val p = (12 * resources.displayMetrics.density).toInt()
            setPadding(0, p, 0, p)
        }

        val itemsSummary = order.items.joinToString(", ") { "${it.quantity}x ${it.itemName}" }
        val assignedStaff = if (order.preparedBy.isNotEmpty()) order.preparedBy else "Unassigned"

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
        _binding = null
    }
}
