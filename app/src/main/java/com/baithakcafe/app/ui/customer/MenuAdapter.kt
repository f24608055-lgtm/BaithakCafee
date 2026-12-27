package com.baithakcafe.app.ui.customer

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import com.baithakcafe.app.R
import com.baithakcafe.app.data.models.MenuItem
import com.baithakcafe.app.data.models.Order
import com.baithakcafe.app.databinding.ItemCreditsBinding
import com.baithakcafe.app.databinding.ItemDishBinding
import com.baithakcafe.app.databinding.ItemEmptyBinding
import com.baithakcafe.app.databinding.ItemHeaderBinding
import com.baithakcafe.app.databinding.ItemOrderBinding
import com.baithakcafe.app.databinding.ItemPopularBinding
import com.baithakcafe.app.databinding.ItemPopularDishBinding
import com.baithakcafe.app.ui.components.CafeUiHelper
import com.baithakcafe.app.ui.components.FoodPhotos
import com.baithakcafe.app.ui.components.Motion
import com.google.android.material.dialog.MaterialAlertDialogBuilder

sealed interface Row {
    val key: String

    data class ActiveOrder(val order: Order) : Row { override val key get() = "o:${order.orderId}" }
    data class Popular(val items: List<MenuItem>) : Row { override val key get() = "popular" }
    data class Header(val title: String, val detail: String) : Row { override val key get() = "h:$title" }
    data class Dish(val item: MenuItem, val inCart: Int) : Row { override val key get() = "d:${item.id}" }
    data object Credits : Row { override val key get() = "credits" }
    data class Empty(val message: String) : Row { override val key get() = "empty" }
}

class BoundHolder<B : ViewBinding>(val b: B) : RecyclerView.ViewHolder(b.root)

class MenuAdapter(
    private val onOpen: (MenuItem) -> Unit,
    private val onAdd: (MenuItem, View) -> Unit,
    private val onCancelOrder: (Order) -> Unit
) : ListAdapter<Row, RecyclerView.ViewHolder>(Diff) {

    /** Rows below this position have already made their entrance. */
    private var revealed = -1

    fun replayEntrance() {
        revealed = -1
    }

    val spans = object : GridLayoutManager.SpanSizeLookup() {
        override fun getSpanSize(position: Int) = if (currentList.getOrNull(position) is Row.Dish) 1 else 2
    }

    override fun getItemViewType(position: Int) = when (getItem(position)) {
        is Row.ActiveOrder -> R.layout.item_order
        is Row.Popular -> R.layout.item_popular
        is Row.Header -> R.layout.item_header
        is Row.Dish -> R.layout.item_dish
        is Row.Empty -> R.layout.item_empty
        is Row.Credits -> R.layout.item_credits
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            R.layout.item_order -> BoundHolder(ItemOrderBinding.inflate(inflater, parent, false))
            R.layout.item_popular -> BoundHolder(ItemPopularBinding.inflate(inflater, parent, false)).also {
                it.b.popularList.layoutManager = LinearLayoutManager(parent.context, RecyclerView.HORIZONTAL, false)
                it.b.popularList.adapter = PopularAdapter(onOpen)
            }
            R.layout.item_header -> BoundHolder(ItemHeaderBinding.inflate(inflater, parent, false))
            R.layout.item_dish -> BoundHolder(ItemDishBinding.inflate(inflater, parent, false))
            R.layout.item_credits -> BoundHolder(ItemCreditsBinding.inflate(inflater, parent, false))
            else -> BoundHolder(ItemEmptyBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val b = (holder as BoundHolder<*>).b
        when (val row = getItem(position)) {
            is Row.ActiveOrder -> bindOrder(b as ItemOrderBinding, row.order)
            is Row.Popular -> ((b as ItemPopularBinding).popularList.adapter as PopularAdapter).submitList(row.items)
            is Row.Header -> (b as ItemHeaderBinding).run {
                headerTitle.text = row.title
                headerCount.text = row.detail
            }
            is Row.Dish -> bindDish(b as ItemDishBinding, row)
            is Row.Empty -> (b as ItemEmptyBinding).emptyText.text = row.message
            is Row.Credits -> holder.itemView.setOnClickListener {
                MaterialAlertDialogBuilder(it.context).setTitle("Photo credits").setMessage(FoodPhotos.credits).setPositiveButton("Close", null).show()
            }
        }
        if (position > revealed) {
            Motion.riseIn(holder.itemView, delay = if (revealed < 0) position.coerceAtMost(8) * 40L else 0L)
            if (position >= 7) revealed = position
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: MutableList<Any>) {
        val row = getItem(position)
        val b = (holder as BoundHolder<*>).b
        when {
            // Only the quantity changed: touch the button, not the whole card.
            payloads.isNotEmpty() && b is ItemDishBinding && row is Row.Dish -> {
                bindAdd(b, row)
                Motion.pop(b.dishAdd)
            }
            payloads.isNotEmpty() && b is ItemOrderBinding && row is Row.ActiveOrder -> bindOrder(b, row.order)
            else -> onBindViewHolder(holder, position)
        }
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        holder.itemView.animate().cancel()
        holder.itemView.alpha = 1f
        holder.itemView.translationY = 0f
    }

    private fun bindDish(b: ItemDishBinding, row: Row.Dish) {
        val item = row.item
        b.dishTint.setBackgroundResource(CafeUiHelper.categoryTint(item.category))
        FoodPhotos.show(b.dishImage, item)
        b.dishImage.alpha = if (item.isAvailable) 1f else 0.4f
        b.soldOut.isVisible = !item.isAvailable
        b.dishName.text = item.name
        b.dishPrice.text = CafeUiHelper.formatRs(item.price)
        b.dishCard.setOnClickListener { onOpen(item) }
        b.dishAdd.setOnClickListener { onAdd(item, b.dishImage) }
        bindAdd(b, row)
    }

    private fun bindAdd(b: ItemDishBinding, row: Row.Dish) {
        b.dishAdd.isVisible = row.item.isAvailable
        b.dishAdd.contentDescription = "Add ${row.item.name}, ${row.inCart} in order"
        if (row.inCart > 0) {
            b.dishAdd.icon = null
            b.dishAdd.text = row.inCart.toString()
        } else {
            b.dishAdd.text = null
            b.dishAdd.setIconResource(R.drawable.ic_plus)
        }
    }

    private fun bindOrder(b: ItemOrderBinding, order: Order) {
        val (headline, progress) = OrderProgress.of(order.orderStatus)
        b.orderStatus.text = headline
        b.orderSummary.text = "${order.tableNumber}, ${CafeUiHelper.formatRs(order.totalAmount)}: " +
            order.items.joinToString { "${it.quantity} ${it.itemName}" }
        b.orderProgress.setProgressCompat(progress, true)
        b.orderCancel.isVisible = order.orderStatus.equals("Awaiting Payment", ignoreCase = true)
        b.orderCancel.setOnClickListener { onCancelOrder(order) }
    }

    private object Diff : DiffUtil.ItemCallback<Row>() {
        override fun areItemsTheSame(a: Row, b: Row) = a.key == b.key
        override fun areContentsTheSame(a: Row, b: Row) = a == b
        override fun getChangePayload(a: Row, b: Row): Any? = when {
            a is Row.Dish && b is Row.Dish && a.item == b.item -> "quantity"
            a is Row.ActiveOrder && b is Row.ActiveOrder -> "status"
            else -> null
        }
    }
}

private class PopularAdapter(private val onOpen: (MenuItem) -> Unit) :
    ListAdapter<MenuItem, BoundHolder<ItemPopularDishBinding>>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        BoundHolder(ItemPopularDishBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: BoundHolder<ItemPopularDishBinding>, position: Int) {
        val item = getItem(position)
        val b = holder.b
        b.popularCard.setCardBackgroundColor(
            ColorStateList.valueOf(b.root.context.getColor(CafeUiHelper.categoryTint(item.category)))
        )
        FoodPhotos.show(b.popularImage, item)
        b.popularName.text = item.name
        b.popularPrice.text = CafeUiHelper.formatRs(item.price)
        b.popularCard.setOnClickListener { onOpen(item) }
    }

    private object Diff : DiffUtil.ItemCallback<MenuItem>() {
        override fun areItemsTheSame(a: MenuItem, b: MenuItem) = a.id == b.id
        override fun areContentsTheSame(a: MenuItem, b: MenuItem) = a == b
    }
}

/** What each internal order status means to the customer, and how far along it is. */
object OrderProgress {
    fun of(status: String): Pair<String, Int> = when (status.lowercase()) {
        "awaiting payment" -> "Order received, pay at the table" to 15
        "payment submitted", "payment verification" -> "Checking your payment" to 30
        "pending confirmation", "pending" -> "Paid, waiting for the kitchen" to 45
        "confirmed" -> "Confirmed, in the kitchen queue" to 60
        "preparing", "in kitchen" -> "Being cooked now" to 80
        "ready" -> "Ready, on its way to you" to 95
        "completed" -> "Served" to 100
        "cancelled" -> "Cancelled" to 0
        else -> status to 15
    }

    fun isActive(status: String): Boolean = status.lowercase() !in setOf("completed", "cancelled")
}
