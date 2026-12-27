package com.baithakcafe.app.ui.customer

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import com.baithakcafe.app.MainActivity
import com.baithakcafe.app.R
import com.baithakcafe.app.data.remote.AuthManager
import com.baithakcafe.app.data.remote.DashboardRepository
import com.baithakcafe.app.databinding.SheetAccountBinding
import com.baithakcafe.app.ui.components.BaseSheet
import com.baithakcafe.app.ui.components.CafeUiHelper
import com.baithakcafe.app.ui.components.Motion
import com.google.firebase.firestore.ListenerRegistration

class AccountSheet : BaseSheet(R.layout.sheet_account) {

    private var ordersListener: ListenerRegistration? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val user = AuthManager.session.value ?: return dismiss()
        val b = SheetAccountBinding.bind(view)

        b.accountName.text = user.name.ifBlank { "Your account" }
        b.accountEmail.text = if (user.email.endsWith(".internal")) "Guest" else user.email
        b.dashboardButton.isVisible = AuthManager.isStaff(user)
        b.dashboardButton.text = "Open ${user.role} dashboard"
        b.dashboardButton.setOnClickListener {
            dismiss()
            (activity as? MainActivity)?.openDashboard(user)
        }
        b.logoutButton.setOnClickListener {
            dismiss()
            AuthManager.logout()
        }
        Motion.stagger(b.accountContent)

        fun line(text: String) = TextView(requireContext()).apply {
            this.text = text
            textSize = 14f
            setTextColor(context.getColor(R.color.secondary_text))
            val gap = (6 * resources.displayMetrics.density).toInt()
            setPadding(0, gap, 0, gap)
        }
        ordersListener = DashboardRepository.observeCustomerOrders(user.uid) { orders ->
            if (getView() == null) return@observeCustomerOrders
            b.historyContainer.removeAllViews()
            if (orders.isEmpty()) b.historyContainer.addView(line("No orders yet. Your first one will show up here."))
            orders.take(6).forEach { order ->
                b.historyContainer.addView(
                    line(
                        "${DashboardRepository.formatKarachiTime(order.createdAt, "d MMM, h:mm a")}: ${OrderProgress.of(order.orderStatus).first}\n" +
                            "${CafeUiHelper.formatRs(order.totalAmount)}, " + order.items.joinToString { "${it.quantity} ${it.itemName}" }
                    )
                )
            }
        }
    }

    override fun onDestroyView() {
        ordersListener?.remove()
        super.onDestroyView()
    }
}
