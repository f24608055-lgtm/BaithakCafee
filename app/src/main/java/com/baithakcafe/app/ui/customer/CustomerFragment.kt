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
import android.widget.ProgressBar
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
import com.baithakcafe.app.ui.components.CafeUiHelper
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.firestore.ListenerRegistration

data class CustomerCartItem(
    val menuItem: MenuItem,
    var quantity: Int,
    var instructions: String = ""
)

@SuppressLint("SetTextI18n")
class CustomerFragment : Fragment(R.layout.fragment_customer) {

    private var _binding: FragmentCustomerBinding? = null
    private val binding get() = _binding!!
    private var menuListener: ListenerRegistration? = null
    private var ordersListener: ListenerRegistration? = null
    private var currentUser: User? = null

    private val cartItems = linkedMapOf<String, CustomerCartItem>()
    private var allMenuItems: List<MenuItem> = emptyList()
    private var selectedCategory = "All"
    private var currentSearchQuery = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentCustomerBinding.bind(view)

        FoodDetailFragment.onAddToCartCallback = { item, quantity, instructions ->
            addItemToCart(item, quantity, instructions)
        }

        updateCartUI()

        AuthManager.verifyRole(
            allowedRoles = listOf("customer", "cashier", "manager", "owner"),
            onAuthorized = { user ->
                if (!isAdded || _binding == null) return@verifyRole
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

        binding.changeTableQrBtn.setOnClickListener {
            findNavController().navigate(R.id.action_customer_to_qrScanner)
        }

        binding.viewCartBtn.setOnClickListener {
            binding.customerScrollView.post {
                binding.customerScrollView.smoothScrollTo(0, binding.cartCard.top)
            }
        }

        binding.placeOrderButton.setOnClickListener {
            promptAndPlaceOrder()
        }

        binding.logoutButton.setOnClickListener {
            AuthManager.logout()
            Toast.makeText(requireContext(), "Logged out successfully", Toast.LENGTH_SHORT).show()
            findNavController().navigate(R.id.action_customer_to_login)
        }
    }

    private fun addItemToCart(item: MenuItem, quantity: Int, instructions: String = "") {
        val key = item.id.ifEmpty { item.name }
        val existing = cartItems[key]
        if (existing != null) {
            existing.quantity += quantity
            if (instructions.isNotBlank()) {
                existing.instructions = if (existing.instructions.isBlank()) instructions else "${existing.instructions}; $instructions"
            }
        } else {
            cartItems[key] = CustomerCartItem(menuItem = item, quantity = quantity, instructions = instructions)
        }
        if (_binding != null && isAdded) {
            updateCartUI()
        }
    }

    private fun setupCustomerUI(user: User) {
        val tableNum = QrTableScannerFragment.activeTableNumber
        val tableToken = QrTableScannerFragment.activeTableToken
        binding.welcomeTextView.text = getString(R.string.welcome_format, user.name.ifEmpty { "Valued Guest" })
        binding.emailTextView.text = "${user.email} • $tableNum ($tableToken)"
        binding.roleTextView.text = user.role.replaceFirstChar { it.uppercase() }
        binding.changeTableQrBtn.text = tableNum
    }

    private fun setupSearchInput() {
        binding.searchEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                currentSearchQuery = s?.toString()?.trim() ?: ""
                renderFilteredMenu()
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
            val isSelected = cat == selectedCategory
            val tabBtn = MaterialButton(
                requireContext(),
                null,
                if (isSelected) com.google.android.material.R.attr.materialButtonStyle
                else com.google.android.material.R.attr.materialButtonOutlinedStyle
            ).apply {
                text = cat
                textSize = 12f
                isAllCaps = false
                insetTop = 0
                insetBottom = 0
                cornerRadius = dp(100)
                setPadding(dp(14), 0, dp(14), 0)
                minWidth = 0
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(36)
                ).apply {
                    marginEnd = dp(8)
                }
                if (isSelected) {
                    setBackgroundColor(requireContext().getColor(R.color.cafe_primary))
                    setTextColor(requireContext().getColor(R.color.cafe_on_primary))
                } else {
                    setBackgroundColor(requireContext().getColor(R.color.card_background))
                    strokeColor = android.content.res.ColorStateList.valueOf(requireContext().getColor(R.color.border_subtle))
                    setTextColor(requireContext().getColor(R.color.main_text))
                }
                setOnClickListener {
                    selectedCategory = cat
                    setupCategoryTabs()
                    renderFilteredMenu()
                }
            }
            binding.categoryTabContainer.addView(tabBtn)
        }
    }

    private fun loadMenuData() {
        menuListener?.remove()
        menuListener = DashboardRepository.observeMenuItems("All", "") { items ->
            if (!isAdded || _binding == null) return@observeMenuItems
            allMenuItems = items
            renderFilteredMenu()
        }
    }

    private fun renderFilteredMenu() {
        if (!isAdded || _binding == null) return
        binding.menuItemsContainer.removeAllViews()

        var filtered = allMenuItems
        if (selectedCategory != "All") {
            filtered = filtered.filter { it.category.equals(selectedCategory, ignoreCase = true) }
        }
        if (currentSearchQuery.isNotEmpty()) {
            val q = currentSearchQuery.lowercase()
            filtered = filtered.filter {
                it.name.lowercase().contains(q) ||
                    it.description.lowercase().contains(q) ||
                    it.ingredients.lowercase().contains(q) ||
                    it.category.lowercase().contains(q)
            }
        }

        if (filtered.isEmpty()) {
            binding.menuItemsContainer.addView(
                CafeUiHelper.createEmptyStateText(requireContext(), "No dishes found matching your filter.")
            )
        } else {
            for (item in filtered) {
                addMenuItemCard(item)
            }
        }
    }

    private fun addMenuItemCard(item: MenuItem) {
        val (card, cardLayout) = CafeUiHelper.createItemCard(requireContext(), paddingDp = 14, bottomMarginDp = 12)

        val topRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val imageFrame = android.widget.FrameLayout(requireContext()).apply {
            setBackgroundResource(R.drawable.bg_surface_inset)
            val p = dp(8)
            setPadding(p, p, p, p)
            layoutParams = LinearLayout.LayoutParams(dp(68), dp(68)).apply {
                marginEnd = dp(14)
            }
        }
        val foodImage = ImageView(requireContext()).apply {
            setImageResource(getDrawableId(item.imageResName))
            layoutParams = android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        imageFrame.addView(foodImage)

        val textInfo = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val titleRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(TextView(requireContext()).apply {
            text = item.name
            setTextColor(requireContext().getColor(R.color.main_text))
            textSize = 15f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (item.is3dAvailable) {
            titleRow.addView(
                CafeUiHelper.createStatusPill(
                    requireContext(),
                    "3D",
                    R.color.cafe_primary,
                    R.color.cafe_gold_soft,
                    R.color.cafe_gold_border
                )
            )
        }

        val metaRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(4))
        }
        metaRow.addView(TextView(requireContext()).apply {
            text = item.category
            setTextColor(requireContext().getColor(R.color.muted_text))
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val availLabel = if (item.isAvailable) "Available" else "Out of Stock"
        val (availFg, availBg, _) = CafeUiHelper.statusStyleFor(availLabel)
        metaRow.addView(CafeUiHelper.createStatusPill(requireContext(), availLabel, availFg, availBg))

        textInfo.addView(titleRow)
        textInfo.addView(metaRow)

        if (item.description.isNotEmpty()) {
            textInfo.addView(TextView(requireContext()).apply {
                text = item.description
                setTextColor(requireContext().getColor(R.color.secondary_text))
                textSize = 12.5f
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
        }

        topRow.addView(imageFrame)
        topRow.addView(textInfo)

        val bottomRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
        }

        bottomRow.addView(TextView(requireContext()).apply {
            text = CafeUiHelper.formatPkr(item.price)
            setTextColor(requireContext().getColor(R.color.cafe_primary))
            textSize = 15f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })

        val viewDetailsBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Details"
            textSize = 12f
            isAllCaps = false
            insetTop = 0
            insetBottom = 0
            cornerRadius = dp(10)
            strokeColor = android.content.res.ColorStateList.valueOf(requireContext().getColor(R.color.border_subtle))
            setTextColor(requireContext().getColor(R.color.main_text))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(36))
            setOnClickListener {
                FoodDetailFragment.selectedMenuItemForDetail = item
                findNavController().navigate(R.id.action_customer_to_detail)
            }
        }

        val addToCartBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonStyle).apply {
            text = if (item.isAvailable) "+ Add" else "Unavailable"
            textSize = 12f
            isAllCaps = false
            isEnabled = item.isAvailable
            insetTop = 0
            insetBottom = 0
            cornerRadius = dp(10)
            setBackgroundColor(requireContext().getColor(if (item.isAvailable) R.color.cafe_primary else R.color.disabled_elements))
            setTextColor(requireContext().getColor(R.color.cafe_on_primary))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(36)).apply {
                marginStart = dp(8)
            }
            setOnClickListener {
                addItemToCart(item, 1)
                Toast.makeText(requireContext(), "Added ${item.name} to Cart", Toast.LENGTH_SHORT).show()
            }
        }

        bottomRow.addView(viewDetailsBtn)
        bottomRow.addView(addToCartBtn)

        cardLayout.addView(topRow)
        cardLayout.addView(bottomRow)

        binding.menuItemsContainer.addView(card)
    }

    private fun updateCartUI() {
        binding.cartItemsContainer.removeAllViews()
        var subtotal = 0.0

        if (cartItems.isEmpty()) {
            binding.cartItemsContainer.addView(
                CafeUiHelper.createEmptyStateText(requireContext(), "Your cart is currently empty. Add dishes from the menu above.")
            )
            binding.stickyCartBar.visibility = View.GONE
        } else {
            val totalCount = cartItems.values.sumOf { it.quantity }
            for ((key, cartItem) in cartItems.toMap()) {
                val item = cartItem.menuItem
                val qty = cartItem.quantity
                val itemSubtotal = item.price * qty
                subtotal += itemSubtotal

                val (rowCard, rowContainer) = CafeUiHelper.createItemCard(
                    requireContext(),
                    bgColorRes = R.color.cafe_background,
                    paddingDp = 12,
                    bottomMarginDp = 8
                )

                val cartRowLayout = LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }

                val noteLine = if (cartItem.instructions.isNotBlank()) "\nNote: ${cartItem.instructions}" else ""
                cartRowLayout.addView(TextView(requireContext()).apply {
                    text = "${item.name}\n${CafeUiHelper.formatPkr(itemSubtotal)}$noteLine"
                    setTextColor(requireContext().getColor(R.color.main_text))
                    textSize = 13f
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })

                val decBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = "−"
                    textSize = 14f
                    insetTop = 0
                    insetBottom = 0
                    minWidth = 0
                    minimumWidth = 0
                    setPadding(0, 0, 0, 0)
                    cornerRadius = dp(8)
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
                    setOnClickListener {
                        if (qty > 1) cartItem.quantity = qty - 1 else cartItems.remove(key)
                        updateCartUI()
                    }
                }

                val qtyLabel = TextView(requireContext()).apply {
                    text = qty.toString()
                    setTextColor(requireContext().getColor(R.color.main_text))
                    textSize = 14f
                    gravity = Gravity.CENTER
                    typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
                    layoutParams = LinearLayout.LayoutParams(dp(28), LinearLayout.LayoutParams.WRAP_CONTENT)
                }

                val incBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = "+"
                    textSize = 14f
                    insetTop = 0
                    insetBottom = 0
                    minWidth = 0
                    minimumWidth = 0
                    setPadding(0, 0, 0, 0)
                    cornerRadius = dp(8)
                    layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
                    setOnClickListener {
                        cartItem.quantity = qty + 1
                        updateCartUI()
                    }
                }

                val removeBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = "Remove"
                    textSize = 11f
                    isAllCaps = false
                    insetTop = 0
                    insetBottom = 0
                    minWidth = 0
                    minimumWidth = 0
                    cornerRadius = dp(8)
                    setPadding(dp(8), 0, dp(8), 0)
                    setTextColor(requireContext().getColor(R.color.cafe_error))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)).apply { marginStart = dp(6) }
                    setOnClickListener {
                        cartItems.remove(key)
                        updateCartUI()
                    }
                }

                cartRowLayout.addView(decBtn)
                cartRowLayout.addView(qtyLabel)
                cartRowLayout.addView(incBtn)
                cartRowLayout.addView(removeBtn)
                rowContainer.addView(cartRowLayout)
                binding.cartItemsContainer.addView(rowCard)
            }

            val taxPreview = subtotal * 0.05
            binding.stickyCartBar.visibility = View.VISIBLE
            binding.stickyCartSummaryTv.text = "$totalCount ${if (totalCount == 1) "item" else "items"} in cart"
            binding.stickyCartTotalTv.text = CafeUiHelper.formatPkr(subtotal + taxPreview)
        }

        val tax = subtotal * 0.05
        val total = subtotal + tax

        binding.subtotalTv.text = CafeUiHelper.formatPkr(subtotal)
        binding.cartTotalTv.text = "${CafeUiHelper.formatPkr(total)} (Inc. 5% Tax)"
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
                val p = dp(16)
                setPadding(p, p, p, p)
            }

            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Baithak Café Easypaisa Payment")
                .setMessage("Please transfer total bill to Easypaisa Account: 0300-1234567 (Title: Baithak Café). Enter your Transaction ID below:")
                .setView(input)
                .setPositiveButton("Submit Payment") { _, _ ->
                    val trxRef = input.text.toString().trim()
                    if (trxRef.isEmpty()) {
                        Toast.makeText(requireContext(), "Please enter transaction reference", Toast.LENGTH_SHORT).show()
                    } else {
                        placeCustomerOrder(paymentMethod, "Payment Submitted", trxRef)
                    }
                }
                .setNegativeButton("Cancel", null)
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
        val generalNotes = binding.orderInstructionsEditText.text?.toString()?.trim() ?: ""

        val orderItems = cartItems.values.map { cartItem ->
            val combinedInstr = listOfNotNull(
                cartItem.instructions.takeIf { it.isNotBlank() },
                generalNotes.takeIf { it.isNotBlank() }?.let { "Order note: $it" }
            ).joinToString(" | ").ifBlank { "Table QR Order" }

            OrderItem(
                itemId = cartItem.menuItem.id,
                itemName = cartItem.menuItem.name,
                price = cartItem.menuItem.price,
                quantity = cartItem.quantity,
                instructions = combinedInstr
            )
        }

        val subtotal = cartItems.values.sumOf { it.menuItem.price * it.quantity }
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
                if (isAdded && _binding != null) {
                    binding.placeOrderButton.isEnabled = true
                    cartItems.clear()
                    binding.orderInstructionsEditText.setText("")
                    updateCartUI()
                    Toast.makeText(requireContext(), "Order #${orderId.takeLast(6)} placed successfully!", Toast.LENGTH_LONG).show()
                }
            },
            onFailure = { errorMsg ->
                if (isAdded && _binding != null) {
                    binding.placeOrderButton.isEnabled = true
                    Toast.makeText(requireContext(), "Order Placement Failed: $errorMsg", Toast.LENGTH_LONG).show()
                }
            }
        )
    }

    private fun listenToCustomerOrders() {
        val uid = currentUser?.uid ?: AuthManager.currentUid ?: return
        ordersListener = DashboardRepository.observeOrders { allOrders ->
            if (!isAdded || _binding == null) return@observeOrders
            binding.activeOrdersContainer.removeAllViews()

            val myActiveOrders = allOrders.filter {
                it.customerUid == uid &&
                    !it.orderStatus.equals("Completed", ignoreCase = true) &&
                    !it.orderStatus.equals("Cancelled", ignoreCase = true)
            }

            if (myActiveOrders.isEmpty()) {
                binding.activeOrdersContainer.addView(
                    CafeUiHelper.createEmptyStateText(requireContext(), "No active orders yet. Select dishes from the menu below.")
                )
            } else {
                for (ord in myActiveOrders) {
                    addActiveOrderCard(ord)
                }
            }
        }
    }

    private fun addActiveOrderCard(ord: Order) {
        val (card, orderLayout) = CafeUiHelper.createItemCard(
            requireContext(),
            bgColorRes = R.color.cafe_background,
            paddingDp = 12,
            bottomMarginDp = 10
        )

        val progress = when (ord.orderStatus.lowercase()) {
            "awaiting payment" -> 15
            "payment submitted", "payment verification" -> 30
            "pending confirmation", "pending" -> 45
            "confirmed" -> 60
            "preparing", "in kitchen" -> 80
            "ready" -> 95
            "completed" -> 100
            else -> 15
        }

        val headerRow = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headerRow.addView(TextView(requireContext()).apply {
            text = "Order #${ord.orderId.takeLast(6)} • ${ord.tableNumber}"
            setTextColor(requireContext().getColor(R.color.main_text))
            textSize = 14f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val (fg, bg, stroke) = CafeUiHelper.statusStyleFor(ord.orderStatus)
        headerRow.addView(CafeUiHelper.createStatusPill(requireContext(), ord.orderStatus, fg, bg, stroke))
        orderLayout.addView(headerRow)

        val summary = ord.items.joinToString(", ") { "${it.quantity}x ${it.itemName}" }
        orderLayout.addView(TextView(requireContext()).apply {
            text = "$summary\n${CafeUiHelper.formatPkr(ord.totalAmount)} • ${ord.paymentMethod} (${ord.paymentStatus})"
            setTextColor(requireContext().getColor(R.color.secondary_text))
            textSize = 12.5f
            setPadding(0, dp(4), 0, 0)
        })

        orderLayout.addView(ProgressBar(requireContext(), null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            this.progress = progress
            progressTintList = android.content.res.ColorStateList.valueOf(requireContext().getColor(R.color.cafe_gold))
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(requireContext().getColor(R.color.divider_color))
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6)).apply {
                topMargin = dp(8)
            }
        })

        if (ord.orderStatus.equals("Awaiting Payment", ignoreCase = true)) {
            val btns = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(10), 0, 0)
            }
            val actor = currentUser?.name?.ifEmpty { "Customer" } ?: "Customer"
            val role = currentUser?.role ?: "customer"

            btns.addView(MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonStyle).apply {
                text = "Submit ${ord.paymentMethod} Payment"
                textSize = 11.5f
                isAllCaps = false
                insetTop = 0
                insetBottom = 0
                cornerRadius = dp(8)
                setBackgroundColor(requireContext().getColor(R.color.cafe_primary))
                setTextColor(requireContext().getColor(R.color.cafe_on_primary))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34))
                setOnClickListener {
                    DashboardRepository.updateOrderStatus(ord.orderId, "Payment Submitted", actor, role, onSuccess = {
                        if (isAdded) Toast.makeText(requireContext(), "Payment submitted for verification!", Toast.LENGTH_SHORT).show()
                    }, onFailure = { e ->
                        if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                    })
                }
            })

            btns.addView(MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = "Cancel"
                textSize = 11.5f
                isAllCaps = false
                insetTop = 0
                insetBottom = 0
                cornerRadius = dp(8)
                setTextColor(requireContext().getColor(R.color.cafe_error))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)).apply { marginStart = dp(8) }
                setOnClickListener {
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Cancel Order #${ord.orderId.takeLast(6)}")
                        .setMessage("Are you sure you want to cancel this order?")
                        .setPositiveButton("Cancel Order") { _, _ ->
                            DashboardRepository.updateOrderStatus(ord.orderId, "Cancelled", actor, role, onSuccess = {
                                if (isAdded) Toast.makeText(requireContext(), "Order cancelled", Toast.LENGTH_SHORT).show()
                            }, onFailure = { e ->
                                if (isAdded) Toast.makeText(requireContext(), "Error: $e", Toast.LENGTH_SHORT).show()
                            })
                        }
                        .setNegativeButton("Keep", null)
                        .show()
                }
            })
            orderLayout.addView(btns)
        }

        binding.activeOrdersContainer.addView(card)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun getDrawableId(resName: String): Int = CafeUiHelper.getFoodDrawableId(resName)

    override fun onDestroyView() {
        menuListener?.remove()
        ordersListener?.remove()
        super.onDestroyView()
        _binding = null
    }
}
