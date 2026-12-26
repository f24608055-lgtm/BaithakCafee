package com.baithakcafe.app.ui.kitchen

import android.annotation.SuppressLint
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.baithakcafe.app.R
import com.baithakcafe.app.data.models.Order
import com.baithakcafe.app.data.models.User
import com.baithakcafe.app.data.remote.AuthManager
import com.baithakcafe.app.data.remote.DashboardRepository
import com.baithakcafe.app.databinding.FragmentKitchenBinding
import com.google.android.material.button.MaterialButton
import com.google.firebase.firestore.ListenerRegistration

@SuppressLint("SetTextI18n")
class KitchenFragment : Fragment(R.layout.fragment_kitchen) {

    private var _binding: FragmentKitchenBinding? = null
    private val binding get() = _binding!!
    private var ordersListener: ListenerRegistration? = null
    private var currentUser: User? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentKitchenBinding.bind(view)

        // Backend role verification for Kitchen portal
        AuthManager.verifyRole(
            allowedRoles = listOf("kitchen", "manager", "owner"),
            onAuthorized = { user ->
                if (!isAdded) return@verifyRole
                currentUser = user
                setupKitchenUI(user)
                listenToKitchenQueue()
            },
            onUnauthorized = { errorMsg ->
                if (!isAdded) return@verifyRole
                Toast.makeText(requireContext(), errorMsg, Toast.LENGTH_LONG).show()
                findNavController().navigate(R.id.action_kitchen_to_login)
            }
        )

        binding.kitchenClockInBtn.setOnClickListener {
            val user = currentUser
            if (user != null) {
                DashboardRepository.recordAttendance(
                    userUid = user.uid,
                    userName = user.name.ifEmpty { "Kitchen Staff" },
                    role = "kitchen",
                    onSuccess = {
                        if (isAdded) {
                            Toast.makeText(requireContext(), "Kitchen Clock-In recorded!", Toast.LENGTH_SHORT).show()
                            binding.kitchenAttendanceStatusTv.text = "Kitchen Duty: Clocked In Today"
                        }
                    },
                    onFailure = { errorMsg ->
                        if (isAdded) {
                            Toast.makeText(requireContext(), "Clock-In failed: $errorMsg", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }

        binding.logoutButton.setOnClickListener {
            AuthManager.logout()
            Toast.makeText(requireContext(), "Logged out successfully", Toast.LENGTH_SHORT).show()
            findNavController().navigate(R.id.action_kitchen_to_login)
        }
    }

    private fun setupKitchenUI(user: User) {
        binding.welcomeTextView.text = getString(R.string.welcome_format, user.name.ifEmpty { "Kitchen Staff" })
        binding.emailTextView.text = user.email
        binding.roleTextView.text = getString(R.string.role_format, "Kitchen")
        binding.designationTextView.text = "Designation: ${user.kitchenDesignation.ifEmpty { "Head Chef" }}"
    }

    private fun listenToKitchenQueue() {
        ordersListener = DashboardRepository.observeOrders { orders ->
            if (!isAdded) return@observeOrders
            binding.kitchenOrdersContainer.removeAllViews()

            val completedCount = orders.count { it.orderStatus.equals("Completed", ignoreCase = true) }
            binding.completedOrdersCountTv.text = "Completed Orders Shift Total: $completedCount Orders"

            val activeKitchenOrders = orders.filter {
                it.orderStatus.equals("Confirmed", ignoreCase = true) ||
                it.orderStatus.equals("In Kitchen", ignoreCase = true) ||
                it.orderStatus.equals("Preparing", ignoreCase = true) ||
                it.orderStatus.equals("Ready", ignoreCase = true)
            }

            if (activeKitchenOrders.isEmpty()) {
                val emptyTv = TextView(requireContext()).apply {
                    text = "No active food preparation orders in queue."
                    setTextColor(requireContext().getColor(R.color.muted_text))
                    setPadding(0, 16, 0, 16)
                }
                binding.kitchenOrdersContainer.addView(emptyTv)
            } else {
                for (order in activeKitchenOrders) {
                    addKitchenOrderItemView(order)
                }
            }
        }
    }

    private fun addKitchenOrderItemView(order: Order) {
        val itemLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val paddingPx = (12 * resources.displayMetrics.density).toInt()
            setPadding(0, paddingPx, 0, paddingPx)
        }

        val headerTv = TextView(requireContext()).apply {
            text = "Order #${order.orderId.takeLast(6)} • ${order.tableNumber} [Status: ${order.orderStatus.uppercase()}]"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            setTextColor(requireContext().getColor(R.color.main_text))
        }

        val itemsWithInstructions = order.items.joinToString("\n") {
            val instr = if (it.instructions.isNotEmpty()) " (Note: ${it.instructions})" else ""
            "  • ${it.quantity}x ${it.itemName}$instr"
        }

        val detailsTv = TextView(requireContext()).apply {
            val staffName = if (order.preparedBy.isNotEmpty()) order.preparedBy else (currentUser?.name ?: "Assigned Chef")
            text = "Food Items:\n$itemsWithInstructions\nAssigned Staff: $staffName"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
            setTextColor(requireContext().getColor(R.color.muted_text))
        }

        val buttonContainer = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            val marginTopPx = (8 * resources.displayMetrics.density).toInt()
            setPadding(0, marginTopPx, 0, 0)
        }

        val statusBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            when (order.orderStatus.lowercase()) {
                "ready" -> {
                    text = "Mark Completed"
                    setOnClickListener {
                        DashboardRepository.updateOrderStatus(order.orderId, "Completed", onSuccess = {
                            Toast.makeText(requireContext(), "Order #${order.orderId.takeLast(6)} marked Completed!", Toast.LENGTH_SHORT).show()
                        }, onFailure = { errorMsg ->
                            Toast.makeText(requireContext(), "Error: $errorMsg", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
                "preparing" -> {
                    text = "Mark Ready"
                    setOnClickListener {
                        DashboardRepository.updateOrderStatus(order.orderId, "Ready", onSuccess = {
                            Toast.makeText(requireContext(), "Order #${order.orderId.takeLast(6)} marked Ready!", Toast.LENGTH_SHORT).show()
                        }, onFailure = { errorMsg ->
                            Toast.makeText(requireContext(), "Error: $errorMsg", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
                else -> {
                    text = "Start Preparing"
                    setOnClickListener {
                        DashboardRepository.updateOrderStatus(order.orderId, "Preparing", onSuccess = {
                            Toast.makeText(requireContext(), "Order #${order.orderId.takeLast(6)} in Preparation!", Toast.LENGTH_SHORT).show()
                        }, onFailure = { errorMsg ->
                            Toast.makeText(requireContext(), "Error: $errorMsg", Toast.LENGTH_SHORT).show()
                        })
                    }
                }
            }
        }

        buttonContainer.addView(statusBtn)

        itemLayout.addView(headerTv)
        itemLayout.addView(detailsTv)
        itemLayout.addView(buttonContainer)

        val divider = View(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                setMargins(0, (8 * resources.displayMetrics.density).toInt(), 0, 0)
            }
            setBackgroundColor(requireContext().getColor(R.color.input_background))
        }

        binding.kitchenOrdersContainer.addView(itemLayout)
        binding.kitchenOrdersContainer.addView(divider)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        ordersListener?.remove()
        _binding = null
    }
}
