package com.baithakcafe.app.ui.customer

import android.os.Bundle
import android.transition.TransitionManager
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import com.baithakcafe.app.R
import com.baithakcafe.app.data.Cart
import com.baithakcafe.app.data.CartStore
import com.baithakcafe.app.data.TableSession
import com.baithakcafe.app.data.models.Order
import com.baithakcafe.app.data.models.User
import com.baithakcafe.app.data.remote.AuthManager
import com.baithakcafe.app.data.remote.DashboardRepository
import com.baithakcafe.app.databinding.ItemCartLineBinding
import com.baithakcafe.app.databinding.SheetCartBinding
import com.baithakcafe.app.ui.auth.LoginSheet
import com.baithakcafe.app.ui.components.BaseSheet
import com.baithakcafe.app.ui.components.CafeUiHelper
import com.baithakcafe.app.ui.components.FoodPhotos
import com.baithakcafe.app.ui.components.Motion

/** Review, pay and place the order. Login is asked for only here, and the order then goes through by itself. */
class CartSheet : BaseSheet(R.layout.sheet_cart) {

    private var _binding: SheetCartBinding? = null
    private val b get() = _binding!!
    private var placing = false
    private var placed = false

    private val easypaisa get() = b.paymentGroup.checkedButtonId == R.id.payEasypaisa

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = SheetCartBinding.bind(view)

        b.cartTable.setOnClickListener { TableSheet().open(childFragmentManager) }
        TableSession.number.observe(viewLifecycleOwner) { b.cartTable.text = "Table $it, change" }
        CartStore.cart.observe(viewLifecycleOwner) { cart ->
            when {
                placed -> Unit
                cart.count == 0 -> dismiss()
                else -> show(cart)
            }
        }
        b.paymentGroup.addOnButtonCheckedListener { _, _, _ ->
            TransitionManager.beginDelayedTransition(b.cartContent)
            b.easypaisaPanel.isVisible = easypaisa
            b.cartError.isVisible = false
        }
        b.placeOrderButton.setOnClickListener { submit() }
        b.successDone.setOnClickListener { dismiss() }

        childFragmentManager.setFragmentResultListener(LoginSheet.RESULT, viewLifecycleOwner) { _, _ -> submit() }
    }

    private fun show(cart: Cart) {
        // Rebuild only when dishes come or go; otherwise update the rows in place.
        if (b.cartLines.childCount != cart.lines.size) {
            if (b.cartLines.childCount > 0) TransitionManager.beginDelayedTransition(b.root as ViewGroup)
            b.cartLines.removeAllViews()
            cart.lines.forEach { b.cartLines.addView(ItemCartLineBinding.inflate(layoutInflater, b.cartLines, false).root) }
        }
        cart.lines.forEachIndexed { i, line ->
            val row = ItemCartLineBinding.bind(b.cartLines.getChildAt(i))
            FoodPhotos.show(row.lineImage, line.item)
            row.lineImage.clipToOutline = true
            row.lineImage.backgroundTintList = requireContext().getColorStateList(CafeUiHelper.categoryTint(line.item.category))
            row.lineName.text = line.item.name
            row.linePrice.text = listOf(CafeUiHelper.formatRs(line.total), line.note).filter { it.isNotBlank() }.joinToString("\n")
            row.stepper.quantity.text = line.quantity.toString()
            row.stepper.minus.setOnClickListener { CartStore.setQuantity(line.item.id, line.quantity - 1) }
            row.stepper.plus.setOnClickListener { CartStore.setQuantity(line.item.id, line.quantity + 1) }
        }
        b.subtotalText.text = CafeUiHelper.formatRs(cart.subtotal)
        b.taxText.text = CafeUiHelper.formatRs(cart.tax)
        b.totalText.text = CafeUiHelper.formatRs(cart.total)
        b.easypaisaHelp.text = "Send ${CafeUiHelper.formatRs(cart.total)} to 0300-1234567 (Baithak Café), then enter the transaction ID."
    }

    private fun submit() {
        if (placing || placed || CartStore.current.count == 0) return
        val trx = b.trxEditText.text.toString().trim()
        if (easypaisa && trx.isEmpty()) {
            fail("Enter the Easypaisa transaction ID so the cashier can check it.")
            return
        }
        val user = AuthManager.session.value
        if (user == null) {
            LoginSheet.forOrder().open(childFragmentManager)
            return
        }
        place(user, CartStore.current, trx)
    }

    private fun place(user: User, cart: Cart, trx: String) {
        val now = System.currentTimeMillis()
        val status = if (easypaisa) "Payment Submitted" else "Awaiting Payment"
        val order = Order(
            tableNumber = TableSession.label,
            tableToken = TableSession.token,
            customerUid = user.uid,
            customerName = user.name.ifEmpty { "Customer" },
            items = cart.toOrderItems(b.orderNoteEditText.text.toString().trim()),
            subtotal = cart.subtotal,
            tax = cart.tax,
            totalAmount = cart.total,
            paymentMethod = if (easypaisa) "Easypaisa" else "Cash",
            paymentStatus = if (easypaisa) "Payment Submitted" else "Unpaid",
            orderStatus = status,
            createdAt = now,
            statusTimestamps = mapOf(status to now),
            paymentScreenshotRef = if (easypaisa) trx else ""
        )
        setPlacing(true)
        // Without a connection Firestore keeps the order and sends it later, so say so instead of looking stuck.
        b.placeOrderButton.postDelayed({
            if (placing && !placed) _binding?.run {
                cartError.text = "Still sending. Check your internet and keep this open; your order goes through once you're connected."
                cartError.isVisible = true
            }
        }, SLOW_SEND_MS)
        DashboardRepository.placeOrder(
            order,
            onSuccess = { id ->
                placed = true
                CartStore.clear()
                if (_binding != null) celebrate(id)
            },
            onFailure = { message ->
                if (_binding != null) {
                    setPlacing(false)
                    fail("Your order didn't go through: $message")
                }
            }
        )
    }

    private fun setPlacing(on: Boolean) {
        placing = on
        b.placeOrderButton.isEnabled = !on
        b.placeOrderButton.text = if (on) "Placing order…" else "Place order"
        b.cartError.isVisible = false
        // Quantities must not change while the order is on its way.
        for (i in 0 until b.cartLines.childCount) {
            val stepper = ItemCartLineBinding.bind(b.cartLines.getChildAt(i)).stepper
            stepper.minus.isEnabled = !on
            stepper.plus.isEnabled = !on
        }
    }

    private fun fail(message: String) {
        b.cartError.text = message
        b.cartError.isVisible = true
        Motion.shake(b.placeOrderButton)
    }

    private fun celebrate(orderId: String) {
        TransitionManager.beginDelayedTransition(b.root as ViewGroup)
        b.cartContent.isVisible = false
        b.successContent.isVisible = true
        b.successText.text = "Order ${orderId.takeLast(6).uppercase()} is on its way to the counter. " +
            if (easypaisa) "We'll check your payment and start cooking." else "Pay in cash at ${TableSession.label.replace("#", "").lowercase()}."
        Motion.pop(b.successCheck, from = 0f)
        Motion.riseIn(b.successTitle, delay = 150)
        Motion.riseIn(b.successText, delay = 230)
        Motion.riseIn(b.successDone, delay = 310)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val SLOW_SEND_MS = 8000L
    }
}
