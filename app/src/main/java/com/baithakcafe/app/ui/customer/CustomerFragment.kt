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

data class CustomerCartItem(
    val menuItem: MenuItem,
    var quantity: Int = 1,
    var instructions: String = ""
)

@SuppressLint("SetTextI18n")
class CustomerFragment : Fragment(R.layout.fragment_customer) {

    private var _binding: FragmentCustomerBinding? = null
    private val binding get() = _binding!!
    private var menuListener: ListenerRegistration? = null
    private var ordersListener: ListenerRegistration? = null
    private var currentUser: User? = null

    private val cartItems = mutableMapOf<String, CustomerCartItem>()
    private var currentSearchQuery = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentCustomerBinding.bind(view)

        FoodDetailFragment.onAddToCartCallback = { item, quantity, instructions ->
            val existing = cartItems[item.id]
            if (existing != null) {
                existing.quantity += quantity
                if (instructions.isNotBlank()) {
                    existing.instructions = if (existing.instructions.isBlank()) instructions else "${existing.instructions}; $instructions"
                }
            } else {
                cartItems[item.id] = CustomerCartItem(menuItem = item, quantity = quantity, instructions = instructions)
            }
            updateCartUI()
        }

        // Backend role verification for Customer portal
        AuthManager.verifyRole(
            allowedRoles = listOf("customer", "cashier", "manager", "owner"),
            onAuthorized = { user ->
                if (!isAdded) return@verifyRole
                currentUser = user
                setupCustomerUI(user)
                setupSearchInput()
                DashboardRepository.seedDefaultDataIfEmpty {
                    if (isAdded) loadMenuData()
                }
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

    private fun loadMenuData() {
        menuListener?.remove()
        menuListener = DashboardRepository.observeMenuItems("All", currentSearchQuery) { items ->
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
                // Display menu in vertical categories: Tea and Coffee, Snacks, Burgers, Sandwiches, Desserts, Cold Drinks, Breakfast
                val categories = listOf("Tea and Coffee", "Snacks", "Burgers", "Sandwiches", "Desserts", "Cold Drinks", "Breakfast")
                val grouped = items.groupBy { it.category }

                for (cat in categories) {
                    val catItems = grouped[cat] ?: continue
                    if (catItems.isEmpty()) continue

                    val headerTv = TextView(requireContext()).apply {
                        text = "☕🍔🍟 $cat"
                        setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleMedium)
                        setTextColor(requireContext().getColor(R.color.cafe_primary))
                        val p = (14 * resources.displayMetrics.density).toInt()
                        setPadding(0, p, 0, (6 * resources.displayMetrics.density).toInt())
                    }
                    binding.menuItemsContainer.addView(headerTv)

                    for (item in catItems) {
                        addVerticalMenuItemCard(item)
                    }
                }

                // Other categories if any
                for ((cat, catItems) in grouped) {
                    if (cat !in categories && catItems.isNotEmpty()) {
                        val headerTv = TextView(requireContext()).apply {
                            text = "📌 $cat"
                            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleMedium)
                            setTextColor(requireContext().getColor(R.color.cafe_primary))
                            val p = (14 * resources.displayMetrics.density).toInt()
                            setPadding(0, p, 0, (6 * resources.displayMetrics.density).toInt())
                        }
                        binding.menuItemsContainer.addView(headerTv)

                        for (item in catItems) {
                            addVerticalMenuItemCard(item)
                        }
                    }
                }
            }
        }
    }

    private fun addVerticalMenuItemCard(item: MenuItem) {
        val locale = Locale.getDefault()
        val cardLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val paddingPx = (12 * resources.displayMetrics.density).toInt()
            setPadding(paddingPx, paddingPx, paddingPx, paddingPx)
            isClickable = true
            isFocusable = true
            // Clicking anywhere on card selects and adds item to cart
            setOnClickListener {
                if (item.isAvailable) {
                    val existing = cartItems[item.id]
                    if (existing != null) {
                        existing.quantity += 1
                    } else {
                        cartItems[item.id] = CustomerCartItem(menuItem = item, quantity = 1, instructions = "")
                    }
                    updateCartUI()
                    Toast.makeText(requireContext(), "Selected & Added ${item.name} to Cart!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(requireContext(), "${item.name} is currently unavailable", Toast.LENGTH_SHORT).show()
                }
            }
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
            text = "PKR ${String.format(locale, "%.2f", item.price)} • Status: $availText"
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
            text = "View 3D & Instructions"
            textSize = 11f
            setOnClickListener {
                FoodDetailFragment.selectedMenuItemForDetail = item
                findNavController().navigate(R.id.action_customer_to_detail)
            }
        }

        val selectItemBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Select & Add"
            textSize = 11f
            isEnabled = item.isAvailable
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                marginStart = (8 * resources.displayMetrics.density).toInt()
            }
            layoutParams = params
            setOnClickListener {
                val existing = cartItems[item.id]
                if (existing != null) {
                    existing.quantity += 1
                } else {
                    cartItems[item.id] = CustomerCartItem(menuItem = item, quantity = 1, instructions = "")
                }
                updateCartUI()
                Toast.makeText(requireContext(), "Selected & Added ${item.name} to Cart", Toast.LENGTH_SHORT).show()
            }
        }

        buttonRow.addView(viewDetailsBtn)
        buttonRow.addView(selectItemBtn)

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
                text = "Your shopping cart is currently empty. Click any item above to select and place order."
                setTextColor(requireContext().getColor(R.color.muted_text))
                setPadding(0, 16, 0, 16)
            }
            binding.cartItemsContainer.addView(emptyTv)
        } else {
            for ((itemId, cartItem) in cartItems.toMap()) {
                val itemSubtotal = cartItem.menuItem.price * cartItem.quantity
                subtotal += itemSubtotal

                val cartRowContainer = LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.VERTICAL
                    val paddingPx = (6 * resources.displayMetrics.density).toInt()
                    setPadding(0, paddingPx, 0, paddingPx)
                }

                val topRowLayout = LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }

                val itemInfoTv = TextView(requireContext()).apply {
                    text = "${cartItem.menuItem.name} x ${cartItem.quantity}\nPKR ${String.format(locale, "%.2f", itemSubtotal)}"
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                    setTextColor(requireContext().getColor(R.color.main_text))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }

                val decBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = "-"
                    textSize = 12f
                    layoutParams = LinearLayout.LayoutParams((36 * resources.displayMetrics.density).toInt(), (36 * resources.displayMetrics.density).toInt())
                    setOnClickListener {
                        if (cartItem.quantity > 1) {
                            cartItem.quantity -= 1
                        } else {
                            cartItems.remove(itemId)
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
                        cartItem.quantity += 1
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
                        cartItems.remove(itemId)
                        updateCartUI()
                    }
                }

                topRowLayout.addView(itemInfoTv)
                topRowLayout.addView(decBtn)
                topRowLayout.addView(incBtn)
                topRowLayout.addView(removeBtn)

                val noteRowLayout = LinearLayout(requireContext()).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        topMargin = (2 * resources.displayMetrics.density).toInt()
                    }
                    layoutParams = params
                }

                val noteTv = TextView(requireContext()).apply {
                    val noteText = if (cartItem.instructions.isNotBlank()) "Note: ${cartItem.instructions}" else "No item instructions"
                    text = noteText
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                    setTextColor(if (cartItem.instructions.isNotBlank()) requireContext().getColor(R.color.cafe_primary) else requireContext().getColor(R.color.muted_text))
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }

                val editNoteBtn = MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                    text = if (cartItem.instructions.isNotBlank()) "Edit Note" else "Add Note"
                    textSize = 10f
                    setOnClickListener {
                        showEditItemInstructionsDialog(cartItem)
                    }
                }

                noteRowLayout.addView(noteTv)
                noteRowLayout.addView(editNoteBtn)

                cartRowContainer.addView(topRowLayout)
                cartRowContainer.addView(noteRowLayout)

                val divider = View(requireContext()).apply {
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                        setMargins(0, (4 * resources.displayMetrics.density).toInt(), 0, 0)
                    }
                    setBackgroundColor(requireContext().getColor(R.color.input_background))
                }

                binding.cartItemsContainer.addView(cartRowContainer)
                binding.cartItemsContainer.addView(divider)
            }
        }

        val tax = subtotal * 0.05 // 5% service charge / tax
        val total = subtotal + tax

        binding.subtotalTv.text = "PKR ${String.format(locale, "%.2f", subtotal)}"
        binding.cartTotalTv.text = "PKR ${String.format(locale, "%.2f", total)} (Inc. 5% Tax)"
    }

    private fun showEditItemInstructionsDialog(cartItem: CustomerCartItem) {
        val input = EditText(requireContext()).apply {
            hint = "e.g., Less sugar, extra spicy, no onions"
            setText(cartItem.instructions)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            val p = (16 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Special Instructions for ${cartItem.menuItem.name}")
            .setView(input)
            .setPositiveButton("Save Note") { dialog, _ ->
                cartItem.instructions = input.text.toString().trim()
                updateCartUI()
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun promptAndPlaceOrder() {
        if (cartItems.isEmpty()) {
            Toast.makeText(requireContext(), "Your shopping cart is empty! Select items from the menu to place order.", Toast.LENGTH_SHORT).show()
            return
        }

        val locale = Locale.getDefault()
        val selectedPaymentRadio = binding.paymentMethodRadioGroup.findViewById<RadioButton>(binding.paymentMethodRadioGroup.checkedRadioButtonId)
        val paymentMethod = if (selectedPaymentRadio?.id == R.id.radioEasypaisa) "Easypaisa" else "Cash"
        val generalInstructions = binding.orderInstructionsEditText.text?.toString()?.trim() ?: ""

        val subtotal = cartItems.values.sumOf { it.menuItem.price * it.quantity }
        val tax = subtotal * 0.05
        val totalAmount = subtotal + tax
        val tableNum = QrTableScannerFragment.activeTableNumber

        val summaryBuilder = StringBuilder()
        summaryBuilder.append("Table: ").append(tableNum).append("\n\nSelected Items:\n")
        for (cartItem in cartItems.values) {
            summaryBuilder.append("• ").append(cartItem.quantity).append("x ").append(cartItem.menuItem.name)
                .append(" - PKR ").append(String.format(locale, "%.2f", cartItem.menuItem.price * cartItem.quantity))
            if (cartItem.instructions.isNotBlank()) {
                summaryBuilder.append("\n  (Note: ").append(cartItem.instructions).append(")")
            }
            summaryBuilder.append("\n")
        }

        if (generalInstructions.isNotBlank()) {
            summaryBuilder.append("\nOrder Notes: ").append(generalInstructions).append("\n")
        }

        summaryBuilder.append("\nSubtotal: PKR ").append(String.format(locale, "%.2f", subtotal))
        summaryBuilder.append("\nTax (5%): PKR ").append(String.format(locale, "%.2f", tax))
        summaryBuilder.append("\nTotal Bill: PKR ").append(String.format(locale, "%.2f", totalAmount))
        summaryBuilder.append("\nPayment Option: ").append(paymentMethod)

        val dialogContainer = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val p = (16 * resources.displayMetrics.density).toInt()
            setPadding(p, p, p, p)
        }

        val messageTv = TextView(requireContext()).apply {
            text = summaryBuilder.toString()
            setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
            setTextColor(requireContext().getColor(R.color.main_text))
        }
        dialogContainer.addView(messageTv)

        var trxInputView: EditText? = null
        if (paymentMethod == "Easypaisa") {
            val easypaisaInfoTv = TextView(requireContext()).apply {
                text = "\nTransfer total bill to Baithak Café Easypaisa Account: 0300-1234567 (Title: Baithak Café).\nEnter Transaction ID below:"
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                setTextColor(requireContext().getColor(R.color.cafe_primary))
            }
            dialogContainer.addView(easypaisaInfoTv)

            trxInputView = EditText(requireContext()).apply {
                hint = "Enter Easypaisa TRX Reference (e.g. TRX-94821)"
                inputType = InputType.TYPE_CLASS_TEXT
                val p = (8 * resources.displayMetrics.density).toInt()
                setPadding(p, p, p, p)
            }
            dialogContainer.addView(trxInputView)
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Confirm & Place Order")
            .setView(dialogContainer)
            .setPositiveButton("Confirm Order") { dialog, _ ->
                val paymentRef = trxInputView?.text?.toString()?.trim() ?: ""
                if (paymentMethod == "Easypaisa" && paymentRef.isEmpty()) {
                    Toast.makeText(requireContext(), "Please enter Easypaisa TRX Reference ID", Toast.LENGTH_SHORT).show()
                } else {
                    val paymentStatus = if (paymentMethod == "Easypaisa") "Payment Submitted" else "Unpaid"
                    placeCustomerOrder(paymentMethod, paymentStatus, paymentRef, generalInstructions)
                }
                dialog.dismiss()
            }
            .setNegativeButton("Edit Order") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun placeCustomerOrder(paymentMethod: String, paymentStatus: String, paymentRef: String, generalInstructions: String) {
        val user = currentUser
        val uid = user?.uid ?: AuthManager.currentUid ?: "guest_user"
        val name = user?.name?.ifEmpty { "Customer" } ?: "Customer"
        val tableNum = QrTableScannerFragment.activeTableNumber
        val tableToken = QrTableScannerFragment.activeTableToken

        val orderItems = cartItems.values.map { cartItem ->
            val itemInstr = cartItem.instructions.trim()
            val finalInstr = when {
                itemInstr.isNotEmpty() && generalInstructions.isNotEmpty() -> "$itemInstr | Order Note: $generalInstructions"
                itemInstr.isNotEmpty() -> itemInstr
                generalInstructions.isNotEmpty() -> generalInstructions
                else -> "Table QR Order"
            }
            OrderItem(
                itemId = cartItem.menuItem.id,
                itemName = cartItem.menuItem.name,
                price = cartItem.menuItem.price,
                quantity = cartItem.quantity,
                instructions = finalInstr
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
                if (isAdded) {
                    binding.placeOrderButton.isEnabled = true
                    cartItems.clear()
                    binding.orderInstructionsEditText.setText("")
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
                    text = "No active orders. Select items from the menu below!"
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
