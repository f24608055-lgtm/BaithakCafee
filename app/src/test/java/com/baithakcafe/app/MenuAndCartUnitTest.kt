package com.baithakcafe.app

import com.baithakcafe.app.data.Cart
import com.baithakcafe.app.data.MenuCatalog
import com.baithakcafe.app.data.models.MenuItem
import com.baithakcafe.app.data.remote.DashboardRepository
import com.baithakcafe.app.ui.components.CafeUiHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MenuAndCartUnitTest {

    private val chai = MenuCatalog.items.first { it.id == "m1" }
    private val biryani = MenuCatalog.items.first { it.id == "m8" }

    @Test
    fun menuIsCompleteAndConsistent() {
        assertTrue(MenuCatalog.items.size >= 70)
        assertEquals(MenuCatalog.items.size, MenuCatalog.items.map { it.id }.toSet().size)
        assertTrue(MenuCatalog.items.all { it.price > 0 && it.name.isNotBlank() && it.description.isNotBlank() })
        assertTrue(MenuCatalog.popularIds.all { MenuCatalog.isBundled(it) })
        MenuCatalog.items.forEach {
            assertNotEquals("${it.name} has no picture", R.drawable.ic_baithak_logo, CafeUiHelper.getFoodDrawableId(it.imageResName))
        }
    }

    @Test
    fun ownerChangesOverrideTheStandardMenu() {
        val merged = MenuCatalog.merge(
            listOf(
                chai.copy(price = 999.0),
                biryani.copy(isDeleted = true),
                MenuItem(id = "x1", name = "Sunday Paya", category = "Specials of the day", price = 700.0),
                MenuItem(id = "x2", name = "classic beef burger", category = "Burgers", price = 1.0)
            )
        )
        assertEquals(999.0, merged.single { it.id == "m1" }.price, 0.0)
        assertFalse(merged.any { it.id == "m8" })
        assertTrue(merged.any { it.id == "x1" })
        assertEquals("same name must not appear twice", 1, merged.count { it.name.equals("Classic Beef Burger", true) })
        assertEquals(MenuCatalog.items.size, MenuCatalog.merge(emptyList()).size)
    }

    @Test
    fun searchLooksAtNamesAndIngredients() {
        assertTrue(MenuCatalog.search(MenuCatalog.items, MenuCatalog.ALL, " BIRYANI ").contains(biryani))
        assertTrue(MenuCatalog.search(MenuCatalog.items, MenuCatalog.ALL, "saffron").contains(biryani))
        assertTrue(MenuCatalog.search(MenuCatalog.items, "Pizza", "").all { it.category == "Pizza" })
        assertTrue(MenuCatalog.search(MenuCatalog.items, "Pizza", "chai").isEmpty())
    }

    @Test
    fun cartAddsUpAndMergesRepeats() {
        val cart = Cart().plus(chai, 1, "less sugar").plus(biryani, 2).plus(chai, 1, "extra hot")
        assertEquals(2, cart.lines.size)
        assertEquals(4, cart.count)
        assertEquals(2 * 140.0 + 2 * 550.0, cart.subtotal, 0.001)
        assertEquals(cart.subtotal * 1.05, cart.total, 0.001)
        assertEquals("less sugar; extra hot | Order note: birthday", cart.toOrderItems("birthday").first().instructions)
        assertEquals(1, cart.withQuantity("m1", 0).lines.size)
        assertEquals(5, cart.withQuantity("m1", 5).quantityOf("m1"))
    }

    @Test
    fun standardDishesDeductStock() {
        assertTrue(DashboardRepository.getRecipeIngredientsForMenuItem("bk_loaded_fries").any { it.inventoryItemId == "inv_potatoes" })
        assertTrue(DashboardRepository.getRecipeIngredientsForMenuItem("unknown").isEmpty())
    }
}
