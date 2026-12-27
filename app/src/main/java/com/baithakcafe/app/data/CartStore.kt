package com.baithakcafe.app.data

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.baithakcafe.app.data.models.MenuItem
import com.baithakcafe.app.data.models.OrderItem

data class CartLine(val item: MenuItem, val quantity: Int, val note: String = "") {
    val total: Double get() = item.price * quantity
}

data class Cart(val lines: List<CartLine> = emptyList()) {
    val count: Int get() = lines.sumOf { it.quantity }
    val subtotal: Double get() = lines.sumOf { it.total }
    val tax: Double get() = subtotal * TAX_RATE
    val total: Double get() = subtotal + tax

    fun quantityOf(id: String): Int = lines.firstOrNull { it.item.id == id }?.quantity ?: 0

    fun plus(item: MenuItem, quantity: Int, note: String = ""): Cart {
        val existing = lines.firstOrNull { it.item.id == item.id }
            ?: return Cart(lines + CartLine(item, quantity, note))
        val notes = listOf(existing.note, note).filter { it.isNotBlank() }.distinct().joinToString("; ")
        return Cart(lines.map { if (it === existing) it.copy(quantity = it.quantity + quantity, note = notes) else it })
    }

    fun withQuantity(id: String, quantity: Int): Cart =
        if (quantity <= 0) Cart(lines.filter { it.item.id != id })
        else Cart(lines.map { if (it.item.id == id) it.copy(quantity = quantity) else it })

    fun toOrderItems(orderNote: String): List<OrderItem> = lines.map { line ->
        OrderItem(
            itemId = line.item.id,
            itemName = line.item.name,
            price = line.item.price,
            quantity = line.quantity,
            instructions = listOf(line.note, orderNote.takeIf { it.isNotBlank() }?.let { "Order note: $it" }.orEmpty())
                .filter { it.isNotBlank() }.joinToString(" | ")
        )
    }

    companion object {
        const val TAX_RATE = 0.05
    }
}

/** Keeps the cart alive across screens and login. */
object CartStore {
    private val _cart = MutableLiveData(Cart())
    val cart: LiveData<Cart> get() = _cart
    val current: Cart get() = _cart.value ?: Cart()

    fun add(item: MenuItem, quantity: Int = 1, note: String = "") {
        _cart.value = current.plus(item, quantity, note)
    }

    fun setQuantity(id: String, quantity: Int) {
        _cart.value = current.withQuantity(id, quantity)
    }

    fun clear() {
        _cart.value = Cart()
    }
}
