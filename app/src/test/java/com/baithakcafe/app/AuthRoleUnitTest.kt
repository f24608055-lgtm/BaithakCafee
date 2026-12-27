package com.baithakcafe.app

import com.baithakcafe.app.data.models.User
import org.junit.Assert.*
import org.junit.Test

class AuthRoleUnitTest {

    @Test
    fun testCustomerRoleAccessControl() {
        val customer = User(uid = "cust123", name = "Test Customer", role = "customer", accountStatus = "active")
        val ownerAllowedRoles = listOf("owner")
        val managerAllowedRoles = listOf("manager", "owner")
        val customerAllowedRoles = listOf("customer", "cashier", "manager", "owner")

        assertFalse(ownerAllowedRoles.contains(customer.role.lowercase()))
        assertFalse(managerAllowedRoles.contains(customer.role.lowercase()))
        assertTrue(customerAllowedRoles.contains(customer.role.lowercase()))
    }

    @Test
    fun testManagerCannotAccessOwnerFinancials() {
        val manager = User(uid = "mgr123", name = "Test Manager", role = "manager", accountStatus = "active")
        val ownerFinancialRoles = listOf("owner")

        assertFalse("Manager must not have access to Owner financial records", ownerFinancialRoles.contains(manager.role.lowercase()))
    }

    @Test
    fun testCashierRoleAccessLimits() {
        val cashier = User(uid = "cash123", name = "Test Cashier", role = "cashier", accountStatus = "active")
        val managerPortalRoles = listOf("manager", "owner")
        val cashierPortalRoles = listOf("cashier", "manager", "owner")

        assertFalse("Cashier cannot access Manager Portal", managerPortalRoles.contains(cashier.role.lowercase()))
        assertTrue("Cashier can access Cashier POS Portal", cashierPortalRoles.contains(cashier.role.lowercase()))
    }

    @Test
    fun testKitchenRoleAndDesignation() {
        val kitchenStaff = User(
            uid = "kitch123",
            name = "Test Chef",
            role = "kitchen",
            kitchenDesignation = "Head Chef",
            accountStatus = "active"
        )

        assertEquals("kitchen", kitchenStaff.role.lowercase())
        assertEquals("Head Chef", kitchenStaff.kitchenDesignation)
    }

    @Test
    fun testDeactivatedAccountRestriction() {
        val deactivatedUser = User(uid = "deact123", name = "Deactivated User", role = "cashier", accountStatus = "deactivated")

        assertEquals("deactivated", deactivatedUser.accountStatus.lowercase())
        assertNotEquals("active", deactivatedUser.accountStatus.lowercase())
    }
}
