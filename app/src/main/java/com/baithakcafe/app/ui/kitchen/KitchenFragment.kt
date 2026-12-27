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
import com.baithakcafe.app.ui.components.CafeUiHelper
import com.baithakcafe.app.ui.components.Motion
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
        if (savedInstanceState == null) Motion.enterDashboard(binding.root)

        AuthManager.verifyRole(
            allowedRoles = listOf("kitchen", "manager", "owner"),
            onAuthorized = { user ->
                if (!isAdded || _binding == null) return@verifyRole
                currentUser = user
                setupKitchenUI(user)
                checkMyAttendance(user.uid)
                listenToKitchenQueue()
            },
            onUnauthorized = { errorMsg ->
                if (!isAdded) return@verifyRole
                Toast.makeText(requireContext(), errorMsg, Toast.LENGTH_LONG).show()
                findNavController().popBackStack(R.id.customerFragment, false)
            }
        )

        binding.kitchenClockInBtn.setOnClickListener {
            val user = currentUser ?: return@setOnClickListener
            DashboardRepository.recordAttendance(
                userUid = user.uid,
                userName = user.name.ifEmpty { "Kitchen Staff" },
                role = user.role,
                onSuccess = {
                    if (isAdded && _binding != null) {
                        Toast.makeText(requireContext(), "Kitchen Clock-In recorded!", Toast.LENGTH_SHORT).show()
                        checkMyAttendance(user.uid)
                    }
                },
                onFailure = { errorMsg ->
                    if (isAdded) Toast.makeText(requireContext(), "Clock-In failed: $errorMsg", Toast.LENGTH_SHORT).show()
                }
            )
        }

        binding.logoutButton.setOnClickListener {
            AuthManager.logout()
            Toast.makeText(requireContext(), "Logged out successfully", Toast.LENGTH_SHORT).show()
            findNavController().popBackStack(R.id.customerFragment, false)
        }
    }

    private fun setupKitchenUI(user: User) {
        binding.welcomeTextView.text = getString(R.string.welcome_format, user.name.ifEmpty { "Kitchen Staff" })
        binding.emailTextView.text = user.email
        binding.roleTextView.text = getString(R.string.role_format, user.role.replaceFirstChar { it.uppercase() })
        binding.designationTextView.text = "Designation: ${user.kitchenDesignation.ifEmpty { "Head Chef" }}"
    }

    private fun checkMyAttendance(uid: String) {
        DashboardRepository.fetchTodayAttendanceForUser(uid) { rec ->
            if (!isAdded || _binding == null) return@fetchTodayAttendanceForUser
            if (rec != null) {
                binding.kitchenAttendanceStatusTv.text = "Clocked In: ${rec.timeIn} (${rec.status})"
                binding.kitchenAttendanceStatusTv.setTextColor(requireContext().getColor(R.color.cafe_success))
                binding.kitchenClockInBtn.text = "Update"
            } else {
                binding.kitchenAttendanceStatusTv.text = "Not Clocked In Yet Today"
                binding.kitchenAttendanceStatusTv.setTextColor(requireContext().getColor(R.color.cafe_warning))
                binding.kitchenClockInBtn.text = getString(R.string.clock_in)
            }
        }
    }

    private fun listenToKitchenQueue() {
        ordersListener = DashboardRepository.observeOrders { orders ->
            if (!isAdded || _binding == null) return@observeOrders
            binding.kitchenOrdersContainer.removeAllViews()

            val today = DashboardRepository.todayDateKey()
            val completedToday = orders.count {
                it.orderStatus.equals("Completed", ignoreCase = true) &&
                    DashboardRepository.dateKeyFor(it.createdAt) == today
            }
            val activeKitchenOrders = orders.filter {
                it.orderStatus.equals("Confirmed", ignoreCase = true) ||
                    it.orderStatus.equals("In Kitchen", ignoreCase = true) ||
                    it.orderStatus.equals("Preparing", ignoreCase = true) ||
                    it.orderStatus.equals("Ready", ignoreCase = true)
            }.sortedBy { it.createdAt } // Oldest orders first (FIFO queue)

            binding.completedOrdersCountTv.text = "Active Queue: ${activeKitchenOrders.size} • Completed Today: $completedToday"

            if (activeKitchenOrders.isEmpty()) {
                binding.kitchenOrdersContainer.addView(
                    CafeUiHelper.createEmptyStateText(requireContext(), "No active food preparation orders in queue.")
                )
            } else {
                for (order in activeKitchenOrders) {
                    addKitchenOrderItemView(order)
                }
            }
        }
    }

    private fun addKitchenOrderItemView(order: Order) {
        val actorName = currentUser?.name?.ifEmpty { "Chef" } ?: "Chef"
        val actorRole = currentUser?.role ?: "kitchen"
        val minutesAgo = ((System.currentTimeMillis() - order.createdAt) / 60000L).coerceAtLeast(0L)

        val (card, itemLayout) = CafeUiHelper.createItemCard(
            requireContext(),
            bgColorRes = R.color.cafe_background,
            paddingDp = 14,
            bottomMarginDp = 12
        )

        val headerRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }

        headerRow.addView(TextView(requireContext()).apply {
            text = "#${order.orderId.takeLast(6)} • ${order.tableNumber}"
            setTextColor(requireContext().getColor(R.color.main_text))
            textSize = 15f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })

        val (fg, bg, stroke) = CafeUiHelper.statusStyleFor(order.orderStatus)
        headerRow.addView(CafeUiHelper.createStatusPill(requireContext(), order.orderStatus, fg, bg, stroke))
        itemLayout.addView(headerRow)

        val itemsWithInstructions = order.items.joinToString("\n") {
            val instr = if (it.instructions.isNotEmpty()) " (${it.instructions})" else ""
            "${it.quantity}×  ${it.itemName}$instr"
        }

        itemLayout.addView(TextView(requireContext()).apply {
            text = itemsWithInstructions
            setTextColor(requireContext().getColor(R.color.main_text))
            textSize = 13.5f
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(0, dp(8), 0, dp(6))
        })

        itemLayout.addView(TextView(requireContext()).apply {
            val assigned = order.preparedBy.ifEmpty { "Unassigned" }
            text = "Assigned: $assigned • ${minutesAgo}m ago (${DashboardRepository.formatKarachiTime(order.createdAt, "hh:mm a")})"
            setTextColor(requireContext().getColor(R.color.muted_text))
            textSize = 12f
        })

        val (btnLabel, nextStatus, toastMsg) = when (order.orderStatus.lowercase()) {
            "ready" -> Triple("Mark Completed", "Completed", "marked Completed!")
            "preparing" -> Triple("Mark Ready", "Ready", "marked Ready!")
            else -> Triple("Start Preparing", "Preparing", "in Preparation!")
        }

        val statusBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonStyle).apply {
            text = btnLabel
            textSize = 13f
            isAllCaps = false
            insetTop = 0
            insetBottom = 0
            cornerRadius = dp(10)
            setBackgroundColor(requireContext().getColor(R.color.cafe_primary))
            setTextColor(requireContext().getColor(R.color.cafe_on_primary))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(42)).apply {
                topMargin = dp(10)
            }
            setOnClickListener {
                DashboardRepository.updateOrderStatus(
                    orderId = order.orderId,
                    newStatus = nextStatus,
                    actorName = actorName,
                    role = actorRole,
                    onSuccess = {
                        if (isAdded) Toast.makeText(requireContext(), "Order #${order.orderId.takeLast(6)} $toastMsg", Toast.LENGTH_SHORT).show()
                    },
                    onFailure = { errorMsg ->
                        if (isAdded) Toast.makeText(requireContext(), "Error: $errorMsg", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        itemLayout.addView(statusBtn)
        binding.kitchenOrdersContainer.addView(card)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun thinDivider(): View = View(requireContext()).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
            setMargins(0, dp(4), 0, dp(4))
        }
        setBackgroundColor(requireContext().getColor(R.color.divider_color))
    }

    override fun onDestroyView() {
        ordersListener?.remove()
        super.onDestroyView()
        _binding = null
    }
}
