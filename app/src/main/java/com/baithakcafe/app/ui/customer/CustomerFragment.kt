package com.baithakcafe.app.ui.customer

import android.animation.ValueAnimator
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.children
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import com.baithakcafe.app.R
import com.baithakcafe.app.data.Cart
import com.baithakcafe.app.data.CartStore
import com.baithakcafe.app.data.MenuCatalog
import com.baithakcafe.app.data.TableSession
import com.baithakcafe.app.data.models.MenuItem
import com.baithakcafe.app.data.models.Order
import com.baithakcafe.app.data.models.User
import com.baithakcafe.app.data.remote.AuthManager
import com.baithakcafe.app.data.remote.DashboardRepository
import com.baithakcafe.app.databinding.FragmentCustomerBinding
import com.baithakcafe.app.ui.auth.LoginSheet
import com.baithakcafe.app.ui.components.CafeUiHelper
import com.baithakcafe.app.ui.components.FoodPhotos
import com.baithakcafe.app.ui.components.Motion
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.firestore.ListenerRegistration

/** The menu: the first thing everyone sees, with or without an account. */
class CustomerFragment : Fragment(R.layout.fragment_customer) {

    private var _binding: FragmentCustomerBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: MenuAdapter
    private var menuListener: ListenerRegistration? = null
    private var ordersListener: ListenerRegistration? = null
    private val loops = mutableListOf<ValueAnimator>()

    private var menu: List<MenuItem> = MenuCatalog.items
    private var activeOrders: List<Order> = emptyList()
    private var category = MenuCatalog.ALL
    private var chipNames: List<String> = emptyList()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentCustomerBinding.bind(view)

        adapter = MenuAdapter(
            onOpen = { DishSheet.of(it).open(childFragmentManager) },
            onAdd = ::addWithFlight,
            onCancelOrder = ::confirmCancel
        )
        binding.menuList.layoutManager = GridLayoutManager(requireContext(), 2).apply { spanSizeLookup = adapter.spans }
        binding.menuList.adapter = adapter

        binding.loginButton.setOnClickListener { LoginSheet().open(childFragmentManager) }
        binding.avatarButton.setOnClickListener { AccountSheet().open(childFragmentManager) }
        binding.tableButton.setOnClickListener { TableSheet().open(childFragmentManager) }
        binding.cartBar.setOnClickListener { CartSheet().open(childFragmentManager) }
        binding.searchEditText.doAfterTextChanged {
            adapter.replayEntrance()
            render(scrollToTop = true)
        }

        loops += Motion.float(binding.heroBiryani)
        loops += Motion.float(binding.heroChai, distanceDp = 5, duration = 1700)

        showCategories()
        TableSession.number.observe(viewLifecycleOwner) { binding.tableTextView.text = "Table $it, tap to change" }
        CartStore.cart.observe(viewLifecycleOwner) { cart ->
            showCart(cart)
            render()
        }
        // Reconnects on every login and logout, since what Firestore lets us read depends on the user.
        AuthManager.session.observe(viewLifecycleOwner) { user ->
            showUser(user)
            observeMenu()
            observeOrders(user)
        }
    }

    private fun showUser(user: User?) {
        binding.loginButton.isVisible = user == null
        binding.avatarButton.isVisible = user != null
        if (user != null) {
            binding.avatarButton.text = user.name.ifBlank { user.email }.take(1).uppercase()
            Motion.pop(binding.avatarButton)
        }
    }

    private fun observeMenu() {
        menuListener?.remove()
        menuListener = DashboardRepository.observeMenuItems { items ->
            if (_binding == null) return@observeMenuItems
            menu = items
            binding.heroSubtitle.text = "${items.size} dishes, cooked when you order."
            showCategories()
            render()
        }
    }

    private fun observeOrders(user: User?) {
        ordersListener?.remove()
        ordersListener = null
        activeOrders = emptyList()
        if (user == null) {
            render()
            return
        }
        ordersListener = DashboardRepository.observeCustomerOrders(user.uid) { orders ->
            if (_binding == null) return@observeCustomerOrders
            val hadOrders = activeOrders.size
            activeOrders = orders.filter { OrderProgress.isActive(it.orderStatus) }
            render(scrollToTop = activeOrders.size > hadOrders)
        }
    }

    private fun showCategories() {
        val names = listOf(MenuCatalog.ALL) + (MenuCatalog.categories + menu.map { it.category }).distinct()
            .filter { name -> menu.any { it.category == name } }
        if (names == chipNames && binding.categoryContainer.childCount > 0) return
        chipNames = names
        if (category !in names) category = MenuCatalog.ALL
        val container = binding.categoryContainer
        container.removeAllViews()
        for (name in names) {
            val chip = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_chip)
                setPadding(dp(if (name == MenuCatalog.ALL) 18 else 8), 0, dp(16), 0)
                stateListAnimator = android.animation.AnimatorInflater.loadStateListAnimator(context, R.animator.press_scale)
                contentDescription = name
                isSelected = name == category
                setOnClickListener { selectCategory(name, this) }
            }
            if (name != MenuCatalog.ALL) {
                chip.addView(ImageView(requireContext()).apply {
                    setImageResource(CafeUiHelper.getFoodDrawableId(menu.first { it.category == name }.imageResName))
                }, LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(6) })
            }
            chip.addView(TextView(requireContext()).apply {
                text = name
                textSize = 14f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(ContextCompat.getColorStateList(context, R.color.chip_text))
                isDuplicateParentStateEnabled = true
            })
            container.addView(chip, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)).apply { marginEnd = dp(8) })
        }
    }

    private fun selectCategory(name: String, chip: View) {
        if (name == category) return
        category = name
        binding.categoryContainer.children.forEach { it.isSelected = it === chip }
        Motion.pop(chip, from = 0.88f)
        binding.categoryScroll.smoothScrollTo(chip.left - (binding.categoryScroll.width - chip.width) / 2, 0)
        adapter.replayEntrance()
        render(scrollToTop = true)
    }

    private fun render(scrollToTop: Boolean = false) {
        val b = _binding ?: return
        val query = b.searchEditText.text.toString().trim()
        val cart = CartStore.current
        val found = MenuCatalog.search(menu, category, query)
        val browsingAll = category == MenuCatalog.ALL && query.isEmpty()

        val rows = buildList {
            activeOrders.forEach { add(Row.ActiveOrder(it)) }
            if (browsingAll) {
                val byId = menu.associateBy { it.id }
                val popular = MenuCatalog.popularIds.mapNotNull { byId[it] }.filter { it.isAvailable }
                if (popular.isNotEmpty()) {
                    add(Row.Header("Regulars' favourites", ""))
                    add(Row.Popular(popular))
                }
            }
            if (found.isEmpty()) {
                add(Row.Empty(if (query.isEmpty()) "Nothing here right now." else "No dish matches \"$query\". Try chai, roll or karahi."))
            }
            val order = chipNames.withIndex().associate { it.value to it.index }
            found.groupBy { it.category }.toList().sortedBy { order[it.first] ?: Int.MAX_VALUE }.forEach { (name, dishes) ->
                add(Row.Header(name, "${dishes.size} ${if (dishes.size == 1) "dish" else "dishes"}"))
                dishes.forEach { add(Row.Dish(it, cart.quantityOf(it.id))) }
            }
            if (isNotEmpty() && last() is Row.Dish) add(Row.Credits)
        }
        adapter.submitList(rows) {
            if (scrollToTop) _binding?.menuList?.scrollToPosition(0)
        }
    }

    private fun showCart(cart: Cart) {
        val bar = binding.cartBar
        if (cart.count == 0) {
            if (bar.isVisible) {
                bar.animate().translationY(bar.height + dp(32).toFloat()).alpha(0f).setDuration(220)
                    .withEndAction { bar.visibility = View.INVISIBLE }.start()
            }
            return
        }
        binding.cartCount.text = cart.count.toString()
        binding.cartTotal.text = CafeUiHelper.formatRs(cart.total)
        bar.contentDescription = "View order, ${cart.count} items, ${CafeUiHelper.formatRs(cart.total)}"
        bar.animate().cancel()
        if (!bar.isVisible) {
            bar.visibility = View.VISIBLE
            bar.alpha = 1f
            bar.translationY = dp(110).toFloat()
        }
        bar.animate().withEndAction(null).alpha(1f).translationY(0f).setDuration(420)
            .setInterpolator(android.view.animation.OvershootInterpolator(1.4f)).start()
        Motion.pop(binding.cartCount, from = 0.7f)
    }

    /** Adds one, with the dish flying into the order bar. */
    private fun addWithFlight(item: MenuItem, source: View) {
        CartStore.add(item)
        val root = binding.homeRoot
        val rootAt = IntArray(2).also(root::getLocationInWindow)
        val from = IntArray(2).also(source::getLocationInWindow)
        val flyer = ImageView(requireContext()).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            FoodPhotos.show(this, item)
            elevation = dp(16).toFloat()
        }
        root.addView(flyer, ViewGroup.LayoutParams(source.width, source.height))
        flyer.x = (from[0] - rootAt[0]).toFloat()
        flyer.y = (from[1] - rootAt[1]).toFloat()
        val targetX = dp(50) - source.width / 2f
        val targetY = root.height - dp(50) - source.height / 2f
        flyer.animate().x(targetX).setDuration(480).start()
        android.animation.ObjectAnimator.ofFloat(flyer, View.Y, flyer.y, targetY).apply {
            duration = 480
            interpolator = android.view.animation.AnticipateInterpolator(1.2f)
            start()
        }
        flyer.animate().scaleX(.25f).scaleY(.25f).alpha(.4f).withEndAction { root.removeView(flyer) }.start()
    }

    private fun confirmCancel(order: Order) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Cancel this order?")
            .setMessage("The kitchen has not started it yet.")
            .setPositiveButton("Cancel order") { _, _ ->
                val user = AuthManager.cachedUser
                DashboardRepository.updateOrderStatus(
                    order.orderId, "Cancelled", user?.name.orEmpty().ifEmpty { "Customer" }, user?.role ?: "customer",
                    onSuccess = { context?.let { Toast.makeText(it, "Order cancelled", Toast.LENGTH_SHORT).show() } },
                    onFailure = { e -> context?.let { Toast.makeText(it, "Couldn't cancel: $e", Toast.LENGTH_LONG).show() } }
                )
            }
            .setNegativeButton("Keep it", null)
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroyView() {
        menuListener?.remove()
        ordersListener?.remove()
        loops.forEach { it.cancel() }
        loops.clear()
        chipNames = emptyList()
        binding.menuList.adapter = null
        super.onDestroyView()
        _binding = null
    }
}
