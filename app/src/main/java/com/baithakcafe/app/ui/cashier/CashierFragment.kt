package com.baithakcafe.app.ui.cashier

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
import com.baithakcafe.app.databinding.FragmentCashierBinding
import com.baithakcafe.app.ui.components.CafeUiHelper
import com.baithakcafe.app.ui.components.Motion
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.firestore.ListenerRegistration
import java.util.Locale

@SuppressLint("SetTextI18n")
class CashierFragment : Fragment(R.layout.fragment_cashier) {

    private var _binding: FragmentCashierBinding? = null
    private val binding get() = _binding!!
    private var ordersListener: ListenerRegistration? = null
    private var currentUser: User? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentCashierBinding.bind(view)
        if (savedInstanceState == null) Motion.enterDashboard(binding.root)

        AuthManager.verifyRole(
            allowedRoles = listOf("cashier", "manager", "owner"),
            onAuthorized = { user ->
                if (!isAdded || _binding == null) return@verifyRole
                currentUser = user
                setupCashierUI(user)
                checkMyAttendance(user.uid)
                listenToOrders()
            },
            onUnauthorized = { errorMsg ->
                if (!isAdded) return@verifyRole
                Toast.makeText(requireContext(), errorMsg, Toast.LENGTH_LONG).show()
                findNavController().popBackStack(R.id.customerFragment, false)
            }
        )

        binding.clockInButton.setOnClickListener {
            val user = currentUser ?: return@setOnClickListener
            DashboardRepository.recordAttendance(
                userUid = user.uid,
                userName = user.name.ifEmpty { "Cashier" },
                role = user.role,
                onSuccess = {
                    if (isAdded && _binding != null) {
                        Toast.makeText(requireContext(), "Clock-In recorded successfully!", Toast.LENGTH_SHORT).show()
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

    private fun setupCashierUI(user: User) {
        binding.welcomeTextView.text = getString(R.string.welcome_format, user.name.ifEmpty { "Cashier" })
        binding.emailTextView.text = user.email
        binding.roleTextView.text = getString(R.string.role_format, user.role.replaceFirstChar { it.uppercase() })
    }

    private fun checkMyAttendance(uid: String) {
        DashboardRepository.fetchTodayAttendanceForUser(uid) { rec ->
            if (!isAdded || _binding == null) return@fetchTodayAttendanceForUser
            if (rec != null) {
                binding.attendanceStatusTv.text = "Clocked In: ${rec.timeIn} (${rec.status})"
                binding.attendanceStatusTv.setTextColor(requireContext().getColor(R.color.cafe_success))
                binding.clockInButton.text = "Update"
            } else {
                binding.attendanceStatusTv.text = "Not Clocked In Yet Today"
                binding.attendanceStatusTv.setTextColor(requireContext().getColor(R.color.cafe_warning))
                binding.clockInButton.text = getString(R.string.clock_in)
            }
        }
    }

    private fun listenToOrders() {
        ordersListener = DashboardRepository.observeOrders { orders ->
            if (!isAdded || _binding == null) return@observeOrders
            binding.billingOrdersContainer.removeAllViews()
            binding.verifiedOrdersContainer.removeAllViews()

            var cashTotal = 0.0
            var easypaisaTotal = 0.0
            var cashCount = 0
            var easypaisaCount = 0

            val verifiedOrders = orders.filter { it.paymentStatus.equals("Verified", ignoreCase = true) }
            val pendingBilling = orders.filter {
                !it.paymentStatus.equals("Verified", ignoreCase = true) &&
                    !it.paymentStatus.equals("Rejected", ignoreCase = true) &&
                    !it.orderStatus.equals("Completed", ignoreCase = true) &&
                    !it.orderStatus.equals("Cancelled", ignoreCase = true)
            }

            for (order in verifiedOrders) {
                if (order.paymentMethod.equals("Cash", ignoreCase = true)) {
                    cashTotal += order.totalAmount
                    cashCount++
                } else if (order.paymentMethod.equals("Easypaisa", ignoreCase = true)) {
                    easypaisaTotal += order.totalAmount
                    easypaisaCount++
                }
            }

            binding.cashTotalTv.text = "${CafeUiHelper.formatPkr(cashTotal)}\n$cashCount txns"
            binding.easypaisaTotalTv.text = "${CafeUiHelper.formatPkr(easypaisaTotal)}\n$easypaisaCount txns • ${pendingBilling.count { it.paymentMethod.equals("Easypaisa", ignoreCase = true) }} pending"

            if (pendingBilling.isEmpty()) {
                binding.billingOrdersContainer.addView(
                    CafeUiHelper.createEmptyStateText(requireContext(), "No pending billing orders.")
                )
            } else {
                for (order in pendingBilling) {
                    addBillingOrderItemView(order)
                }
            }

            if (verifiedOrders.isEmpty()) {
                binding.verifiedOrdersContainer.addView(
                    CafeUiHelper.createEmptyStateText(requireContext(), "No verified receipts yet.")
                )
            } else {
                for (order in verifiedOrders.take(10)) {
                    addVerifiedReceiptRow(order)
                }
            }
        }
    }

    private fun addBillingOrderItemView(order: Order) {
        val (card, itemLayout) = CafeUiHelper.createItemCard(
            requireContext(),
            bgColorRes = R.color.cafe_background,
            paddingDp = 14,
            bottomMarginDp = 10
        )

        val headerRow = LinearLayout(requireContext()).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        headerRow.addView(TextView(requireContext()).apply {
            text = "#${order.orderId.takeLast(6)} • ${order.tableNumber}"
            setTextColor(requireContext().getColor(R.color.main_text))
            textSize = 14f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val (fg, bg, stroke) = CafeUiHelper.statusStyleFor(order.paymentStatus)
        headerRow.addView(CafeUiHelper.createStatusPill(requireContext(), "${order.paymentMethod} • ${order.paymentStatus}", fg, bg, stroke))
        itemLayout.addView(headerRow)

        val refText = if (order.paymentScreenshotRef.isNotEmpty()) "\nTRX Reference: ${order.paymentScreenshotRef}" else ""
        val detailsText = order.items.joinToString(", ") { item ->
            "${item.quantity}x ${item.itemName}" + if (item.instructions.isNotBlank()) " (${item.instructions})" else ""
        }
        itemLayout.addView(TextView(requireContext()).apply {
            text = "${order.customerName.ifEmpty { "Customer" }} • $detailsText$refText"
            setTextColor(requireContext().getColor(R.color.secondary_text))
            textSize = 12.5f
            setPadding(0, dp(6), 0, 0)
        })

        itemLayout.addView(TextView(requireContext()).apply {
            text = "Total: ${CafeUiHelper.formatPkr(order.totalAmount)} (Subtotal ${CafeUiHelper.formatPkr(order.subtotal)} + 5% Tax)"
            setTextColor(requireContext().getColor(R.color.cafe_primary))
            textSize = 13f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            setPadding(0, dp(4), 0, 0)
        })

        val btns = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, 0)
        }

        val verifyBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonStyle).apply {
            text = "Verify ${order.paymentMethod}"
            textSize = 12f
            isAllCaps = false
            insetTop = 0
            insetBottom = 0
            cornerRadius = dp(10)
            setBackgroundColor(requireContext().getColor(R.color.cafe_primary))
            setTextColor(requireContext().getColor(R.color.cafe_on_primary))
            layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f)
            setOnClickListener { showPaymentVerificationDialog(order) }
        }

        val rejectBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Reject"
            textSize = 12f
            isAllCaps = false
            insetTop = 0
            insetBottom = 0
            cornerRadius = dp(10)
            setTextColor(requireContext().getColor(R.color.cafe_error))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(38)).apply {
                marginStart = dp(8)
            }
            setOnClickListener { showRejectPaymentDialog(order) }
        }

        btns.addView(verifyBtn)
        btns.addView(rejectBtn)
        itemLayout.addView(btns)

        binding.billingOrdersContainer.addView(card)
    }

    private fun addVerifiedReceiptRow(order: Order) {
        val (card, row) = CafeUiHelper.createItemCard(
            requireContext(),
            bgColorRes = R.color.cafe_background,
            paddingDp = 12,
            bottomMarginDp = 8
        )
        card.setOnClickListener { showReceiptDialog(order) }

        val topRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        topRow.addView(TextView(requireContext()).apply {
            text = "#${order.orderId.takeLast(6)} • ${order.tableNumber} • ${CafeUiHelper.formatPkr(order.totalAmount)}"
            setTextColor(requireContext().getColor(R.color.main_text))
            textSize = 13f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        topRow.addView(
            CafeUiHelper.createStatusPill(requireContext(), order.paymentMethod, R.color.cafe_success, R.color.cafe_success_bg)
        )
        row.addView(topRow)

        row.addView(TextView(requireContext()).apply {
            text = "${order.orderStatus} • ${DashboardRepository.formatKarachiTime(order.createdAt)} • Tap for receipt"
            setTextColor(requireContext().getColor(R.color.muted_text))
            textSize = 12f
            setPadding(0, dp(4), 0, 0)
        })
        binding.verifiedOrdersContainer.addView(card)
    }

    private fun showPaymentVerificationDialog(order: Order) {
        val refMsg = if (order.paymentScreenshotRef.isNotEmpty()) "\nEasypaisa TRX Reference: ${order.paymentScreenshotRef}" else ""
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Verify Payment — #${order.orderId.takeLast(6)}")
            .setMessage("Confirm receiving PKR ${String.format(Locale.US, "%,.2f", order.totalAmount)} via ${order.paymentMethod} for ${order.tableNumber}?$refMsg")
            .setPositiveButton("Verify & Mark Paid") { _, _ ->
                DashboardRepository.updatePaymentStatus(
                    orderId = order.orderId,
                    paymentStatus = "Verified",
                    cashierName = currentUser?.name ?: "Cashier",
                    newOrderStatus = "Pending Confirmation",
                    onSuccess = {
                        if (isAdded) {
                            Toast.makeText(requireContext(), "Payment verified & forwarded to Manager!", Toast.LENGTH_SHORT).show()
                            showReceiptDialog(order.copy(paymentStatus = "Verified"))
                        }
                    },
                    onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Verification failed: $e", Toast.LENGTH_SHORT).show()
                    }
                )
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showRejectPaymentDialog(order: Order) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Flag / Reject Payment")
            .setMessage("Mark payment for Order #${order.orderId.takeLast(6)} (${order.paymentMethod}) as Rejected and cancel the order?")
            .setPositiveButton("Reject") { _, _ ->
                DashboardRepository.updatePaymentStatus(
                    orderId = order.orderId,
                    paymentStatus = "Rejected",
                    cashierName = currentUser?.name ?: "Cashier",
                    newOrderStatus = "Cancelled",
                    onSuccess = {
                        if (isAdded) Toast.makeText(requireContext(), "Payment rejected", Toast.LENGTH_SHORT).show()
                    },
                    onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                    }
                )
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showReceiptDialog(order: Order) {
        val itemsText = order.items.joinToString("\n") {
            "${it.quantity}x ${it.itemName} — PKR ${String.format(Locale.US, "%,.2f", it.price * it.quantity)}"
        }
        fun pkr(value: Double) = "PKR ${String.format(Locale.US, "%,.2f", value)}"
        val msg = listOfNotNull(
            "Baithak Café, payment receipt",
            "Order: #${order.orderId.takeLast(6)}",
            "Table: ${order.tableNumber}",
            "Customer: ${order.customerName.ifEmpty { "Customer" }}",
            "Date: ${DashboardRepository.formatKarachiTime(order.createdAt)}",
            "\n$itemsText\n",
            "Subtotal: ${pkr(order.subtotal)}",
            "Tax (5%): ${pkr(order.tax)}",
            "Total: ${pkr(order.totalAmount)}\n",
            "Method: ${order.paymentMethod}",
            "Status: ${order.paymentStatus}",
            order.paymentScreenshotRef.takeIf { it.isNotEmpty() }?.let { "TRX Ref: $it" }
        ).joinToString("\n")

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Receipt #${order.orderId.takeLast(6)}")
            .setMessage(msg)
            .setPositiveButton("Close", null)
            .show()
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
