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

        // Backend role verification for Cashier portal
        AuthManager.verifyRole(
            allowedRoles = listOf("cashier", "manager", "owner"),
            onAuthorized = { user ->
                if (!isAdded) return@verifyRole
                currentUser = user
                setupCashierUI(user)
                listenToOrders()
            },
            onUnauthorized = { errorMsg ->
                if (!isAdded) return@verifyRole
                Toast.makeText(requireContext(), errorMsg, Toast.LENGTH_LONG).show()
                findNavController().navigate(R.id.action_cashier_to_login)
            }
        )

        binding.clockInButton.setOnClickListener {
            val user = currentUser
            if (user != null) {
                DashboardRepository.recordAttendance(
                    userUid = user.uid,
                    userName = user.name.ifEmpty { "Cashier" },
                    role = "cashier",
                    onSuccess = {
                        if (isAdded) {
                            Toast.makeText(requireContext(), "Clock-In recorded successfully!", Toast.LENGTH_SHORT).show()
                            binding.attendanceStatusTv.text = "Attendance: Clocked In Today"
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
            findNavController().navigate(R.id.action_cashier_to_login)
        }
    }

    private fun setupCashierUI(user: User) {
        binding.welcomeTextView.text = getString(R.string.welcome_format, user.name.ifEmpty { "Cashier" })
        binding.emailTextView.text = user.email
        binding.roleTextView.text = getString(R.string.role_format, "Cashier")
    }

    private fun listenToOrders() {
        ordersListener = DashboardRepository.observeOrders { orders ->
            if (!isAdded) return@observeOrders
            binding.billingOrdersContainer.removeAllViews()

            var cashTotal = 0.0
            var easypaisaTotal = 0.0
            var cashCount = 0
            var easypaisaCount = 0
            var pendingCount = 0

            for (order in orders) {
                if (order.paymentStatus.equals("Verified", ignoreCase = true)) {
                    if (order.paymentMethod.equals("Cash", ignoreCase = true)) {
                        cashTotal += order.totalAmount
                        cashCount++
                    } else if (order.paymentMethod.equals("Easypaisa", ignoreCase = true)) {
                        easypaisaTotal += order.totalAmount
                        easypaisaCount++
                    }
                } else {
                    pendingCount++
                }
            }

            val locale = Locale.getDefault()
            binding.cashTotalTv.text = "Cash Verified: PKR ${String.format(locale, "%.2f", cashTotal)} ($cashCount txns)"
            binding.easypaisaTotalTv.text = "Easypaisa Verified: PKR ${String.format(locale, "%.2f", easypaisaTotal)} ($easypaisaCount txns) • Pending: $pendingCount"

            val pendingBilling = orders.filter { !it.paymentStatus.equals("Verified", ignoreCase = true) && !it.orderStatus.equals("Completed", ignoreCase = true) }

            if (pendingBilling.isEmpty()) {
                val emptyTv = TextView(requireContext()).apply {
                    text = "No pending billing orders."
                    setTextColor(requireContext().getColor(R.color.muted_text))
                    setPadding(0, 16, 0, 16)
                }
                binding.billingOrdersContainer.addView(emptyTv)
            } else {
                for (order in pendingBilling) {
                    addBillingOrderItemView(order)
                }
            }
        }
    }

    private fun addBillingOrderItemView(order: Order) {
        val locale = Locale.getDefault()
        val itemLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val paddingPx = (12 * resources.displayMetrics.density).toInt()
            setPadding(0, paddingPx, 0, paddingPx)
        }

        val refText = if (order.paymentScreenshotRef.isNotEmpty()) " (TRX Ref: ${order.paymentScreenshotRef})" else ""
        val headerTv = TextView(requireContext()).apply {
            text = "Order #${order.orderId.takeLast(6)} • ${order.tableNumber} (${order.customerName.ifEmpty { "Customer" }})$refText"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            setTextColor(requireContext().getColor(R.color.main_text))
        }

        val detailsText = order.items.joinToString(", ") { item ->
            "${item.quantity}x ${item.itemName}" + if (item.instructions.isNotBlank()) " (${item.instructions})" else ""
        }
        val detailsTv = TextView(requireContext()).apply {
            text = "Items: $detailsText\nSubtotal: PKR ${String.format(locale, "%.2f", order.subtotal)} | Tax(5%): PKR ${String.format(locale, "%.2f", order.tax)}\nTotal Bill: PKR ${String.format(locale, "%.2f", order.totalAmount)} [${order.paymentMethod} - ${order.paymentStatus}]"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
            setTextColor(requireContext().getColor(R.color.muted_text))
        }

        val buttonContainer = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            val marginTopPx = (8 * resources.displayMetrics.density).toInt()
            setPadding(0, marginTopPx, 0, 0)
        }

        val verifyPaymentBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Verify ${order.paymentMethod} Payment"
            textSize = 12f
            setOnClickListener {
                showPaymentVerificationDialog(order)
            }
        }

        buttonContainer.addView(verifyPaymentBtn)

        itemLayout.addView(headerTv)
        itemLayout.addView(detailsTv)
        itemLayout.addView(buttonContainer)

        val divider = View(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                setMargins(0, (8 * resources.displayMetrics.density).toInt(), 0, 0)
            }
            setBackgroundColor(requireContext().getColor(R.color.input_background))
        }

        binding.billingOrdersContainer.addView(itemLayout)
        binding.billingOrdersContainer.addView(divider)
    }

    private fun showPaymentVerificationDialog(order: Order) {
        val locale = Locale.getDefault()
        val refMsg = if (order.paymentScreenshotRef.isNotEmpty()) "\nEasypaisa TRX Reference: ${order.paymentScreenshotRef}" else ""
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Verify Payment for Order #${order.orderId.takeLast(6)}")
            .setMessage("Confirm receiving total bill of PKR ${String.format(locale, "%.2f", order.totalAmount)} via ${order.paymentMethod} for ${order.tableNumber}?$refMsg")
            .setPositiveButton("Verify & Mark Paid") { dialog, _ ->
                DashboardRepository.updatePaymentStatus(
                    orderId = order.orderId,
                    paymentStatus = "Verified",
                    cashierName = currentUser?.name ?: "Cashier",
                    onSuccess = {
                        if (isAdded) {
                            Toast.makeText(requireContext(), "Payment verified successfully!", Toast.LENGTH_SHORT).show()
                            DashboardRepository.updateOrderStatus(order.orderId, "Pending Confirmation", currentUser?.name ?: "Cashier", "cashier", onSuccess = {}, onFailure = {})
                        }
                    },
                    onFailure = { errorMsg ->
                        if (isAdded) {
                            Toast.makeText(requireContext(), "Verification failed: $errorMsg", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        ordersListener?.remove()
        _binding = null
    }
}
