package com.baithakcafe.app.ui.customer

import android.annotation.SuppressLint
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.baithakcafe.app.R
import com.baithakcafe.app.data.models.MenuItem
import com.baithakcafe.app.data.models.Order
import com.baithakcafe.app.data.models.OrderItem
import com.baithakcafe.app.data.models.User
import com.baithakcafe.app.data.remote.AuthManager
import com.baithakcafe.app.data.remote.DashboardRepository
import com.baithakcafe.app.databinding.FragmentCustomerBinding
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.firestore.ListenerRegistration
import java.util.Locale

@SuppressLint("SetTextI18n")
class CustomerFragment : Fragment(R.layout.fragment_customer) {

    private var _binding: FragmentCustomerBinding? = null
    private val binding get() = _binding!!
    private var menuListener: ListenerRegistration? = null
    private var ordersListener: ListenerRegistration? = null
    private var currentUser: User? = null

    private val cartItems = mutableMapOf<MenuItem, Int>()
    private var selectedCategory = "All"
    private var currentSearchQuery = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentCustomerBinding.bind(view)

        FoodDetailFragment.onAddToCartCallback = { item, quantity ->
            cartItems[item] = (cartItems[item] ?: 0) + quantity
            updateCartUI()
        }

        // Backend role verification for Customer portal
        AuthManager.verifyRole(
            allowedRoles = listOf("customer", "cashier", "manager", "owner"),
            onAuthorized = { user ->
                if (!isAdded) return@verifyRole
                currentUser = user
                setupCustomerUI(user)
                setupCategoryTabs()
                setupSearchInput()
                loadMenuData()
                listenToCustomerOrders()
            },
            onUnauthorized = { errorMsg ->
                if (!isAdded) return@verifyRole
                Toast.makeText(requireContext(), errorMsg, Toast.LENGTH_LONG).show()
                findNavController().navigate(R.id.action_customer_to_login)
            }
        )

        binding.placeOrderButton.setOnClickListener {
            promptAndPlaceOrder()
        }

        binding.logoutButton.setOnClickListener {
            AuthManager.logout()
            Toast.makeText(requireContext(), "Logged out successfully", Toast.LENGTH_SHORT).show()
            findNavController().navigate(R.id.action_customer_to_login)
        }
    }

    private fun setupCustomerUI(user: User) {
        val tableNum = QrTableScannerFragment.activeTableNumber
        val tableToken = QrTableScannerFragment.activeTableToken
        binding.welcomeTextView.text = getString(R.string.welcome_format, user.name.ifEmpty { "Valued Customer" })
        binding.emailTextView.text = "${user.email} • QR Scanned: $tableNum ($tableToken)"
        binding.roleTextView.text = getString(R.string.role_format, user.role.replaceFirstChar { it.uppercase() })
    }

    private fun setupSearchInput() {
        binding.searchEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                currentSearchQuery = s?.toString()?.trim() ?: ""
                loadMenuData()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun setupCategoryTabs() {
        binding.categoryTabContainer.removeAllViews()
        val categories = listOf(
            "All",
            "Tea and Coffee",
            "Breakfast",
            "Sandwiches",
            "Burgers",
            "Snacks",
            "Desserts",
            "Cold Drinks",
            "Special Items"
        )

        for (cat in categories) {
            val tabBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = cat
                textSize = 11f
                val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = (8 * resources.displayMetrics.density).toInt()
                }
                layoutParams = params
                setOnClickListener {
                    selectedCategory = cat
                    loadMenuData()
                }
            }
            binding.categoryTabContainer.addView(tabBtn)
        }
    }

    private fun loadMenuData() {
        menuListener?.remove()
        menuListener = DashboardRepository.observeMenuItems(selectedCategory, currentSearchQuery) { items ->
            if (!isAdded) return@observeMenuItems
            binding.menuItemsContainer.removeAllViews()

            if (items.isEmpty()) {
                val emptyTv = TextView(requireContext()).apply {
                    text = "No food items found matching criteria."
                    setTextColor(requireContext().getColor(R.color.muted_text))
                    setPadding(0, 16, 0, 16)
                }
                binding.menuItemsContainer.addView(emptyTv)
            } else {
                for (item in items) {
                    addMenuItemCard(item)
                }
            }
        }
    }

    private fun addMenuItemCard(item: MenuItem) {
        val locale = Locale.getDefault()
        val cardLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val paddingPx = (12 * resources.displayMetrics.density).toInt()
            setPadding(0, paddingPx, 0, paddingPx)
        }

        val topRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val foodImage = ImageView(requireContext()).apply {
            val resId = getDrawableId(item.imageResName)
            setImageResource(resId)
            val sizePx = (56 * resources.displayMetrics.density).toInt()
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx).apply {
                marginEnd = (12 * resources.displayMetrics.density).toInt()
            }
        }

        val textInfo = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val nameTv = TextView(requireContext()).apply {
            val badge3d = if (item.is3dAvailable) " [3D Model]" else ""
            text = "${item.name}$badge3d"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            setTextColor(requireContext().getColor(R.color.main_text))
        }

        val priceCategoryTv = TextView(requireContext()).apply {
            val availText = if (item.isAvailable) "Available" else "UNAVAILABLE"
            text = "Category: ${item.category} • PKR ${String.format(locale, "%.2f", item.price)}\nStatus: $availText"
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
            setTextColor(if (item.isAvailable) requireContext().getColor(R.color.muted_text) else requireContext().getColor(R.color.cafe_error))
        }

        val descTv = TextView(requireContext()).apply {
            text = item.description
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
            setTextColor(requireContext().getColor(R.color.muted_text))
        }

        textInfo.addView(nameTv)
        textInfo.addView(priceCategoryTv)
        textInfo.addView(descTv)

        topRow.addView(foodImage)
        topRow.addView(textInfo)

        val buttonRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            val marginTopPx = (8 * resources.displayMetrics.density).toInt()
            setPadding(0, marginTopPx, 0, 0)
        }

        val viewDetailsBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "View 3D & Ingredients"
            textSize = 11f
            setOnClickListener {
                FoodDetailFragment.selectedMenuItemForDetail = item
                findNavController().navigate(R.id.action_customer_to_detail)
            }
        }

        val addToCartBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Add to Cart"
            textSize = 11f
            isEnabled = item.isAvailable
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = (8 * resources.displayMetrics.density).toInt()
            }
            layoutParams = params
            setOnClickListener {
                cartItems[item] = (cartItems[item] ?: 0) + 1
                updateCartUI()
                Toast.makeText(requireContext(), "Added ${item.name} to Cart", Toast.LENGTH_SHORT).show()
            }
        }

        buttonRow.addView(viewDetailsBtn)
        buttonRow.addView(addToCartBtn)

        cardLayout.addView(topRow)
        cardLayout.addView(buttonRow)

        val divider = View(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                setMargins(0, (8 * resources.displayMetrics.density).toInt(), 0, 0)
            }
            setBackgroundColor(requireContext().getColor(R.color.input_background))
        }

        binding.menuItemsContainer.addView(cardLayout)
        binding.menuItemsContainer.addView(divider)
    }

    private fun updateCartUI() {
        val locale = Locale.getDefault()
        binding.cartItemsContainer.removeAllViews()
        var subtotal = 0.0

        if (cartItems.isEmpty()) {
            val emptyTv = TextView(requireContext()).apply {
                text = "Your shopping cart is currently empty."
                setTextColor(requireContext().getColor(R.color.muted_text))
                setPadding(0, 16, 0, 16)
            }
            binding.cartItemsContainer.addView(emptyTv)
        } else {
            for ((item, qty) in cartItems.toMap()) {
                val itemSubtotal = item.price * qty
                subtotal += itemSubtotal

                val cartRowLayout = LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    val paddingPx = (6 * resources.displayMetrics.density).toInt()
                    setPadding(0, paddingPx, 0, paddingPx)
                }

                val itemInfoTv = TextView(requireContext()).apply {
                    text = "${item.name} x $qty\nPKR ${String.format(locale, "%.2f", itemSubtotal)}"
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                    setTextColor(requireContext().getColor(R.color.main_text))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }

                val decBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = "-"
                    textSize = 12f
                    layoutParams = LinearLayout.LayoutParams((36 * resources.displayMetrics.density).toInt(), (36 * resources.displayMetrics.density).toInt())
                    setOnClickListener {
                        val currentQty = cartItems[item] ?: 1
                        if (currentQty > 1) {
                            cartItems[item] = currentQty - 1
                        } else {
                            cartItems.remove(item)
                        }
                        updateCartUI()
                    }
                }

                val incBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = "+"
                    textSize = 12f
                    val params = LinearLayout.LayoutParams((36 * resources.displayMetrics.density).toInt(), (36 * resources.displayMetrics.density).toInt()).apply {
                        marginStart = (4 * resources.displayMetrics.density).toInt()
                    }
                    layoutParams = params
                    setOnClickListener {
                        cartItems[item] = (cartItems[item] ?: 0) + 1
                        updateCartUI()
                    }
                }

                val removeBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = "Remove"
                    textSize = 10f
                    val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (36 * resources.displayMetrics.density).toInt()).apply {
                        marginStart = (4 * resources.displayMetrics.density).toInt()
                    }
                    layoutParams = params
                    setOnClickListener {
                        cartItems.remove(item)
                        updateCartUI()
                    }
                }

                cartRowLayout.addView(itemInfoTv)
                cartRowLayout.addView(decBtn)
                cartRowLayout.addView(incBtn)
                cartRowLayout.addView(removeBtn)

                binding.cartItemsContainer.addView(cartRowLayout)
            }
        }

        val tax = subtotal * 0.05 // 5% service charge / tax
        val total = subtotal + tax

        binding.subtotalTv.text = "PKR ${String.format(locale, "%.2f", subtotal)}"
        binding.cartTotalTv.text = "PKR ${String.format(locale, "%.2f", total)} (Inc. 5% Tax)"
    }

    private fun promptAndPlaceOrder() {
        if (cartItems.isEmpty()) {
            Toast.makeText(requireContext(), "Your shopping cart is empty!", Toast.LENGTH_SHORT).show()
            return
        }

        val selectedPaymentRadio = binding.paymentMethodRadioGroup.findViewById<RadioButton>(binding.paymentMethodRadioGroup.checkedRadioButtonId)
        val paymentMethod = if (selectedPaymentRadio?.id == R.id.radioEasypaisa) "Easypaisa" else "Cash"

        if (paymentMethod == "Easypaisa") {
            val input = EditText(requireContext()).apply {
                hint = "Enter Easypaisa TRX Reference (e.g. TRX-94821)"
                inputType = InputType.TYPE_CLASS_TEXT
                val p = (16 * resources.displayMetrics.density).toInt()
                setPadding(p, p, p, p)
            }

            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Baithak Café Easypaisa Payment")
                .setMessage("Please transfer total bill to Baithak Café Easypaisa Account: 0300-1234567 (Title: Baithak Café). Enter your Transaction ID below:")
                .setView(input)
                .setPositiveButton("Submit Payment") { dialog, _ ->
                    val trxRef = input.text.toString().trim()
                    if (trxRef.isEmpty()) {
                        Toast.makeText(requireContext(), "Please enter transaction reference", Toast.LENGTH_SHORT).show()
                    } else {
                        placeCustomerOrder(paymentMethod, "Payment Submitted", trxRef)
                    }
                    dialog.dismiss()
                }
                .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
                .show()
        } else {
            placeCustomerOrder("Cash", "Unpaid", "")
        }
    }

    private fun placeCustomerOrder(paymentMethod: String, paymentStatus: String, paymentRef: String) {
        val user = currentUser
        val uid = user?.uid ?: AuthManager.currentUid ?: "guest_user"
        val name = user?.name?.ifEmpty { "Customer" } ?: "Customer"
        val tableNum = QrTableScannerFragment.activeTableNumber
        val tableToken = QrTableScannerFragment.activeTableToken

        val orderItems = cartItems.map { (item, qty) ->
            OrderItem(
                itemId = item.id,
                itemName = item.name,
                price = item.price,
                quantity = qty,
                instructions = "Table QR Order"
            )
        }

        val subtotal = cartItems.entries.sumOf { it.key.price * it.value }
        val tax = subtotal * 0.05
        val totalAmt = subtotal + tax

        val initialStatus = if (paymentMethod == "Easypaisa") "Payment Submitted" else "Awaiting Payment"

        val newOrder = Order(
            tableNumber = tableNum,
            tableToken = tableToken,
            customerUid = uid,
            customerName = name,
            items = orderItems,
            subtotal = subtotal,
            tax = tax,
            totalAmount = totalAmt,
            paymentMethod = paymentMethod,
            paymentStatus = paymentStatus,
            orderStatus = initialStatus,
            createdAt = System.currentTimeMillis(),
            statusTimestamps = mapOf(initialStatus to System.currentTimeMillis()),
            paymentScreenshotRef = paymentRef
        )

        binding.placeOrderButton.isEnabled = false

        DashboardRepository.placeOrder(
            order = newOrder,
            onSuccess = { orderId ->
                if (isAdded) {
                    binding.placeOrderButton.isEnabled = true
                    cartItems.clear()
                    updateCartUI()
                    Toast.makeText(requireContext(), "Order #${orderId.takeLast(6)} placed successfully!", Toast.LENGTH_LONG).show()
                }
            },
            onFailure = { errorMsg ->
                if (isAdded) {
                    binding.placeOrderButton.isEnabled = true
                    Toast.makeText(requireContext(), "Order Placement Failed: $errorMsg", Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    private fun listenToCustomerOrders() {
        val uid = currentUser?.uid ?: AuthManager.currentUid ?: return
        ordersListener = DashboardRepository.observeOrders { allOrders ->
            if (!isAdded) return@observeOrders
            binding.activeOrdersContainer.removeAllViews()

            val myActiveOrders = allOrders.filter { it.customerUid == uid && !it.orderStatus.equals("Completed", ignoreCase = true) && !it.orderStatus.equals("Cancelled", ignoreCase = true) }

            if (myActiveOrders.isEmpty()) {
                val emptyTv = TextView(requireContext()).apply {
                    text = "No active orders. Select dishes from the menu below!"
                    setTextColor(requireContext().getColor(R.color.muted_text))
                    setPadding(0, 16, 0, 16)
                }
                binding.activeOrdersContainer.addView(emptyTv)
            } else {
                for (ord in myActiveOrders) {
                    val orderLayout = LinearLayout(requireContext()).apply {
                        orientation = LinearLayout.VERTICAL
                        val p = (8 * resources.displayMetrics.density).toInt()
                        setPadding(0, p, 0, p)
                    }

                    val trackTv = TextView(requireContext()).apply {
                        text = "• Order #${ord.orderId.takeLast(6)} (${ord.tableNumber})\n  Status: ${ord.orderStatus.uppercase()} • Payment: ${ord.paymentStatus} (${ord.paymentMethod})"
                        setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                        setTextColor(requireContext().getColor(R.color.cafe_primary))
                    }

                    orderLayout.addView(trackTv)

                    if (ord.orderStatus.equals("Awaiting Payment", ignoreCase = true)) {
                        val submitPaymentBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                            text = "Submit ${ord.paymentMethod} Payment"
                            textSize = 11f
                            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                                topMargin = (4 * resources.displayMetrics.density).toInt()
                            }
                            layoutParams = params
                            setOnClickListener {
                                DashboardRepository.updateOrderStatus(ord.orderId, "Payment Submitted", onSuccess = {
                                    Toast.makeText(requireContext(), "Payment submitted for verification!", Toast.LENGTH_SHORT).show()
                                }, onFailure = { errorMsg ->
                                    Toast.makeText(requireContext(), "Error: $errorMsg", Toast.LENGTH_SHORT).show()
                                })
                            }
                        }
                        orderLayout.addView(submitPaymentBtn)
                    }

                    val divider = View(requireContext()).apply {
                        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                            setMargins(0, (6 * resources.displayMetrics.density).toInt(), 0, 0)
                        }
                        setBackgroundColor(requireContext().getColor(R.color.input_background))
                    }

                    binding.activeOrdersContainer.addView(orderLayout)
                    binding.activeOrdersContainer.addView(divider)
                }
            }
        }
    }

    private fun getDrawableId(resName: String): Int {
        return when (resName) {
            "ic_food_chai" -> R.drawable.ic_food_chai
            "ic_food_coffee" -> R.drawable.ic_food_coffee
            "ic_food_halwa_puri" -> R.drawable.ic_food_halwa_puri
            "ic_food_club_sandwich" -> R.drawable.ic_food_club_sandwich
            "ic_food_burger" -> R.drawable.ic_food_burger
            "ic_food_samosa" -> R.drawable.ic_food_samosa
            "ic_food_lava_cake" -> R.drawable.ic_food_lava_cake
            "ic_food_cold_drink" -> R.drawable.ic_food_cold_drink
            "ic_food_biryani" -> R.drawable.ic_food_biryani
            else -> R.drawable.ic_launcher_foreground
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        menuListener?.remove()
        ordersListener?.remove()
        _binding = null
    }
}
